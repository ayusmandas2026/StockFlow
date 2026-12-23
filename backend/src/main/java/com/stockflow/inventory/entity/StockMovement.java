package com.stockflow.inventory.entity;

import com.stockflow.catalog.entity.Product;
import com.stockflow.warehouse.entity.Warehouse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false, updatable = false)
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, updatable = false, length = 30)
    private MovementType movementType;

    @Column(name = "quantity", nullable = false, updatable = false)
    private int quantity;

    @Column(name = "previous_on_hand_qty", nullable = false, updatable = false)
    private int previousOnHandQty;

    @Column(name = "new_on_hand_qty", nullable = false, updatable = false)
    private int newOnHandQty;

    @Column(name = "reason", nullable = false, updatable = false, length = 500)
    private String reason;

    @Column(name = "reference_number", updatable = false, length = 100)
    private String referenceNumber;

    @Column(name = "idempotency_key", unique = true, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "performed_by_user_id", updatable = false)
    private Long performedByUserId;

    @Column(name = "performed_by_email", nullable = false, updatable = false, length = 255)
    private String performedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StockMovement() {
    }

    public StockMovement(
            Product product,
            Warehouse warehouse,
            MovementType movementType,
            int quantity,
            int previousOnHandQty,
            int newOnHandQty,
            String reason,
            String referenceNumber,
            String idempotencyKey,
            Long performedByUserId,
            String performedByEmail
    ) {
        this.product = product;
        this.warehouse = warehouse;
        this.movementType = movementType;
        this.quantity = quantity;
        this.previousOnHandQty = previousOnHandQty;
        this.newOnHandQty = newOnHandQty;
        this.reason = reason;
        this.referenceNumber = referenceNumber;
        this.idempotencyKey = idempotencyKey;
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

    public Product getProduct() {
        return product;
    }

    public Warehouse getWarehouse() {
        return warehouse;
    }

    public MovementType getMovementType() {
        return movementType;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getPreviousOnHandQty() {
        return previousOnHandQty;
    }

    public int getNewOnHandQty() {
        return newOnHandQty;
    }

    public String getReason() {
        return reason;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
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
