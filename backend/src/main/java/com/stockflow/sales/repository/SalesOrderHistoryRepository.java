package com.stockflow.sales.repository;

import com.stockflow.sales.entity.SalesOrderHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesOrderHistoryRepository extends JpaRepository<SalesOrderHistory, Long> {

    List<SalesOrderHistory> findBySalesOrderIdOrderByCreatedAtAscIdAsc(Long salesOrderId);
}
