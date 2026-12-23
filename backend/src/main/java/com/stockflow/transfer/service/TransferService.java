package com.stockflow.transfer.service;

import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.notification.entity.NotificationType;
import com.stockflow.notification.service.NotificationEvent;
import com.stockflow.security.UserPrincipal;
import com.stockflow.transfer.dto.CancelTransferRequest;
import com.stockflow.transfer.dto.TransferActionItemRequest;
import com.stockflow.transfer.dto.TransferActionRequest;
import com.stockflow.transfer.dto.TransferHistoryResponse;
import com.stockflow.transfer.dto.TransferItemRequest;
import com.stockflow.transfer.dto.TransferRequest;
import com.stockflow.transfer.dto.TransferResponse;
import com.stockflow.transfer.entity.TransferHistory;
import com.stockflow.transfer.entity.TransferStatus;
import com.stockflow.transfer.entity.WarehouseTransfer;
import com.stockflow.transfer.entity.WarehouseTransferItem;
import com.stockflow.transfer.mapper.TransferMapper;
import com.stockflow.transfer.repository.TransferHistoryRepository;
import com.stockflow.transfer.repository.WarehouseTransferRepository;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    private final WarehouseTransferRepository transferRepository;
    private final TransferHistoryRepository historyRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;
    private final TransferMapper mapper;
    private final AuditLogService audit;
    private final ApplicationEventPublisher eventPublisher;

    public TransferService(
            WarehouseTransferRepository transferRepository,
            TransferHistoryRepository historyRepository,
            WarehouseRepository warehouseRepository,
            ProductRepository productRepository,
            InventoryService inventoryService,
            TransferMapper mapper,
            AuditLogService audit,
            ApplicationEventPublisher eventPublisher
    ) {
        this.transferRepository = transferRepository;
        this.historyRepository = historyRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
        this.mapper = mapper;
        this.audit = audit;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<TransferResponse> listTransfers(
            Long sourceWarehouseId,
            Long destinationWarehouseId,
            TransferStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        Specification<WarehouseTransfer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (sourceWarehouseId != null) {
                predicates.add(cb.equal(root.get("sourceWarehouse").get("id"), sourceWarehouseId));
            }
            if (destinationWarehouseId != null) {
                predicates.add(cb.equal(root.get("destinationWarehouse").get("id"), destinationWarehouseId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transferDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("transferDate"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return transferRepository.findAll(spec, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public TransferResponse getById(Long id) {
        return mapper.toResponse(loadTransfer(id));
    }

    @Transactional(readOnly = true)
    public List<TransferHistoryResponse> getHistory(Long id) {
        if (!transferRepository.existsById(id)) {
            throw new ResourceNotFoundException("WarehouseTransfer", id);
        }
        return historyRepository.findByTransferIdOrderByCreatedAtAscIdAsc(id).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public TransferResponse create(TransferRequest request, UserPrincipal actor) {
        String transferNumber = normalizeCode(request.transferNumber());
        if (transferRepository.existsByTransferNumberIgnoreCase(transferNumber)) {
            throw new ConflictException("Transfer number already exists: " + transferNumber);
        }
        validateDifferentWarehouses(request.sourceWarehouseId(), request.destinationWarehouseId());
        Warehouse source = loadActiveWarehouse(request.sourceWarehouseId());
        Warehouse dest = loadActiveWarehouse(request.destinationWarehouseId());

        WarehouseTransfer transfer = new WarehouseTransfer(
                transferNumber, source, dest, request.transferDate(), request.expectedArrivalDate(),
                trimOrNull(request.notes()), actor.getId(), actor.getEmail()
        );
        applyItems(transfer, request.items());
        WarehouseTransfer saved = transferRepository.save(transfer);

        recordHistory(saved.getId(), null, TransferStatus.DRAFT, "TRANSFER_CREATED", null, actor);
        audit.record(actor.getId(), actor.getEmail(), "TRANSFER_CREATED",
                "WAREHOUSE_TRANSFER", String.valueOf(saved.getId()), "transferNumber=" + transferNumber);
        return mapper.toResponse(saved);
    }

    @Transactional
    public TransferResponse updateDraft(Long id, TransferRequest request, UserPrincipal actor) {
        WarehouseTransfer transfer = loadTransferForUpdate(id);
        if (transfer.getStatus() != TransferStatus.DRAFT) {
            throw new ConflictException("Only DRAFT transfers can be updated");
        }
        String transferNumber = normalizeCode(request.transferNumber());
        if (!transfer.getTransferNumber().equalsIgnoreCase(transferNumber)
                && transferRepository.existsByTransferNumberIgnoreCase(transferNumber)) {
            throw new ConflictException("Transfer number already exists: " + transferNumber);
        }
        validateDifferentWarehouses(request.sourceWarehouseId(), request.destinationWarehouseId());
        Warehouse source = loadActiveWarehouse(request.sourceWarehouseId());
        Warehouse dest = loadActiveWarehouse(request.destinationWarehouseId());

        transfer.updateDraftHeader(source, dest, request.transferDate(), request.expectedArrivalDate(),
                trimOrNull(request.notes()));
        transfer.getItems().clear();
        transferRepository.flush();
        applyItems(transfer, request.items());

        WarehouseTransfer saved = transferRepository.save(transfer);
        recordHistory(saved.getId(), TransferStatus.DRAFT, TransferStatus.DRAFT, "TRANSFER_UPDATED", null, actor);
        return mapper.toResponse(saved);
    }

    @Transactional
    public TransferResponse submit(Long id, UserPrincipal actor) {
        WarehouseTransfer transfer = loadTransferForUpdate(id);
        if (transfer.getStatus() != TransferStatus.DRAFT) {
            throw new ConflictException("Only DRAFT transfers can be submitted");
        }
        transfer.setStatus(TransferStatus.PENDING_APPROVAL);
        WarehouseTransfer saved = transferRepository.save(transfer);
        recordHistory(saved.getId(), TransferStatus.DRAFT, TransferStatus.PENDING_APPROVAL,
                "TRANSFER_SUBMITTED", null, actor);
        return mapper.toResponse(saved);
    }

    @Transactional
    public TransferResponse approve(Long id, UserPrincipal actor) {
        WarehouseTransfer transfer = loadTransferForUpdate(id);
        if (transfer.getStatus() != TransferStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only PENDING_APPROVAL transfers can be approved");
        }
        transfer.markApproved(actor.getId(), actor.getEmail());
        WarehouseTransfer saved = transferRepository.save(transfer);
        recordHistory(saved.getId(), TransferStatus.PENDING_APPROVAL, TransferStatus.APPROVED,
                "TRANSFER_APPROVED", null, actor);
        return mapper.toResponse(saved);
    }

    @Transactional
    public TransferResponse dispatch(Long id, TransferActionRequest request, UserPrincipal actor) {
        WarehouseTransfer transfer = loadTransferForUpdate(id);
        if (transfer.getStatus() == TransferStatus.IN_TRANSIT
                || transfer.getStatus() == TransferStatus.PARTIALLY_RECEIVED
                || transfer.getStatus() == TransferStatus.RECEIVED) {
            throw new ConflictException("Transfer has already been dispatched: " + transfer.getTransferNumber());
        }
        if (transfer.getStatus() != TransferStatus.APPROVED) {
            throw new BusinessRuleException("Only APPROVED transfers can be dispatched");
        }
        if (!transfer.getSourceWarehouse().isActive() || !transfer.getDestinationWarehouse().isActive()) {
            throw new BusinessRuleException("Both source and destination warehouses must be active");
        }

        Map<Long, WarehouseTransferItem> itemByProductId = transfer.getItems().stream()
                .collect(Collectors.toMap(item -> item.getProduct().getId(), Function.identity()));

        List<TransferActionItemRequest> dispatchItems = resolveDispatchItems(request, transfer);
        dispatchItems = dispatchItems.stream()
                .sorted(Comparator.comparing(TransferActionItemRequest::productId))
                .toList();

        Set<Long> seen = new HashSet<>();
        for (TransferActionItemRequest req : dispatchItems) {
            if (!seen.add(req.productId())) {
                throw new BusinessRuleException("Duplicate product ID in dispatch request: " + req.productId());
            }
            WarehouseTransferItem item = itemByProductId.get(req.productId());
            if (item == null) {
                throw new BusinessRuleException("Product ID " + req.productId() + " is not part of this transfer");
            }
            if (req.quantity() > item.getRemainingToDispatchQty()) {
                throw new BusinessRuleException(
                        "Dispatch quantity exceeds remaining requested quantity for product "
                                + item.getProduct().getSku()
                );
            }
            inventoryService.transferOut(
                    item.getProduct(), transfer.getSourceWarehouse(),
                    req.quantity(), transfer.getTransferNumber(), actor
            );
            item.addDispatchedQty(req.quantity());
        }

        transfer.markDispatched(actor.getId(), actor.getEmail(), request.actionDate());
        WarehouseTransfer saved = transferRepository.save(transfer);
        recordHistory(saved.getId(), TransferStatus.APPROVED, TransferStatus.IN_TRANSIT,
                "TRANSFER_DISPATCHED", trimOrNull(request.notes()), actor);

        if (saved.getRequestedByUserId() != null) {
            eventPublisher.publishEvent(new NotificationEvent(
                    saved.getRequestedByUserId(),
                    NotificationType.TRANSFER_DISPATCHED,
                    "Transfer dispatched: " + saved.getTransferNumber(),
                    "Stock is now in transit from " + saved.getSourceWarehouse().getCode()
                            + " to " + saved.getDestinationWarehouse().getCode(),
                    "WAREHOUSE_TRANSFER",
                    String.valueOf(saved.getId()),
                    "TRANSFER_DISPATCHED:" + saved.getId()
            ));
        }
        return mapper.toResponse(saved);
    }

    @Transactional
    public TransferResponse receive(Long id, TransferActionRequest request, UserPrincipal actor) {
        WarehouseTransfer transfer = loadTransferForUpdate(id);
        TransferStatus previous = transfer.getStatus();
        if (previous == TransferStatus.RECEIVED) {
            throw new ConflictException("Transfer has already been fully received: " + transfer.getTransferNumber());
        }
        if (previous != TransferStatus.IN_TRANSIT && previous != TransferStatus.PARTIALLY_RECEIVED) {
            throw new BusinessRuleException("Only IN_TRANSIT or PARTIALLY_RECEIVED transfers can be received");
        }
        if (!transfer.getDestinationWarehouse().isActive()) {
            throw new BusinessRuleException("Cannot receive stock into an inactive warehouse");
        }

        Map<Long, WarehouseTransferItem> itemByProductId = transfer.getItems().stream()
                .collect(Collectors.toMap(item -> item.getProduct().getId(), Function.identity()));

        List<TransferActionItemRequest> receiveItems = resolveReceiveItems(request, transfer);
        receiveItems = receiveItems.stream()
                .sorted(Comparator.comparing(TransferActionItemRequest::productId))
                .toList();

        Set<Long> seen = new HashSet<>();
        for (TransferActionItemRequest req : receiveItems) {
            if (!seen.add(req.productId())) {
                throw new BusinessRuleException("Duplicate product ID in receive request: " + req.productId());
            }
            WarehouseTransferItem item = itemByProductId.get(req.productId());
            if (item == null) {
                throw new BusinessRuleException("Product ID " + req.productId() + " is not part of this transfer");
            }
            int inTransit = item.getInTransitQty();
            if (req.quantity() > inTransit) {
                throw new BusinessRuleException(
                        "Receive quantity " + req.quantity() + " exceeds in-transit quantity " + inTransit
                                + " for product " + item.getProduct().getSku()
                );
            }
            inventoryService.transferIn(
                    item.getProduct(), transfer.getDestinationWarehouse(),
                    req.quantity(), transfer.getTransferNumber(), actor
            );
            item.addReceivedQty(req.quantity());
        }

        boolean fullyReceived = transfer.getItems().stream()
                .allMatch(item -> item.getInTransitQty() == 0);
        transfer.markReceived(actor.getId(), actor.getEmail(), request.actionDate(), fullyReceived);
        WarehouseTransfer saved = transferRepository.save(transfer);
        recordHistory(saved.getId(), previous, saved.getStatus(),
                fullyReceived ? "TRANSFER_RECEIVED" : "TRANSFER_PARTIALLY_RECEIVED",
                trimOrNull(request.notes()), actor);

        if (fullyReceived && saved.getRequestedByUserId() != null) {
            eventPublisher.publishEvent(new NotificationEvent(
                    saved.getRequestedByUserId(),
                    NotificationType.TRANSFER_RECEIVED,
                    "Transfer received: " + saved.getTransferNumber(),
                    "All dispatched stock arrived at " + saved.getDestinationWarehouse().getCode(),
                    "WAREHOUSE_TRANSFER",
                    String.valueOf(saved.getId()),
                    "TRANSFER_RECEIVED:" + saved.getId()
            ));
        }
        return mapper.toResponse(saved);
    }

    @Transactional
    public TransferResponse cancel(Long id, CancelTransferRequest request, UserPrincipal actor) {
        WarehouseTransfer transfer = loadTransferForUpdate(id);
        TransferStatus current = transfer.getStatus();
        if (current == TransferStatus.CANCELLED) {
            throw new ConflictException("Transfer is already cancelled");
        }
        if (current != TransferStatus.DRAFT && current != TransferStatus.APPROVED) {
            throw new BusinessRuleException("Transfer cannot be cancelled from status: " + current);
        }
        String reason = request != null ? trimOrNull(request.reason()) : null;
        transfer.markCancelled(reason);
        WarehouseTransfer saved = transferRepository.save(transfer);
        recordHistory(saved.getId(), current, TransferStatus.CANCELLED, "TRANSFER_CANCELLED", reason, actor);
        return mapper.toResponse(saved);
    }

    private List<TransferActionItemRequest> resolveDispatchItems(
            TransferActionRequest request, WarehouseTransfer transfer
    ) {
        if (request.items() != null && !request.items().isEmpty()) {
            return request.items();
        }
        return transfer.getItems().stream()
                .filter(i -> i.getRemainingToDispatchQty() > 0)
                .map(i -> new TransferActionItemRequest(i.getProduct().getId(), i.getRemainingToDispatchQty()))
                .toList();
    }

    private List<TransferActionItemRequest> resolveReceiveItems(
            TransferActionRequest request, WarehouseTransfer transfer
    ) {
        if (request.items() != null && !request.items().isEmpty()) {
            return request.items();
        }
        return transfer.getItems().stream()
                .filter(i -> i.getInTransitQty() > 0)
                .map(i -> new TransferActionItemRequest(i.getProduct().getId(), i.getInTransitQty()))
                .toList();
    }

    private void applyItems(WarehouseTransfer transfer, List<TransferItemRequest> requests) {
        Set<Long> seen = new HashSet<>();
        List<WarehouseTransferItem> items = new ArrayList<>();
        for (TransferItemRequest req : requests) {
            if (!seen.add(req.productId())) {
                throw new BusinessRuleException("Duplicate product ID in transfer items: " + req.productId());
            }
            Product product = productRepository.findById(req.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", req.productId()));
            items.add(new WarehouseTransferItem(product, req.requestedQty()));
        }
        transfer.replaceItems(items);
    }

    private void validateDifferentWarehouses(Long sourceId, Long destId) {
        if (sourceId.equals(destId)) {
            throw new BusinessRuleException("Source and destination warehouses must be different");
        }
    }

    private void recordHistory(
            Long transferId, TransferStatus from, TransferStatus to,
            String action, String notes, UserPrincipal actor
    ) {
        historyRepository.save(new TransferHistory(
                transferId, from, to, action, notes, actor.getId(), actor.getEmail()
        ));
    }

    private WarehouseTransfer loadTransfer(Long id) {
        return transferRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("WarehouseTransfer", id));
    }

    private WarehouseTransfer loadTransferForUpdate(Long id) {
        return transferRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("WarehouseTransfer", id));
    }

    private Warehouse loadActiveWarehouse(Long id) {
        Warehouse warehouse = warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse", id));
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Transfers are not permitted for an inactive warehouse");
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
