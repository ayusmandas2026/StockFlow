import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useAuth } from '../../app/providers/AuthProvider';
import { analyticsApi } from '../../lib/api/services';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { formatCurrency, formatNumber } from '../../lib/utils/format';
import { Card, PageHeader } from '../../components/ui/Card';
import { ErrorBanner, LoadingState } from '../../components/feedback/Feedback';

export function AnalyticsPage() {
  const { hasRole } = useAuth();
  const canInv = hasRole(PERMISSIONS.analyticsInventory);
  const canSales = hasRole(PERMISSIONS.analyticsSales);
  const canProc = hasRole(PERMISSIONS.analyticsProcurement);

  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');

  const invQuery = useQuery({
    queryKey: ['analytics', 'inventory'],
    queryFn: analyticsApi.inventory,
    enabled: canInv,
  });
  const salesQuery = useQuery({
    queryKey: ['analytics', 'sales', fromDate, toDate],
    queryFn: () => analyticsApi.sales({ fromDate: fromDate || undefined, toDate: toDate || undefined }),
    enabled: canSales,
  });
  const procQuery = useQuery({
    queryKey: ['analytics', 'procurement', fromDate, toDate],
    queryFn: () => analyticsApi.procurement({ fromDate: fromDate || undefined, toDate: toDate || undefined }),
    enabled: canProc,
  });
  const trQuery = useQuery({
    queryKey: ['analytics', 'transfers', fromDate, toDate],
    queryFn: () => analyticsApi.transfers({ fromDate: fromDate || undefined, toDate: toDate || undefined }),
    enabled: canInv,
  });

  const loading = invQuery.isLoading || salesQuery.isLoading || procQuery.isLoading || trQuery.isLoading;

  return (
    <div>
      <PageHeader
        title="Analytics"
        subtitle="Database-backed aggregations. Sales revenue reflects FULFILLED orders only."
      />

      <Card className="mb-6 p-4">
        <div className="flex flex-wrap items-end gap-4">
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-600">From Date</label>
            <input type="date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-600">To Date</label>
            <input type="date" value={toDate} onChange={(e) => setToDate(e.target.value)} className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm" />
          </div>
        </div>
      </Card>

      <ErrorBanner error={invQuery.error || salesQuery.error || procQuery.error || trQuery.error} />

      {loading ? (
        <LoadingState message="Computing analytics..." />
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          {invQuery.data && (
            <Card className="p-5">
              <h2 className="mb-1 text-sm font-semibold text-slate-900">Inventory Valuation by Category</h2>
              <p className="mb-4 text-xs text-slate-500">
                Total Valuation: {formatCurrency(invQuery.data.totalInventoryValuation)} · On-Hand: {formatNumber(invQuery.data.totalOnHandQty)}
              </p>
              <div className="h-60">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={invQuery.data.valuationByCategory}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="value" fill="#2563eb" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </Card>
          )}

          {salesQuery.data && (
            <Card className="p-5">
              <h2 className="mb-1 text-sm font-semibold text-slate-900">Sales Summary</h2>
              <p className="mb-4 text-xs text-slate-500">
                Orders: {formatNumber(salesQuery.data.totalOrders)} · Fulfilled Revenue: {formatCurrency(salesQuery.data.recognizedRevenueFromFulfilledOrders)}
              </p>
              <div className="h-60">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={salesQuery.data.revenueOverTime}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="date" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="revenue" fill="#059669" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </Card>
          )}

          {procQuery.data && (
            <Card className="p-5">
              <h2 className="mb-1 text-sm font-semibold text-slate-900">Procurement by Supplier</h2>
              <p className="mb-4 text-xs text-slate-500">
                Total PO Value: {formatCurrency(procQuery.data.totalProcurementValue)} · Received Units: {formatNumber(procQuery.data.totalGoodsReceiptQty)}
              </p>
              <div className="h-60">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={procQuery.data.purchaseValueBySupplier}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="value" fill="#4f46e5" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </Card>
          )}

          {trQuery.data && (
            <Card className="p-5">
              <h2 className="mb-1 text-sm font-semibold text-slate-900">Warehouse Transfers</h2>
              <p className="mb-4 text-xs text-slate-500">
                Total Transfers: {formatNumber(trQuery.data.totalTransfers)} · Units In Transit: {formatNumber(trQuery.data.totalUnitsInTransit)}
              </p>
              <div className="space-y-2 text-sm">
                {trQuery.data.transfersByStatus.map((s) => (
                  <div key={s.status} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2">
                    <span className="text-slate-700">{s.status.replaceAll('_', ' ')}</span>
                    <span className="font-semibold text-slate-900">{s.count}</span>
                  </div>
                ))}
              </div>
            </Card>
          )}
        </div>
      )}
    </div>
  );
}
