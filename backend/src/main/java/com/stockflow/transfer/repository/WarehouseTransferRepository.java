package com.stockflow.transfer.repository;

import com.stockflow.transfer.entity.WarehouseTransfer;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WarehouseTransferRepository
        extends JpaRepository<WarehouseTransfer, Long>, JpaSpecificationExecutor<WarehouseTransfer> {

    boolean existsByTransferNumberIgnoreCase(String transferNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM WarehouseTransfer t WHERE t.id = :id")
    Optional<WarehouseTransfer> findByIdForUpdate(@Param("id") Long id);
}
