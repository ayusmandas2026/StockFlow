package com.stockflow.procurement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.procurement.dto.PurchaseOrderItemRequest;
import com.stockflow.procurement.dto.PurchaseOrderRequest;
import com.stockflow.procurement.dto.PurchaseOrderResponse;
import com.stockflow.procurement.dto.RejectPurchaseOrderRequest;
import com.stockflow.procurement.entity.PurchaseOrder;
import com.stockflow.procurement.entity.PurchaseOrderItem;
import com.stockflow.procurement.entity.PurchaseOrderStatus;
import com.stockflow.procurement.mapper.ProcurementMapper;
import com.stockflow.procurement.repository.PurchaseOrderRepository;
import com.stockflow.security.UserPrincipal;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.supplier.repository.SupplierRepository;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceTest {

    @Mock
    private PurchaseOrderRepository poRepository;

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private WarehouseRepository warehouseRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private AuditLogService audit;

    private PurchaseOrderService poService;
    private UserPrincipal creator;
    private UserPrincipal approver;
    private Supplier activeSupplier;
    private Warehouse activeWarehouse;
    private Product product;

    @BeforeEach
    void setUp() {
        poService = new PurchaseOrderService(
                poRepository, supplierRepository, warehouseRepository, productRepository,
                new ProcurementMapper(), audit
        );
        creator = new UserPrincipal(1L, "proc@stockflow.local", "hash", "Creator", true, List.of());
        approver = new UserPrincipal(2L, "admin@stockflow.local", "hash", "Approver", true, List.of());
        activeSupplier = new Supplier("SUP-1", "Acme", null, "a@b.test", null,
                null, null, null, null, null, null, null, true);
        ReflectionTestUtils.setField(activeSupplier, "id", 10L);
        activeWarehouse = new Warehouse("WH-1", "Main", null, null, null, null, true);
        ReflectionTestUtils.setField(activeWarehouse, "id", 20L);
        Category cat = new Category("Cat", null, true);
        product = new Product("SKU-1", "Item", null, cat, "PCS",
                BigDecimal.TEN, new BigDecimal("20"), 5, true);
        ReflectionTestUtils.setField(product, "id", 30L);
    }

    private PurchaseOrder buildPo(Long id, PurchaseOrderStatus status, Long createdBy) {
        PurchaseOrder po = new PurchaseOrder(
                "PO-100", activeSupplier, activeWarehouse, LocalDate.now(),
                LocalDate.now().plusDays(5), null, createdBy, "proc@stockflow.local"
        );
        ReflectionTestUtils.setField(po, "id", id);
        PurchaseOrderItem item = new PurchaseOrderItem(
                product, 10, new BigDecimal("100.0000"), new BigDecimal("10.0000"), new BigDecimal("1100.0000")
        );
        po.replaceItems(List.of(item), new BigDecimal("1000.0000"),
                new BigDecimal("100.0000"), new BigDecimal("1100.0000"));
        po.setStatus(status);
        return po;
    }

    @Test
    void createCalculatesTotalsAndStartsAsDraft() {
        when(poRepository.existsByPoNumberIgnoreCase("PO-1")).thenReturn(false);
        when(supplierRepository.findById(10L)).thenReturn(Optional.of(activeSupplier));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(activeWarehouse));
        when(productRepository.findById(30L)).thenReturn(Optional.of(product));
        when(poRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> {
            PurchaseOrder saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 50L);
            return saved;
        });

        PurchaseOrderResponse res = poService.create(new PurchaseOrderRequest(
                "po-1", 10L, 20L, LocalDate.now(), LocalDate.now().plusDays(7), "Initial PO",
                List.of(new PurchaseOrderItemRequest(30L, 4, new BigDecimal("25.00"), new BigDecimal("10")))
        ), creator);

        assertThat(res.status()).isEqualTo(PurchaseOrderStatus.DRAFT);
        assertThat(res.poNumber()).isEqualTo("PO-1");
        assertThat(res.subtotal()).isEqualByComparingTo("100.0000");
        assertThat(res.taxAmount()).isEqualByComparingTo("10.0000");
        assertThat(res.totalAmount()).isEqualByComparingTo("110.0000");
    }

    @Test
    void createRejectsDuplicatePoNumberAndInactiveSupplier() {
        when(poRepository.existsByPoNumberIgnoreCase("PO-DUP")).thenReturn(true);
        assertThatThrownBy(() -> poService.create(new PurchaseOrderRequest(
                "po-dup", 10L, 20L, LocalDate.now(), null, null,
                List.of(new PurchaseOrderItemRequest(30L, 1, BigDecimal.TEN, BigDecimal.ZERO))
        ), creator)).isInstanceOf(ConflictException.class);

        Supplier inactive = new Supplier("SUP-OFF", "Inactive", null, "x@y.test", null,
                null, null, null, null, null, null, null, false);
        when(poRepository.existsByPoNumberIgnoreCase("PO-2")).thenReturn(false);
        when(supplierRepository.findById(11L)).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> poService.create(new PurchaseOrderRequest(
                "po-2", 11L, 20L, LocalDate.now(), null, null,
                List.of(new PurchaseOrderItemRequest(30L, 1, BigDecimal.TEN, BigDecimal.ZERO))
        ), creator)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void approveBlocksSelfApprovalAndAllowsDifferentApprover() {
        PurchaseOrder po = buildPo(100L, PurchaseOrderStatus.PENDING_APPROVAL, creator.getId());
        when(poRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(po));

        assertThatThrownBy(() -> poService.approve(100L, creator))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("own purchase order");

        when(poRepository.save(po)).thenReturn(po);
        PurchaseOrderResponse approved = poService.approve(100L, approver);
        assertThat(approved.status()).isEqualTo(PurchaseOrderStatus.APPROVED);
        assertThat(approved.approvedByEmail()).isEqualTo("admin@stockflow.local");
    }

    @Test
    void rejectAndInvalidTransitionsEnforced() {
        PurchaseOrder draft = buildPo(101L, PurchaseOrderStatus.DRAFT, creator.getId());
        when(poRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() -> poService.approve(101L, approver))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> poService.reject(101L, new RejectPurchaseOrderRequest("Nope"), approver))
                .isInstanceOf(BusinessRuleException.class);

        PurchaseOrder pending = buildPo(102L, PurchaseOrderStatus.PENDING_APPROVAL, creator.getId());
        when(poRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(pending));
        when(poRepository.save(pending)).thenReturn(pending);
        PurchaseOrderResponse rejected = poService.reject(
                102L, new RejectPurchaseOrderRequest("Over budget"), approver
        );
        assertThat(rejected.status()).isEqualTo(PurchaseOrderStatus.REJECTED);
        assertThat(rejected.rejectionReason()).isEqualTo("Over budget");
    }

    @Test
    void cancelBlocksApprovedPoWithReceivedGoods() {
        PurchaseOrder po = buildPo(103L, PurchaseOrderStatus.APPROVED, creator.getId());
        po.getItems().get(0).addReceivedQty(2);
        when(poRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(po));

        assertThatThrownBy(() -> poService.cancel(103L, null, creator))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("received goods");
    }
}
