package com.stockflow.inventory.entity;

import com.stockflow.catalog.entity.Product;
import com.stockflow.common.entity.BaseAuditableEntity;
import com.stockflow.warehouse.entity.Warehouse;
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
import jakarta.persistence.Version;

@Entity
@Table(
        name = "inventory_balances",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_inventory_product_warehouse",
                columnNames = {"product_id", "warehouse_id"}
        )
)
public class InventoryBalance extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "on_hand_qty", nullable = false)
    private int onHandQty;

    @Column(name = "reserved_qty", nullable = false)
    private int reservedQty;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected InventoryBalance() {
    }

    public InventoryBalance(Product product, Warehouse warehouse, int onHandQty, int reservedQty) {
        this.product = product;
        this.warehouse = warehouse;
        this.onHandQty = onHandQty;
        this.reservedQty = reservedQty;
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

    public int getOnHandQty() {
        return onHandQty;
    }

    public int getReservedQty() {
        return reservedQty;
    }

    public int getAvailableQty() {
        return onHandQty - reservedQty;
    }

    public Long getVersion() {
        return version;
    }

    public void setOnHandQty(int onHandQty) {
        this.onHandQty = onHandQty;
    }

    public void setReservedQty(int reservedQty) {
        this.reservedQty = reservedQty;
    }
}
