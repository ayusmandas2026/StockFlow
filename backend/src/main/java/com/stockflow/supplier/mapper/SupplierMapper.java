package com.stockflow.supplier.mapper;

import com.stockflow.catalog.entity.Product;
import com.stockflow.supplier.dto.SupplierProductResponse;
import com.stockflow.supplier.dto.SupplierResponse;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.supplier.entity.SupplierProduct;
import org.springframework.stereotype.Component;

@Component
public class SupplierMapper {

    public SupplierResponse toResponse(Supplier supplier) {
        return new SupplierResponse(
                supplier.getId(),
                supplier.getCode(),
                supplier.getCompanyName(),
                supplier.getContactPerson(),
                supplier.getEmail(),
                supplier.getPhone(),
                supplier.getAddress(),
                supplier.getCity(),
                supplier.getState(),
                supplier.getCountry(),
                supplier.getPostalCode(),
                supplier.getGstin(),
                supplier.getPaymentTerms(),
                supplier.isActive(),
                supplier.getCreatedAt(),
                supplier.getUpdatedAt()
        );
    }

    public SupplierProductResponse toResponse(SupplierProduct sp) {
        Supplier supplier = sp.getSupplier();
        Product product = sp.getProduct();
        return new SupplierProductResponse(
                sp.getId(),
                supplier.getId(),
                supplier.getCode(),
                product.getId(),
                product.getSku(),
                product.getName(),
                sp.getSupplierProductCode(),
                sp.getUnitPurchasePrice(),
                sp.getMinOrderQty(),
                sp.getLeadTimeDays(),
                sp.isActive(),
                sp.getCreatedAt(),
                sp.getUpdatedAt()
        );
    }
}
