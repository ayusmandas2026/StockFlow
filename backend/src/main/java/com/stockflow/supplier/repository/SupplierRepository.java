package com.stockflow.supplier.repository;

import com.stockflow.supplier.entity.Supplier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Query("""
            SELECT s FROM Supplier s
            WHERE (:search IS NULL
                   OR LOWER(s.companyName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(s.code) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))
              AND (:active IS NULL OR s.active = :active)
            """)
    Page<Supplier> search(
            @Param("search") String search,
            @Param("active") Boolean active,
            Pageable pageable
    );
}
