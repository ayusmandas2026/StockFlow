package com.stockflow.inventory.repository;

import com.stockflow.inventory.entity.StockReservation;
import com.stockflow.inventory.entity.StockReservationStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockReservationRepository extends JpaRepository<StockReservation, Long> {

    Optional<StockReservation> findBySalesOrderItemId(Long salesOrderItemId);

    List<StockReservation> findBySalesOrderId(Long salesOrderId);

    @Query("""
            SELECT r FROM StockReservation r
            WHERE (:salesOrderId IS NULL OR r.salesOrderId = :salesOrderId)
              AND (:productId IS NULL OR r.product.id = :productId)
              AND (:warehouseId IS NULL OR r.warehouse.id = :warehouseId)
              AND (:status IS NULL OR r.status = :status)
            """)
    Page<StockReservation> findFiltered(
            @Param("salesOrderId") Long salesOrderId,
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") StockReservationStatus status,
            Pageable pageable
    );
}
