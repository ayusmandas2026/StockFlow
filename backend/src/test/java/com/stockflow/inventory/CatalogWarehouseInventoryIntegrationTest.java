package com.stockflow.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import com.stockflow.auth.repository.RoleRepository;
import com.stockflow.auth.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogWarehouseInventoryIntegrationTest {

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
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String inventoryToken;
    private String procurementToken;
    private String salesToken;
    private String suffix;

    @BeforeEach
    void setUp() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        adminToken = createUserAndLogin(RoleName.ADMIN);
        inventoryToken = createUserAndLogin(RoleName.INVENTORY_MANAGER);
        procurementToken = createUserAndLogin(RoleName.PROCUREMENT_MANAGER);
        salesToken = createUserAndLogin(RoleName.SALES_MANAGER);
    }

    private String createUserAndLogin(RoleName roleName) throws Exception {
        String email = roleName.name().toLowerCase() + "-" + suffix + "@stockflow.local";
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

    private long createCategory(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CategoryPayload(name, "Test cat", true))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private long createProduct(String token, String sku, String name, long categoryId, int reorderLevel)
            throws Exception {
        ProductPayload payload = new ProductPayload(
                sku, name, "Description", categoryId, "PCS",
                new BigDecimal("10.00"), new BigDecimal("25.00"), reorderLevel, true
        );
        MvcResult result = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private long createWarehouse(String token, String code, String name, boolean active) throws Exception {
        WarehousePayload payload = new WarehousePayload(code, name, "123 St", "City", "ST", "10001", active);
        MvcResult result = mockMvc.perform(post("/api/v1/warehouses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    @Test
    void categoryProductAndWarehouseFullLifecycleWithConstraints() throws Exception {
        String catName = "Electronics-" + suffix;
        long categoryId = createCategory(inventoryToken, catName);

        // Duplicate category name rejected
        mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CategoryPayload(catName.toUpperCase(), "Dup", true))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));

        String sku = "sku-" + suffix;
        long productId = createProduct(inventoryToken, sku, "Thermal Sensor " + suffix, categoryId, 10);

        // Normalized SKU returned & duplicate SKU rejected
        mockMvc.perform(get("/api/v1/products/{id}", productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sku").value(sku.toUpperCase()));

        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProductPayload(
                                sku, "Dup Sensor", null, categoryId, "PCS",
                                BigDecimal.ONE, BigDecimal.TEN, 2, true))))
                .andExpect(status().isConflict());

        // Search by SKU & filter by category
        mockMvc.perform(get("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesToken)
                        .param("search", suffix)
                        .param("categoryId", String.valueOf(categoryId))
                        .param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        // Category referenced by product cannot be deleted
        mockMvc.perform(delete("/api/v1/categories/{id}", categoryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Product status toggle
        mockMvc.perform(patch("/api/v1/products/{id}/status", productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        // Warehouse create, update, deactivate
        long warehouseId = createWarehouse(inventoryToken, "wh-" + suffix, "Main Hub", true);
        mockMvc.perform(put("/api/v1/warehouses/{id}", warehouseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new WarehousePayload(
                                "wh-" + suffix, "Updated Hub", "456 Ave", "City", "ST", "10002", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated Hub"));

        mockMvc.perform(patch("/api/v1/warehouses/{id}/status", warehouseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        // Inactive warehouse rejects inventory adjustments
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "INITIAL_STOCK", 20, "Opening", "REF-1", null))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    void inventoryAdjustmentsMovementsLowStockAndConstraintsWork() throws Exception {
        long categoryId = createCategory(adminToken, "Hardware-" + suffix);
        long productId = createProduct(adminToken, "HW-" + suffix, "Bolt Pack " + suffix, categoryId, 15);
        long warehouseId = createWarehouse(adminToken, "WHI-" + suffix, "Inv Hub", true);
        String idemKey = "idem-" + suffix;

        // INITIAL_STOCK
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "INITIAL_STOCK", 20, "Opening balance", "INIT-1", idemKey))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.previousOnHandQty").value(0))
                .andExpect(jsonPath("$.data.newOnHandQty").value(20))
                .andExpect(jsonPath("$.data.movementType").value("INITIAL_STOCK"));

        // Duplicate idempotency key rejected
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "ADJUSTMENT_IN", 5, "Retry", "INIT-1", idemKey))))
                .andExpect(status().isConflict());

        // ADJUSTMENT_IN
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "ADJUSTMENT_IN", 10, "Cycle count surplus", "CC-1", null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.previousOnHandQty").value(20))
                .andExpect(jsonPath("$.data.newOnHandQty").value(30));

        // ADJUSTMENT_OUT bringing available stock (12) <= reorderLevel (15) -> low stock
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "ADJUSTMENT_OUT", 18, "Damaged goods", "DMG-1", null))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.previousOnHandQty").value(30))
                .andExpect(jsonPath("$.data.newOnHandQty").value(12));

        // Negative stock rejected
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "ADJUSTMENT_OUT", 50, "Over-deduct", null, null))))
                .andExpect(status().isUnprocessableEntity());

        // Low-stock endpoint finds the product
        mockMvc.perform(get("/api/v1/inventory/low-stock")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + procurementToken)
                        .param("warehouseId", String.valueOf(warehouseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].availableQty").value(12))
                .andExpect(jsonPath("$.data.content[0].lowStock").value(true));

        // Reserved qty constraint enforced by service
        MvcResult invList = mockMvc.perform(get("/api/v1/inventory")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId))
                        .param("warehouseId", String.valueOf(warehouseId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode bal = objectMapper.readTree(invList.getResponse().getContentAsString())
                .path("data").path("content").get(0);
        long balanceId = bal.path("id").asLong();

        jdbcTemplate.update("UPDATE inventory_balances SET reserved_qty = 10 WHERE id = ?", balanceId);
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + inventoryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                productId, warehouseId, "ADJUSTMENT_OUT", 5, "Below reserved", null, null))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Cannot reduce on-hand stock below reserved quantity"));

        // Product referenced by inventory/movements cannot be deleted
        mockMvc.perform(delete("/api/v1/products/{id}", productId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // Stock movements recorded (3 entries) and cannot be edited or deleted via API
        mockMvc.perform(get("/api/v1/inventory/movements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .param("productId", String.valueOf(productId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3));

        mockMvc.perform(delete("/api/v1/inventory/movements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.path").value("/api/v1/inventory/movements"));

        mockMvc.perform(put("/api/v1/inventory/movements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"));

        mockMvc.perform(patch("/api/v1/inventory/movements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"));

        Integer movementCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stock_movements WHERE product_id = ?", Integer.class, productId
        );
        assertThat(movementCount).isEqualTo(3);
    }

    @Test
    void rbacEnforcedForAllFourRoles() throws Exception {
        long categoryId = createCategory(adminToken, "RBAC-" + suffix);
        long productId = createProduct(adminToken, "RBAC-" + suffix, "RBAC Item", categoryId, 5);
        long warehouseId = createWarehouse(adminToken, "WRB-" + suffix, "RBAC Hub", true);

        // Read allowed for PROCUREMENT_MANAGER and SALES_MANAGER
        for (String readOnlyToken : new String[]{procurementToken, salesToken}) {
            mockMvc.perform(get("/api/v1/categories")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/products")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/warehouses")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/inventory")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/inventory/low-stock")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/inventory/movements")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken))
                    .andExpect(status().isOk());

            // Writes forbidden for read-only roles
            mockMvc.perform(post("/api/v1/categories")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new CategoryPayload("Forb-" + UUID.randomUUID(), null, true))))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/products")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ProductPayload(
                                    "FRB-" + suffix, "Forbidden", null, categoryId, "PCS",
                                    BigDecimal.ONE, BigDecimal.TEN, 1, true))))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/warehouses")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new WarehousePayload(
                                    "FRB-" + suffix, "Forbidden", null, null, null, null, true))))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/inventory/adjustments")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + readOnlyToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                    productId, warehouseId, "INITIAL_STOCK", 10, "Blocked", null, null))))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void invalidIdsAndValidationErrorsReturnProperStatusCodes() throws Exception {
        mockMvc.perform(get("/api/v1/products/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/api/v1/categories/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/warehouses/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/inventory/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Validation failure: negative price & blank SKU
        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProductPayload(
                                "", "Bad", null, 1L, "PCS",
                                new BigDecimal("-5"), new BigDecimal("10"), -1, true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        // Validation failure: missing reason and quantity 0
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AdjustmentPayload(
                                1L, 1L, "ADJUSTMENT_IN", 0, "", null, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private record LoginPayload(String email, String password) {
    }

    private record CategoryPayload(String name, String description, Boolean active) {
    }

    private record ProductPayload(
            String sku,
            String name,
            String description,
            Long categoryId,
            String unitOfMeasure,
            BigDecimal costPrice,
            BigDecimal sellingPrice,
            Integer reorderLevel,
            Boolean active
    ) {
    }

    private record WarehousePayload(
            String code,
            String name,
            String address,
            String city,
            String state,
            String postalCode,
            Boolean active
    ) {
    }

    private record AdjustmentPayload(
            Long productId,
            Long warehouseId,
            String movementType,
            Integer quantity,
            String reason,
            String referenceNumber,
            String idempotencyKey
    ) {
    }
}
