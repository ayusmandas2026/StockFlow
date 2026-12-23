package com.stockflow.sales.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.sales.dto.CancelSalesOrderRequest;
import com.stockflow.sales.dto.FulfilOrderRequest;
import com.stockflow.sales.dto.SalesOrderHistoryResponse;
import com.stockflow.sales.dto.SalesOrderRequest;
import com.stockflow.sales.dto.SalesOrderResponse;
import com.stockflow.sales.entity.SalesOrderStatus;
import com.stockflow.sales.service.SalesOrderService;
import com.stockflow.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sales-orders")
@Tag(name = "Sales Orders", description = "Sales order lifecycle, stock reservation, fulfilment and history")
@SecurityRequirement(name = "bearerAuth")
public class SalesOrderController {

    private final SalesOrderService salesOrderService;

    public SalesOrderController(SalesOrderService salesOrderService) {
        this.salesOrderService = salesOrderService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "List sales orders with pagination and filters")
    public ResponseEntity<ApiResponse<PageResponse<SalesOrderResponse>>> listOrders(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) SalesOrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(
                salesOrderService.listOrders(customerId, warehouseId, status, fromDate, toDate, pageable)
        )));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get sales order details by ID")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> getOrder(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(salesOrderService.getById(id)));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get sales order state transition history")
    public ResponseEntity<ApiResponse<List<SalesOrderHistoryResponse>>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(salesOrderService.getHistory(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Create a draft sales order")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> createOrder(
            @Valid @RequestBody SalesOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        SalesOrderResponse created = salesOrderService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Sales order created", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Update a draft sales order")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody SalesOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Sales order updated", salesOrderService.updateDraft(id, request, actor))
        );
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Submit a draft sales order for confirmation")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Sales order submitted", salesOrderService.submit(id, actor))
        );
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Confirm sales order and atomically reserve stock")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> confirm(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Sales order confirmed and stock reserved", salesOrderService.confirm(id, actor))
        );
    }

    @PostMapping("/{id}/fulfil")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Fulfil a confirmed sales order (full or partial)")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> fulfil(
            @PathVariable Long id,
            @Valid @RequestBody FulfilOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Sales order fulfilment recorded", salesOrderService.fulfil(id, request, actor))
        );
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Cancel an eligible sales order and release outstanding reservations")
    public ResponseEntity<ApiResponse<SalesOrderResponse>> cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelSalesOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Sales order cancelled", salesOrderService.cancel(id, request, actor))
        );
    }
}
