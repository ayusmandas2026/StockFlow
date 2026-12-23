package com.stockflow.inventory.service;

import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.inventory.dto.InventoryBalanceResponse;
import com.stockflow.inventory.dto.StockAdjustmentRequest;
import com.stockflow.inventory.dto.StockMovementResponse;
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.entity.StockMovement;
import com.stockflow.inventory.mapper.InventoryMapper;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.security.UserPrincipal;
import com.stockflow.warehouse.entity.Warehouse;
import com.stockflow.warehouse.repository.WarehouseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryMapper mapper;
    private final AuditLogService audit;

    public InventoryService(
            InventoryBalanceRepository balanceRepository,
            StockMovementRepository movementRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            InventoryMapper mapper,
            AuditLogService audit
    ) {
        this.balanceRepository = balanceRepository;
        this.movementRepository = movementRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<InventoryBalanceResponse> listBalances(Long productId, Long warehouseId, Pageable pageable) {
        return balanceRepository.findFiltered(productId, warehouseId, pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public InventoryBalanceResponse getById(Long id) {
        InventoryBalance balance = balanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("InventoryBalance", id));
        return mapper.toResponse(balance);
    }

    @Transactional(readOnly = true)
    public Page<InventoryBalanceResponse> listLowStock(
            Long warehouseId,
            Long categoryId,
            boolean activeOnly,
            Pageable pageable
    ) {
        return balanceRepository.findLowStock(warehouseId, categoryId, activeOnly, pageable)
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<StockMovementResponse> listMovements(
            Long productId,
            Long warehouseId,
            MovementType movementType,
            Pageable pageable
    ) {
        return movementRepository.findFiltered(productId, warehouseId, movementType, pageable)
                .map(mapper::toResponse);
    }

    @Transactional
    public StockMovementResponse adjustStock(StockAdjustmentRequest request, UserPrincipal actor) {
        if (request.movementType() == MovementType.PURCHASE_RECEIPT) {
            throw new BusinessRuleException(
                    "PURCHASE_RECEIPT movements can only be created through goods receiving"
            );
        }

        String idempotencyKey = trimOrNull(request.idempotencyKey());
        if (idempotencyKey != null && movementRepository.existsByIdempotencyKey(idempotencyKey)) {
            throw new ConflictException("Duplicate stock adjustment rejected for idempotency key: " + idempotencyKey);
        }

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse", request.warehouseId()));

        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Inventory operations are not permitted on an inactive warehouse");
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(product.getId(), warehouse.getId())
                .orElse(null);

        if (balance == null) {
            if (request.movementType() == MovementType.ADJUSTMENT_OUT) {
                throw new BusinessRuleException("Insufficient stock: cannot decrease stock below zero");
            }
            balance = balanceRepository.saveAndFlush(new InventoryBalance(product, warehouse, 0, 0));
        } else if (request.movementType() == MovementType.INITIAL_STOCK) {
            throw new ConflictException("Initial stock has already been recorded for this product and warehouse");
        }

        int previousOnHand = balance.getOnHandQty();
        int newOnHand = calculateNewOnHand(
                previousOnHand,
                balance.getReservedQty(),
                request.quantity(),
                request.movementType()
        );

        balance.setOnHandQty(newOnHand);
        balanceRepository.save(balance);

        StockMovement movement = movementRepository.save(new StockMovement(
                product,
                warehouse,
                request.movementType(),
                request.quantity(),
                previousOnHand,
                newOnHand,
                request.reason().trim(),
                trimOrNull(request.referenceNumber()),
                idempotencyKey,
                actor.getId(),
                actor.getEmail()
        ));

        audit.record(
                actor.getId(),
                actor.getEmail(),
                "STOCK_" + request.movementType().name(),
                "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "product=" + product.getSku()
                        + ", warehouse=" + warehouse.getCode()
                        + ", qty=" + request.quantity()
                        + ", prev=" + previousOnHand
                        + ", new=" + newOnHand
        );

        return mapper.toResponse(movement);
    }

    @Transactional
    public StockMovementResponse receiveStock(
            Product product,
            Warehouse warehouse,
            int quantity,
            String referenceNumber,
            String reason,
            UserPrincipal actor
    ) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Received quantity must be positive");
        }
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Inventory operations are not permitted on an inactive warehouse");
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(product.getId(), warehouse.getId())
                .orElse(null);

        if (balance == null) {
            balance = balanceRepository.saveAndFlush(new InventoryBalance(product, warehouse, 0, 0));
        }

        int previousOnHand = balance.getOnHandQty();
        int newOnHand = calculateNewOnHand(
                previousOnHand,
                balance.getReservedQty(),
                quantity,
                MovementType.PURCHASE_RECEIPT
        );

        balance.setOnHandQty(newOnHand);
        balanceRepository.save(balance);

        StockMovement movement = movementRepository.save(new StockMovement(
                product,
                warehouse,
                MovementType.PURCHASE_RECEIPT,
                quantity,
                previousOnHand,
                newOnHand,
                reason,
                trimOrNull(referenceNumber),
                null,
                actor.getId(),
                actor.getEmail()
        ));

        audit.record(
                actor.getId(),
                actor.getEmail(),
                "STOCK_PURCHASE_RECEIPT",
                "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "product=" + product.getSku()
                        + ", warehouse=" + warehouse.getCode()
                        + ", qty=" + quantity
                        + ", prev=" + previousOnHand
                        + ", new=" + newOnHand
                        + ", ref=" + referenceNumber
        );

        return mapper.toResponse(movement);
    }

    private int calculateNewOnHand(int previousOnHand, int reservedQty, int quantity, MovementType movementType) {
        if (movementType == MovementType.ADJUSTMENT_OUT) {
            int updated = previousOnHand - quantity;
            if (updated < 0) {
                throw new BusinessRuleException("Stock cannot become negative");
            }
            if (updated < reservedQty) {
                throw new BusinessRuleException("Cannot reduce on-hand stock below reserved quantity");
            }
            return updated;
        }
        try {
            return Math.addExact(previousOnHand, quantity);
        } catch (ArithmeticException ex) {
            throw new BusinessRuleException("Adjusted stock quantity exceeds supported maximum");
        }
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
