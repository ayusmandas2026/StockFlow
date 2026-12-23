package com.stockflow.sales.repository;

import com.stockflow.sales.entity.FulfilmentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FulfilmentRecordRepository extends JpaRepository<FulfilmentRecord, Long> {

    boolean existsByIdempotencyKey(String idempotencyKey);
}
