package com.stockflow.sales.entity;

import com.stockflow.common.entity.BaseAuditableEntity;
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
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_orders")
public class SalesOrder extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "so_number", nullable = false, unique = true, length = 64)
    private String soNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SalesOrderStatus status = SalesOrderStatus.DRAFT;

    @Column(name = "subtotal", nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_by_email", nullable = false, length = 255)
    private String createdByEmail;

    @Column(name = "confirmed_by_user_id")
    private Long confirmedByUserId;

    @Column(name = "confirmed_by_email", length = 255)
    private String confirmedByEmail;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "fulfilled_by_user_id")
    private Long fulfilledByUserId;

    @Column(name = "fulfilled_by_email", length = 255)
    private String fulfilledByEmail;

    @Column(name = "fulfilled_at")
    private Instant fulfilledAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "salesOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalesOrderItem> items = new ArrayList<>();

    protected SalesOrder() {
    }

    public SalesOrder(
            String soNumber,
            Customer customer,
            Warehouse warehouse,
            LocalDate orderDate,
            LocalDate expectedDeliveryDate,
            String notes,
            Long createdByUserId,
            String createdByEmail
    ) {
        this.soNumber = soNumber;
        this.customer = customer;
        this.warehouse = warehouse;
        this.orderDate = orderDate;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
        this.createdByUserId = createdByUserId;
        this.createdByEmail = createdByEmail;
        this.status = SalesOrderStatus.DRAFT;
    }

    public Long getId() {
        return id;
    }

    public String getSoNumber() {
        return soNumber;
    }

    public Customer getCustomer() {
        return customer;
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

    public SalesOrderStatus getStatus() {
        return status;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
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

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Long getCreatedByUserId() {
        return createdByUserId;
    }

    public String getCreatedByEmail() {
        return createdByEmail;
    }

    public Long getConfirmedByUserId() {
        return confirmedByUserId;
    }

    public String getConfirmedByEmail() {
        return confirmedByEmail;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Long getFulfilledByUserId() {
        return fulfilledByUserId;
    }

    public String getFulfilledByEmail() {
        return fulfilledByEmail;
    }

    public Instant getFulfilledAt() {
        return fulfilledAt;
    }

    public List<SalesOrderItem> getItems() {
        return items;
    }

    public void updateDraftHeader(
            Customer customer,
            Warehouse warehouse,
            LocalDate orderDate,
            LocalDate expectedDeliveryDate,
            String notes
    ) {
        this.customer = customer;
        this.warehouse = warehouse;
        this.orderDate = orderDate;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.notes = notes;
    }

    public void replaceItems(
            List<SalesOrderItem> newItems,
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount
    ) {
        this.items.clear();
        for (SalesOrderItem item : newItems) {
            item.attachTo(this);
            this.items.add(item);
        }
        this.subtotal = subtotal;
        this.discountAmount = discountAmount;
        this.taxAmount = taxAmount;
        this.totalAmount = totalAmount;
    }

    public void setStatus(SalesOrderStatus status) {
        this.status = status;
    }

    public void markConfirmed(Long userId, String email) {
        this.status = SalesOrderStatus.CONFIRMED;
        this.confirmedByUserId = userId;
        this.confirmedByEmail = email;
        this.confirmedAt = Instant.now();
    }

    public void markFulfilled(Long userId, String email, boolean fullyFulfilled) {
        this.status = fullyFulfilled ? SalesOrderStatus.FULFILLED : SalesOrderStatus.PARTIALLY_FULFILLED;
        this.fulfilledByUserId = userId;
        this.fulfilledByEmail = email;
        this.fulfilledAt = Instant.now();
    }

    public void markCancelled(String reason) {
        this.status = SalesOrderStatus.CANCELLED;
        this.cancellationReason = reason;
    }
}
