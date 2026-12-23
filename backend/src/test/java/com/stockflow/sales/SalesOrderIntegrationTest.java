package com.stockflow.sales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.inventory.service.InventoryService;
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
class SalesOrderIntegrationTest {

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

    private String adminToken;
    private String salesToken;
    private String inventoryToken;
    private String procurementToken;
    private String suffix;
    private Product productA;
    private Product productB;
    private Warehouse warehouse;

    @BeforeEach
    void setUp() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        adminToken = createUserAndLogin(RoleName.ADMIN);
        salesToken = createUserAndLogin(RoleName.SALES_MANAGER);
        inventoryToken = createUserAndLogin(RoleName.INVENTORY_MANAGER);
        procurementToken = createUserAndLogin(RoleName.PROCUREMENT_MANAGER);

        Category category = categoryRepository.save(new Category("SalesCat-" + suffix, null, true));
        productA = productRepository.save(new Product(
                "SSKU-A-" + suffix, "Item A " + suffix, null, category, "PCS",
                new BigDecimal("10.00"), new BigDecimal("25.00"), 5, true
        ));
        productB = productRepository.save(new Product(
                "SSKU-B-" + suffix, "Item B " + suffix, null, category, "PCS",
                new BigDecimal("20.00"), new BigDecimal("50.00"), 5, true
        ));
        warehouse = warehouseRepository.save(
                new Warehouse("SWH-" + suffix, "Sales Hub", "1 St", "NYC", "NY", "10001", true)
        );

        UserPrincipal seeder = new UserPrincipal(null, "seed@stockflow.local", "h", "Seed", true, List.of());
        inventoryService.adjustStock(new StockAdjustmentRequest(
                productA.getId(), warehouse.getId(), MovementType.INITIAL_STOCK, 100, "Seed A", null, null
        ), seeder);
        inventoryService.adjustStock(new StockAdjustmentRequest(
                productB.getId(), warehouse.getId(), MovementType.INITIAL_STOCK, 5, "Seed B", null, null
        ), seeder);
    }

    private String createUserAndLogin(RoleName roleName) throws Exception {
        String email = roleName.name().toLowerCase() + "-p5-" + suffix + "@stockflow.local";
        Role role = roleRepository.findByName(roleName).orElseThrow();
        userRepository.save(new User(
                email, passwordEncoder.encode(TEST_PASSWORD), roleName.name(), true, Set.of(role)
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(email, TEST_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private long createCustomer(String token, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CustomerPayload(
                                code, "Customer " + code, "BUSINESS", code.toLowerCase() + "@cust.test",
                                "555-0101", "1 Bill", "1 Ship", "NYC", "NY", "US", "10001", "GST123", true
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    @Test
    void fullSalesOrderReserveFulfilAndAtomicFailureFlow() throws Exception {
        long customerId = createCustomer(salesToken, "CUST-" + suffix);

        // Create SO with 20 of productA (unit 25, discount 50, tax 10%) -> gross 500, taxable 450, tax 45, total 495
        SoPayload payload = new SoPayload(
                "SO-" + suffix, customerId, warehouse.getId(), LocalDate.now(), LocalDate.now().plusDays(3), "Note",
                List.of(new SoItemPayload(productA.getId(), 20, new BigDecimal("25.00"),
                        new BigDecimal("50.00"), new BigDecimal("10")))
        );
        MvcResult createRes = mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.subtotal").value(500.0))
                .andExpect(jsonPath("$.data.discountAmount").value(50.0))
                .andExpect(jsonPath("$.data.taxAmount").value(45.0))
                .andExpect(jsonPath("$.data.totalAmount").value(495.0))
                .andReturn();
        long soId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Update draft SO
        mockMvc.perform(put("/api/v1/sales-orders/{id}", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        // Submit -> PENDING_CONFIRMATION
        mockMvc.perform(post("/api/v1/sales-orders/{id}/submit", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRMATION"));

        // Confirm -> reserves 20, on-hand stays 100, available becomes 80
        mockMvc.perform(post("/api/v1/sales-orders/{id}/confirm", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        InventoryBalance afterConfirm = balanceRepository
                .findByProductIdAndWarehouseId(productA.getId(), warehouse.getId()).orElseThrow();
        assertThat(afterConfirm.getOnHandQty()).isEqualTo(100);
        assertThat(afterConfirm.getReservedQty()).isEqualTo(20);
        assertThat(afterConfirm.getAvailableQty()).isEqualTo(80);

        // Duplicate confirm returns 409
        mockMvc.perform(post("/api/v1/sales-orders/{id}/confirm", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isConflict());

        // Reservation visible on /api/v1/inventory/reservations
        mockMvc.perform(get("/api/v1/inventory/reservations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .param("salesOrderId", String.valueOf(soId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].reservedQty").value(20));

        // Partial fulfil 8 with idempotency key
        String idemKey = "fulfil-1-" + suffix;
        mockMvc.perform(post("/api/v1/sales-orders/{id}/fulfil", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FulfilPayload(
                                LocalDate.now(), idemKey, "Batch 1",
                                List.of(new FulfilItemPayload(productA.getId(), 8))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PARTIALLY_FULFILLED"));

        // Duplicate fulfilment rejected with 409
        mockMvc.perform(post("/api/v1/sales-orders/{id}/fulfil", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FulfilPayload(
                                LocalDate.now(), idemKey, "Retry",
                                List.of(new FulfilItemPayload(productA.getId(), 1))))))
                .andExpect(status().isConflict());

        // Over-fulfilment rejected (remaining is 12, try 15)
        mockMvc.perform(post("/api/v1/sales-orders/{id}/fulfil", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new FulfilPayload(
                                LocalDate.now(), null, "Too many",
                                List.of(new FulfilItemPayload(productA.getId(), 15))))))
                .andExpect(status().isUnprocessableEntity());

        InventoryBalance afterPartial = balanceRepository
                .findByProductIdAndWarehouseId(productA.getId(), warehouse.getId()).orElseThrow();
        assertThat(afterPartial.getOnHandQty()).isEqualTo(92);
        assertThat(afterPartial.getReservedQty()).isEqualTo(12);
        assertThat(afterPartial.getAvailableQty()).isEqualTo(80);

        // Cancel partially fulfilled order -> releases remaining 12, does NOT restore fulfilled 8
        mockMvc.perform(post("/api/v1/sales-orders/{id}/cancel", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Customer cancelled balance\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        InventoryBalance afterCancel = balanceRepository
                .findByProductIdAndWarehouseId(productA.getId(), warehouse.getId()).orElseThrow();
        assertThat(afterCancel.getOnHandQty()).isEqualTo(92);
        assertThat(afterCancel.getReservedQty()).isZero();
        assertThat(afterCancel.getAvailableQty()).isEqualTo(92);

        // Duplicate cancellation returns 409
        mockMvc.perform(post("/api/v1/sales-orders/{id}/cancel", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isConflict());

        // Order history & SALES_FULFILMENT movement recorded
        mockMvc.perform(get("/api/v1/sales-orders/{id}/history", soId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(6));

        assertThat(movementRepository.findFiltered(productA.getId(), warehouse.getId(),
                MovementType.SALES_FULFILMENT, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);

        // Multi-product order atomic rollback: A has 92 (req 10), B has 5 (req 10) -> NO partial reservation on A
        SoPayload multiPayload = new SoPayload(
                "SO-MULTI-" + suffix, customerId, warehouse.getId(), LocalDate.now(), null, null,
                List.of(
                        new SoItemPayload(productA.getId(), 10, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO),
                        new SoItemPayload(productB.getId(), 10, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO)
                )
        );
        MvcResult multiRes = mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(multiPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        long multiId = objectMapper.readTree(multiRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/sales-orders/{id}/submit", multiId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/sales-orders/{id}/confirm", multiId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isUnprocessableEntity());

        InventoryBalance prodAAfterFail = balanceRepository
                .findByProductIdAndWarehouseId(productA.getId(), warehouse.getId()).orElseThrow();
        assertThat(prodAAfterFail.getReservedQty()).isZero();
    }

    @Test
    void inactiveCustomerRejectedAndRbacEnforcedForAllFourRoles() throws Exception {
        long customerId = createCustomer(adminToken, "CRBAC-" + suffix);

        mockMvc.perform(patch("/api/v1/customers/{id}/status", customerId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk());

        SoPayload payload = new SoPayload(
                "SO-INACT-" + suffix, customerId, warehouse.getId(), LocalDate.now(), null, null,
                List.of(new SoItemPayload(productA.getId(), 1, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO))
        );
        mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isUnprocessableEntity());

        // INVENTORY_MANAGER can read sales orders/customers but cannot create/modify
        mockMvc.perform(get("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());

        // PROCUREMENT_MANAGER cannot read or write sales orders/customers
        mockMvc.perform(get("/api/v1/customers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/sales-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());
    }

    private record LoginPayload(String email, String password) {
    }

    private record CustomerPayload(
            String code,
            String name,
            String customerType,
            String email,
            String phone,
            String billingAddress,
            String shippingAddress,
            String city,
            String state,
            String country,
            String postalCode,
            String gstin,
            Boolean active
    ) {
    }

    private record SoItemPayload(
            Long productId,
            Integer orderedQty,
            BigDecimal unitSellingPrice,
            BigDecimal discountAmount,
            BigDecimal taxRate
    ) {
    }

    private record SoPayload(
            String soNumber,
            Long customerId,
            Long warehouseId,
            LocalDate orderDate,
            LocalDate expectedDeliveryDate,
            String notes,
            List<SoItemPayload> items
    ) {
    }

    private record FulfilItemPayload(Long productId, Integer quantity) {
    }

    private record FulfilPayload(
            LocalDate fulfilmentDate,
            String idempotencyKey,
            String notes,
            List<FulfilItemPayload> items
    ) {
    }
}
