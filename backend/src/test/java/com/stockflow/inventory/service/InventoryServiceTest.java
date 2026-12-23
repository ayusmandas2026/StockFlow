package com.stockflow.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.inventory.dto.StockAdjustmentRequest;
import com.stockflow.inventory.dto.StockMovementResponse;
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.entity.StockMovement;
import com.stockflow.inventory.mapper.InventoryMapper;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.inventory.repository.StockReservationRepository;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryBalanceRepository balanceRepository;

    @Mock
    private StockMovementRepository movementRepository;

    @Mock
    private StockReservationRepository reservationRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private WarehouseRepository warehouseRepository;

    @Mock
    private AuditLogService audit;

    private InventoryService inventoryService;
    private UserPrincipal actor;
    private Product product;
    private Warehouse activeWarehouse;
    private Warehouse inactiveWarehouse;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(
                balanceRepository,
                movementRepository,
                reservationRepository,
                productRepository,
                warehouseRepository,
                new InventoryMapper(),
                audit
        );
        actor = new UserPrincipal(1L, "inv@stockflow.local", "hash", "Inv Manager", true, List.of());
        Category category = new Category("Electronics", null, true);
        ReflectionTestUtils.setField(category, "id", 1L);
        product = new Product("SKU-1", "Widget", null, category, "PCS",
                BigDecimal.TEN, new BigDecimal("25"), 5, true);
        ReflectionTestUtils.setField(product, "id", 10L);
        activeWarehouse = new Warehouse("WH-1", "Main", null, null, null, null, true);
        ReflectionTestUtils.setField(activeWarehouse, "id", 20L);
        inactiveWarehouse = new Warehouse("WH-OFF", "Closed", null, null, null, null, false);
        ReflectionTestUtils.setField(inactiveWarehouse, "id", 21L);
    }

    @Test
    void adjustStockInitializesBalanceAndCreatesMovement() {
        when(movementRepository.existsByIdempotencyKey("idem-1")).thenReturn(false);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(activeWarehouse));
        when(balanceRepository.findByProductIdAndWarehouseIdForUpdate(10L, 20L)).thenReturn(Optional.empty());
        when(balanceRepository.saveAndFlush(any(InventoryBalance.class))).thenAnswer(inv -> {
            InventoryBalance bal = inv.getArgument(0);
            ReflectionTestUtils.setField(bal, "id", 100L);
            return bal;
        });
        when(balanceRepository.save(any(InventoryBalance.class))).thenAnswer(inv -> inv.getArgument(0));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(inv -> {
            StockMovement mov = inv.getArgument(0);
            ReflectionTestUtils.setField(mov, "id", 200L);
            return mov;
        });

        StockMovementResponse response = inventoryService.adjustStock(
                new StockAdjustmentRequest(
                        10L, 20L, MovementType.INITIAL_STOCK, 50, "Opening count", "REF-1", "idem-1"
                ),
                actor
        );

        assertThat(response.id()).isEqualTo(200L);
        assertThat(response.previousOnHandQty()).isZero();
        assertThat(response.newOnHandQty()).isEqualTo(50);
        assertThat(response.quantity()).isEqualTo(50);
        assertThat(response.performedByEmail()).isEqualTo("inv@stockflow.local");
    }

    @Test
    void adjustStockRejectsDuplicateIdempotencyKey() {
        when(movementRepository.existsByIdempotencyKey("dup-key")).thenReturn(true);

        assertThatThrownBy(() -> inventoryService.adjustStock(
                new StockAdjustmentRequest(10L, 20L, MovementType.ADJUSTMENT_IN, 5, "Retry", null, "dup-key"),
                actor
        )).isInstanceOf(ConflictException.class);
        verify(balanceRepository, never()).save(any());
    }

    @Test
    void adjustStockRejectsInactiveWarehouse() {
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(warehouseRepository.findById(21L)).thenReturn(Optional.of(inactiveWarehouse));

        assertThatThrownBy(() -> inventoryService.adjustStock(
                new StockAdjustmentRequest(10L, 21L, MovementType.ADJUSTMENT_IN, 5, "Restock", null, null),
                actor
        )).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inactive warehouse");
    }

    @Test
    void adjustStockPreventsNegativeStock() {
        InventoryBalance balance = new InventoryBalance(product, activeWarehouse, 4, 0);
        ReflectionTestUtils.setField(balance, "id", 101L);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(activeWarehouse));
        when(balanceRepository.findByProductIdAndWarehouseIdForUpdate(10L, 20L)).thenReturn(Optional.of(balance));

        assertThatThrownBy(() -> inventoryService.adjustStock(
                new StockAdjustmentRequest(10L, 20L, MovementType.ADJUSTMENT_OUT, 10, "Shrinkage", null, null),
                actor
        )).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("negative");
        verify(movementRepository, never()).save(any());
    }

    @Test
    void adjustStockPreventsReducingBelowReservedQuantity() {
        InventoryBalance balance = new InventoryBalance(product, activeWarehouse, 10, 8);
        ReflectionTestUtils.setField(balance, "id", 102L);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(activeWarehouse));
        when(balanceRepository.findByProductIdAndWarehouseIdForUpdate(10L, 20L)).thenReturn(Optional.of(balance));

        assertThatThrownBy(() -> inventoryService.adjustStock(
                new StockAdjustmentRequest(10L, 20L, MovementType.ADJUSTMENT_OUT, 5, "Damage", null, null),
                actor
        )).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("reserved");
        verify(movementRepository, never()).save(any());
    }

    @Test
    void adjustStockRejectsSecondInitialStock() {
        InventoryBalance balance = new InventoryBalance(product, activeWarehouse, 10, 0);
        ReflectionTestUtils.setField(balance, "id", 103L);
        when(productRepository.findById(10L)).thenReturn(Optional.of(product));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(activeWarehouse));
        when(balanceRepository.findByProductIdAndWarehouseIdForUpdate(10L, 20L)).thenReturn(Optional.of(balance));

        assertThatThrownBy(() -> inventoryService.adjustStock(
                new StockAdjustmentRequest(10L, 20L, MovementType.INITIAL_STOCK, 5, "Second init", null, null),
                actor
        )).isInstanceOf(ConflictException.class);
    }
}
