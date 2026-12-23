package com.stockflow.sales.repository;

import com.stockflow.sales.entity.Customer;
import com.stockflow.sales.entity.CustomerType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Query("""
            SELECT c FROM Customer c
            WHERE (:search IS NULL
                   OR LOWER(c.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(c.code) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(c.email) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR (c.phone IS NOT NULL
                       AND LOWER(c.phone) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))))
              AND (:customerType IS NULL OR c.customerType = :customerType)
              AND (:active IS NULL OR c.active = :active)
            """)
    Page<Customer> search(
            @Param("search") String search,
            @Param("customerType") CustomerType customerType,
            @Param("active") Boolean active,
            Pageable pageable
    );
}
