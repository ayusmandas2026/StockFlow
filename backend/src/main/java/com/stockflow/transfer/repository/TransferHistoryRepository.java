package com.stockflow.transfer.repository;

import com.stockflow.transfer.entity.TransferHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferHistoryRepository extends JpaRepository<TransferHistory, Long> {

    List<TransferHistory> findByTransferIdOrderByCreatedAtAscIdAsc(Long transferId);
}
