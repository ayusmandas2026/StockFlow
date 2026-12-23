package com.stockflow.procurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SupplierProcurementIntegrationTest {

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
    private InventoryBalanceRepository balanceRepository;

    @Autowired
    private StockMovementRepository movementRepository;

    private String adminToken;
    private String procurementToken;
    private String inventoryToken;
    private String salesToken;
    private String suffix;
    private Product product;
    private Warehouse warehouse;

    @BeforeEach
    void setUp() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        adminToken = createUserAndLogin(RoleName.ADMIN);
        procurementToken = createUserAndLogin(RoleName.PROCUREMENT_MANAGER);
        inventoryToken = createUserAndLogin(RoleName.INVENTORY_MANAGER);
        salesToken = createUserAndLogin(RoleName.SALES_MANAGER);

        Category category = categoryRepository.save(new Category("ProcCat-" + suffix, null, true));
        product = productRepository.save(new Product(
                "PSKU-" + suffix, "Proc Item " + suffix, null, category, "PCS",
                new BigDecimal("10.00"), new BigDecimal("25.00"), 5, true
        ));
        warehouse = warehouseRepository.save(
                new Warehouse("PWH-" + suffix, "Proc Warehouse", "1 St", "NYC", "NY", "10001", true)
        );
    }

    private String createUserAndLogin(RoleName roleName) throws Exception {
        String email = roleName.name().toLowerCase() + "-p4-" + suffix + "@stockflow.local";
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

    private long createSupplier(String token, String code) throws Exception {
        SupplierPayload payload = new SupplierPayload(
                code, "Supplier " + code, "John Doe", code.toLowerCase() + "@sup.test", "555-0199",
                "10 Vendor Ln", "Austin", "TX", "US", "78701", "GSTIN12345", "Net 30", true
        );
        MvcResult result = mockMvc.perform(post("/api/v1/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    @Test
    void fullProcurementWorkflowPartialAndFullReceiptsWithoutEarlyStockChange() throws Exception {
        long supplierId = createSupplier(procurementToken, "SUP-" + suffix);

        // Link supplier-product
        mockMvc.perform(post("/api/v1/suppliers/{id}/products", supplierId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SupplierProductPayload(
                                product.getId(), "VEND-P1", new BigDecimal("11.25"), 5, 4, true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.unitPurchasePrice").value(11.25));

        // Duplicate supplier-product link rejected
        mockMvc.perform(post("/api/v1/suppliers/{id}/products", supplierId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SupplierProductPayload(
                                product.getId(), "VEND-P1", new BigDecimal("11.25"), 5, 4, true))))
                .andExpect(status().isConflict());

        // Create PO (DRAFT) -> must NOT increase inventory
        String poNumber = "PO-" + suffix;
        PoPayload poPayload = new PoPayload(
                poNumber, supplierId, warehouse.getId(), LocalDate.now(), LocalDate.now().plusDays(7), "Test PO",
                List.of(new PoItemPayload(product.getId(), 10, new BigDecimal("12.00"), new BigDecimal("10")))
        );
        MvcResult poResult = mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.totalAmount").value(132.0))
                .andReturn();
        long poId = objectMapper.readTree(poResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId())).isEmpty();

        // Update draft PO
        mockMvc.perform(put("/api/v1/purchase-orders/{id}", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poPayload)))
                .andExpect(status().isOk());

        // Submit -> PENDING_APPROVAL
        mockMvc.perform(post("/api/v1/purchase-orders/{id}/submit", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        // Approve by ADMIN (different user than creator) -> APPROVED, still NO inventory increase
        mockMvc.perform(post("/api/v1/purchase-orders/{id}/approve", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId())).isEmpty();

        // Partial receipt #1 (qty 4 of 10) -> PARTIALLY_RECEIVED, inventory = 4
        String gr1Num = "GR1-" + suffix;
        String idem1 = "idem-gr1-" + suffix;
        mockMvc.perform(post("/api/v1/goods-receipts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GrPayload(
                                gr1Num, poId, LocalDate.now(), "DEL-1", idem1, "First batch",
                                List.of(new GrItemPayload(product.getId(), 4))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.receiptNumber").value(gr1Num.toUpperCase()));

        // Duplicate idempotency key rejected
        mockMvc.perform(post("/api/v1/goods-receipts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GrPayload(
                                "GRDUP-" + suffix, poId, LocalDate.now(), "DEL-1", idem1, "Retry",
                                List.of(new GrItemPayload(product.getId(), 1))))))
                .andExpect(status().isConflict());

        // Over-receiving rejected (outstanding is 6, try 7)
        mockMvc.perform(post("/api/v1/goods-receipts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GrPayload(
                                "GROVER-" + suffix, poId, LocalDate.now(), "DEL-2", null, "Too many",
                                List.of(new GrItemPayload(product.getId(), 7))))))
                .andExpect(status().isUnprocessableEntity());

        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(4);

        // Partial receipt #2 (qty 6 of remaining 6) -> RECEIVED, inventory = 10
        mockMvc.perform(post("/api/v1/goods-receipts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new GrPayload(
                                "GR2-" + suffix, poId, LocalDate.now(), "DEL-2", null, "Final batch",
                                List.of(new GrItemPayload(product.getId(), 6))))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/purchase-orders/{id}", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RECEIVED"));

        mockMvc.perform(get("/api/v1/purchase-orders/{id}/receipts", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), warehouse.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(10);
        assertThat(movementRepository.findFiltered(product.getId(), warehouse.getId(),
                com.stockflow.inventory.entity.MovementType.PURCHASE_RECEIPT,
                org.springframework.data.domain.PageRequest.of(0, 10)).getTotalElements()).isEqualTo(2);

        // Stock movements remain immutable (405 on DELETE)
        mockMvc.perform(delete("/api/v1/inventory/movements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void selfApprovalBlockedAndRbacEnforcedAcrossAllFourRoles() throws Exception {
        long supplierId = createSupplier(adminToken, "SUPR-" + suffix);

        PoPayload poPayload = new PoPayload(
                "PO-SELF-" + suffix, supplierId, warehouse.getId(), LocalDate.now(), null, null,
                List.of(new PoItemPayload(product.getId(), 5, new BigDecimal("10.00"), BigDecimal.ZERO))
        );
        MvcResult poResult = mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        long poId = objectMapper.readTree(poResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/purchase-orders/{id}/submit", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Same ADMIN cannot approve their own PO
        mockMvc.perform(post("/api/v1/purchase-orders/{id}/approve", poId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));

        // PROCUREMENT_MANAGER and INVENTORY_MANAGER cannot approve/reject POs
        for (String token : new String[]{procurementToken, inventoryToken}) {
            mockMvc.perform(post("/api/v1/purchase-orders/{id}/approve", poId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        // INVENTORY_MANAGER can read suppliers/POs/receipts but cannot write suppliers or create receipts
        mockMvc.perform(get("/api/v1/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SupplierPayload(
                                "NO-" + suffix, "No Co", null, "no@co.test", null,
                                null, null, null, null, null, null, null, true))))
                .andExpect(status().isForbidden());

        // SALES_MANAGER cannot access supplier/procurement write or admin endpoints
        mockMvc.perform(get("/api/v1/suppliers")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/purchase-orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poPayload)))
                .andExpect(status().isForbidden());
    }

    private record LoginPayload(String email, String password) {
    }

    private record SupplierPayload(
            String code,
            String companyName,
            String contactPerson,
            String email,
            String phone,
            String address,
            String city,
            String state,
            String country,
            String postalCode,
            String gstin,
            String paymentTerms,
            Boolean active
    ) {
    }

    private record SupplierProductPayload(
            Long productId,
            String supplierProductCode,
            BigDecimal unitPurchasePrice,
            Integer minOrderQty,
            Integer leadTimeDays,
            Boolean active
    ) {
    }

    private record PoItemPayload(Long productId, Integer orderedQty, BigDecimal unitPrice, BigDecimal taxRate) {
    }

    private record PoPayload(
            String poNumber,
            Long supplierId,
            Long warehouseId,
            LocalDate orderDate,
            LocalDate expectedDeliveryDate,
            String notes,
            List<PoItemPayload> items
    ) {
    }

    private record GrItemPayload(Long productId, Integer receivedQty) {
    }

    private record GrPayload(
            String receiptNumber,
            Long purchaseOrderId,
            LocalDate receivedDate,
            String supplierDeliveryReference,
            String idempotencyKey,
            String notes,
            List<GrItemPayload> items
    ) {
    }
}
