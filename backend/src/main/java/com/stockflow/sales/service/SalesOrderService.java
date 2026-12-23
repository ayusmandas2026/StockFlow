package com.stockflow.sales.service;

import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.sales.dto.CancelSalesOrderRequest;
import com.stockflow.sales.dto.FulfilOrderItemRequest;
import com.stockflow.sales.dto.FulfilOrderRequest;
import com.stockflow.sales.dto.SalesOrderHistoryResponse;
import com.stockflow.sales.dto.SalesOrderItemRequest;
import com.stockflow.sales.dto.SalesOrderRequest;
import com.stockflow.sales.dto.SalesOrderResponse;
import com.stockflow.sales.entity.Customer;
import com.stockflow.sales.entity.FulfilmentRecord;
import com.stockflow.sales.entity.SalesOrder;
import com.stockflow.sales.entity.SalesOrderHistory;
import com.stockflow.sales.entity.SalesOrderItem;
import com.stockflow.sales.entity.SalesOrderStatus;
import com.stockflow.sales.mapper.SalesMapper;
import com.stockflow.sales.repository.CustomerRepository;
import com.stockflow.sales.repository.FulfilmentRecordRepository;
import com.stockflow.sales.repository.SalesOrderHistoryRepository;
import com.stockflow.sales.repository.SalesOrderRepository;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
public class SalesOrderService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final int MONEY_SCALE = 4;

    private final SalesOrderRepository soRepository;
    private final SalesOrderHistoryRepository historyRepository;
    private final FulfilmentRecordRepository fulfilmentRepository;
    private final CustomerRepository customerRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;
    private final SalesMapper mapper;
    private final AuditLogService audit;

    public SalesOrderService(
            SalesOrderRepository soRepository,
            SalesOrderHistoryRepository historyRepository,
            FulfilmentRecordRepository fulfilmentRepository,
            CustomerRepository customerRepository,
            WarehouseRepository warehouseRepository,
            ProductRepository productRepository,
            InventoryService inventoryService,
            SalesMapper mapper,
            AuditLogService audit
    ) {
        this.soRepository = soRepository;
        this.historyRepository = historyRepository;
        this.fulfilmentRepository = fulfilmentRepository;
        this.customerRepository = customerRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<SalesOrderResponse> listOrders(
            Long customerId,
            Long warehouseId,
            SalesOrderStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {
        Specification<SalesOrder> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (customerId != null) {
                predicates.add(cb.equal(root.get("customer").get("id"), customerId));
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
        return soRepository.findAll(spec, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse getById(Long id) {
        return mapper.toResponse(loadOrder(id));
    }

    @Transactional(readOnly = true)
    public List<SalesOrderHistoryResponse> getHistory(Long id) {
        if (!soRepository.existsById(id)) {
            throw new ResourceNotFoundException("SalesOrder", id);
        }
        return historyRepository.findBySalesOrderIdOrderByCreatedAtAscIdAsc(id).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public SalesOrderResponse create(SalesOrderRequest request, UserPrincipal actor) {
        String soNumber = normalizeCode(request.soNumber());
        if (soRepository.existsBySoNumberIgnoreCase(soNumber)) {
            throw new ConflictException("Sales order number already exists: " + soNumber);
        }
        Customer customer = loadActiveCustomer(request.customerId());
        Warehouse warehouse = loadActiveWarehouse(request.warehouseId());

        SalesOrder order = new SalesOrder(
                soNumber,
                customer,
                warehouse,
                request.orderDate(),
                request.expectedDeliveryDate(),
                trimOrNull(request.notes()),
                actor.getId(),
                actor.getEmail()
        );
        applyCalculatedItems(order, request.items());
        SalesOrder saved = soRepository.save(order);

        recordHistory(saved.getId(), null, SalesOrderStatus.DRAFT, "ORDER_CREATED",
                "Created with total=" + saved.getTotalAmount(), actor);
        audit.record(actor.getId(), actor.getEmail(), "SO_CREATED",
                "SALES_ORDER", String.valueOf(saved.getId()),
                "soNumber=" + saved.getSoNumber() + ", total=" + saved.getTotalAmount());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse updateDraft(Long id, SalesOrderRequest request, UserPrincipal actor) {
        SalesOrder order = loadOrderForUpdate(id);
        if (order.getStatus() != SalesOrderStatus.DRAFT) {
            throw new ConflictException("Only DRAFT sales orders can be updated");
        }
        String soNumber = normalizeCode(request.soNumber());
        if (!order.getSoNumber().equalsIgnoreCase(soNumber) && soRepository.existsBySoNumberIgnoreCase(soNumber)) {
            throw new ConflictException("Sales order number already exists: " + soNumber);
        }
        Customer customer = loadActiveCustomer(request.customerId());
        Warehouse warehouse = loadActiveWarehouse(request.warehouseId());

        order.updateDraftHeader(
                customer,
                warehouse,
                request.orderDate(),
                request.expectedDeliveryDate(),
                trimOrNull(request.notes())
        );
        // Flush orphan removals before inserting replacement items to satisfy uq_so_item_product.
        order.getItems().clear();
        soRepository.flush();
        applyCalculatedItems(order, request.items());

        SalesOrder saved = soRepository.save(order);
        recordHistory(saved.getId(), SalesOrderStatus.DRAFT, SalesOrderStatus.DRAFT, "ORDER_UPDATED",
                "Updated draft order", actor);
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse submit(Long id, UserPrincipal actor) {
        SalesOrder order = loadOrderForUpdate(id);
        if (order.getStatus() != SalesOrderStatus.DRAFT) {
            throw new ConflictException("Only DRAFT sales orders can be submitted");
        }
        if (order.getItems().isEmpty()) {
            throw new BusinessRuleException("Sales order must contain at least one item");
        }
        order.setStatus(SalesOrderStatus.PENDING_CONFIRMATION);
        SalesOrder saved = soRepository.save(order);
        recordHistory(saved.getId(), SalesOrderStatus.DRAFT, SalesOrderStatus.PENDING_CONFIRMATION,
                "ORDER_SUBMITTED", "Submitted for confirmation", actor);
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse confirm(Long id, UserPrincipal actor) {
        SalesOrder order = loadOrderForUpdate(id);
        if (order.getStatus() == SalesOrderStatus.CONFIRMED
                || order.getStatus() == SalesOrderStatus.PARTIALLY_FULFILLED
                || order.getStatus() == SalesOrderStatus.FULFILLED) {
            throw new ConflictException("Sales order is already confirmed: " + order.getSoNumber());
        }
        if (order.getStatus() != SalesOrderStatus.PENDING_CONFIRMATION) {
            throw new BusinessRuleException("Only PENDING_CONFIRMATION sales orders can be confirmed");
        }
        if (!order.getWarehouse().isActive()) {
            throw new BusinessRuleException("Cannot confirm sales order for an inactive warehouse");
        }

        // Deterministic locking order by productId ascending within the order's warehouse.
        List<SalesOrderItem> sortedItems = order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (SalesOrderItem item : sortedItems) {
            inventoryService.reserveStock(
                    order.getId(),
                    order.getSoNumber(),
                    item.getId(),
                    item.getProduct(),
                    order.getWarehouse(),
                    item.getOrderedQty(),
                    actor
            );
            item.setReservedQty(item.getOrderedQty());
        }

        order.markConfirmed(actor.getId(), actor.getEmail());
        SalesOrder saved = soRepository.save(order);
        recordHistory(saved.getId(), SalesOrderStatus.PENDING_CONFIRMATION, SalesOrderStatus.CONFIRMED,
                "ORDER_CONFIRMED", "Stock reserved atomically", actor);
        audit.record(actor.getId(), actor.getEmail(), "SO_CONFIRMED",
                "SALES_ORDER", String.valueOf(saved.getId()), "soNumber=" + saved.getSoNumber());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse fulfil(Long id, FulfilOrderRequest request, UserPrincipal actor) {
        String idempotencyKey = trimOrNull(request.idempotencyKey());
        if (idempotencyKey != null && fulfilmentRepository.existsByIdempotencyKey(idempotencyKey)) {
            throw new ConflictException("Duplicate fulfilment rejected for idempotency key: " + idempotencyKey);
        }

        SalesOrder order = loadOrderForUpdate(id);
        SalesOrderStatus previousStatus = order.getStatus();
        if (previousStatus == SalesOrderStatus.FULFILLED || previousStatus == SalesOrderStatus.CANCELLED) {
            throw new ConflictException("Sales order cannot be fulfilled from status: " + previousStatus);
        }
        if (previousStatus != SalesOrderStatus.CONFIRMED
                && previousStatus != SalesOrderStatus.PARTIALLY_FULFILLED) {
            throw new BusinessRuleException(
                    "Only CONFIRMED or PARTIALLY_FULFILLED sales orders can be fulfilled"
            );
        }

        Map<Long, SalesOrderItem> itemByProductId = order.getItems().stream()
                .collect(Collectors.toMap(item -> item.getProduct().getId(), Function.identity()));

        Set<Long> seenProductIds = new HashSet<>();
        List<FulfilOrderItemRequest> sortedItems = request.items().stream()
                .sorted(Comparator.comparing(FulfilOrderItemRequest::productId))
                .toList();

        for (FulfilOrderItemRequest itemReq : sortedItems) {
            if (!seenProductIds.add(itemReq.productId())) {
                throw new BusinessRuleException(
                        "Duplicate product ID in fulfilment request: " + itemReq.productId()
                );
            }
            SalesOrderItem orderItem = itemByProductId.get(itemReq.productId());
            if (orderItem == null) {
                throw new BusinessRuleException(
                        "Product ID " + itemReq.productId() + " is not part of sales order " + order.getSoNumber()
                );
            }
            if (itemReq.quantity() > orderItem.getRemainingToFulfilQty()) {
                throw new BusinessRuleException(
                        "Fulfilment quantity " + itemReq.quantity()
                                + " exceeds remaining quantity " + orderItem.getRemainingToFulfilQty()
                                + " for product " + orderItem.getProduct().getSku()
                );
            }

            inventoryService.fulfilStock(orderItem.getId(), order.getSoNumber(), itemReq.quantity(), actor);
            orderItem.addFulfilledQty(itemReq.quantity());
        }

        fulfilmentRepository.saveAndFlush(new FulfilmentRecord(
                order.getId(),
                request.fulfilmentDate(),
                idempotencyKey,
                trimOrNull(request.notes()),
                actor.getId(),
                actor.getEmail()
        ));

        boolean fullyFulfilled = order.getItems().stream().allMatch(item -> item.getRemainingToFulfilQty() == 0);
        order.markFulfilled(actor.getId(), actor.getEmail(), fullyFulfilled);
        SalesOrder saved = soRepository.save(order);

        recordHistory(saved.getId(), previousStatus, saved.getStatus(),
                fullyFulfilled ? "ORDER_FULFILLED" : "ORDER_PARTIALLY_FULFILLED",
                trimOrNull(request.notes()), actor);
        audit.record(actor.getId(), actor.getEmail(), "SO_" + saved.getStatus().name(),
                "SALES_ORDER", String.valueOf(saved.getId()), "soNumber=" + saved.getSoNumber());
        return mapper.toResponse(saved);
    }

    @Transactional
    public SalesOrderResponse cancel(Long id, CancelSalesOrderRequest request, UserPrincipal actor) {
        SalesOrder order = loadOrderForUpdate(id);
        SalesOrderStatus current = order.getStatus();
        if (current == SalesOrderStatus.CANCELLED || current == SalesOrderStatus.FULFILLED) {
            throw new ConflictException("Sales order cannot be cancelled from status: " + current);
        }

        if (current == SalesOrderStatus.CONFIRMED || current == SalesOrderStatus.PARTIALLY_FULFILLED) {
            List<SalesOrderItem> sortedItems = order.getItems().stream()
                    .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                    .toList();
            for (SalesOrderItem item : sortedItems) {
                inventoryService.releaseReservedStock(item.getId(), order.getSoNumber(), actor);
            }
        }

        String reason = request != null ? trimOrNull(request.reason()) : null;
        order.markCancelled(reason);
        SalesOrder saved = soRepository.save(order);

        recordHistory(saved.getId(), current, SalesOrderStatus.CANCELLED, "ORDER_CANCELLED", reason, actor);
        audit.record(actor.getId(), actor.getEmail(), "SO_CANCELLED",
                "SALES_ORDER", String.valueOf(saved.getId()),
                "soNumber=" + saved.getSoNumber() + ", fromStatus=" + current);
        return mapper.toResponse(saved);
    }

    private void applyCalculatedItems(SalesOrder order, List<SalesOrderItemRequest> itemRequests) {
        Set<Long> seenProductIds = new HashSet<>();
        List<SalesOrderItem> builtItems = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discountTotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;

        for (SalesOrderItemRequest itemReq : itemRequests) {
            if (!seenProductIds.add(itemReq.productId())) {
                throw new BusinessRuleException(
                        "Duplicate product ID in sales order items: " + itemReq.productId()
                );
            }
            Product product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", itemReq.productId()));

            BigDecimal gross = itemReq.unitSellingPrice()
                    .multiply(BigDecimal.valueOf(itemReq.orderedQty()))
                    .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal discount = itemReq.discountAmount() == null
                    ? BigDecimal.ZERO
                    : itemReq.discountAmount().setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            if (discount.compareTo(gross) > 0) {
                throw new BusinessRuleException(
                        "Discount cannot exceed gross amount for product " + product.getSku()
                );
            }
            BigDecimal taxable = gross.subtract(discount);
            BigDecimal taxRate = itemReq.taxRate() == null ? BigDecimal.ZERO : itemReq.taxRate();
            BigDecimal lineTax = taxable.multiply(taxRate).divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal lineTotal = taxable.add(lineTax).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

            subtotal = subtotal.add(gross);
            discountTotal = discountTotal.add(discount);
            taxTotal = taxTotal.add(lineTax);

            builtItems.add(new SalesOrderItem(
                    product,
                    itemReq.orderedQty(),
                    itemReq.unitSellingPrice().setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                    discount,
                    taxRate.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                    lineTotal
            ));
        }

        BigDecimal totalAmount = subtotal.subtract(discountTotal).add(taxTotal)
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        order.replaceItems(builtItems, subtotal, discountTotal, taxTotal, totalAmount);
    }

    private void recordHistory(
            Long salesOrderId,
            SalesOrderStatus fromStatus,
            SalesOrderStatus toStatus,
            String action,
            String notes,
            UserPrincipal actor
    ) {
        historyRepository.save(new SalesOrderHistory(
                salesOrderId, fromStatus, toStatus, action, notes, actor.getId(), actor.getEmail()
        ));
    }

    private SalesOrder loadOrder(Long id) {
        return soRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder", id));
    }

    private SalesOrder loadOrderForUpdate(Long id) {
        return soRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("SalesOrder", id));
    }

    private Customer loadActiveCustomer(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
        if (!customer.isActive()) {
            throw new BusinessRuleException("Sales orders are not permitted for an inactive customer");
        }
        return customer;
    }

    private Warehouse loadActiveWarehouse(Long warehouseId) {
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse", warehouseId));
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Sales orders are not permitted for an inactive warehouse");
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
