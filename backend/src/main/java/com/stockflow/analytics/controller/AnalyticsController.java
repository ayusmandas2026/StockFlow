package com.stockflow.analytics.controller;

import com.stockflow.analytics.dto.AnalyticsResponses.DashboardAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.InventoryAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.ProcurementAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.SalesAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.TransferAnalytics;
import com.stockflow.analytics.service.AnalyticsService;
import com.stockflow.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Database-backed operational and financial analytics")
@SecurityRequirement(name = "bearerAuth")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get combined dashboard analytics (ADMIN only)")
    public ResponseEntity<ApiResponse<DashboardAnalytics>> dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getDashboard(fromDate, toDate)));
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get inventory analytics and valuation")
    public ResponseEntity<ApiResponse<InventoryAnalytics>> inventory() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getInventoryAnalytics()));
    }

    @GetMapping("/sales")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Get sales analytics (revenue from fulfilled orders)")
    public ResponseEntity<ApiResponse<SalesAnalytics>> sales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getSalesAnalytics(fromDate, toDate)));
    }

    @GetMapping("/procurement")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Get procurement and supplier analytics")
    public ResponseEntity<ApiResponse<ProcurementAnalytics>> procurement(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getProcurementAnalytics(fromDate, toDate)));
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Get warehouse transfer and in-transit analytics")
    public ResponseEntity<ApiResponse<TransferAnalytics>> transfers(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getTransferAnalytics(fromDate, toDate)));
    }
}
