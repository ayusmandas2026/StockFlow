package com.stockflow.procurement.service;

import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.procurement.dto.CancelPurchaseOrderRequest;
import com.stockflow.procurement.dto.PurchaseOrderItemRequest;
import com.stockflow.procurement.dto.PurchaseOrderRequest;
import com.stockflow.procurement.dto.PurchaseOrderResponse;
import com.stockflow.procurement.dto.RejectPurchaseOrderRequest;
import com.stockflow.procurement.entity.PurchaseOrder;
import com.stockflow.procurement.entity.PurchaseOrderItem;
import com.stockflow.procurement.entity.PurchaseOrderStatus;
import com.stockflow.procurement.mapper.ProcurementMapper;
import com.stockflow.procurement.repository.PurchaseOrderRepository;
import com.stockflow.security.UserPrincipal;
import com.stockflow.supplier.entity.Supplier;
import com.stockflow.supplier.repository.SupplierRepository;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseOrderService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int MONEY_SCALE = 4;

    private final PurchaseOrderRepository poRepository;
    private final SupplierRepository supplierRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final ProcurementMapper mapper;
    private final AuditLogService audit;

    public PurchaseOrderService(
            PurchaseOrderRepository poRepository,
            SupplierRepository supplierRepository,
            WarehouseRepository warehouseRepository,
            ProductRepository productRepository,
            ProcurementMapper mapper,
            AuditLogService audit
    ) {
        this.poRepository = poRepository;
        this.supplierRepository = supplierRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<PurchaseOrderResponse> listPurchaseOrders(
            Long supplierId,
            Long warehouseId,
            PurchaseOrderStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        Specification<PurchaseOrder> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierId));
            }
            if (warehouseId != null) {
                predicates.add(cb.equal(root.get("warehouse").get("id"), warehouseId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("orderDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("orderDate"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return poRepository.findAll(spec, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse getById(Long id) {
        return mapper.toResponse(loadPo(id));
    }

    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request, UserPrincipal actor) {
        String poNumber = normalizeCode(request.poNumber());
        if (poRepository.existsByPoNumberIgnoreCase(poNumber)) {
            throw new ConflictException("Purchase order number already exists: " + poNumber);
        }

        Supplier supplier = loadActiveSupplier(request.supplierId());
        Warehouse warehouse = loadActiveWarehouse(request.warehouseId());

        PurchaseOrder po = new PurchaseOrder(
                poNumber,
                supplier,
                warehouse,
                request.orderDate(),
                request.expectedDeliveryDate(),
                trimOrNull(request.notes()),
                actor.getId(),
                actor.getEmail()
        );
        applyCalculatedItems(po, request.items());

        PurchaseOrder saved = poRepository.save(po);
        audit.record(actor.getId(), actor.getEmail(), "PO_CREATED",
                "PURCHASE_ORDER", String.valueOf(saved.getId()),
                "poNumber=" + saved.getPoNumber() + ", total=" + saved.getTotalAmount());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse updateDraft(Long id, PurchaseOrderRequest request, UserPrincipal actor) {
        PurchaseOrder po = loadPoForUpdate(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BusinessRuleException("Only DRAFT purchase orders can be updated");
        }

        String poNumber = normalizeCode(request.poNumber());
        if (!po.getPoNumber().equalsIgnoreCase(poNumber) && poRepository.existsByPoNumberIgnoreCase(poNumber)) {
            throw new ConflictException("Purchase order number already exists: " + poNumber);
        }

        Supplier supplier = loadActiveSupplier(request.supplierId());
        Warehouse warehouse = loadActiveWarehouse(request.warehouseId());
        po.updateDraftHeader(
                supplier,
                warehouse,
                request.orderDate(),
                request.expectedDeliveryDate(),
                trimOrNull(request.notes())
        );
        // Flush orphan removals before inserting replacement items to satisfy uq_po_item_product.
        po.getItems().clear();
        poRepository.flush();
        applyCalculatedItems(po, request.items());

        PurchaseOrder saved = poRepository.save(po);
        audit.record(actor.getId(), actor.getEmail(), "PO_UPDATED",
                "PURCHASE_ORDER", String.valueOf(saved.getId()), "poNumber=" + saved.getPoNumber());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse submit(Long id, UserPrincipal actor) {
        PurchaseOrder po = loadPoForUpdate(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BusinessRuleException("Only DRAFT purchase orders can be submitted for approval");
        }
        if (po.getItems().isEmpty()) {
            throw new BusinessRuleException("Purchase order must contain at least one item");
        }
        po.setStatus(PurchaseOrderStatus.PENDING_APPROVAL);
        PurchaseOrder saved = poRepository.save(po);
        audit.record(actor.getId(), actor.getEmail(), "PO_SUBMITTED",
                "PURCHASE_ORDER", String.valueOf(saved.getId()), "poNumber=" + saved.getPoNumber());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse approve(Long id, UserPrincipal actor) {
        PurchaseOrder po = loadPoForUpdate(id);
        if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL) {
            throw new BusinessRuleException("Only PENDING_APPROVAL purchase orders can be approved");
        }
        if (po.getCreatedByUserId() != null && po.getCreatedByUserId().equals(actor.getId())) {
            throw new BusinessRuleException("Users cannot approve their own purchase order");
        }
        po.markApproved(actor.getId(), actor.getEmail());
        PurchaseOrder saved = poRepository.save(po);
        audit.record(actor.getId(), actor.getEmail(), "PO_APPROVED",
                "PURCHASE_ORDER", String.valueOf(saved.getId()), "poNumber=" + saved.getPoNumber());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse reject(Long id, RejectPurchaseOrderRequest request, UserPrincipal actor) {
        PurchaseOrder po = loadPoForUpdate(id);
        if (po.getStatus() != PurchaseOrderStatus.PENDING_APPROVAL) {
            throw new BusinessRuleException("Only PENDING_APPROVAL purchase orders can be rejected");
        }
        po.markRejected(request.reason().trim());
        PurchaseOrder saved = poRepository.save(po);
        audit.record(actor.getId(), actor.getEmail(), "PO_REJECTED",
                "PURCHASE_ORDER", String.valueOf(saved.getId()),
                "poNumber=" + saved.getPoNumber() + ", reason=" + request.reason().trim());
        return mapper.toResponse(saved);
    }

    @Transactional
    public PurchaseOrderResponse cancel(Long id, CancelPurchaseOrderRequest request, UserPrincipal actor) {
        PurchaseOrder po = loadPoForUpdate(id);
        PurchaseOrderStatus current = po.getStatus();
        if (current != PurchaseOrderStatus.DRAFT
                && current != PurchaseOrderStatus.APPROVED
                && current != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new BusinessRuleException("Purchase order cannot be cancelled from status: " + current);
        }
        if (current == PurchaseOrderStatus.APPROVED) {
            boolean anyReceived = po.getItems().stream().anyMatch(item -> item.getReceivedQty() > 0);
            if (anyReceived) {
                throw new BusinessRuleException("Approved purchase order with received goods cannot be cancelled");
            }
        }
        String reason = request != null ? trimOrNull(request.reason()) : null;
        po.markCancelled(reason);
        PurchaseOrder saved = poRepository.save(po);
        audit.record(actor.getId(), actor.getEmail(), "PO_CANCELLED",
                "PURCHASE_ORDER", String.valueOf(saved.getId()),
                "poNumber=" + saved.getPoNumber() + ", fromStatus=" + current);
        return mapper.toResponse(saved);
    }

    private void applyCalculatedItems(PurchaseOrder po, List<PurchaseOrderItemRequest> itemRequests) {
        Set<Long> seenProductIds = new HashSet<>();
        List<PurchaseOrderItem> builtItems = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;

        for (PurchaseOrderItemRequest itemReq : itemRequests) {
            if (!seenProductIds.add(itemReq.productId())) {
                throw new BusinessRuleException(
                        "Duplicate product ID in purchase order items: " + itemReq.productId()
                );
            }
            Product product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", itemReq.productId()));

            BigDecimal taxRate = itemReq.taxRate() == null ? BigDecimal.ZERO : itemReq.taxRate();
            BigDecimal lineSubtotal = itemReq.unitPrice()
                    .multiply(BigDecimal.valueOf(itemReq.orderedQty()))
                    .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal lineTax = lineSubtotal
                    .multiply(taxRate)
                    .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal lineTotal = lineSubtotal.add(lineTax).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

            subtotal = subtotal.add(lineSubtotal);
            taxAmount = taxAmount.add(lineTax);
            builtItems.add(new PurchaseOrderItem(
                    product,
                    itemReq.orderedQty(),
                    itemReq.unitPrice().setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                    taxRate.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                    lineTotal
            ));
        }

        BigDecimal totalAmount = subtotal.add(taxAmount).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        po.replaceItems(builtItems, subtotal, taxAmount, totalAmount);
    }

    private PurchaseOrder loadPo(Long id) {
        return poRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));
    }

    private PurchaseOrder loadPoForUpdate(Long id) {
        return poRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", id));
    }

    private Supplier loadActiveSupplier(Long supplierId) {
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", supplierId));
        if (!supplier.isActive()) {
            throw new BusinessRuleException("Procurement is not permitted against an inactive supplier");
        }
        return supplier;
    }

    private Warehouse loadActiveWarehouse(Long warehouseId) {
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse", warehouseId));
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Procurement is not permitted for an inactive warehouse");
        }
        return warehouse;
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
