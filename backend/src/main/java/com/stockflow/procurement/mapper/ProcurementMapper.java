package com.stockflow.procurement.mapper;

import com.stockflow.procurement.dto.GoodsReceiptItemResponse;
import com.stockflow.procurement.dto.GoodsReceiptResponse;
import com.stockflow.procurement.dto.PurchaseOrderItemResponse;
import com.stockflow.procurement.dto.PurchaseOrderResponse;
import com.stockflow.procurement.entity.GoodsReceipt;
import com.stockflow.procurement.entity.GoodsReceiptItem;
import com.stockflow.procurement.entity.PurchaseOrder;
import com.stockflow.procurement.entity.PurchaseOrderItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ProcurementMapper {

    public PurchaseOrderResponse toResponse(PurchaseOrder po) {
        List<PurchaseOrderItemResponse> itemResponses = po.getItems().stream()
                .map(this::toItemResponse)
                .toList();
        return new PurchaseOrderResponse(
                po.getId(),
                po.getPoNumber(),
                po.getSupplier().getId(),
                po.getSupplier().getCode(),
                po.getSupplier().getCompanyName(),
                po.getWarehouse().getId(),
                po.getWarehouse().getCode(),
                po.getWarehouse().getName(),
                po.getOrderDate(),
                po.getExpectedDeliveryDate(),
                po.getStatus(),
                po.getSubtotal(),
                po.getTaxAmount(),
                po.getTotalAmount(),
                po.getNotes(),
                po.getRejectionReason(),
                po.getCancellationReason(),
                po.getCreatedByUserId(),
                po.getCreatedByEmail(),
                po.getApprovedByUserId(),
                po.getApprovedByEmail(),
                po.getApprovedAt(),
                itemResponses,
                po.getCreatedAt(),
                po.getUpdatedAt()
        );
    }

    public PurchaseOrderItemResponse toItemResponse(PurchaseOrderItem item) {
        return new PurchaseOrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getSku(),
                item.getProduct().getName(),
                item.getOrderedQty(),
                item.getReceivedQty(),
                item.getOutstandingQty(),
                item.getUnitPrice(),
                item.getTaxRate(),
                item.getLineTotal()
        );
    }

    public GoodsReceiptResponse toResponse(GoodsReceipt receipt) {
        List<GoodsReceiptItemResponse> itemResponses = receipt.getItems().stream()
                .map(this::toItemResponse)
                .toList();
        return new GoodsReceiptResponse(
                receipt.getId(),
                receipt.getReceiptNumber(),
                receipt.getPurchaseOrder().getId(),
                receipt.getPurchaseOrder().getPoNumber(),
                receipt.getWarehouse().getId(),
                receipt.getWarehouse().getCode(),
                receipt.getReceivedDate(),
                receipt.getReceivedByUserId(),
                receipt.getReceivedByEmail(),
                receipt.getSupplierDeliveryReference(),
                receipt.getIdempotencyKey(),
                receipt.getNotes(),
                itemResponses,
                receipt.getCreatedAt()
        );
    }

    public GoodsReceiptItemResponse toItemResponse(GoodsReceiptItem item) {
        return new GoodsReceiptItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getSku(),
                item.getProduct().getName(),
                item.getOrderedQty(),
                item.getPreviouslyReceivedQty(),
                item.getNewlyReceivedQty(),
                item.getUnitPrice()
        );
    }
}
