package com.stockflow.inventory.repository;

import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    boolean existsByProductId(Long productId);

    boolean existsByWarehouseId(Long warehouseId);

    boolean existsByIdempotencyKey(String idempotencyKey);

    @Query("""
            SELECT m FROM StockMovement m
            WHERE (:productId IS NULL OR m.product.id = :productId)
              AND (:warehouseId IS NULL OR m.warehouse.id = :warehouseId)
              AND (:movementType IS NULL OR m.movementType = :movementType)
            """)
    Page<StockMovement> findFiltered(
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId,
            @Param("movementType") MovementType movementType,
            Pageable pageable
    );
}
