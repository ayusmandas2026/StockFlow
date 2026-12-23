package com.stockflow.sales.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "fulfilment_records")
public class FulfilmentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sales_order_id", nullable = false)
    private Long salesOrderId;

    @Column(name = "fulfilment_date", nullable = false)
    private LocalDate fulfilmentDate;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "performed_by_user_id")
    private Long performedByUserId;

    @Column(name = "performed_by_email", nullable = false, length = 255)
    private String performedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FulfilmentRecord() {
    }

    public FulfilmentRecord(
            Long salesOrderId,
            LocalDate fulfilmentDate,
            String idempotencyKey,
            String notes,
            Long performedByUserId,
            String performedByEmail
    ) {
        this.salesOrderId = salesOrderId;
        this.fulfilmentDate = fulfilmentDate;
        this.idempotencyKey = idempotencyKey;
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

    public Long getSalesOrderId() {
        return salesOrderId;
    }

    public LocalDate getFulfilmentDate() {
        return fulfilmentDate;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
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
