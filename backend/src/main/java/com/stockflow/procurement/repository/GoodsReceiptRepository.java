package com.stockflow.procurement.repository;

import com.stockflow.procurement.entity.GoodsReceipt;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface GoodsReceiptRepository
        extends JpaRepository<GoodsReceipt, Long>, JpaSpecificationExecutor<GoodsReceipt> {

    boolean existsByReceiptNumberIgnoreCase(String receiptNumber);

    boolean existsByIdempotencyKey(String idempotencyKey);

    List<GoodsReceipt> findByPurchaseOrderIdOrderByCreatedAtDesc(Long purchaseOrderId);
}
