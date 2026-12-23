package com.stockflow.inventory.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.inventory.dto.InventoryBalanceResponse;
import com.stockflow.inventory.dto.StockAdjustmentRequest;
import com.stockflow.inventory.dto.StockMovementResponse;
import com.stockflow.inventory.dto.StockReservationResponse;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.entity.StockReservationStatus;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Inventory", description = "Inventory balances, stock adjustments, movements and low-stock monitoring")
@SecurityRequirement(name = "bearerAuth")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER', 'SALES_MANAGER')")
    @Operation(summary = "List inventory balances with pagination and filters")
    public ResponseEntity<ApiResponse<PageResponse<InventoryBalanceResponse>>> listInventory(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok(PageResponse.from(inventoryService.listBalances(productId, warehouseId, pageable)))
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER', 'SALES_MANAGER')")
    @Operation(summary = "Get inventory balance by ID")
    public ResponseEntity<ApiResponse<InventoryBalanceResponse>> getInventory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getById(id)));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER', 'SALES_MANAGER')")
    @Operation(summary = "List low-stock inventory balances where available quantity <= reorder level")
    public ResponseEntity<ApiResponse<PageResponse<InventoryBalanceResponse>>> listLowStock(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                PageResponse.from(inventoryService.listLowStock(warehouseId, categoryId, activeOnly, pageable))
        ));
    }

    @PostMapping("/adjustments")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Apply a controlled stock adjustment and record an immutable stock movement")
    public ResponseEntity<ApiResponse<StockMovementResponse>> adjustStock(
            @Valid @RequestBody StockAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        StockMovementResponse movement = inventoryService.adjustStock(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Stock adjustment recorded", movement));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER', 'SALES_MANAGER')")
    @Operation(summary = "List immutable stock movement ledger entries")
    public ResponseEntity<ApiResponse<PageResponse<StockMovementResponse>>> listMovements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) MovementType movementType,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                PageResponse.from(inventoryService.listMovements(productId, warehouseId, movementType, pageable))
        ));
    }

    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER', 'SALES_MANAGER')")
    @Operation(summary = "List stock reservations with pagination and filters")
    public ResponseEntity<ApiResponse<PageResponse<StockReservationResponse>>> listReservations(
            @RequestParam(required = false) Long salesOrderId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) StockReservationStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(
                inventoryService.listReservations(salesOrderId, productId, warehouseId, status, pageable)
        )));
    }

    @GetMapping("/reservations/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER', 'SALES_MANAGER')")
    @Operation(summary = "Get stock reservation by ID")
    public ResponseEntity<ApiResponse<StockReservationResponse>> getReservation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(inventoryService.getReservationById(id)));
    }
}
