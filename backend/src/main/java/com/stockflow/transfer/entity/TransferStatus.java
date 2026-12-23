package com.stockflow.transfer.entity;

public enum TransferStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    IN_TRANSIT,
    PARTIALLY_RECEIVED,
    RECEIVED,
    REJECTED,
    CANCELLED
}
