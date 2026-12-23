package com.stockflow.supplier.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.security.UserPrincipal;
import com.stockflow.supplier.dto.SupplierProductRequest;
import com.stockflow.supplier.dto.SupplierProductResponse;
import com.stockflow.supplier.dto.SupplierRequest;
import com.stockflow.supplier.dto.SupplierResponse;
import com.stockflow.supplier.dto.SupplierStatusRequest;
import com.stockflow.supplier.service.SupplierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/suppliers")
@Tag(name = "Suppliers", description = "Supplier registration and supplier-product relationships")
@SecurityRequirement(name = "bearerAuth")
public class SupplierController {

    private final SupplierService supplierService;

    public SupplierController(SupplierService supplierService) {
        this.supplierService = supplierService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "List and search suppliers with pagination")
    public ResponseEntity<ApiResponse<PageResponse<SupplierResponse>>> listSuppliers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active,
            @PageableDefault(size = 20, sort = "companyName", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok(PageResponse.from(supplierService.listSuppliers(search, active, pageable)))
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get supplier by ID")
    public ResponseEntity<ApiResponse<SupplierResponse>> getSupplier(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(supplierService.getById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Create a supplier")
    public ResponseEntity<ApiResponse<SupplierResponse>> createSupplier(
            @Valid @RequestBody SupplierRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        SupplierResponse created = supplierService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Supplier created", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Update a supplier")
    public ResponseEntity<ApiResponse<SupplierResponse>> updateSupplier(
            @PathVariable Long id,
            @Valid @RequestBody SupplierRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok("Supplier updated", supplierService.update(id, request, actor)));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Activate or deactivate a supplier")
    public ResponseEntity<ApiResponse<SupplierResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody SupplierStatusRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Supplier status updated", supplierService.updateStatus(id, request, actor))
        );
    }

    @GetMapping("/{supplierId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "List products supplied by a supplier")
    public ResponseEntity<ApiResponse<List<SupplierProductResponse>>> listSupplierProducts(
            @PathVariable Long supplierId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(supplierService.listSupplierProducts(supplierId)));
    }

    @PostMapping("/{supplierId}/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Link a product to a supplier")
    public ResponseEntity<ApiResponse<SupplierProductResponse>> addSupplierProduct(
            @PathVariable Long supplierId,
            @Valid @RequestBody SupplierProductRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        SupplierProductResponse created = supplierService.addSupplierProduct(supplierId, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Supplier product linked", created));
    }

    @PutMapping("/{supplierId}/products/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Update a supplier-product relationship")
    public ResponseEntity<ApiResponse<SupplierProductResponse>> updateSupplierProduct(
            @PathVariable Long supplierId,
            @PathVariable Long productId,
            @Valid @RequestBody SupplierProductRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Supplier product updated",
                supplierService.updateSupplierProduct(supplierId, productId, request, actor)
        ));
    }

    @DeleteMapping("/{supplierId}/products/{productId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Remove a supplier-product relationship")
    public ResponseEntity<ApiResponse<Void>> removeSupplierProduct(
            @PathVariable Long supplierId,
            @PathVariable Long productId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        supplierService.removeSupplierProduct(supplierId, productId, actor);
        return ResponseEntity.ok(ApiResponse.okMessage("Supplier product removed"));
    }
}
