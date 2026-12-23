package com.stockflow.sales.entity;

import com.stockflow.catalog.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;

@Entity
@Table(
        name = "sales_order_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_so_item_product",
                columnNames = {"sales_order_id", "product_id"}
        )
)
public class SalesOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false)
    private SalesOrder salesOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "ordered_qty", nullable = false)
    private int orderedQty;

    @Column(name = "reserved_qty", nullable = false)
    private int reservedQty;

    @Column(name = "fulfilled_qty", nullable = false)
    private int fulfilledQty;

    @Column(name = "unit_selling_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitSellingPrice;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountAmount;

    @Column(name = "tax_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal taxRate;

    @Column(name = "line_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal lineTotal;

    protected SalesOrderItem() {
    }

    public SalesOrderItem(
            Product product,
            int orderedQty,
            BigDecimal unitSellingPrice,
            BigDecimal discountAmount,
            BigDecimal taxRate,
            BigDecimal lineTotal
    ) {
        this.product = product;
        this.orderedQty = orderedQty;
        this.reservedQty = 0;
        this.fulfilledQty = 0;
        this.unitSellingPrice = unitSellingPrice;
        this.discountAmount = discountAmount;
        this.taxRate = taxRate;
        this.lineTotal = lineTotal;
    }

    void attachTo(SalesOrder salesOrder) {
        this.salesOrder = salesOrder;
    }

    public Long getId() {
        return id;
    }

    public SalesOrder getSalesOrder() {
        return salesOrder;
    }

    public Product getProduct() {
        return product;
    }

    public int getOrderedQty() {
        return orderedQty;
    }

    public int getReservedQty() {
        return reservedQty;
    }

    public int getFulfilledQty() {
        return fulfilledQty;
    }

    public int getRemainingToFulfilQty() {
        return orderedQty - fulfilledQty;
    }

    public BigDecimal getUnitSellingPrice() {
        return unitSellingPrice;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setReservedQty(int reservedQty) {
        this.reservedQty = reservedQty;
    }

    public void addFulfilledQty(int qty) {
        this.fulfilledQty += qty;
    }
}
