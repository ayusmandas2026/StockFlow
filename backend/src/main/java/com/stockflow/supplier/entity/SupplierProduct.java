package com.stockflow.supplier.entity;

import com.stockflow.catalog.entity.Product;
import com.stockflow.common.entity.BaseAuditableEntity;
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
        name = "supplier_products",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_supplier_product",
                columnNames = {"supplier_id", "product_id"}
        )
)
public class SupplierProduct extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "supplier_product_code", length = 100)
    private String supplierProductCode;

    @Column(name = "unit_purchase_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPurchasePrice;

    @Column(name = "min_order_qty", nullable = false)
    private int minOrderQty;

    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected SupplierProduct() {
    }

    public SupplierProduct(
            Supplier supplier,
            Product product,
            String supplierProductCode,
            BigDecimal unitPurchasePrice,
            int minOrderQty,
            int leadTimeDays,
            boolean active
    ) {
        this.supplier = supplier;
        this.product = product;
        this.supplierProductCode = supplierProductCode;
        this.unitPurchasePrice = unitPurchasePrice;
        this.minOrderQty = minOrderQty;
        this.leadTimeDays = leadTimeDays;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public Product getProduct() {
        return product;
    }

    public String getSupplierProductCode() {
        return supplierProductCode;
    }

    public BigDecimal getUnitPurchasePrice() {
        return unitPurchasePrice;
    }

    public int getMinOrderQty() {
        return minOrderQty;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public boolean isActive() {
        return active;
    }

    public void updateDetails(
            String supplierProductCode,
            BigDecimal unitPurchasePrice,
            int minOrderQty,
            int leadTimeDays,
            boolean active
    ) {
        this.supplierProductCode = supplierProductCode;
        this.unitPurchasePrice = unitPurchasePrice;
        this.minOrderQty = minOrderQty;
        this.leadTimeDays = leadTimeDays;
        this.active = active;
    }
}
