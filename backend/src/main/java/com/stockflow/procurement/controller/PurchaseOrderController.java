package com.stockflow.procurement.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.procurement.dto.CancelPurchaseOrderRequest;
import com.stockflow.procurement.dto.GoodsReceiptResponse;
import com.stockflow.procurement.dto.PurchaseOrderRequest;
import com.stockflow.procurement.dto.PurchaseOrderResponse;
import com.stockflow.procurement.dto.RejectPurchaseOrderRequest;
import com.stockflow.procurement.entity.PurchaseOrderStatus;
import com.stockflow.procurement.service.GoodsReceiptService;
import com.stockflow.procurement.service.PurchaseOrderService;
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
@RequestMapping("/api/v1/purchase-orders")
@Tag(name = "Purchase Orders", description = "Purchase order lifecycle, approval workflow and receipts")
@SecurityRequirement(name = "bearerAuth")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;
    private final GoodsReceiptService goodsReceiptService;

    public PurchaseOrderController(
            PurchaseOrderService purchaseOrderService,
            GoodsReceiptService goodsReceiptService
    ) {
        this.purchaseOrderService = purchaseOrderService;
        this.goodsReceiptService = goodsReceiptService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "List purchase orders with pagination and filters")
    public ResponseEntity<ApiResponse<PageResponse<PurchaseOrderResponse>>> listPurchaseOrders(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) PurchaseOrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(
                purchaseOrderService.listPurchaseOrders(supplierId, warehouseId, status, fromDate, toDate, pageable)
        )));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get purchase order details by ID")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> getPurchaseOrder(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(purchaseOrderService.getById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Create a draft purchase order (does not change inventory)")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> createPurchaseOrder(
            @Valid @RequestBody PurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        PurchaseOrderResponse created = purchaseOrderService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Purchase order created", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Update a draft purchase order")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Purchase order updated", purchaseOrderService.updateDraft(id, request, actor))
        );
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Submit a draft purchase order for approval")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Purchase order submitted", purchaseOrderService.submit(id, actor))
        );
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Approve a pending purchase order (ADMIN only, self-approval blocked)")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Purchase order approved", purchaseOrderService.approve(id, actor))
        );
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reject a pending purchase order with reason (ADMIN only)")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> reject(
            @PathVariable Long id,
            @Valid @RequestBody RejectPurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Purchase order rejected", purchaseOrderService.reject(id, request, actor))
        );
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Cancel a purchase order where permitted")
    public ResponseEntity<ApiResponse<PurchaseOrderResponse>> cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelPurchaseOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Purchase order cancelled", purchaseOrderService.cancel(id, request, actor))
        );
    }

    @GetMapping("/{id}/receipts")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "List goods receipts for a purchase order")
    public ResponseEntity<ApiResponse<List<GoodsReceiptResponse>>> listOrderReceipts(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(goodsReceiptService.listByPurchaseOrder(id)));
    }
}
