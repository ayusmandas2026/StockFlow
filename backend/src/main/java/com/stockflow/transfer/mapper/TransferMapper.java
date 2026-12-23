package com.stockflow.transfer.mapper;

import com.stockflow.transfer.dto.TransferHistoryResponse;
import com.stockflow.transfer.dto.TransferItemResponse;
import com.stockflow.transfer.dto.TransferResponse;
import com.stockflow.transfer.entity.TransferHistory;
import com.stockflow.transfer.entity.WarehouseTransfer;
import com.stockflow.transfer.entity.WarehouseTransferItem;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class TransferMapper {

    public TransferResponse toResponse(WarehouseTransfer t) {
        List<TransferItemResponse> items = t.getItems().stream()
                .map(this::toItemResponse)
                .toList();
        return new TransferResponse(
                t.getId(),
                t.getTransferNumber(),
                t.getSourceWarehouse().getId(),
                t.getSourceWarehouse().getCode(),
                t.getSourceWarehouse().getName(),
                t.getDestinationWarehouse().getId(),
                t.getDestinationWarehouse().getCode(),
                t.getDestinationWarehouse().getName(),
                t.getStatus(),
                t.getRequestedByUserId(),
                t.getRequestedByEmail(),
                t.getApprovedByUserId(),
                t.getApprovedByEmail(),
                t.getDispatchedByUserId(),
                t.getDispatchedByEmail(),
                t.getReceivedByUserId(),
                t.getReceivedByEmail(),
                t.getTransferDate(),
                t.getExpectedArrivalDate(),
                t.getDispatchDate(),
                t.getReceiptDate(),
                t.getNotes(),
                t.getCancellationReason(),
                items,
                t.getCreatedAt(),
                t.getUpdatedAt()
        );
    }

    public TransferItemResponse toItemResponse(WarehouseTransferItem item) {
        return new TransferItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getSku(),
                item.getProduct().getName(),
                item.getRequestedQty(),
                item.getDispatchedQty(),
                item.getReceivedQty(),
                item.getInTransitQty(),
                item.getRemainingToDispatchQty()
        );
    }

    public TransferHistoryResponse toResponse(TransferHistory h) {
        return new TransferHistoryResponse(
                h.getId(),
                h.getTransferId(),
                h.getFromStatus(),
                h.getToStatus(),
                h.getAction(),
                h.getNotes(),
                h.getPerformedByUserId(),
                h.getPerformedByEmail(),
                h.getCreatedAt()
        );
    }
}
