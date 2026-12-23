package com.stockflow.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AnalyticsResponses {

    private AnalyticsResponses() {
    }

    public record StatusCount(String status, long count) {
    }

    public record NamedValue(String name, BigDecimal value) {
    }

    public record NamedQuantity(String name, long quantity) {
    }

    public record DailyRevenue(LocalDate date, BigDecimal revenue) {
    }

    public record InventoryAnalytics(
            long totalActiveProducts,
            long totalActiveWarehouses,
            long totalOnHandQty,
            long totalReservedQty,
            long totalAvailableQty,
            BigDecimal totalInventoryValuation,
            long lowStockCount,
            long outOfStockCount,
            List<NamedQuantity> distributionByWarehouse,
            List<NamedValue> valuationByCategory
    ) {
    }

    public record SalesAnalytics(
            long totalOrders,
            List<StatusCount> ordersByStatus,
            BigDecimal recognizedRevenueFromFulfilledOrders,
            List<DailyRevenue> revenueOverTime,
            List<NamedQuantity> topSellingProducts,
            List<NamedValue> salesByWarehouse,
            List<NamedValue> salesByCustomer
    ) {
    }

    public record ProcurementAnalytics(
            long totalPurchaseOrders,
            List<StatusCount> ordersByStatus,
            BigDecimal totalProcurementValue,
            List<NamedValue> purchaseValueBySupplier,
            long totalGoodsReceiptQty,
            BigDecimal pendingPurchaseOrderValue
    ) {
    }

    public record TransferAnalytics(
            long totalTransfers,
            List<StatusCount> transfersByStatus,
            long totalUnitsInTransit,
            List<NamedQuantity> transferActivityBySourceWarehouse
    ) {
    }

    public record DashboardAnalytics(
            InventoryAnalytics inventory,
            SalesAnalytics sales,
            ProcurementAnalytics procurement,
            TransferAnalytics transfers
    ) {
    }
}
