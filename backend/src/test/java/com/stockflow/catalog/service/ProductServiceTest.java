package com.stockflow.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.stockflow.catalog.dto.ProductRequest;
import com.stockflow.catalog.dto.ProductResponse;
import com.stockflow.catalog.dto.StatusUpdateRequest;
import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.mapper.CatalogMapper;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.security.UserPrincipal;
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
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private InventoryBalanceRepository inventoryBalanceRepository;

    @Mock
    private StockMovementRepository stockMovementRepository;

    @Mock
    private AuditLogService audit;

    private ProductService productService;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
                productRepository,
                categoryRepository,
                inventoryBalanceRepository,
                stockMovementRepository,
                new CatalogMapper(),
                audit
        );
        actor = new UserPrincipal(1L, "inv@stockflow.local", "hash", "Inv Manager", true, List.of());
    }

    private Category buildCategory(Long id, String name) {
        Category category = new Category(name, "Desc", true);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    private Product buildProduct(Long id, String sku, Category category) {
        Product product = new Product(
                sku, "Widget", "Desc", category, "PCS",
                new BigDecimal("10.00"), new BigDecimal("20.00"), 5, true
        );
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    @Test
    void createNormalizesSkuAndSavesProduct() {
        Category category = buildCategory(1L, "Electronics");
        when(productRepository.existsBySkuIgnoreCase("SKU-100")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 50L);
            return saved;
        });

        ProductRequest request = new ProductRequest(
                "  sku-100 ", "  Sensor Pro  ", "Optical", 1L, "PCS",
                new BigDecimal("12.5000"), new BigDecimal("29.9900"), 10, true
        );
        ProductResponse response = productService.create(request, actor);

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.sku()).isEqualTo("SKU-100");
        assertThat(response.name()).isEqualTo("Sensor Pro");
        assertThat(response.costPrice()).isEqualByComparingTo("12.5000");
        assertThat(response.sellingPrice()).isEqualByComparingTo("29.9900");
        assertThat(response.active()).isTrue();
    }

    @Test
    void createRejectsDuplicateSku() {
        when(productRepository.existsBySkuIgnoreCase("DUP-SKU")).thenReturn(true);

        ProductRequest request = new ProductRequest(
                "dup-sku", "Duplicate", null, 1L, "PCS",
                BigDecimal.ONE, BigDecimal.TEN, 1, true
        );
        assertThatThrownBy(() -> productService.create(request, actor))
                .isInstanceOf(ConflictException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void createRejectsNegativePrices() {
        when(productRepository.existsBySkuIgnoreCase("NEG-SKU")).thenReturn(false);

        ProductRequest request = new ProductRequest(
                "neg-sku", "Bad Price", null, 1L, "PCS",
                new BigDecimal("-1.00"), BigDecimal.TEN, 1, true
        );
        assertThatThrownBy(() -> productService.create(request, actor))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void updateStatusChangesActiveFlag() {
        Category category = buildCategory(1L, "Electronics");
        Product product = buildProduct(5L, "SKU-5", category);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        ProductResponse response = productService.updateStatus(5L, new StatusUpdateRequest(false), actor);

        assertThat(response.active()).isFalse();
    }

    @Test
    void deleteRejectsProductReferencedByInventoryOrMovements() {
        Category category = buildCategory(1L, "Electronics");
        Product product = buildProduct(9L, "SKU-9", category);
        when(productRepository.findById(9L)).thenReturn(Optional.of(product));
        when(inventoryBalanceRepository.existsByProductId(9L)).thenReturn(true);

        assertThatThrownBy(() -> productService.delete(9L, actor))
                .isInstanceOf(ConflictException.class);
        verify(productRepository, never()).delete(any());
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(productRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getById(404L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
