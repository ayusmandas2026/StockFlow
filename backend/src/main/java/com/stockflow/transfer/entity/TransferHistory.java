package com.stockflow.transfer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "transfer_history")
public class TransferHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transfer_id", nullable = false, updatable = false)
    private Long transferId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", updatable = false, length = 30)
    private TransferStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, updatable = false, length = 30)
    private TransferStatus toStatus;

    @Column(name = "action", nullable = false, updatable = false, length = 50)
    private String action;

    @Column(name = "notes", updatable = false, length = 500)
    private String notes;

    @Column(name = "performed_by_user_id", updatable = false)
    private Long performedByUserId;

    @Column(name = "performed_by_email", nullable = false, updatable = false, length = 255)
    private String performedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TransferHistory() {
    }

    public TransferHistory(
            Long transferId,
            TransferStatus fromStatus,
            TransferStatus toStatus,
            String action,
            String notes,
            Long performedByUserId,
            String performedByEmail
    ) {
        this.transferId = transferId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.action = action;
        this.notes = notes;
        this.performedByUserId = performedByUserId;
        this.performedByEmail = performedByEmail;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getTransferId() {
        return transferId;
    }

    public TransferStatus getFromStatus() {
        return fromStatus;
    }

    public TransferStatus getToStatus() {
        return toStatus;
    }

    public String getAction() {
        return action;
    }

    public String getNotes() {
        return notes;
    }

    public Long getPerformedByUserId() {
        return performedByUserId;
    }

    public String getPerformedByEmail() {
        return performedByEmail;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
