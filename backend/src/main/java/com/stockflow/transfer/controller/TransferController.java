package com.stockflow.transfer.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.security.UserPrincipal;
import com.stockflow.transfer.dto.CancelTransferRequest;
import com.stockflow.transfer.dto.TransferActionRequest;
import com.stockflow.transfer.dto.TransferHistoryResponse;
import com.stockflow.transfer.dto.TransferRequest;
import com.stockflow.transfer.dto.TransferResponse;
import com.stockflow.transfer.entity.TransferStatus;
import com.stockflow.transfer.service.TransferService;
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
@RequestMapping("/api/v1/transfers")
@Tag(name = "Warehouse Transfers", description = "Inter-warehouse inventory transfers with in-transit tracking")
@SecurityRequirement(name = "bearerAuth")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "List warehouse transfers with pagination and filters")
    public ResponseEntity<ApiResponse<PageResponse<TransferResponse>>> listTransfers(
            @RequestParam(required = false) Long sourceWarehouseId,
            @RequestParam(required = false) Long destinationWarehouseId,
            @RequestParam(required = false) TransferStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(
                transferService.listTransfers(
                        sourceWarehouseId, destinationWarehouseId, status, fromDate, toDate, pageable
                )
        )));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Get warehouse transfer details by ID")
    public ResponseEntity<ApiResponse<TransferResponse>> getTransfer(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(transferService.getById(id)));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Get transfer state transition history")
    public ResponseEntity<ApiResponse<List<TransferHistoryResponse>>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(transferService.getHistory(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Create a draft warehouse transfer")
    public ResponseEntity<ApiResponse<TransferResponse>> createTransfer(
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        TransferResponse created = transferService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Transfer created", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Update a draft warehouse transfer")
    public ResponseEntity<ApiResponse<TransferResponse>> updateDraft(
            @PathVariable Long id,
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Transfer updated", transferService.updateDraft(id, request, actor))
        );
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Submit a draft transfer for approval")
    public ResponseEntity<ApiResponse<TransferResponse>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Transfer submitted", transferService.submit(id, actor)));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Approve a pending transfer")
    public ResponseEntity<ApiResponse<TransferResponse>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Transfer approved", transferService.approve(id, actor)));
    }

    @PostMapping("/{id}/dispatch")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Dispatch an approved transfer (creates TRANSFER_OUT movements)")
    public ResponseEntity<ApiResponse<TransferResponse>> dispatch(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Transfer dispatched", transferService.dispatch(id, request, actor))
        );
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Receive an in-transit transfer (creates TRANSFER_IN movements)")
    public ResponseEntity<ApiResponse<TransferResponse>> receive(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Transfer received", transferService.receive(id, request, actor))
        );
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Cancel an eligible draft or approved transfer")
    public ResponseEntity<ApiResponse<TransferResponse>> cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelTransferRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Transfer cancelled", transferService.cancel(id, request, actor))
        );
    }
}
