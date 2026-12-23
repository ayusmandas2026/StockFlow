import { useQuery } from '@tanstack/react-query';
import {
  AlertTriangle,
  ArrowLeftRight,
  Boxes,
  Building2,
  ClipboardList,
  DollarSign,
  Package,
  ShoppingCart,
} from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { useAuth } from '../../app/providers/AuthProvider';
import { analyticsApi, inventoryApi } from '../../lib/api/services';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { formatCurrency, formatDateTime, formatNumber } from '../../lib/utils/format';
import { Card, PageHeader } from '../../components/ui/Card';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState } from '../../components/feedback/Feedback';

function KpiCard({
  label,
  value,
  icon: Icon,
  accent = 'text-brand-600 bg-brand-50',
}: {
  label: string;
  value: string;
  icon: typeof Package;
  accent?: string;
}) {
  return (
    <Card className="p-5">
      <div className="flex items-start justify-between">
        <div>
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</p>
          <p className="mt-2 text-2xl font-semibold text-slate-900">{value}</p>
        </div>
        <div className={`rounded-lg p-2.5 ${accent}`}>
          <Icon className="h-5 w-5" />
        </div>
      </div>
    </Card>
  );
}

export function DashboardPage() {
  const { user, hasRole } = useAuth();
  const isAdmin = hasRole(PERMISSIONS.analyticsDashboard);
  const canSeeInventory = hasRole(PERMISSIONS.analyticsInventory);
  const canSeeSales = hasRole(PERMISSIONS.analyticsSales);
  const canSeeProcurement = hasRole(PERMISSIONS.analyticsProcurement);

  const dashboardQuery = useQuery({
    queryKey: ['analytics', 'dashboard'],
    queryFn: () => analyticsApi.dashboard(),
    enabled: isAdmin,
  });

  const invQuery = useQuery({
    queryKey: ['analytics', 'inventory'],
    queryFn: () => analyticsApi.inventory(),
    enabled: !isAdmin && canSeeInventory,
  });

  const salesQuery = useQuery({
    queryKey: ['analytics', 'sales'],
    queryFn: () => analyticsApi.sales(),
    enabled: !isAdmin && canSeeSales,
  });

  const procQuery = useQuery({
    queryKey: ['analytics', 'procurement'],
    queryFn: () => analyticsApi.procurement(),
    enabled: !isAdmin && canSeeProcurement,
  });

  const movementsQuery = useQuery({
    queryKey: ['inventory', 'movements', 'recent'],
    queryFn: () => inventoryApi.movements({ page: 0, size: 8 }),
  });

  const inventory = isAdmin ? dashboardQuery.data?.inventory : invQuery.data;
  const sales = isAdmin ? dashboardQuery.data?.sales : salesQuery.data;
  const procurement = isAdmin ? dashboardQuery.data?.procurement : procQuery.data;
  const transfers = isAdmin ? dashboardQuery.data?.transfers : undefined;

  const isLoading =
    (isAdmin && dashboardQuery.isLoading) ||
    (!isAdmin && canSeeInventory && invQuery.isLoading) ||
    (!isAdmin && canSeeSales && salesQuery.isLoading) ||
    (!isAdmin && canSeeProcurement && procQuery.isLoading);

  return (
    <div>
      <PageHeader
        title={`Welcome back, ${user?.fullName ?? 'User'}`}
        subtitle="Operational overview scoped to your authorized StockFlow role."
      />

      <ErrorBanner
        error={dashboardQuery.error || invQuery.error || salesQuery.error || procQuery.error}
      />

      {isLoading ? (
        <LoadingState message="Loading dashboard metrics..." />
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {inventory && (
              <>
                <KpiCard
                  label="Active Products"
                  value={formatNumber(inventory.totalActiveProducts)}
                  icon={Package}
                />
                <KpiCard
                  label="Active Warehouses"
                  value={formatNumber(inventory.totalActiveWarehouses)}
                  icon={Building2}
                />
                <KpiCard
                  label="Inventory Valuation"
                  value={formatCurrency(inventory.totalInventoryValuation)}
                  icon={DollarSign}
                  accent="text-emerald-600 bg-emerald-50"
                />
                <KpiCard
                  label="Low-Stock Items"
                  value={formatNumber(inventory.lowStockCount)}
                  icon={AlertTriangle}
                  accent="text-amber-600 bg-amber-50"
                />
              </>
            )}
            {procurement && (
              <KpiCard
                label="Pending PO Value"
                value={formatCurrency(procurement.pendingPurchaseOrderValue)}
                icon={ClipboardList}
                accent="text-indigo-600 bg-indigo-50"
              />
            )}
            {sales && (
              <KpiCard
                label="Fulfilled Revenue"
                value={formatCurrency(sales.recognizedRevenueFromFulfilledOrders)}
                icon={ShoppingCart}
                accent="text-emerald-600 bg-emerald-50"
              />
            )}
            {transfers && (
              <KpiCard
                label="Units In Transit"
                value={formatNumber(transfers.totalUnitsInTransit)}
                icon={ArrowLeftRight}
                accent="text-indigo-600 bg-indigo-50"
              />
            )}
            {inventory && (
              <KpiCard
                label="Available Units"
                value={formatNumber(inventory.totalAvailableQty)}
                icon={Boxes}
              />
            )}
          </div>

          {inventory && inventory.distributionByWarehouse.length > 0 && (
            <Card className="p-5">
              <h2 className="mb-4 text-sm font-semibold text-slate-900">
                Stock Distribution by Warehouse
              </h2>
              <div className="h-64 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={inventory.distributionByWarehouse}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                    <XAxis dataKey="name" tick={{ fontSize: 12 }} />
                    <YAxis tick={{ fontSize: 12 }} />
                    <Tooltip />
                    <Bar dataKey="quantity" fill="#2563eb" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </Card>
          )}

          <Card>
            <div className="border-b border-slate-200 px-5 py-4">
              <h2 className="text-sm font-semibold text-slate-900">Recent Stock Movements</h2>
            </div>
            {movementsQuery.isLoading ? (
              <LoadingState message="Loading movements..." />
            ) : !movementsQuery.data || movementsQuery.data.content.length === 0 ? (
              <EmptyState
                title="No stock movements yet"
                description="Movements appear automatically when stock is adjusted, received, fulfilled, or transferred."
              />
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                    <tr>
                      <th className="px-4 py-3">Product</th>
                      <th className="px-4 py-3">Warehouse</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3 text-right">Qty</th>
                      <th className="px-4 py-3 text-right">Prev → New</th>
                      <th className="px-4 py-3">Time</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {movementsQuery.data.content.map((m) => (
                      <tr key={m.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 font-medium text-slate-900">{m.productSku}</td>
                        <td className="px-4 py-3 text-slate-600">{m.warehouseCode}</td>
                        <td className="px-4 py-3">
                          <StatusBadge status={m.movementType} />
                        </td>
                        <td className="px-4 py-3 text-right font-medium text-slate-900">
                          {formatNumber(m.quantity)}
                        </td>
                        <td className="px-4 py-3 text-right text-slate-600">
                          {m.previousOnHandQty} → {m.newOnHandQty}
                        </td>
                        <td className="px-4 py-3 text-xs text-slate-500">
                          {formatDateTime(m.createdAt)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </div>
      )}
    </div>
  );
}
