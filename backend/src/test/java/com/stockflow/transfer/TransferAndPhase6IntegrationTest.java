package com.stockflow.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import com.stockflow.auth.repository.RoleRepository;
import com.stockflow.auth.repository.UserRepository;
import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.inventory.dto.StockAdjustmentRequest;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.notification.entity.NotificationType;
import com.stockflow.notification.service.NotificationEvent;
import com.stockflow.notification.service.NotificationService;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransferAndPhase6IntegrationTest {

    private static final String TEST_PASSWORD = "TestPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryBalanceRepository balanceRepository;

    @Autowired
    private StockMovementRepository movementRepository;

    @Autowired
    private NotificationService notificationService;

    private String adminToken;
    private String inventoryToken;
    private String procurementToken;
    private String salesToken;
    private User inventoryUser;
    private String suffix;
    private Product product;
    private Warehouse sourceWh;
    private Warehouse destWh;

    @BeforeEach
    void setUp() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        adminToken = createUserAndLogin(RoleName.ADMIN).token();
        UserAndToken inv = createUserAndLogin(RoleName.INVENTORY_MANAGER);
        inventoryToken = inv.token();
        inventoryUser = inv.user();
        procurementToken = createUserAndLogin(RoleName.PROCUREMENT_MANAGER).token();
        salesToken = createUserAndLogin(RoleName.SALES_MANAGER).token();

        Category cat = categoryRepository.save(new Category("T6Cat-" + suffix, null, true));
        product = productRepository.save(new Product(
                "T6SKU-" + suffix, "=FormulaItem " + suffix, null, cat, "PCS",
                new BigDecimal("10.00"), new BigDecimal("25.00"), 5, true
        ));
        sourceWh = warehouseRepository.save(
                new Warehouse("T6SRC-" + suffix, "Source Hub", null, null, null, null, true)
        );
        destWh = warehouseRepository.save(
                new Warehouse("T6DST-" + suffix, "Dest Hub", null, null, null, null, true)
        );

        UserPrincipal seeder = new UserPrincipal(null, "seed@stockflow.local", "h", "Seed", true, List.of());
        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), sourceWh.getId(), MovementType.INITIAL_STOCK, 50, "Seed A", null, null
        ), seeder);
        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), destWh.getId(), MovementType.INITIAL_STOCK, 20, "Seed B", null, null
        ), seeder);
    }

    private UserAndToken createUserAndLogin(RoleName roleName) throws Exception {
        String email = roleName.name().toLowerCase() + "-p6-" + suffix + "@stockflow.local";
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User user = userRepository.save(new User(
                email, passwordEncoder.encode(TEST_PASSWORD), roleName.name(), true, Set.of(role)
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(email, TEST_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
        return new UserAndToken(user, token);
    }

    @Test
    void fullTransferWorkflowInTransitInvariantAndNotifications() throws Exception {
        // Same source and destination rejected
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransferPayload(
                                "TR-SAME-" + suffix, sourceWh.getId(), sourceWh.getId(),
                                LocalDate.now(), null, null,
                                List.of(new TransferItemPayload(product.getId(), 5))))))
                .andExpect(status().isUnprocessableEntity());

        // Create transfer of 10 units A -> B
        String trNum = "TR-" + suffix;
        MvcResult createdRes = mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransferPayload(
                                trNum, sourceWh.getId(), destWh.getId(),
                                LocalDate.now(), LocalDate.now().plusDays(2), "Rebalance",
                                List.of(new TransferItemPayload(product.getId(), 10))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();
        long transferId = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Submit -> Approve
        mockMvc.perform(post("/api/v1/transfers/{id}/submit", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        mockMvc.perform(post("/api/v1/transfers/{id}/approve", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Dispatch all 10: A=40, B=20, inTransit=10 (total=70 preserved)
        mockMvc.perform(post("/api/v1/transfers/{id}/dispatch", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ActionPayload(LocalDate.now(), "Shipped", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_TRANSIT"));

        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), sourceWh.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(40);
        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), destWh.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(20);

        // Duplicate dispatch -> 409; cancel while IN_TRANSIT -> 422
        mockMvc.perform(post("/api/v1/transfers/{id}/dispatch", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ActionPayload(LocalDate.now(), "Retry", null))))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/transfers/{id}/cancel", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isUnprocessableEntity());

        // Partial receive 4 -> PARTIALLY_RECEIVED, A=40, B=24, inTransit=6
        mockMvc.perform(post("/api/v1/transfers/{id}/receive", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ActionPayload(
                                LocalDate.now(), "Batch 1",
                                List.of(new ActionItemPayload(product.getId(), 4))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARTIALLY_RECEIVED"));

        // Over-receive 7 -> 422
        mockMvc.perform(post("/api/v1/transfers/{id}/receive", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ActionPayload(
                                LocalDate.now(), "Too much",
                                List.of(new ActionItemPayload(product.getId(), 7))))))
                .andExpect(status().isUnprocessableEntity());

        // Final receive 6 -> RECEIVED, A=40, B=30, inTransit=0 (total=70 preserved)
        mockMvc.perform(post("/api/v1/transfers/{id}/receive", transferId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ActionPayload(LocalDate.now(), "Final", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"));

        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), destWh.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(30);
        assertThat(movementRepository.findFiltered(product.getId(), sourceWh.getId(),
                MovementType.TRANSFER_OUT, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);
        assertThat(movementRepository.findFiltered(product.getId(), destWh.getId(),
                MovementType.TRANSFER_IN, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);

        // Notifications created for inventoryUser (dispatched + received = 2)
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(2));

        MvcResult notifList = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andReturn();
        long notifId = objectMapper.readTree(notifList.getResponse().getContentAsString())
                .path("data").path("content").get(0).path("id").asLong();

        // Privacy check: even ADMIN cannot access inventoryUser's notification!
        mockMvc.perform(get("/api/v1/notifications/{id}", notifId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Deduplication check
        notificationService.createIfNotDuplicate(new NotificationEvent(
                inventoryUser.getId(), NotificationType.TRANSFER_DISPATCHED,
                "Dup", "Dup msg", "WAREHOUSE_TRANSFER", String.valueOf(transferId),
                "TRANSFER_DISPATCHED:" + transferId
        ));
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(2));

        // Mark one read & mark all read
        mockMvc.perform(patch("/api/v1/notifications/{id}/read", notifId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));
        mockMvc.perform(post("/api/v1/notifications/read-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));
    }

    @Test
    void analyticsReportsCsvFormulaProtectionAndRbacWork() throws Exception {
        // Analytics endpoints
        mockMvc.perform(get("/api/v1/analytics/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inventory.totalActiveProducts").isNumber());

        mockMvc.perform(get("/api/v1/analytics/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/analytics/sales")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/analytics/procurement")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken))
                .andExpect(status().isOk());

        // CSV export neutralizes leading '=' in product name
        MvcResult csvRes = mockMvc.perform(get("/api/v1/reports/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .param("productId", String.valueOf(product.getId()))
                        .param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("inventory-report.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("'=FormulaItem " + suffix);

        // RBAC restrictions
        mockMvc.perform(get("/api/v1/analytics/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/analytics/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransferPayload(
                                "TR-FORB-" + suffix, sourceWh.getId(), destWh.getId(),
                                LocalDate.now(), null, null,
                                List.of(new TransferItemPayload(product.getId(), 1))))))
                .andExpect(status().isForbidden());
    }

    private record UserAndToken(User user, String token) {
    }

    private record LoginPayload(String email, String password) {
    }

    private record TransferItemPayload(Long productId, Integer requestedQty) {
    }

    private record TransferPayload(
            String transferNumber,
            Long sourceWarehouseId,
            Long destinationWarehouseId,
            LocalDate transferDate,
            LocalDate expectedArrivalDate,
            String notes,
            List<TransferItemPayload> items
    ) {
    }

    private record ActionItemPayload(Long productId, Integer quantity) {
    }

    private record ActionPayload(LocalDate actionDate, String notes, List<ActionItemPayload> items) {
    }
}
