package com.stockflow.sales;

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
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.sales.dto.FulfilOrderItemRequest;
import com.stockflow.sales.dto.FulfilOrderRequest;
import com.stockflow.sales.dto.SalesOrderItemRequest;
import com.stockflow.sales.dto.SalesOrderRequest;
import com.stockflow.sales.dto.SalesOrderResponse;
import com.stockflow.sales.entity.Customer;
import com.stockflow.sales.entity.CustomerType;
import com.stockflow.sales.entity.SalesOrder;
import com.stockflow.sales.entity.SalesOrderStatus;
import com.stockflow.sales.repository.CustomerRepository;
import com.stockflow.sales.repository.SalesOrderRepository;
import com.stockflow.sales.service.SalesOrderService;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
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
class SalesOrderConcurrencyAndRollbackTest {

    @Autowired
    private SalesOrderService soService;

    @Autowired
    private SalesOrderRepository soRepository;

    @Autowired
    private CustomerRepository customerRepository;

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
            null, "sales-conc@stockflow.local", "hash", "Sales Conc", true, List.of()
    );

    @Test
    void concurrentConfirmationsCannotOversellStock() throws InterruptedException {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Category category = categoryRepository.save(new Category("SOCCat-" + id, null, true));
        Product product = productRepository.save(new Product(
                "SOC-" + id, "Conc Product", null, category, "PCS",
                BigDecimal.TEN, new BigDecimal("25"), 2, true
        ));
        Warehouse warehouse = warehouseRepository.save(
                new Warehouse("SOW-" + id, "Conc WH", null, null, null, null, true)
        );
        Customer customer = customerRepository.save(new Customer(
                "SOCC-" + id, "Conc Customer", CustomerType.BUSINESS, "c@test.local", null,
                null, null, null, null, null, null, null, true
        ));

        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), warehouse.getId(), MovementType.INITIAL_STOCK, 10, "Seed", null, null
        ), actor);

        List<Long> orderIds = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            SalesOrderResponse created = soService.create(new SalesOrderRequest(
                    "SOC-SO-" + id + "-" + i, customer.getId(), warehouse.getId(), LocalDate.now(), null, null,
                    List.of(new SalesOrderItemRequest(product.getId(), 4, new BigDecimal("25"),
                            BigDecimal.ZERO, BigDecimal.ZERO))
            ), actor);
            soService.submit(created.id(), actor);
            orderIds.add(created.id());
        }

        ExecutorService executor = Executors.newFixedThreadPool(6);
        CountDownLatch ready = new CountDownLatch(6);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(6);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        for (Long orderId : orderIds) {
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    soService.confirm(orderId, actor);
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

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseId(product.getId(), warehouse.getId()).orElseThrow();
        assertThat(succeeded.get()).isEqualTo(2);
        assertThat(failed.get()).isEqualTo(4);
        assertThat(balance.getOnHandQty()).isEqualTo(10);
        assertThat(balance.getReservedQty()).isEqualTo(8);
        assertThat(balance.getAvailableQty()).isEqualTo(2);
    }

    @Test
    void fulfilmentRollsBackCompletelyWhenInventoryUpdateFails() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Category category = categoryRepository.save(new Category("SORBCat-" + id, null, true));
        Product product = productRepository.save(new Product(
                "SORB-" + id, "Rollback Product", null, category, "PCS",
                BigDecimal.TEN, new BigDecimal("25"), 2, true
        ));
        Warehouse warehouse = warehouseRepository.save(
                new Warehouse("SORBW-" + id, "Rollback WH", null, null, null, null, true)
        );
        Customer customer = customerRepository.save(new Customer(
                "SORBC-" + id, "Rollback Customer", CustomerType.INDIVIDUAL, "rb@test.local", null,
                null, null, null, null, null, null, null, true
        ));

        inventoryService.adjustStock(new StockAdjustmentRequest(
                product.getId(), warehouse.getId(), MovementType.INITIAL_STOCK, 20, "Seed", null, null
        ), actor);

        SalesOrderResponse created = soService.create(new SalesOrderRequest(
                "SORB-SO-" + id, customer.getId(), warehouse.getId(), LocalDate.now(), null, null,
                List.of(new SalesOrderItemRequest(product.getId(), 10, new BigDecimal("25"),
                        BigDecimal.ZERO, BigDecimal.ZERO))
        ), actor);
        soService.submit(created.id(), actor);
        soService.confirm(created.id(), actor);

        doThrow(new RuntimeException("Simulated fulfilment failure"))
                .when(inventoryService)
                .fulfilStock(any(), anyString(), anyInt(), any());

        assertThatThrownBy(() -> soService.fulfil(created.id(), new FulfilOrderRequest(
                LocalDate.now(), null, "Should fail",
                List.of(new FulfilOrderItemRequest(product.getId(), 5))
        ), actor))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Simulated fulfilment failure");

        SalesOrder after = soRepository.findById(created.id()).orElseThrow();
        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseId(product.getId(), warehouse.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(SalesOrderStatus.CONFIRMED);
        assertThat(balance.getOnHandQty()).isEqualTo(20);
        assertThat(balance.getReservedQty()).isEqualTo(10);
    }
}
