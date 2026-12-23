package com.stockflow.procurement.entity;

import com.stockflow.common.entity.BaseAuditableEntity;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.warehouse.entity.Warehouse;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "po_number", nullable = false, unique = true, length = 64)
    private String poNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PurchaseOrderStatus status = PurchaseOrderStatus.DRAFT;

    @Column(name = "subtotal", nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_by_email", length = 255)
    private String approvedByEmail;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseOrderItem> items = new ArrayList<>();

    protected PurchaseOrder() {
    }

    public PurchaseOrder(
            String poNumber,
            Supplier supplier,
            Warehouse warehouse,
            LocalDate orderDate,
            LocalDate expectedDeliveryDate,
            String notes,
            Long createdByUserId,
            String createdByEmail
    ) {
        this.poNumber = poNumber;
        this.supplier = supplier;
        this.warehouse = warehouse;
        this.orderDate = orderDate;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
        this.createdByUserId = createdByUserId;
        this.createdByEmail = createdByEmail;
        this.status = PurchaseOrderStatus.DRAFT;
    }

    public Long getId() {
        return id;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public Warehouse getWarehouse() {
        return warehouse;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public PurchaseOrderStatus getStatus() {
        return status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getNotes() {
        return notes;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Long getCreatedByUserId() {
        return createdByUserId;
    }

    public String getCreatedByEmail() {
        return createdByEmail;
    }

    public Long getApprovedByUserId() {
        return approvedByUserId;
    }

    public String getApprovedByEmail() {
        return approvedByEmail;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public List<PurchaseOrderItem> getItems() {
        return items;
    }

    public void updateDraftHeader(
            Supplier supplier,
            Warehouse warehouse,
            LocalDate orderDate,
            LocalDate expectedDeliveryDate,
            String notes
    ) {
        this.supplier = supplier;
        this.warehouse = warehouse;
        this.orderDate = orderDate;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
    }

    public void replaceItems(
            List<PurchaseOrderItem> newItems,
            BigDecimal subtotal,
            BigDecimal taxAmount,
            BigDecimal totalAmount
    ) {
        this.items.clear();
        for (PurchaseOrderItem item : newItems) {
            item.attachTo(this);
            this.items.add(item);
        }
        this.subtotal = subtotal;
        this.taxAmount = taxAmount;
        this.totalAmount = totalAmount;
    }

    public void setStatus(PurchaseOrderStatus status) {
        this.status = status;
    }

    public void markApproved(Long approverUserId, String approverEmail) {
        this.status = PurchaseOrderStatus.APPROVED;
        this.approvedByUserId = approverUserId;
        this.approvedByEmail = approverEmail;
        this.approvedAt = Instant.now();
    }

    public void markRejected(String reason) {
        this.status = PurchaseOrderStatus.REJECTED;
        this.rejectionReason = reason;
    }

    public void markCancelled(String reason) {
        this.status = PurchaseOrderStatus.CANCELLED;
        this.cancellationReason = reason;
    }
}
