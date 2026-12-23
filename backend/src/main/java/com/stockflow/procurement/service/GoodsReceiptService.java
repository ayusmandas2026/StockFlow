package com.stockflow.procurement.service;

import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.procurement.dto.GoodsReceiptItemRequest;
import com.stockflow.procurement.dto.GoodsReceiptRequest;
import com.stockflow.procurement.dto.GoodsReceiptResponse;
import com.stockflow.procurement.entity.GoodsReceipt;
import com.stockflow.procurement.entity.GoodsReceiptItem;
import com.stockflow.procurement.entity.PurchaseOrder;
import com.stockflow.procurement.entity.PurchaseOrderItem;
import com.stockflow.procurement.entity.PurchaseOrderStatus;
import com.stockflow.procurement.mapper.ProcurementMapper;
import com.stockflow.procurement.repository.GoodsReceiptRepository;
import com.stockflow.procurement.repository.PurchaseOrderRepository;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoodsReceiptService {

    private final GoodsReceiptRepository receiptRepository;
    private final PurchaseOrderRepository poRepository;
    private final InventoryService inventoryService;
    private final ProcurementMapper mapper;
    private final AuditLogService audit;

    public GoodsReceiptService(
            GoodsReceiptRepository receiptRepository,
            PurchaseOrderRepository poRepository,
            InventoryService inventoryService,
            ProcurementMapper mapper,
            AuditLogService audit
    ) {
        this.receiptRepository = receiptRepository;
        this.poRepository = poRepository;
        this.inventoryService = inventoryService;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<GoodsReceiptResponse> listReceipts(
            Long purchaseOrderId,
            Long supplierId,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        Specification<GoodsReceipt> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (purchaseOrderId != null) {
                predicates.add(cb.equal(root.get("purchaseOrder").get("id"), purchaseOrderId));
            }
            if (supplierId != null) {
                predicates.add(cb.equal(root.get("purchaseOrder").get("supplier").get("id"), supplierId));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("receivedDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("receivedDate"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return receiptRepository.findAll(spec, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public GoodsReceiptResponse getById(Long id) {
        GoodsReceipt receipt = receiptRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("GoodsReceipt", id));
        return mapper.toResponse(receipt);
    }

    @Transactional(readOnly = true)
    public List<GoodsReceiptResponse> listByPurchaseOrder(Long purchaseOrderId) {
        if (!poRepository.existsById(purchaseOrderId)) {
            throw new ResourceNotFoundException("PurchaseOrder", purchaseOrderId);
        }
        return receiptRepository.findByPurchaseOrderIdOrderByCreatedAtDesc(purchaseOrderId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public GoodsReceiptResponse createReceipt(GoodsReceiptRequest request, UserPrincipal actor) {
        String receiptNumber = request.receiptNumber().trim().toUpperCase(Locale.ROOT);
        if (receiptRepository.existsByReceiptNumberIgnoreCase(receiptNumber)) {
            throw new ConflictException("Goods receipt number already exists: " + receiptNumber);
        }

        String idempotencyKey = trimOrNull(request.idempotencyKey());
        if (idempotencyKey != null && receiptRepository.existsByIdempotencyKey(idempotencyKey)) {
            throw new ConflictException("Duplicate goods receipt rejected for idempotency key: " + idempotencyKey);
        }

        PurchaseOrder po = poRepository.findByIdForUpdate(request.purchaseOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("PurchaseOrder", request.purchaseOrderId()));

        if (po.getStatus() != PurchaseOrderStatus.APPROVED
                && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new BusinessRuleException(
                    "Goods can only be received against APPROVED or PARTIALLY_RECEIVED purchase orders"
            );
        }

        Warehouse warehouse = po.getWarehouse();
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Inventory operations are not permitted on an inactive warehouse");
        }

        Map<Long, PurchaseOrderItem> poItemByProductId = po.getItems().stream()
                .collect(Collectors.toMap(item -> item.getProduct().getId(), Function.identity()));

        Set<Long> seenProductIds = new HashSet<>();
        List<GoodsReceiptItemRequest> sortedItems = request.items().stream()
                .sorted(Comparator.comparing(GoodsReceiptItemRequest::productId))
                .toList();

        GoodsReceipt receipt = new GoodsReceipt(
                receiptNumber,
                po,
                warehouse,
                request.receivedDate(),
                actor.getId(),
                actor.getEmail(),
                trimOrNull(request.supplierDeliveryReference()),
                idempotencyKey,
                trimOrNull(request.notes())
        );

        for (GoodsReceiptItemRequest itemReq : sortedItems) {
            if (!seenProductIds.add(itemReq.productId())) {
                throw new BusinessRuleException(
                        "Duplicate product ID in goods receipt items: " + itemReq.productId()
                );
            }
            PurchaseOrderItem poItem = poItemByProductId.get(itemReq.productId());
            if (poItem == null) {
                throw new BusinessRuleException(
                        "Product ID " + itemReq.productId() + " is not part of purchase order " + po.getPoNumber()
                );
            }
            int outstanding = poItem.getOutstandingQty();
            if (itemReq.receivedQty() > outstanding) {
                throw new BusinessRuleException(
                        "Received quantity " + itemReq.receivedQty()
                                + " exceeds outstanding quantity " + outstanding
                                + " for product " + poItem.getProduct().getSku()
                );
            }

            int previouslyReceived = poItem.getReceivedQty();
            poItem.addReceivedQty(itemReq.receivedQty());
            receipt.addItem(new GoodsReceiptItem(
                    poItem.getProduct(),
                    poItem.getOrderedQty(),
                    previouslyReceived,
                    itemReq.receivedQty(),
                    poItem.getUnitPrice()
            ));

            inventoryService.receiveStock(
                    poItem.getProduct(),
                    warehouse,
                    itemReq.receivedQty(),
                    receiptNumber,
                    "Goods receipt for PO " + po.getPoNumber(),
                    actor
            );
        }

        GoodsReceipt savedReceipt = receiptRepository.saveAndFlush(receipt);

        boolean allReceived = po.getItems().stream().allMatch(item -> item.getOutstandingQty() == 0);
        po.setStatus(allReceived ? PurchaseOrderStatus.RECEIVED : PurchaseOrderStatus.PARTIALLY_RECEIVED);
        poRepository.save(po);

        audit.record(
                actor.getId(),
                actor.getEmail(),
                "GOODS_RECEIPT_CREATED",
                "GOODS_RECEIPT",
                String.valueOf(savedReceipt.getId()),
                "receiptNumber=" + receiptNumber + ", po=" + po.getPoNumber() + ", poStatus=" + po.getStatus()
        );

        return mapper.toResponse(savedReceipt);
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
