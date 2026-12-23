package com.stockflow.inventory.repository;

import com.stockflow.inventory.entity.InventoryBalance;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryBalanceRepository extends JpaRepository<InventoryBalance, Long> {

    boolean existsByProductId(Long productId);

    boolean existsByWarehouseId(Long warehouseId);

    Optional<InventoryBalance> findByProductIdAndWarehouseId(Long productId, Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM InventoryBalance b WHERE b.product.id = :productId AND b.warehouse.id = :warehouseId")
    Optional<InventoryBalance> findByProductIdAndWarehouseIdForUpdate(
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId
    );

    @Query("""
            SELECT b FROM InventoryBalance b
            WHERE (:productId IS NULL OR b.product.id = :productId)
              AND (:warehouseId IS NULL OR b.warehouse.id = :warehouseId)
            """)
    Page<InventoryBalance> findFiltered(
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId,
            Pageable pageable
    );

    @Query("""
            SELECT b FROM InventoryBalance b
            WHERE (b.onHandQty - b.reservedQty) <= b.product.reorderLevel
              AND (:warehouseId IS NULL OR b.warehouse.id = :warehouseId)
              AND (:categoryId IS NULL OR b.product.category.id = :categoryId)
              AND (:activeOnly = FALSE OR (b.product.active = TRUE AND b.warehouse.active = TRUE))
            """)
    Page<InventoryBalance> findLowStock(
            @Param("warehouseId") Long warehouseId,
            @Param("categoryId") Long categoryId,
            @Param("activeOnly") boolean activeOnly,
            Pageable pageable
    );
}
