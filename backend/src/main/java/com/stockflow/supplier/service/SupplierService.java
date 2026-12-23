package com.stockflow.supplier.service;

import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.security.UserPrincipal;
import com.stockflow.supplier.dto.SupplierProductRequest;
import com.stockflow.supplier.dto.SupplierProductResponse;
import com.stockflow.supplier.dto.SupplierRequest;
import com.stockflow.supplier.dto.SupplierResponse;
import com.stockflow.supplier.dto.SupplierStatusRequest;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.supplier.entity.SupplierProduct;
import com.stockflow.supplier.mapper.SupplierMapper;
import com.stockflow.supplier.repository.SupplierProductRepository;
import com.stockflow.supplier.repository.SupplierRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final SupplierProductRepository supplierProductRepository;
    private final ProductRepository productRepository;
    private final SupplierMapper mapper;
    private final AuditLogService audit;

    public SupplierService(
            SupplierRepository supplierRepository,
            SupplierProductRepository supplierProductRepository,
            ProductRepository productRepository,
            SupplierMapper mapper,
            AuditLogService audit
    ) {
        this.supplierRepository = supplierRepository;
        this.supplierProductRepository = supplierProductRepository;
        this.productRepository = productRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<SupplierResponse> listSuppliers(String search, Boolean active, Pageable pageable) {
        return supplierRepository.search(trimOrNull(search), active, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SupplierResponse getById(Long id) {
        return mapper.toResponse(loadSupplier(id));
    }

    @Transactional
    public SupplierResponse create(SupplierRequest request, UserPrincipal actor) {
        String normalizedCode = normalizeCode(request.code());
        if (supplierRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException("Supplier code already exists: " + normalizedCode);
        }
        boolean active = request.active() == null || request.active();
        Supplier saved = supplierRepository.save(new Supplier(
                normalizedCode,
                request.companyName().trim(),
                trimOrNull(request.contactPerson()),
                request.email().trim().toLowerCase(Locale.ROOT),
                trimOrNull(request.phone()),
                trimOrNull(request.address()),
                trimOrNull(request.city()),
                trimOrNull(request.state()),
                trimOrNull(request.country()),
                trimOrNull(request.postalCode()),
                trimOrNull(request.gstin()),
                trimOrNull(request.paymentTerms()),
                active
        ));
        audit.record(actor.getId(), actor.getEmail(), "SUPPLIER_CREATED",
                "SUPPLIER", String.valueOf(saved.getId()), "code=" + saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request, UserPrincipal actor) {
        Supplier supplier = loadSupplier(id);
        String normalizedCode = normalizeCode(request.code());
        if (supplierRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new ConflictException("Supplier code already exists: " + normalizedCode);
        }
        supplier.updateDetails(
                normalizedCode,
                request.companyName().trim(),
                trimOrNull(request.contactPerson()),
                request.email().trim().toLowerCase(Locale.ROOT),
                trimOrNull(request.phone()),
                trimOrNull(request.address()),
                trimOrNull(request.city()),
                trimOrNull(request.state()),
                trimOrNull(request.country()),
                trimOrNull(request.postalCode()),
                trimOrNull(request.gstin()),
                trimOrNull(request.paymentTerms())
        );
        if (request.active() != null) {
            supplier.setActive(request.active());
        }
        Supplier saved = supplierRepository.save(supplier);
        audit.record(actor.getId(), actor.getEmail(), "SUPPLIER_UPDATED",
                "SUPPLIER", String.valueOf(saved.getId()), "code=" + saved.getCode());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SupplierResponse updateStatus(Long id, SupplierStatusRequest request, UserPrincipal actor) {
        Supplier supplier = loadSupplier(id);
        supplier.setActive(request.active());
        Supplier saved = supplierRepository.save(supplier);
        audit.record(actor.getId(), actor.getEmail(), "SUPPLIER_STATUS_UPDATED",
                "SUPPLIER", String.valueOf(saved.getId()), "active=" + request.active());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SupplierProductResponse> listSupplierProducts(Long supplierId) {
        loadSupplier(supplierId);
        return supplierProductRepository.findBySupplierId(supplierId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public SupplierProductResponse addSupplierProduct(
            Long supplierId,
            SupplierProductRequest request,
            UserPrincipal actor
    ) {
        Supplier supplier = loadSupplier(supplierId);
        if (!supplier.isActive()) {
            throw new BusinessRuleException("Cannot link products to an inactive supplier");
        }
        if (request.unitPurchasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("Unit purchase price cannot be negative");
        }
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));

        if (supplierProductRepository.existsBySupplierIdAndProductId(supplierId, product.getId())) {
            throw new ConflictException("Supplier-product relationship already exists");
        }
        boolean active = request.active() == null || request.active();
        SupplierProduct saved = supplierProductRepository.save(new SupplierProduct(
                supplier,
                product,
                trimOrNull(request.supplierProductCode()),
                request.unitPurchasePrice(),
                request.minOrderQty(),
                request.leadTimeDays(),
                active
        ));
        audit.record(actor.getId(), actor.getEmail(), "SUPPLIER_PRODUCT_LINKED",
                "SUPPLIER_PRODUCT", String.valueOf(saved.getId()),
                "supplier=" + supplier.getCode() + ", product=" + product.getSku());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SupplierProductResponse updateSupplierProduct(
            Long supplierId,
            Long productId,
            SupplierProductRequest request,
            UserPrincipal actor
    ) {
        SupplierProduct existing = supplierProductRepository.findBySupplierIdAndProductId(supplierId, productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SupplierProduct", supplierId + ":" + productId
                ));
        if (request.unitPurchasePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("Unit purchase price cannot be negative");
        }
        boolean active = request.active() == null ? existing.isActive() : request.active();
        existing.updateDetails(
                trimOrNull(request.supplierProductCode()),
                request.unitPurchasePrice(),
                request.minOrderQty(),
                request.leadTimeDays(),
                active
        );
        SupplierProduct saved = supplierProductRepository.save(existing);
        audit.record(actor.getId(), actor.getEmail(), "SUPPLIER_PRODUCT_UPDATED",
                "SUPPLIER_PRODUCT", String.valueOf(saved.getId()),
                "supplierId=" + supplierId + ", productId=" + productId);
        return mapper.toResponse(saved);
    }

    @Transactional
    public void removeSupplierProduct(Long supplierId, Long productId, UserPrincipal actor) {
        SupplierProduct existing = supplierProductRepository.findBySupplierIdAndProductId(supplierId, productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SupplierProduct", supplierId + ":" + productId
                ));
        supplierProductRepository.delete(existing);
        audit.record(actor.getId(), actor.getEmail(), "SUPPLIER_PRODUCT_REMOVED",
                "SUPPLIER_PRODUCT", String.valueOf(existing.getId()),
                "supplierId=" + supplierId + ", productId=" + productId);
    }

    private Supplier loadSupplier(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", id));
    }

    private String normalizeCode(String raw) {
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
