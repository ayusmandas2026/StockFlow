package com.stockflow.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.inventory.dto.StockAdjustmentRequest;
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.entity.StockMovement;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.math.BigDecimal;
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
class InventoryConcurrencyAndRollbackTest {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private WarehouseRepository warehouseRepository;

    @Autowired
    private InventoryBalanceRepository balanceRepository;

    @MockitoSpyBean
    private StockMovementRepository movementRepository;

    private final UserPrincipal actor = new UserPrincipal(
            null, "concurrency@stockflow.local", "hash", "Concurrency Tester", true, List.of()
    );

    @Test
    void concurrentAdjustmentsDoNotLoseUpdatesOrGoNegative() throws InterruptedException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Category category = categoryRepository.save(new Category("Conc-" + id, null, true));
        Product product = productRepository.save(new Product(
                "CONC-" + id, "Concurrent Item", null, category, "PCS",
                BigDecimal.ONE, BigDecimal.TEN, 2, true
        ));
        Warehouse warehouse = warehouseRepository.save(
                new Warehouse("WC-" + id, "Conc Warehouse", null, null, null, null, true)
        );

        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), warehouse.getId(), MovementType.INITIAL_STOCK, 10, "Seed", null, null
        ), actor);

        int threads = 8;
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
                    inventoryService.adjustStock(new StockAdjustmentRequest(
                            product.getId(), warehouse.getId(), MovementType.ADJUSTMENT_OUT, 2,
                            "Concurrent deduction", null, null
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

        InventoryBalance updated = balanceRepository
                .findByProductIdAndWarehouseId(product.getId(), warehouse.getId())
                .orElseThrow();
        assertThat(succeeded.get()).isEqualTo(5);
        assertThat(failed.get()).isEqualTo(3);
        assertThat(updated.getOnHandQty()).isZero();
    }

    @Test
    void transactionRollsBackBalanceUpdateWhenMovementSaveFails() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Category category = categoryRepository.save(new Category("Rollback-" + id, null, true));
        Product product = productRepository.save(new Product(
                "RB-" + id, "Rollback Item", null, category, "PCS",
                BigDecimal.ONE, BigDecimal.TEN, 2, true
        ));
        Warehouse warehouse = warehouseRepository.save(
                new Warehouse("WR-" + id, "Rollback Warehouse", null, null, null, null, true)
        );

        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), warehouse.getId(), MovementType.INITIAL_STOCK, 25, "Seed", null, null
        ), actor);

        doThrow(new RuntimeException("Simulated ledger failure"))
                .when(movementRepository).save(any(StockMovement.class));

        assertThatThrownBy(() -> inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), warehouse.getId(), MovementType.ADJUSTMENT_IN, 15, "Should roll back", null, null
        ), actor))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Simulated ledger failure");

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseId(product.getId(), warehouse.getId())
                .orElseThrow();
        assertThat(balance.getOnHandQty()).isEqualTo(25);
    }
}
