package com.stockflow.procurement.entity;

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
import java.math.BigDecimal;

@Entity
@Table(name = "goods_receipt_items")
public class GoodsReceiptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goods_receipt_id", nullable = false)
    private GoodsReceipt goodsReceipt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "ordered_qty", nullable = false)
    private int orderedQty;

    @Column(name = "previously_received_qty", nullable = false)
    private int previouslyReceivedQty;

    @Column(name = "newly_received_qty", nullable = false)
    private int newlyReceivedQty;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    protected GoodsReceiptItem() {
    }

    public GoodsReceiptItem(
            Product product,
            int orderedQty,
            int previouslyReceivedQty,
            int newlyReceivedQty,
            BigDecimal unitPrice
    ) {
        this.product = product;
        this.orderedQty = orderedQty;
        this.previouslyReceivedQty = previouslyReceivedQty;
        this.newlyReceivedQty = newlyReceivedQty;
        this.unitPrice = unitPrice;
    }

    void attachTo(GoodsReceipt goodsReceipt) {
        this.goodsReceipt = goodsReceipt;
    }

    public Long getId() {
        return id;
    }

    public GoodsReceipt getGoodsReceipt() {
        return goodsReceipt;
    }

    public Product getProduct() {
        return product;
    }

    public int getOrderedQty() {
        return orderedQty;
    }

    public int getPreviouslyReceivedQty() {
        return previouslyReceivedQty;
    }

    public int getNewlyReceivedQty() {
        return newlyReceivedQty;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }
}
