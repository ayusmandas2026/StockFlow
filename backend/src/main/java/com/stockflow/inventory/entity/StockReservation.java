package com.stockflow.inventory.entity;

import com.stockflow.catalog.entity.Product;
import com.stockflow.common.entity.BaseAuditableEntity;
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
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "stock_reservations")
public class StockReservation extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sales_order_id", nullable = false)
    private Long salesOrderId;

    @Column(name = "sales_order_number", nullable = false, length = 64)
    private String salesOrderNumber;

    @Column(name = "sales_order_item_id", nullable = false, unique = true)
    private Long salesOrderItemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_balance_id", nullable = false)
    private InventoryBalance inventoryBalance;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "reserved_qty", nullable = false)
    private int reservedQty;

    @Column(name = "fulfilled_qty", nullable = false)
    private int fulfilledQty;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StockReservationStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected StockReservation() {
    }

    public StockReservation(
            Long salesOrderId,
            String salesOrderNumber,
            Long salesOrderItemId,
            InventoryBalance inventoryBalance,
            Product product,
            Warehouse warehouse,
            int reservedQty
    ) {
        this.salesOrderId = salesOrderId;
        this.salesOrderNumber = salesOrderNumber;
        this.salesOrderItemId = salesOrderItemId;
        this.inventoryBalance = inventoryBalance;
        this.product = product;
        this.warehouse = warehouse;
        this.reservedQty = reservedQty;
        this.fulfilledQty = 0;
        this.status = StockReservationStatus.ACTIVE;
    }

    public Long getId() {
        return id;
    }

    public Long getSalesOrderId() {
        return salesOrderId;
    }

    public String getSalesOrderNumber() {
        return salesOrderNumber;
    }

    public Long getSalesOrderItemId() {
        return salesOrderItemId;
    }

    public InventoryBalance getInventoryBalance() {
        return inventoryBalance;
    }

    public Product getProduct() {
        return product;
    }

    public Warehouse getWarehouse() {
        return warehouse;
    }

    public int getReservedQty() {
        return reservedQty;
    }

    public int getFulfilledQty() {
        return fulfilledQty;
    }

    public int getOutstandingQty() {
        return reservedQty - fulfilledQty;
    }

    public StockReservationStatus getStatus() {
        return status;
    }

    public void recordFulfilment(int qty) {
        this.fulfilledQty += qty;
        if (this.fulfilledQty >= this.reservedQty) {
            this.status = StockReservationStatus.FULFILLED;
        } else {
            this.status = StockReservationStatus.PARTIALLY_FULFILLED;
        }
    }

    public void markReleased() {
        this.status = StockReservationStatus.RELEASED;
    }
}
