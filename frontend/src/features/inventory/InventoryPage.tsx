import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { ArrowUpDown } from 'lucide-react';
import { inventoryApi, productApi, warehouseApi } from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { cn, formatDateTime, formatNumber } from '../../lib/utils/format';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

type TabKey = 'balances' | 'low-stock' | 'movements' | 'reservations';

const adjustmentSchema = z.object({
  productId: z.coerce.number().int().positive('Product is required'),
  warehouseId: z.coerce.number().int().positive('Warehouse is required'),
  movementType: z.enum(['INITIAL_STOCK', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT']),
  quantity: z.coerce.number().int().min(1, 'Quantity must be at least 1'),
  reason: z.string().trim().min(2, 'Reason is required').max(500),
  referenceNumber: z.string().max(100).optional(),
});

type AdjustmentForm = z.infer<typeof adjustmentSchema>;

export function InventoryPage() {
  const { hasRole } = useAuth();
  const canAdjust = hasRole(PERMISSIONS.inventoryAdjust);
  const queryClient = useQueryClient();

  const [tab, setTab] = useState<TabKey>('balances');
  const [page, setPage] = useState(0);
  const [warehouseFilter, setWarehouseFilter] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [pendingAdjustment, setPendingAdjustment] = useState<AdjustmentForm | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const whId = warehouseFilter ? Number(warehouseFilter) : undefined;

  const balancesQuery = useQuery({
    queryKey: ['inventory', 'balances', page, whId],
    queryFn: () => inventoryApi.list({ warehouseId: whId, page, size: 15 }),
    enabled: tab === 'balances',
  });

  const lowStockQuery = useQuery({
    queryKey: ['inventory', 'low-stock', page, whId],
    queryFn: () => inventoryApi.lowStock({ warehouseId: whId, page, size: 15 }),
    enabled: tab === 'low-stock',
  });

  const movementsQuery = useQuery({
    queryKey: ['inventory', 'movements', page, whId],
    queryFn: () => inventoryApi.movements({ warehouseId: whId, page, size: 15 }),
    enabled: tab === 'movements',
  });

  const reservationsQuery = useQuery({
    queryKey: ['inventory', 'reservations', page, whId],
    queryFn: () => inventoryApi.reservations({ warehouseId: whId, page, size: 15 }),
    enabled: tab === 'reservations',
  });

  const productsQuery = useQuery({
    queryKey: ['products', 'select'],
    queryFn: () => productApi.list({ active: true, page: 0, size: 100 }),
    enabled: modalOpen,
  });

  const warehousesQuery = useQuery({
    queryKey: ['warehouses', 'select'],
    queryFn: () => warehouseApi.list({ page: 0, size: 100 }),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<AdjustmentForm>({
    resolver: zodResolver(adjustmentSchema),
    defaultValues: {
      productId: 0,
      warehouseId: 0,
      movementType: 'ADJUSTMENT_IN',
      quantity: 1,
      reason: '',
      referenceNumber: '',
    },
  });

  const adjustMutation = useMutation({
    mutationFn: (values: AdjustmentForm) => inventoryApi.adjust(values),
    onSuccess: (res) => {
      queryClient.invalidateQueries({ queryKey: ['inventory'] });
      queryClient.invalidateQueries({ queryKey: ['analytics'] });
      setPendingAdjustment(null);
      setModalOpen(false);
      setError(null);
      setFeedback(
        `Adjustment applied: ${res.productSku} at ${res.warehouseCode} (${res.previousOnHandQty} → ${res.newOnHandQty}).`,
      );
    },
    onError: (err) => {
      setPendingAdjustment(null);
      setError(err);
    },
  });

  const openAdjust = () => {
    setError(null);
    reset({
      productId: 0,
      warehouseId: warehousesQuery.data?.content.find((w) => w.active)?.id ?? 0,
      movementType: 'ADJUSTMENT_IN',
      quantity: 1,
      reason: '',
      referenceNumber: '',
    });
    setModalOpen(true);
  };

  return (
    <div>
      <PageHeader
        title="Inventory"
        subtitle="Available = On-hand − Reserved. All stock changes are recorded in an immutable ledger."
        actions={
          canAdjust && (
            <Button onClick={openAdjust}>
              <ArrowUpDown className="h-4 w-4" />
              Adjust Stock
            </Button>
          )
        }
      />

      <SuccessBanner message={feedback} />
      <ErrorBanner
        error={
          balancesQuery.error ||
          lowStockQuery.error ||
          movementsQuery.error ||
          reservationsQuery.error ||
          error
        }
      />

      <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex flex-wrap gap-1 rounded-lg border border-slate-200 bg-white p-1">
          {([
            ['balances', 'Balances'],
            ['low-stock', 'Low Stock'],
            ['movements', 'Movements'],
            ['reservations', 'Reservations'],
          ] as Array<[TabKey, string]>).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => {
                setTab(key);
                setPage(0);
              }}
              className={cn(
                'rounded-md px-3 py-1.5 text-xs font-medium transition-colors',
                tab === key
                  ? 'bg-brand-600 text-white'
                  : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900',
              )}
            >
              {label}
            </button>
          ))}
        </div>

        <select
          aria-label="Filter by warehouse"
          value={warehouseFilter}
          onChange={(e) => {
            setWarehouseFilter(e.target.value);
            setPage(0);
          }}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
        >
          <option value="">All Warehouses</option>
          {warehousesQuery.data?.content.map((w) => (
            <option key={w.id} value={w.id}>
              {w.code} — {w.name}
            </option>
          ))}
        </select>
      </div>

      <Card>
        {(tab === 'balances' || tab === 'low-stock') && (() => {
          const q = tab === 'balances' ? balancesQuery : lowStockQuery;
          if (q.isLoading) {
            return <LoadingState />;
          }
          if (!q.data || q.data.content.length === 0) {
            return (
              <EmptyState
                title={tab === 'low-stock' ? 'No low-stock items' : 'No inventory balances yet'}
              />
            );
          }
          return (
            <>
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                    <tr>
                      <th className="px-4 py-3">SKU</th>
                      <th className="px-4 py-3">Product</th>
                      <th className="px-4 py-3">Warehouse</th>
                      <th className="px-4 py-3 text-right">On-Hand</th>
                      <th className="px-4 py-3 text-right">Reserved</th>
                      <th className="px-4 py-3 text-right">Available</th>
                      <th className="px-4 py-3 text-right">Reorder</th>
                      <th className="px-4 py-3">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {q.data.content.map((b) => (
                      <tr key={b.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 font-mono text-xs font-medium">{b.productSku}</td>
                        <td className="px-4 py-3 font-medium text-slate-900">{b.productName}</td>
                        <td className="px-4 py-3 text-slate-600">{b.warehouseCode}</td>
                        <td className="px-4 py-3 text-right">{formatNumber(b.onHandQty)}</td>
                        <td className="px-4 py-3 text-right text-amber-700">
                          {formatNumber(b.reservedQty)}
                        </td>
                        <td className="px-4 py-3 text-right font-semibold text-slate-900">
                          {formatNumber(b.availableQty)}
                        </td>
                        <td className="px-4 py-3 text-right text-slate-500">
                          {formatNumber(b.reorderLevel)}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            status={
                              b.availableQty <= 0
                                ? 'OUT_OF_STOCK'
                                : b.lowStock
                                  ? 'LOW_STOCK'
                                  : 'ACTIVE'
                            }
                          />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <Pagination
                page={q.data.page}
                totalPages={q.data.totalPages}
                totalElements={q.data.totalElements}
                onPageChange={setPage}
              />
            </>
          );
        })()}

        {tab === 'movements' && (
          movementsQuery.isLoading ? (
            <LoadingState />
          ) : !movementsQuery.data || movementsQuery.data.content.length === 0 ? (
            <EmptyState title="No stock movements recorded" />
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                    <tr>
                      <th className="px-4 py-3">ID</th>
                      <th className="px-4 py-3">Product</th>
                      <th className="px-4 py-3">Warehouse</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3 text-right">Qty</th>
                      <th className="px-4 py-3 text-right">Prev → New</th>
                      <th className="px-4 py-3">Reason</th>
                      <th className="px-4 py-3">Time</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {movementsQuery.data.content.map((m) => (
                      <tr key={m.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 text-xs text-slate-500">#{m.id}</td>
                        <td className="px-4 py-3 font-mono text-xs font-medium">{m.productSku}</td>
                        <td className="px-4 py-3 text-slate-600">{m.warehouseCode}</td>
                        <td className="px-4 py-3">
                          <StatusBadge status={m.movementType} />
                        </td>
                        <td className="px-4 py-3 text-right font-medium">{m.quantity}</td>
                        <td className="px-4 py-3 text-right text-slate-600">
                          {m.previousOnHandQty} → {m.newOnHandQty}
                        </td>
                        <td className="px-4 py-3 text-slate-600">{m.reason}</td>
                        <td className="px-4 py-3 text-xs text-slate-500">
                          {formatDateTime(m.createdAt)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <Pagination
                page={movementsQuery.data.page}
                totalPages={movementsQuery.data.totalPages}
                totalElements={movementsQuery.data.totalElements}
                onPageChange={setPage}
              />
            </>
          )
        )}

        {tab === 'reservations' && (
          reservationsQuery.isLoading ? (
            <LoadingState />
          ) : !reservationsQuery.data || reservationsQuery.data.content.length === 0 ? (
            <EmptyState title="No stock reservations found" />
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                    <tr>
                      <th className="px-4 py-3">Sales Order</th>
                      <th className="px-4 py-3">Product</th>
                      <th className="px-4 py-3">Warehouse</th>
                      <th className="px-4 py-3 text-right">Reserved</th>
                      <th className="px-4 py-3 text-right">Fulfilled</th>
                      <th className="px-4 py-3 text-right">Outstanding</th>
                      <th className="px-4 py-3">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {reservationsQuery.data.content.map((r) => (
                      <tr key={r.id} className="hover:bg-slate-50">
                        <td className="px-4 py-3 font-mono text-xs font-medium">
                          {r.salesOrderNumber}
                        </td>
                        <td className="px-4 py-3 font-medium text-slate-900">{r.productSku}</td>
                        <td className="px-4 py-3 text-slate-600">{r.warehouseCode}</td>
                        <td className="px-4 py-3 text-right">{r.reservedQty}</td>
                        <td className="px-4 py-3 text-right">{r.fulfilledQty}</td>
                        <td className="px-4 py-3 text-right font-semibold">{r.outstandingQty}</td>
                        <td className="px-4 py-3">
                          <StatusBadge status={r.status} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <Pagination
                page={reservationsQuery.data.page}
                totalPages={reservationsQuery.data.totalPages}
                totalElements={reservationsQuery.data.totalElements}
                onPageChange={setPage}
              />
            </>
          )
        )}
      </Card>

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title="Adjust Stock">
        <ErrorBanner error={error} />
        <form
          onSubmit={handleSubmit((values) => setPendingAdjustment(values))}
          className="space-y-4"
        >
          <div>
            <label htmlFor="adj-prod" className="mb-1 block text-sm font-medium text-slate-700">
              Product
            </label>
            <select
              id="adj-prod"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('productId')}
            >
              <option value={0}>Select product...</option>
              {productsQuery.data?.content.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.sku} — {p.name}
                </option>
              ))}
            </select>
            {errors.productId && (
              <p className="mt-1 text-xs text-rose-600">{errors.productId.message}</p>
            )}
          </div>
          <div>
            <label htmlFor="adj-wh" className="mb-1 block text-sm font-medium text-slate-700">
              Warehouse
            </label>
            <select
              id="adj-wh"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('warehouseId')}
            >
              <option value={0}>Select warehouse...</option>
              {warehousesQuery.data?.content
                .filter((w) => w.active)
                .map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.code} — {w.name}
                  </option>
                ))}
            </select>
            {errors.warehouseId && (
              <p className="mt-1 text-xs text-rose-600">{errors.warehouseId.message}</p>
            )}
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label htmlFor="adj-type" className="mb-1 block text-sm font-medium text-slate-700">
                Movement Type
              </label>
              <select
                id="adj-type"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                {...register('movementType')}
              >
                <option value="INITIAL_STOCK">Initial Stock</option>
                <option value="ADJUSTMENT_IN">Adjustment In (+)</option>
                <option value="ADJUSTMENT_OUT">Adjustment Out (−)</option>
              </select>
            </div>
            <div>
              <label htmlFor="adj-qty" className="mb-1 block text-sm font-medium text-slate-700">
                Quantity
              </label>
              <input
                id="adj-qty"
                type="number"
                min={1}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                {...register('quantity')}
              />
              {errors.quantity && (
                <p className="mt-1 text-xs text-rose-600">{errors.quantity.message}</p>
              )}
            </div>
          </div>
          <div>
            <label htmlFor="adj-reason" className="mb-1 block text-sm font-medium text-slate-700">
              Reason
            </label>
            <input
              id="adj-reason"
              placeholder="e.g., Cycle count correction"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('reason')}
            />
            {errors.reason && (
              <p className="mt-1 text-xs text-rose-600">{errors.reason.message}</p>
            )}
          </div>
          <div>
            <label htmlFor="adj-ref" className="mb-1 block text-sm font-medium text-slate-700">
              Reference Number (optional)
            </label>
            <input
              id="adj-ref"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('referenceNumber')}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit">Review &amp; Confirm</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(pendingAdjustment)}
        title="Confirm Stock Adjustment"
        description={
          pendingAdjustment
            ? `Apply ${pendingAdjustment.movementType.replaceAll('_', ' ')} of ${pendingAdjustment.quantity} unit(s) with reason "${pendingAdjustment.reason}"?`
            : ''
        }
        confirmLabel="Apply Adjustment"
        loading={adjustMutation.isPending}
        onCancel={() => setPendingAdjustment(null)}
        onConfirm={() => {
          if (pendingAdjustment) {
            adjustMutation.mutate(pendingAdjustment);
          }
        }}
      />
    </div>
  );
}
