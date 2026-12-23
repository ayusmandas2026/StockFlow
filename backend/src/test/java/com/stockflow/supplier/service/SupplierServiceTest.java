package com.stockflow.supplier.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.security.UserPrincipal;
import com.stockflow.supplier.dto.SupplierProductRequest;
import com.stockflow.supplier.dto.SupplierProductResponse;
import com.stockflow.supplier.dto.SupplierRequest;
import com.stockflow.supplier.dto.SupplierResponse;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.supplier.entity.SupplierProduct;
import com.stockflow.supplier.mapper.SupplierMapper;
import com.stockflow.supplier.repository.SupplierProductRepository;
import com.stockflow.supplier.repository.SupplierRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SupplierServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private SupplierProductRepository supplierProductRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private AuditLogService audit;

    private SupplierService supplierService;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        supplierService = new SupplierService(
                supplierRepository, supplierProductRepository, productRepository, new SupplierMapper(), audit
        );
        actor = new UserPrincipal(1L, "proc@stockflow.local", "hash", "Proc Manager", true, List.of());
    }

    private Supplier buildSupplier(Long id, String code, boolean active) {
        Supplier supplier = new Supplier(
                code, "Acme Supplies", "Jane Doe", "jane@acme.test", "555-0100",
                "1 Supply Way", "Austin", "TX", "US", "78701", "GST123", "Net 30", active
        );
        ReflectionTestUtils.setField(supplier, "id", id);
        return supplier;
    }

    private Product buildProduct(Long id, String sku) {
        Category cat = new Category("Parts", null, true);
        ReflectionTestUtils.setField(cat, "id", 1L);
        Product product = new Product(sku, "Part A", null, cat, "PCS",
                BigDecimal.TEN, new BigDecimal("20"), 5, true);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    @Test
    void createNormalizesCodeAndEmail() {
        when(supplierRepository.existsByCodeIgnoreCase("SUP-01")).thenReturn(false);
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(inv -> {
            Supplier s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 10L);
            return s;
        });

        SupplierResponse response = supplierService.create(new SupplierRequest(
                "  sup-01 ", "Acme Supplies", "Jane", "  JANE@ACME.TEST ", "555-0100",
                "1 Way", "Austin", "TX", "US", "78701", "GST123", "Net 30", true
        ), actor);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.code()).isEqualTo("SUP-01");
        assertThat(response.email()).isEqualTo("jane@acme.test");
    }

    @Test
    void createRejectsDuplicateSupplierCode() {
        when(supplierRepository.existsByCodeIgnoreCase("SUP-DUP")).thenReturn(true);

        assertThatThrownBy(() -> supplierService.create(new SupplierRequest(
                "sup-dup", "Dup Co", null, "dup@co.test", null,
                null, null, null, null, null, null, null, true
        ), actor)).isInstanceOf(ConflictException.class);
        verify(supplierRepository, never()).save(any());
    }

    @Test
    void addSupplierProductLinksSuccessfully() {
        Supplier supplier = buildSupplier(1L, "SUP-1", true);
        Product product = buildProduct(2L, "SKU-2");
        when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
        when(productRepository.findById(2L)).thenReturn(Optional.of(product));
        when(supplierProductRepository.existsBySupplierIdAndProductId(1L, 2L)).thenReturn(false);
        when(supplierProductRepository.save(any(SupplierProduct.class))).thenAnswer(inv -> {
            SupplierProduct sp = inv.getArgument(0);
            ReflectionTestUtils.setField(sp, "id", 99L);
            return sp;
        });

        SupplierProductResponse res = supplierService.addSupplierProduct(
                1L, new SupplierProductRequest(2L, "ACME-P2", new BigDecimal("8.5000"), 10, 7, true), actor
        );

        assertThat(res.id()).isEqualTo(99L);
        assertThat(res.unitPurchasePrice()).isEqualByComparingTo("8.5000");
        assertThat(res.minOrderQty()).isEqualTo(10);
    }

    @Test
    void addSupplierProductRejectsInactiveSupplierAndDuplicates() {
        Supplier inactive = buildSupplier(3L, "SUP-OFF", false);
        when(supplierRepository.findById(3L)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> supplierService.addSupplierProduct(
                3L, new SupplierProductRequest(2L, null, BigDecimal.TEN, 1, 3, true), actor
        )).isInstanceOf(BusinessRuleException.class);

        Supplier active = buildSupplier(4L, "SUP-ON", true);
        Product product = buildProduct(5L, "SKU-5");
        when(supplierRepository.findById(4L)).thenReturn(Optional.of(active));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(supplierProductRepository.existsBySupplierIdAndProductId(4L, 5L)).thenReturn(true);

        assertThatThrownBy(() -> supplierService.addSupplierProduct(
                4L, new SupplierProductRequest(5L, null, BigDecimal.TEN, 1, 3, true), actor
        )).isInstanceOf(ConflictException.class);
    }
}
