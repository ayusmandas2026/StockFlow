package com.stockflow.catalog.service;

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
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryBalanceRepository inventoryBalanceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final CatalogMapper mapper;
    private final AuditLogService audit;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            InventoryBalanceRepository inventoryBalanceRepository,
            StockMovementRepository stockMovementRepository,
            CatalogMapper mapper,
            AuditLogService audit
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.inventoryBalanceRepository = inventoryBalanceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> listProducts(String search, Long categoryId, Boolean active, Pageable pageable) {
        String normalizedSearch = trimOrNull(search);
        return productRepository.search(normalizedSearch, categoryId, active, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return mapper.toResponse(loadProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request, UserPrincipal actor) {
        String normalizedSku = normalizeSku(request.sku());
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new ConflictException("Product SKU already exists: " + normalizedSku);
        }
        validatePrices(request.costPrice(), request.sellingPrice());
        Category category = loadCategory(request.categoryId());
        boolean active = request.active() == null || request.active();

        Product saved = productRepository.save(new Product(
                normalizedSku,
                request.name().trim(),
                trimOrNull(request.description()),
                category,
                request.unitOfMeasure().trim(),
                request.costPrice(),
                request.sellingPrice(),
                request.reorderLevel(),
                active
        ));
        audit.record(actor.getId(), actor.getEmail(), "PRODUCT_CREATED",
                "PRODUCT", String.valueOf(saved.getId()), "sku=" + saved.getSku());
        return mapper.toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request, UserPrincipal actor) {
        Product product = loadProduct(id);
        String normalizedSku = normalizeSku(request.sku());
        if (productRepository.existsBySkuIgnoreCaseAndIdNot(normalizedSku, id)) {
            throw new ConflictException("Product SKU already exists: " + normalizedSku);
        }
        validatePrices(request.costPrice(), request.sellingPrice());
        Category category = loadCategory(request.categoryId());

        product.updateDetails(
                normalizedSku,
                request.name().trim(),
                trimOrNull(request.description()),
                category,
                request.unitOfMeasure().trim(),
                request.costPrice(),
                request.sellingPrice(),
                request.reorderLevel()
        );
        if (request.active() != null) {
            product.setActive(request.active());
        }
        Product saved = productRepository.save(product);
        audit.record(actor.getId(), actor.getEmail(), "PRODUCT_UPDATED",
                "PRODUCT", String.valueOf(saved.getId()), "sku=" + saved.getSku());
        return mapper.toResponse(saved);
    }

    @Transactional
    public ProductResponse updateStatus(Long id, StatusUpdateRequest request, UserPrincipal actor) {
        Product product = loadProduct(id);
        product.setActive(request.active());
        Product saved = productRepository.save(product);
        audit.record(actor.getId(), actor.getEmail(), "PRODUCT_STATUS_UPDATED",
                "PRODUCT", String.valueOf(saved.getId()), "active=" + request.active());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id, UserPrincipal actor) {
        Product product = loadProduct(id);
        if (inventoryBalanceRepository.existsByProductId(id) || stockMovementRepository.existsByProductId(id)) {
            throw new ConflictException(
                    "Cannot delete product referenced by inventory or stock movement records; deactivate instead"
            );
        }
        productRepository.delete(product);
        audit.record(actor.getId(), actor.getEmail(), "PRODUCT_DELETED",
                "PRODUCT", String.valueOf(id), "sku=" + product.getSku());
    }

    private Product loadProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }

    private Category loadCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));
    }

    private void validatePrices(BigDecimal costPrice, BigDecimal sellingPrice) {
        if (costPrice.compareTo(BigDecimal.ZERO) < 0 || sellingPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("Product prices cannot be negative");
        }
    }

    private String normalizeSku(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
