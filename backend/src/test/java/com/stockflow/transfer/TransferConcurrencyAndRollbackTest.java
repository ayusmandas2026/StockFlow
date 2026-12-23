package com.stockflow.transfer;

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
import com.stockflow.inventory.dto.StockAdjustmentRequest;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.security.UserPrincipal;
import com.stockflow.transfer.dto.TransferActionItemRequest;
import com.stockflow.transfer.dto.TransferActionRequest;
import com.stockflow.transfer.dto.TransferItemRequest;
import com.stockflow.transfer.dto.TransferRequest;
import com.stockflow.transfer.dto.TransferResponse;
import com.stockflow.transfer.entity.TransferStatus;
import com.stockflow.transfer.repository.WarehouseTransferRepository;
import com.stockflow.transfer.service.TransferService;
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
class TransferConcurrencyAndRollbackTest {

    @Autowired
    private TransferService transferService;

    @Autowired
    private WarehouseTransferRepository transferRepository;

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

    private final UserPrincipal actor = new UserPrincipal(
            null, "tr-conc@stockflow.local", "hash", "Transfer Tester", true, List.of()
    );

    @Test
    void concurrentReceiptsCannotDuplicateDestinationStock() throws InterruptedException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Category cat = categoryRepository.save(new Category("TRCCat-" + id, null, true));
        Product product = productRepository.save(new Product(
                "TRC-" + id, "Transfer Conc Item", null, cat, "PCS",
                BigDecimal.TEN, new BigDecimal("20"), 2, true
        ));
        Warehouse src = warehouseRepository.save(new Warehouse("TRS-" + id, "Src", null, null, null, null, true));
        Warehouse dst = warehouseRepository.save(new Warehouse("TRD-" + id, "Dst", null, null, null, null, true));

        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), src.getId(), MovementType.INITIAL_STOCK, 30, "Seed", null, null
        ), actor);

        TransferResponse created = transferService.create(new TransferRequest(
                "TRC-TR-" + id, src.getId(), dst.getId(), LocalDate.now(), null, null,
                List.of(new TransferItemRequest(product.getId(), 10))
        ), actor);
        transferService.submit(created.id(), actor);
        transferService.approve(created.id(), actor);
        transferService.dispatch(created.id(), new TransferActionRequest(LocalDate.now(), "Ship", null), actor);

        int threads = 6;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    transferService.receive(created.id(), new TransferActionRequest(
                            LocalDate.now(), "Concurrent rx",
                            List.of(new TransferActionItemRequest(product.getId(), 4))
                    ), actor);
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

        assertThat(succeeded.get()).isEqualTo(2);
        assertThat(failed.get()).isEqualTo(4);
        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), src.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(20);
        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), dst.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(8);
        assertThat(transferRepository.findById(created.id()).orElseThrow().getStatus())
                .isEqualTo(TransferStatus.PARTIALLY_RECEIVED);
    }

    @Test
    void dispatchRollsBackWhenTransferOutFails() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Category cat = categoryRepository.save(new Category("TRRBCat-" + id, null, true));
        Product product = productRepository.save(new Product(
                "TRRB-" + id, "Rollback Item", null, cat, "PCS",
                BigDecimal.TEN, new BigDecimal("20"), 2, true
        ));
        Warehouse src = warehouseRepository.save(new Warehouse("TRRS-" + id, "Src", null, null, null, null, true));
        Warehouse dst = warehouseRepository.save(new Warehouse("TRRD-" + id, "Dst", null, null, null, null, true));

        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), src.getId(), MovementType.INITIAL_STOCK, 25, "Seed", null, null
        ), actor);

        TransferResponse created = transferService.create(new TransferRequest(
                "TRRB-TR-" + id, src.getId(), dst.getId(), LocalDate.now(), null, null,
                List.of(new TransferItemRequest(product.getId(), 10))
        ), actor);
        transferService.submit(created.id(), actor);
        transferService.approve(created.id(), actor);

        doThrow(new RuntimeException("Simulated transfer-out failure"))
                .when(inventoryService)
                .transferOut(any(), any(), anyInt(), anyString(), any());

        assertThatThrownBy(() -> transferService.dispatch(
                created.id(), new TransferActionRequest(LocalDate.now(), "Fail", null), actor
        )).isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Simulated transfer-out failure");

        assertThat(transferRepository.findById(created.id()).orElseThrow().getStatus())
                .isEqualTo(TransferStatus.APPROVED);
        assertThat(balanceRepository.findByProductIdAndWarehouseId(product.getId(), src.getId())
                .orElseThrow().getOnHandQty()).isEqualTo(25);
    }
}
