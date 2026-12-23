package com.stockflow.supplier.repository;

import com.stockflow.supplier.entity.SupplierProduct;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierProductRepository extends JpaRepository<SupplierProduct, Long> {

    boolean existsBySupplierIdAndProductId(Long supplierId, Long productId);

    Optional<SupplierProduct> findBySupplierIdAndProductId(Long supplierId, Long productId);

    List<SupplierProduct> findBySupplierId(Long supplierId);
}
