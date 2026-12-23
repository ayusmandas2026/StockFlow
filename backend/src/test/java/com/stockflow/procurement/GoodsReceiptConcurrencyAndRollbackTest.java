package com.stockflow.procurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.procurement.dto.GoodsReceiptItemRequest;
import com.stockflow.procurement.dto.GoodsReceiptRequest;
import com.stockflow.procurement.dto.PurchaseOrderItemRequest;
import com.stockflow.procurement.dto.PurchaseOrderRequest;
import com.stockflow.procurement.dto.PurchaseOrderResponse;
import com.stockflow.procurement.entity.PurchaseOrder;
import com.stockflow.procurement.entity.PurchaseOrderStatus;
import com.stockflow.procurement.repository.GoodsReceiptRepository;
import com.stockflow.procurement.repository.PurchaseOrderRepository;
import com.stockflow.procurement.service.GoodsReceiptService;
import com.stockflow.procurement.service.PurchaseOrderService;
import com.stockflow.security.UserPrincipal;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.supplier.repository.SupplierRepository;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@ActiveProfiles("test")
class GoodsReceiptConcurrencyAndRollbackTest {

    @Autowired
    private PurchaseOrderService poService;

    @Autowired
    private GoodsReceiptService receiptService;

    @Autowired
    private PurchaseOrderRepository poRepository;

    @Autowired
    private GoodsReceiptRepository receiptRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private InventoryBalanceRepository balanceRepository;

    @MockitoSpyBean
    private InventoryService inventoryService;

    private final UserPrincipal creator = new UserPrincipal(
            null, "creator@stockflow.local", "hash", "Creator", true, List.of()
    );
    private final UserPrincipal approver = new UserPrincipal(
            null, "approver@stockflow.local", "hash", "Approver", true, List.of()
    );

    private PurchaseOrderResponse createAndApprovePo(String id, int orderedQty) {
        Category category = categoryRepository.save(new Category("GRCat-" + id, null, true));
        Product product = productRepository.save(new Product(
                "GRSKU-" + id, "GR Item " + id, null, category, "PCS",
                BigDecimal.TEN, new BigDecimal("20"), 2, true
        ));
        Supplier supplier = supplierRepository.save(new Supplier(
                "GRSUP-" + id, "GR Supplier", null, "gr@sup.test", null,
                null, null, null, null, null, null, null, true
        ));
        Warehouse warehouse = warehouseRepository.save(
                new Warehouse("GRWH-" + id, "GR Hub", null, null, null, null, true)
        );
        PurchaseOrderResponse created = poService.create(new PurchaseOrderRequest(
                "GRPO-" + id, supplier.getId(), warehouse.getId(), LocalDate.now(), null, null,
                List.of(new PurchaseOrderItemRequest(product.getId(), orderedQty, BigDecimal.TEN, BigDecimal.ZERO))
        ), creator);
        poService.submit(created.id(), creator);
        return poService.approve(created.id(), approver);
    }

    @Test
    void concurrentReceiptsCannotOverReceive() throws InterruptedException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        PurchaseOrderResponse po = createAndApprovePo(id, 10);
        Long productId = po.items().get(0).productId();

        int threads = 6;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    receiptService.createReceipt(new GoodsReceiptRequest(
                            "GRC-" + id + "-" + idx, po.id(), LocalDate.now(), null, null, null,
                            List.of(new GoodsReceiptItemRequest(productId, 4))
                    ), creator);
                    succeeded.incrementAndGet();
                } catch (Exception ex) {
                    failed.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();
        assertThat(done.await(15, TimeUnit.SECONDS)).isTrue();
        executor.shutdownNow();

        PurchaseOrder updatedPo = poRepository.findById(po.id()).orElseThrow();
        int totalReceived = balanceRepository.findByProductIdAndWarehouseId(productId, po.warehouseId())
                .orElseThrow().getOnHandQty();
        assertThat(succeeded.get()).isEqualTo(2);
        assertThat(failed.get()).isEqualTo(4);
        assertThat(totalReceived).isEqualTo(8);
        assertThat(updatedPo.getStatus()).isEqualTo(PurchaseOrderStatus.PARTIALLY_RECEIVED);
    }

    @Test
    void receiptRollsBackCompletelyWhenInventoryUpdateFails() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        PurchaseOrderResponse po = createAndApprovePo(id, 10);
        Long productId = po.items().get(0).productId();

        doThrow(new RuntimeException("Simulated inventory failure"))
                .when(inventoryService)
                .receiveStock(any(), any(), anyInt(), anyString(), anyString(), any());

        assertThatThrownBy(() -> receiptService.createReceipt(new GoodsReceiptRequest(
                "GRRB-" + id, po.id(), LocalDate.now(), null, null, null,
                List.of(new GoodsReceiptItemRequest(productId, 5))
        ), creator))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Simulated inventory failure");

        PurchaseOrder after = poRepository.findById(po.id()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(PurchaseOrderStatus.APPROVED);
        assertThat(receiptRepository.findByPurchaseOrderIdOrderByCreatedAtDesc(po.id())).isEmpty();
        assertThat(balanceRepository.findByProductIdAndWarehouseId(productId, po.warehouseId())).isEmpty();
    }
}
