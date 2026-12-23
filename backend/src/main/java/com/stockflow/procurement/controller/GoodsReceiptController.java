package com.stockflow.procurement.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.procurement.dto.GoodsReceiptRequest;
import com.stockflow.procurement.dto.GoodsReceiptResponse;
import com.stockflow.procurement.service.GoodsReceiptService;
import com.stockflow.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/goods-receipts")
@Tag(name = "Goods Receipts", description = "Goods receiving against approved purchase orders")
@SecurityRequirement(name = "bearerAuth")
public class GoodsReceiptController {

    private final GoodsReceiptService goodsReceiptService;

    public GoodsReceiptController(GoodsReceiptService goodsReceiptService) {
        this.goodsReceiptService = goodsReceiptService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "List goods receipts with pagination and filters")
    public ResponseEntity<ApiResponse<PageResponse<GoodsReceiptResponse>>> listReceipts(
            @RequestParam(required = false) Long purchaseOrderId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(
                goodsReceiptService.listReceipts(purchaseOrderId, supplierId, fromDate, toDate, pageable)
        )));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get goods receipt details by ID")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> getReceipt(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(goodsReceiptService.getById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Create a goods receipt and increase inventory transactionally")
    public ResponseEntity<ApiResponse<GoodsReceiptResponse>> createReceipt(
            @Valid @RequestBody GoodsReceiptRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        GoodsReceiptResponse created = goodsReceiptService.createReceipt(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Goods receipt recorded", created));
    }
}
