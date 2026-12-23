package com.stockflow.analytics.service;

import com.stockflow.analytics.dto.AnalyticsResponses.DailyRevenue;
import com.stockflow.analytics.dto.AnalyticsResponses.DashboardAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.InventoryAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.NamedQuantity;
import com.stockflow.analytics.dto.AnalyticsResponses.NamedValue;
import com.stockflow.analytics.dto.AnalyticsResponses.ProcurementAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.SalesAnalytics;
import com.stockflow.analytics.dto.AnalyticsResponses.StatusCount;
import com.stockflow.analytics.dto.AnalyticsResponses.TransferAnalytics;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int MONEY_SCALE = 4;

    private final EntityManager em;

    public AnalyticsService(EntityManager em) {
        this.em = em;
    }

    public DashboardAnalytics getDashboard(LocalDate fromDate, LocalDate toDate) {
        return new DashboardAnalytics(
                getInventoryAnalytics(),
                getSalesAnalytics(fromDate, toDate),
                getProcurementAnalytics(fromDate, toDate),
                getTransferAnalytics(fromDate, toDate)
        );
    }

    public InventoryAnalytics getInventoryAnalytics() {
        long activeProducts = singleLong("SELECT COUNT(p) FROM Product p WHERE p.active = TRUE");
        long activeWarehouses = singleLong("SELECT COUNT(w) FROM Warehouse w WHERE w.active = TRUE");

        Object[] sums = em.createQuery(
                "SELECT COALESCE(SUM(b.onHandQty), 0), COALESCE(SUM(b.reservedQty), 0), "
                        + "COALESCE(SUM(b.onHandQty * b.product.costPrice), 0) "
                        + "FROM InventoryBalance b",
                Object[].class
        ).getSingleResult();

        long onHand = toLong(sums[0]);
        long reserved = toLong(sums[1]);
        long available = onHand - reserved;
        BigDecimal valuation = toBigDecimal(sums[2]);

        long lowStock = singleLong(
                "SELECT COUNT(b) FROM InventoryBalance b "
                        + "WHERE (b.onHandQty - b.reservedQty) <= b.product.reorderLevel "
                        + "AND b.product.active = TRUE AND b.warehouse.active = TRUE"
        );
        long outOfStock = singleLong(
                "SELECT COUNT(b) FROM InventoryBalance b "
                        + "WHERE (b.onHandQty - b.reservedQty) <= 0 "
                        + "AND b.product.active = TRUE AND b.warehouse.active = TRUE"
        );

        List<NamedQuantity> byWarehouse = em.createQuery(
                "SELECT b.warehouse.name, COALESCE(SUM(b.onHandQty), 0) "
                        + "FROM InventoryBalance b GROUP BY b.warehouse.name ORDER BY b.warehouse.name",
                Object[].class
        ).getResultList().stream()
                .map(r -> new NamedQuantity((String) r[0], toLong(r[1])))
                .toList();

        List<NamedValue> byCategory = em.createQuery(
                "SELECT b.product.category.name, COALESCE(SUM(b.onHandQty * b.product.costPrice), 0) "
                        + "FROM InventoryBalance b GROUP BY b.product.category.name "
                        + "ORDER BY b.product.category.name",
                Object[].class
        ).getResultList().stream()
                .map(r -> new NamedValue((String) r[0], toBigDecimal(r[1])))
                .toList();

        return new InventoryAnalytics(
                activeProducts, activeWarehouses, onHand, reserved, available,
                valuation, lowStock, outOfStock, byWarehouse, byCategory
        );
    }

    public SalesAnalytics getSalesAnalytics(LocalDate fromDate, LocalDate toDate) {
        String dateFilter = buildDateClause("so.orderDate", fromDate, toDate);

        long totalOrders = bindDates(em.createQuery(
                "SELECT COUNT(so) FROM SalesOrder so WHERE 1=1" + dateFilter, Long.class
        ), fromDate, toDate).getSingleResult();

        List<StatusCount> byStatus = bindDates(em.createQuery(
                "SELECT so.status, COUNT(so) FROM SalesOrder so WHERE 1=1" + dateFilter
                        + " GROUP BY so.status ORDER BY so.status",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new StatusCount(r[0].toString(), toLong(r[1])))
                .toList();

        BigDecimal revenue = toBigDecimal(bindDates(em.createQuery(
                "SELECT COALESCE(SUM(so.totalAmount), 0) FROM SalesOrder so "
                        + "WHERE so.status = com.stockflow.sales.entity.SalesOrderStatus.FULFILLED" + dateFilter,
                BigDecimal.class
        ), fromDate, toDate).getSingleResult());

        List<DailyRevenue> revenueOverTime = bindDates(em.createQuery(
                "SELECT so.orderDate, COALESCE(SUM(so.totalAmount), 0) FROM SalesOrder so "
                        + "WHERE so.status = com.stockflow.sales.entity.SalesOrderStatus.FULFILLED" + dateFilter
                        + " GROUP BY so.orderDate ORDER BY so.orderDate",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new DailyRevenue((LocalDate) r[0], toBigDecimal(r[1])))
                .toList();

        List<NamedQuantity> topProducts = bindDates(em.createQuery(
                "SELECT i.product.name, COALESCE(SUM(i.fulfilledQty), 0) FROM SalesOrderItem i "
                        + "JOIN i.salesOrder so WHERE i.fulfilledQty > 0" + dateFilter
                        + " GROUP BY i.product.name ORDER BY SUM(i.fulfilledQty) DESC",
                Object[].class
        ), fromDate, toDate).setMaxResults(10).getResultList().stream()
                .map(r -> new NamedQuantity((String) r[0], toLong(r[1])))
                .toList();

        List<NamedValue> byWarehouse = bindDates(em.createQuery(
                "SELECT so.warehouse.name, COALESCE(SUM(so.totalAmount), 0) FROM SalesOrder so "
                        + "WHERE so.status = com.stockflow.sales.entity.SalesOrderStatus.FULFILLED" + dateFilter
                        + " GROUP BY so.warehouse.name ORDER BY SUM(so.totalAmount) DESC",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new NamedValue((String) r[0], toBigDecimal(r[1])))
                .toList();

        List<NamedValue> byCustomer = bindDates(em.createQuery(
                "SELECT so.customer.name, COALESCE(SUM(so.totalAmount), 0) FROM SalesOrder so "
                        + "WHERE so.status = com.stockflow.sales.entity.SalesOrderStatus.FULFILLED" + dateFilter
                        + " GROUP BY so.customer.name ORDER BY SUM(so.totalAmount) DESC",
                Object[].class
        ), fromDate, toDate).setMaxResults(10).getResultList().stream()
                .map(r -> new NamedValue((String) r[0], toBigDecimal(r[1])))
                .toList();

        return new SalesAnalytics(
                totalOrders, byStatus, revenue, revenueOverTime, topProducts, byWarehouse, byCustomer
        );
    }

    public ProcurementAnalytics getProcurementAnalytics(LocalDate fromDate, LocalDate toDate) {
        String dateFilter = buildDateClause("po.orderDate", fromDate, toDate);

        long totalPos = bindDates(em.createQuery(
                "SELECT COUNT(po) FROM PurchaseOrder po WHERE 1=1" + dateFilter, Long.class
        ), fromDate, toDate).getSingleResult();

        List<StatusCount> byStatus = bindDates(em.createQuery(
                "SELECT po.status, COUNT(po) FROM PurchaseOrder po WHERE 1=1" + dateFilter
                        + " GROUP BY po.status ORDER BY po.status",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new StatusCount(r[0].toString(), toLong(r[1])))
                .toList();

        BigDecimal totalValue = toBigDecimal(bindDates(em.createQuery(
                "SELECT COALESCE(SUM(po.totalAmount), 0) FROM PurchaseOrder po "
                        + "WHERE po.status NOT IN (com.stockflow.procurement.entity.PurchaseOrderStatus.REJECTED, "
                        + "com.stockflow.procurement.entity.PurchaseOrderStatus.CANCELLED)" + dateFilter,
                BigDecimal.class
        ), fromDate, toDate).getSingleResult());

        BigDecimal pendingValue = toBigDecimal(bindDates(em.createQuery(
                "SELECT COALESCE(SUM(po.totalAmount), 0) FROM PurchaseOrder po "
                        + "WHERE po.status IN ("
                        + "com.stockflow.procurement.entity.PurchaseOrderStatus.PENDING_APPROVAL, "
                        + "com.stockflow.procurement.entity.PurchaseOrderStatus.APPROVED, "
                        + "com.stockflow.procurement.entity.PurchaseOrderStatus.PARTIALLY_RECEIVED)" + dateFilter,
                BigDecimal.class
        ), fromDate, toDate).getSingleResult());

        List<NamedValue> bySupplier = bindDates(em.createQuery(
                "SELECT po.supplier.companyName, COALESCE(SUM(po.totalAmount), 0) FROM PurchaseOrder po "
                        + "WHERE po.status NOT IN (com.stockflow.procurement.entity.PurchaseOrderStatus.REJECTED, "
                        + "com.stockflow.procurement.entity.PurchaseOrderStatus.CANCELLED)" + dateFilter
                        + " GROUP BY po.supplier.companyName ORDER BY SUM(po.totalAmount) DESC",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new NamedValue((String) r[0], toBigDecimal(r[1])))
                .toList();

        String receiptDateFilter = buildDateClause("gri.goodsReceipt.receivedDate", fromDate, toDate);
        long receivedQty = toLong(bindDates(em.createQuery(
                "SELECT COALESCE(SUM(gri.newlyReceivedQty), 0) FROM GoodsReceiptItem gri WHERE 1=1"
                        + receiptDateFilter,
                Long.class
        ), fromDate, toDate).getSingleResult());

        return new ProcurementAnalytics(totalPos, byStatus, totalValue, bySupplier, receivedQty, pendingValue);
    }

    public TransferAnalytics getTransferAnalytics(LocalDate fromDate, LocalDate toDate) {
        String dateFilter = buildDateClause("t.transferDate", fromDate, toDate);

        long totalTransfers = bindDates(em.createQuery(
                "SELECT COUNT(t) FROM WarehouseTransfer t WHERE 1=1" + dateFilter, Long.class
        ), fromDate, toDate).getSingleResult();

        List<StatusCount> byStatus = bindDates(em.createQuery(
                "SELECT t.status, COUNT(t) FROM WarehouseTransfer t WHERE 1=1" + dateFilter
                        + " GROUP BY t.status ORDER BY t.status",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new StatusCount(r[0].toString(), toLong(r[1])))
                .toList();

        long inTransit = toLong(em.createQuery(
                "SELECT COALESCE(SUM(i.dispatchedQty - i.receivedQty), 0) FROM WarehouseTransferItem i "
                        + "WHERE i.transfer.status IN ("
                        + "com.stockflow.transfer.entity.TransferStatus.IN_TRANSIT, "
                        + "com.stockflow.transfer.entity.TransferStatus.PARTIALLY_RECEIVED)",
                Long.class
        ).getSingleResult());

        List<NamedQuantity> bySource = bindDates(em.createQuery(
                "SELECT t.sourceWarehouse.name, COUNT(t) FROM WarehouseTransfer t WHERE 1=1" + dateFilter
                        + " GROUP BY t.sourceWarehouse.name ORDER BY t.sourceWarehouse.name",
                Object[].class
        ), fromDate, toDate).getResultList().stream()
                .map(r -> new NamedQuantity((String) r[0], toLong(r[1])))
                .toList();

        return new TransferAnalytics(totalTransfers, byStatus, inTransit, bySource);
    }

    private long singleLong(String jpql) {
        Number result = em.createQuery(jpql, Number.class).getSingleResult();
        return toLong(result);
    }

    private String buildDateClause(String field, LocalDate fromDate, LocalDate toDate) {
        StringBuilder sb = new StringBuilder();
        if (fromDate != null) {
            sb.append(" AND ").append(field).append(" >= :fromDate");
        }
        if (toDate != null) {
            sb.append(" AND ").append(field).append(" <= :toDate");
        }
        return sb.toString();
    }

    private <T> TypedQuery<T> bindDates(TypedQuery<T> query, LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null) {
            query.setParameter("fromDate", fromDate);
        }
        if (toDate != null) {
            query.setParameter("toDate", toDate);
        }
        return query;
    }

    private long toLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        }
        if (value instanceof BigDecimal bd) {
            return bd.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        }
        return new BigDecimal(value.toString()).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
