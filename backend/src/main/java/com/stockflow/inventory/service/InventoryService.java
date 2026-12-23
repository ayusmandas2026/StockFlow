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
import com.stockflow.inventory.dto.StockReservationResponse;
import com.stockflow.inventory.entity.InventoryBalance;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.entity.StockMovement;
import com.stockflow.inventory.entity.StockReservation;
import com.stockflow.inventory.entity.StockReservationStatus;
import com.stockflow.inventory.mapper.InventoryMapper;
import com.stockflow.inventory.repository.InventoryBalanceRepository;
import com.stockflow.inventory.repository.StockMovementRepository;
import com.stockflow.inventory.repository.StockReservationRepository;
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
    private final StockReservationRepository reservationRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryMapper mapper;
    private final AuditLogService audit;

    public InventoryService(
            InventoryBalanceRepository balanceRepository,
            StockMovementRepository movementRepository,
            StockReservationRepository reservationRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            InventoryMapper mapper,
            AuditLogService audit
    ) {
        this.balanceRepository = balanceRepository;
        this.movementRepository = movementRepository;
        this.reservationRepository = reservationRepository;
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
        if (request.movementType() == MovementType.PURCHASE_RECEIPT
                || request.movementType() == MovementType.SALES_FULFILMENT
                || request.movementType() == MovementType.TRANSFER_OUT
                || request.movementType() == MovementType.TRANSFER_IN) {
            throw new BusinessRuleException(
                    request.movementType() + " movements can only be created through their dedicated workflow"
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

    @Transactional(readOnly = true)
    public Page<StockReservationResponse> listReservations(
            Long salesOrderId,
            Long productId,
            Long warehouseId,
            StockReservationStatus status,
            Pageable pageable
    ) {
        return reservationRepository.findFiltered(salesOrderId, productId, warehouseId, status, pageable)
                .map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public StockReservationResponse getReservationById(Long id) {
        StockReservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("StockReservation", id));
        return mapper.toResponse(reservation);
    }

    @Transactional
    public StockReservation reserveStock(
            Long salesOrderId,
            String salesOrderNumber,
            Long salesOrderItemId,
            Product product,
            Warehouse warehouse,
            int quantity,
            UserPrincipal actor
    ) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Reserved quantity must be positive");
        }
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("Inventory operations are not permitted on an inactive warehouse");
        }
        if (reservationRepository.findBySalesOrderItemId(salesOrderItemId).isPresent()) {
            throw new ConflictException(
                    "Stock reservation already exists for sales order item: " + salesOrderItemId
            );
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(product.getId(), warehouse.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Insufficient stock for product " + product.getSku()
                                + " in warehouse " + warehouse.getCode()
                ));

        if (balance.getAvailableQty() < quantity) {
            throw new BusinessRuleException(
                    "Insufficient available stock for product " + product.getSku()
                            + ": available=" + balance.getAvailableQty() + ", requested=" + quantity
            );
        }

        balance.setReservedQty(balance.getReservedQty() + quantity);
        balanceRepository.save(balance);

        StockReservation reservation = reservationRepository.save(new StockReservation(
                salesOrderId, salesOrderNumber, salesOrderItemId, balance, product, warehouse, quantity
        ));

        audit.record(
                actor.getId(), actor.getEmail(), "STOCK_RESERVED", "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "so=" + salesOrderNumber + ", product=" + product.getSku() + ", reserved=" + quantity
        );
        return reservation;
    }

    @Transactional
    public StockMovementResponse fulfilStock(
            Long salesOrderItemId,
            String salesOrderNumber,
            int quantity,
            UserPrincipal actor
    ) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Fulfilled quantity must be positive");
        }
        StockReservation reservation = reservationRepository.findBySalesOrderItemId(salesOrderItemId)
                .orElseThrow(() -> new ResourceNotFoundException("StockReservation", salesOrderItemId));

        if (reservation.getStatus() == StockReservationStatus.RELEASED
                || reservation.getStatus() == StockReservationStatus.FULFILLED) {
            throw new ConflictException(
                    "Reservation for sales order item " + salesOrderItemId
                            + " is already " + reservation.getStatus()
            );
        }
        if (quantity > reservation.getOutstandingQty()) {
            throw new BusinessRuleException(
                    "Fulfilled quantity " + quantity + " exceeds outstanding reserved quantity "
                            + reservation.getOutstandingQty() + " for product " + reservation.getProduct().getSku()
            );
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(
                        reservation.getProduct().getId(),
                        reservation.getWarehouse().getId()
                )
                .orElseThrow(() -> new ResourceNotFoundException(
                        "InventoryBalance", reservation.getInventoryBalance().getId()
                ));

        int previousOnHand = balance.getOnHandQty();
        int newOnHand = previousOnHand - quantity;
        int newReserved = balance.getReservedQty() - quantity;
        if (newOnHand < 0 || newReserved < 0 || newReserved > newOnHand) {
            throw new BusinessRuleException("Fulfilment would violate inventory quantity constraints");
        }

        balance.setOnHandQty(newOnHand);
        balance.setReservedQty(newReserved);
        balanceRepository.save(balance);

        reservation.recordFulfilment(quantity);
        reservationRepository.save(reservation);

        StockMovement movement = movementRepository.save(new StockMovement(
                reservation.getProduct(),
                reservation.getWarehouse(),
                MovementType.SALES_FULFILMENT,
                quantity,
                previousOnHand,
                newOnHand,
                "Fulfilment for sales order " + salesOrderNumber,
                salesOrderNumber,
                null,
                actor.getId(),
                actor.getEmail()
        ));

        audit.record(
                actor.getId(), actor.getEmail(), "STOCK_SALES_FULFILMENT", "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "so=" + salesOrderNumber + ", product=" + reservation.getProduct().getSku()
                        + ", qty=" + quantity + ", prev=" + previousOnHand + ", new=" + newOnHand
        );
        return mapper.toResponse(movement);
    }

    @Transactional
    public void releaseReservedStock(Long salesOrderItemId, String salesOrderNumber, UserPrincipal actor) {
        StockReservation reservation = reservationRepository.findBySalesOrderItemId(salesOrderItemId)
                .orElse(null);
        if (reservation == null || reservation.getStatus() == StockReservationStatus.RELEASED
                || reservation.getStatus() == StockReservationStatus.FULFILLED) {
            return;
        }
        int outstanding = reservation.getOutstandingQty();
        if (outstanding <= 0) {
            reservation.markReleased();
            reservationRepository.save(reservation);
            return;
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(
                        reservation.getProduct().getId(),
                        reservation.getWarehouse().getId()
                )
                .orElseThrow(() -> new ResourceNotFoundException(
                        "InventoryBalance", reservation.getInventoryBalance().getId()
                ));

        int updatedReserved = Math.max(0, balance.getReservedQty() - outstanding);
        balance.setReservedQty(updatedReserved);
        balanceRepository.save(balance);

        reservation.markReleased();
        reservationRepository.save(reservation);

        audit.record(
                actor.getId(), actor.getEmail(), "STOCK_RESERVATION_RELEASED", "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "so=" + salesOrderNumber + ", product=" + reservation.getProduct().getSku()
                        + ", released=" + outstanding
        );
    }

    @Transactional
    public StockMovementResponse transferOut(
            Product product,
            Warehouse sourceWarehouse,
            int quantity,
            String transferNumber,
            UserPrincipal actor
    ) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Transfer dispatch quantity must be positive");
        }
        if (!sourceWarehouse.isActive()) {
            throw new BusinessRuleException("Cannot dispatch stock from an inactive warehouse");
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(product.getId(), sourceWarehouse.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "Insufficient stock for product " + product.getSku()
                                + " in warehouse " + sourceWarehouse.getCode()
                ));

        if (balance.getAvailableQty() < quantity) {
            throw new BusinessRuleException(
                    "Insufficient available stock for transfer: available="
                            + balance.getAvailableQty() + ", requested=" + quantity
            );
        }

        int previousOnHand = balance.getOnHandQty();
        int newOnHand = previousOnHand - quantity;
        balance.setOnHandQty(newOnHand);
        balanceRepository.save(balance);

        StockMovement movement = movementRepository.save(new StockMovement(
                product,
                sourceWarehouse,
                MovementType.TRANSFER_OUT,
                quantity,
                previousOnHand,
                newOnHand,
                "Transfer dispatch " + transferNumber,
                transferNumber,
                null,
                actor.getId(),
                actor.getEmail()
        ));

        audit.record(
                actor.getId(), actor.getEmail(), "STOCK_TRANSFER_OUT", "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "transfer=" + transferNumber + ", product=" + product.getSku()
                        + ", qty=" + quantity + ", prev=" + previousOnHand + ", new=" + newOnHand
        );
        return mapper.toResponse(movement);
    }

    @Transactional
    public StockMovementResponse transferIn(
            Product product,
            Warehouse destinationWarehouse,
            int quantity,
            String transferNumber,
            UserPrincipal actor
    ) {
        if (quantity <= 0) {
            throw new BusinessRuleException("Transfer receipt quantity must be positive");
        }
        if (!destinationWarehouse.isActive()) {
            throw new BusinessRuleException("Cannot receive stock into an inactive warehouse");
        }

        InventoryBalance balance = balanceRepository
                .findByProductIdAndWarehouseIdForUpdate(product.getId(), destinationWarehouse.getId())
                .orElse(null);

        if (balance == null) {
            balance = balanceRepository.saveAndFlush(new InventoryBalance(product, destinationWarehouse, 0, 0));
        }

        int previousOnHand = balance.getOnHandQty();
        int newOnHand = calculateNewOnHand(
                previousOnHand,
                balance.getReservedQty(),
                quantity,
                MovementType.TRANSFER_IN
        );
        balance.setOnHandQty(newOnHand);
        balanceRepository.save(balance);

        StockMovement movement = movementRepository.save(new StockMovement(
                product,
                destinationWarehouse,
                MovementType.TRANSFER_IN,
                quantity,
                previousOnHand,
                newOnHand,
                "Transfer receipt " + transferNumber,
                transferNumber,
                null,
                actor.getId(),
                actor.getEmail()
        ));

        audit.record(
                actor.getId(), actor.getEmail(), "STOCK_TRANSFER_IN", "INVENTORY_BALANCE",
                String.valueOf(balance.getId()),
                "transfer=" + transferNumber + ", product=" + product.getSku()
                        + ", qty=" + quantity + ", prev=" + previousOnHand + ", new=" + newOnHand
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
