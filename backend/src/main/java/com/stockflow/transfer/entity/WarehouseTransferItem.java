package com.stockflow.transfer.entity;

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

@Entity
@Table(
        name = "warehouse_transfer_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_transfer_item_product",
                columnNames = {"transfer_id", "product_id"}
        )
)
public class WarehouseTransferItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id", nullable = false)
    private WarehouseTransfer transfer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "requested_qty", nullable = false)
    private int requestedQty;

    @Column(name = "dispatched_qty", nullable = false)
    private int dispatchedQty;

    @Column(name = "received_qty", nullable = false)
    private int receivedQty;

    protected WarehouseTransferItem() {
    }

    public WarehouseTransferItem(Product product, int requestedQty) {
        this.product = product;
        this.requestedQty = requestedQty;
        this.dispatchedQty = 0;
        this.receivedQty = 0;
    }

    void attachTo(WarehouseTransfer transfer) {
        this.transfer = transfer;
    }

    public Long getId() {
        return id;
    }

    public WarehouseTransfer getTransfer() {
        return transfer;
    }

    public Product getProduct() {
        return product;
    }

    public int getRequestedQty() {
        return requestedQty;
    }

    public int getDispatchedQty() {
        return dispatchedQty;
    }

    public int getReceivedQty() {
        return receivedQty;
    }

    public int getInTransitQty() {
        return dispatchedQty - receivedQty;
    }

    public int getRemainingToDispatchQty() {
        return requestedQty - dispatchedQty;
    }

    public void addDispatchedQty(int qty) {
        this.dispatchedQty += qty;
    }

    public void addReceivedQty(int qty) {
        this.receivedQty += qty;
    }
}
