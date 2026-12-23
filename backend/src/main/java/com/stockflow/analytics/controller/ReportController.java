package com.stockflow.analytics.controller;

import com.stockflow.analytics.dto.AnalyticsResponses.NamedValue;
import com.stockflow.analytics.dto.AnalyticsResponses.SalesAnalytics;
import com.stockflow.analytics.service.AnalyticsService;
import com.stockflow.analytics.service.CsvExportUtil;
import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.inventory.dto.InventoryBalanceResponse;
import com.stockflow.inventory.dto.StockMovementResponse;
import com.stockflow.inventory.entity.MovementType;
import com.stockflow.inventory.service.InventoryService;
import com.stockflow.procurement.dto.GoodsReceiptResponse;
import com.stockflow.procurement.dto.PurchaseOrderResponse;
import com.stockflow.procurement.entity.PurchaseOrderStatus;
import com.stockflow.procurement.service.GoodsReceiptService;
import com.stockflow.procurement.service.PurchaseOrderService;
import com.stockflow.sales.dto.SalesOrderResponse;
import com.stockflow.sales.entity.SalesOrderStatus;
import com.stockflow.sales.service.SalesOrderService;
import com.stockflow.transfer.dto.TransferResponse;
import com.stockflow.transfer.entity.TransferStatus;
import com.stockflow.transfer.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Business reports with pagination, filters and formula-safe CSV export")
@SecurityRequirement(name = "bearerAuth")
public class ReportController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final InventoryService inventoryService;
    private final SalesOrderService salesOrderService;
    private final PurchaseOrderService purchaseOrderService;
    private final GoodsReceiptService goodsReceiptService;
    private final TransferService transferService;
    private final AnalyticsService analyticsService;

    public ReportController(
            InventoryService inventoryService,
            SalesOrderService salesOrderService,
            PurchaseOrderService purchaseOrderService,
            GoodsReceiptService goodsReceiptService,
            TransferService transferService,
            AnalyticsService analyticsService
    ) {
        this.inventoryService = inventoryService;
        this.salesOrderService = salesOrderService;
        this.purchaseOrderService = purchaseOrderService;
        this.goodsReceiptService = goodsReceiptService;
        this.transferService = transferService;
        this.analyticsService = analyticsService;
    }

    @GetMapping("/inventory")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Inventory summary report (JSON or CSV)")
    public ResponseEntity<?> inventoryReport(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<InventoryBalanceResponse> page = inventoryService.listBalances(productId, warehouseId, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(b -> List.<Object>of(
                            b.productSku(), b.productName(), b.warehouseCode(), b.warehouseName(),
                            b.onHandQty(), b.reservedQty(), b.availableQty(), b.reorderLevel(), b.lowStock()
                    ))
                    .toList();
            return csvResponse("inventory-report.csv",
                    List.of("SKU", "Product", "WarehouseCode", "Warehouse", "OnHand",
                            "Reserved", "Available", "ReorderLevel", "LowStock"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    @GetMapping("/inventory-valuation")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Inventory valuation report by category (JSON or CSV)")
    public ResponseEntity<?> inventoryValuationReport(@RequestParam(defaultValue = "json") String format) {
        var analytics = analyticsService.getInventoryAnalytics();
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = analytics.valuationByCategory().stream()
                    .map(v -> List.<Object>of(v.name(), v.value()))
                    .toList();
            return csvResponse("inventory-valuation.csv", List.of("Category", "Valuation"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(analytics));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Low-stock report (JSON or CSV)")
    public ResponseEntity<?> lowStockReport(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<InventoryBalanceResponse> page = inventoryService
                .listLowStock(warehouseId, categoryId, activeOnly, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(b -> List.<Object>of(
                            b.productSku(), b.productName(), b.warehouseCode(),
                            b.onHandQty(), b.reservedQty(), b.availableQty(), b.reorderLevel()
                    ))
                    .toList();
            return csvResponse("low-stock-report.csv",
                    List.of("SKU", "Product", "WarehouseCode", "OnHand",
                            "Reserved", "Available", "ReorderLevel"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    @GetMapping("/stock-movements")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Stock movement report (JSON or CSV)")
    public ResponseEntity<?> stockMovementReport(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) MovementType movementType,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<StockMovementResponse> page = inventoryService
                .listMovements(productId, warehouseId, movementType, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(m -> List.<Object>of(
                            m.id(), m.productSku(), m.warehouseCode(), m.movementType(),
                            m.quantity(), m.previousOnHandQty(), m.newOnHandQty(),
                            m.reason(), m.referenceNumber() == null ? "" : m.referenceNumber(),
                            m.createdAt()
                    ))
                    .toList();
            return csvResponse("stock-movements.csv",
                    List.of("ID", "SKU", "WarehouseCode", "Type", "Quantity",
                            "PreviousOnHand", "NewOnHand", "Reason", "Reference", "CreatedAt"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    @GetMapping("/sales-orders")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Sales order report (JSON or CSV)")
    public ResponseEntity<?> salesOrdersReport(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) SalesOrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<SalesOrderResponse> page = salesOrderService
                .listOrders(customerId, warehouseId, status, fromDate, toDate, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(so -> List.<Object>of(
                            so.soNumber(), so.customerCode(), so.customerName(), so.warehouseCode(),
                            so.orderDate(), so.status(), so.subtotal(), so.discountAmount(),
                            so.taxAmount(), so.totalAmount()
                    ))
                    .toList();
            return csvResponse("sales-orders.csv",
                    List.of("OrderNumber", "CustomerCode", "Customer", "WarehouseCode",
                            "OrderDate", "Status", "Subtotal", "Discount", "Tax", "Total"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    @GetMapping("/sales-performance")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES_MANAGER')")
    @Operation(summary = "Sales performance report (JSON or CSV)")
    public ResponseEntity<?> salesPerformanceReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "json") String format
    ) {
        SalesAnalytics analytics = analyticsService.getSalesAnalytics(fromDate, toDate);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = analytics.revenueOverTime().stream()
                    .map(r -> List.<Object>of(r.date(), r.revenue()))
                    .toList();
            return csvResponse("sales-performance.csv", List.of("Date", "FulfilledRevenue"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(analytics));
    }

    @GetMapping("/purchase-orders")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Purchase order report (JSON or CSV)")
    public ResponseEntity<?> purchaseOrdersReport(
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) PurchaseOrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<PurchaseOrderResponse> page = purchaseOrderService
                .listPurchaseOrders(supplierId, warehouseId, status, fromDate, toDate, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(po -> List.<Object>of(
                            po.poNumber(), po.supplierCode(), po.supplierName(), po.warehouseCode(),
                            po.orderDate(), po.status(), po.subtotal(), po.taxAmount(), po.totalAmount()
                    ))
                    .toList();
            return csvResponse("purchase-orders.csv",
                    List.of("PONumber", "SupplierCode", "Supplier", "WarehouseCode",
                            "OrderDate", "Status", "Subtotal", "Tax", "Total"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    @GetMapping("/supplier-procurement")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER')")
    @Operation(summary = "Supplier-wise procurement report (JSON or CSV)")
    public ResponseEntity<?> supplierProcurementReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "json") String format
    ) {
        List<NamedValue> bySupplier = analyticsService.getProcurementAnalytics(fromDate, toDate)
                .purchaseValueBySupplier();
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = bySupplier.stream()
                    .map(v -> List.<Object>of(v.name(), v.value()))
                    .toList();
            return csvResponse("supplier-procurement.csv", List.of("Supplier", "PurchaseValue"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(bySupplier));
    }

    @GetMapping("/goods-receipts")
    @PreAuthorize("hasAnyRole('ADMIN', 'PROCUREMENT_MANAGER', 'INVENTORY_MANAGER')")
    @Operation(summary = "Goods receipt report (JSON or CSV)")
    public ResponseEntity<?> goodsReceiptsReport(
            @RequestParam(required = false) Long purchaseOrderId,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<GoodsReceiptResponse> page = goodsReceiptService
                .listReceipts(purchaseOrderId, supplierId, fromDate, toDate, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(gr -> List.<Object>of(
                            gr.receiptNumber(), gr.poNumber(), gr.warehouseCode(),
                            gr.receivedDate(), gr.supplierDeliveryReference() == null
                                    ? "" : gr.supplierDeliveryReference()
                    ))
                    .toList();
            return csvResponse("goods-receipts.csv",
                    List.of("ReceiptNumber", "PONumber", "WarehouseCode", "ReceivedDate", "DeliveryRef"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    @GetMapping("/transfers")
    @PreAuthorize("hasAnyRole('ADMIN', 'INVENTORY_MANAGER')")
    @Operation(summary = "Warehouse transfer report (JSON or CSV)")
    public ResponseEntity<?> transfersReport(
            @RequestParam(required = false) Long sourceWarehouseId,
            @RequestParam(required = false) Long destinationWarehouseId,
            @RequestParam(required = false) TransferStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "json") String format,
            @PageableDefault(size = 50) Pageable pageable
    ) {
        Page<TransferResponse> page = transferService
                .listTransfers(sourceWarehouseId, destinationWarehouseId, status, fromDate, toDate, pageable);
        if ("csv".equalsIgnoreCase(format)) {
            List<List<Object>> rows = page.getContent().stream()
                    .map(t -> List.<Object>of(
                            t.transferNumber(), t.sourceWarehouseCode(), t.destinationWarehouseCode(),
                            t.status(), t.transferDate(),
                            t.dispatchDate() == null ? "" : t.dispatchDate(),
                            t.receiptDate() == null ? "" : t.receiptDate()
                    ))
                    .toList();
            return csvResponse("warehouse-transfers.csv",
                    List.of("TransferNumber", "SourceWarehouse", "DestinationWarehouse",
                            "Status", "TransferDate", "DispatchDate", "ReceiptDate"), rows);
        }
        return ResponseEntity.ok(ApiResponse.ok(PageResponse.from(page)));
    }

    private ResponseEntity<byte[]> csvResponse(String filename, List<String> headers, List<List<Object>> rows) {
        byte[] bytes = CsvExportUtil.toCsvBytes(headers, rows);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(bytes);
    }
}
