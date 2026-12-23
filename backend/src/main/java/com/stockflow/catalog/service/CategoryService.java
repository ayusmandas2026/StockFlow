package com.stockflow.catalog.service;

import com.stockflow.catalog.dto.CategoryRequest;
import com.stockflow.catalog.dto.CategoryResponse;
import com.stockflow.catalog.dto.StatusUpdateRequest;
import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.mapper.CatalogMapper;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CatalogMapper mapper;
    private final AuditLogService audit;

    public CategoryService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            CatalogMapper mapper,
            AuditLogService audit
    ) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<CategoryResponse> listCategories(Boolean active, Pageable pageable) {
        Page<Category> page = active == null
                ? categoryRepository.findAll(pageable)
                : categoryRepository.findByActive(active, pageable);
        return page.map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CategoryResponse getById(Long id) {
        return mapper.toResponse(loadCategory(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request, UserPrincipal actor) {
        String normalizedName = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException("Category name already exists: " + normalizedName);
        }
        boolean active = request.active() == null || request.active();
        Category saved = categoryRepository.save(new Category(
                normalizedName,
                trimOrNull(request.description()),
                active
        ));
        audit.record(actor.getId(), actor.getEmail(), "CATEGORY_CREATED",
                "CATEGORY", String.valueOf(saved.getId()), "name=" + saved.getName());
        return mapper.toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request, UserPrincipal actor) {
        Category category = loadCategory(id);
        String normalizedName = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
            throw new ConflictException("Category name already exists: " + normalizedName);
        }
        category.updateDetails(normalizedName, trimOrNull(request.description()));
        if (request.active() != null) {
            category.setActive(request.active());
        }
        Category saved = categoryRepository.save(category);
        audit.record(actor.getId(), actor.getEmail(), "CATEGORY_UPDATED",
                "CATEGORY", String.valueOf(saved.getId()), "name=" + saved.getName());
        return mapper.toResponse(saved);
    }

    @Transactional
    public CategoryResponse updateStatus(Long id, StatusUpdateRequest request, UserPrincipal actor) {
        Category category = loadCategory(id);
        category.setActive(request.active());
        Category saved = categoryRepository.save(category);
        audit.record(actor.getId(), actor.getEmail(), "CATEGORY_STATUS_UPDATED",
                "CATEGORY", String.valueOf(saved.getId()), "active=" + request.active());
        return mapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long id, UserPrincipal actor) {
        Category category = loadCategory(id);
        if (productRepository.existsByCategoryId(id)) {
            throw new ConflictException("Cannot delete category referenced by existing products; deactivate instead");
        }
        categoryRepository.delete(category);
        audit.record(actor.getId(), actor.getEmail(), "CATEGORY_DELETED",
                "CATEGORY", String.valueOf(id), "name=" + category.getName());
    }

    private Category loadCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
