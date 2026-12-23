package com.stockflow.procurement.entity;

import com.stockflow.warehouse.entity.Warehouse;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "goods_receipts")
public class GoodsReceipt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receipt_number", nullable = false, unique = true, length = 64)
    private String receiptNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "received_date", nullable = false)
    private LocalDate receivedDate;

    @Column(name = "received_by_user_id")
    private Long receivedByUserId;

    @Column(name = "received_by_email", nullable = false, length = 255)
    private String receivedByEmail;

    @Column(name = "supplier_delivery_reference", length = 150)
    private String supplierDeliveryReference;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "goodsReceipt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GoodsReceiptItem> items = new ArrayList<>();

    protected GoodsReceipt() {
    }

    public GoodsReceipt(
            String receiptNumber,
            PurchaseOrder purchaseOrder,
            Warehouse warehouse,
            LocalDate receivedDate,
            Long receivedByUserId,
            String receivedByEmail,
            String supplierDeliveryReference,
            String idempotencyKey,
            String notes
    ) {
        this.receiptNumber = receiptNumber;
        this.purchaseOrder = purchaseOrder;
        this.warehouse = warehouse;
        this.receivedDate = receivedDate;
        this.receivedByUserId = receivedByUserId;
        this.receivedByEmail = receivedByEmail;
        this.supplierDeliveryReference = supplierDeliveryReference;
        this.idempotencyKey = idempotencyKey;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public void addItem(GoodsReceiptItem item) {
        item.attachTo(this);
        this.items.add(item);
    }

    public Long getId() {
        return id;
    }

    public String getReceiptNumber() {
        return receiptNumber;
    }

    public PurchaseOrder getPurchaseOrder() {
        return purchaseOrder;
    }

    public Warehouse getWarehouse() {
        return warehouse;
    }

    public LocalDate getReceivedDate() {
        return receivedDate;
    }

    public Long getReceivedByUserId() {
        return receivedByUserId;
    }

    public String getReceivedByEmail() {
        return receivedByEmail;
    }

    public String getSupplierDeliveryReference() {
        return supplierDeliveryReference;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<GoodsReceiptItem> getItems() {
        return items;
    }
}
