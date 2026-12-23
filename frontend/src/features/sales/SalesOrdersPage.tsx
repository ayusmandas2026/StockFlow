import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import {
  customerApi,
  productApi,
  salesOrderApi,
  warehouseApi,
} from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { formatCurrency, formatDate, todayIsoDate } from '../../lib/utils/format';
import type { SalesOrderResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

export function SalesOrdersPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.salesWrite);
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedSo, setSelectedSo] = useState<SalesOrderResponse | null>(null);
  const [fulfilSo, setFulfilSo] = useState<SalesOrderResponse | null>(null);
  const [cancelSo, setCancelSo] = useState<SalesOrderResponse | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const [soNumber, setSoNumber] = useState('');
  const [customerId, setCustomerId] = useState(0);
  const [warehouseId, setWarehouseId] = useState(0);
  const [productId, setProductId] = useState(0);
  const [orderedQty, setOrderedQty] = useState(1);
  const [unitSellingPrice, setUnitSellingPrice] = useState(25);
  const [discountAmount, setDiscountAmount] = useState(0);
  const [taxRate, setTaxRate] = useState(0);
  const [fulfilQtyMap, setFulfilQtyMap] = useState<Record<number, number>>({});

  const listQuery = useQuery({
    queryKey: ['sales-orders', page],
    queryFn: () => salesOrderApi.list({ page, size: 15 }),
  });
  const customersQuery = useQuery({
    queryKey: ['customers', 'select'],
    queryFn: () => customerApi.list({ active: true, page: 0, size: 100 }),
    enabled: createOpen,
  });
  const warehousesQuery = useQuery({
    queryKey: ['warehouses', 'select'],
    queryFn: () => warehouseApi.list({ active: true, page: 0, size: 100 }),
    enabled: createOpen,
  });
  const productsQuery = useQuery({
    queryKey: ['products', 'select'],
    queryFn: () => productApi.list({ active: true, page: 0, size: 100 }),
    enabled: createOpen,
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['sales-orders'] });
    queryClient.invalidateQueries({ queryKey: ['inventory'] });
    queryClient.invalidateQueries({ queryKey: ['analytics'] });
  };

  const createMutation = useMutation({
    mutationFn: () =>
      salesOrderApi.create({
        soNumber,
        customerId,
        warehouseId,
        orderDate: todayIsoDate(),
        items: [{ productId, orderedQty, unitSellingPrice, discountAmount, taxRate }],
      }),
    onSuccess: (so) => {
      invalidate();
      setCreateOpen(false);
      setError(null);
      setFeedback(`Sales order ${so.soNumber} created as DRAFT.`);
    },
    onError: (err) => setError(err),
  });

  const actionMutation = useMutation({
    mutationFn: ({ action, id }: { action: 'submit' | 'confirm' | 'cancel'; id: number }) => {
      if (action === 'submit') return salesOrderApi.submit(id);
      if (action === 'confirm') return salesOrderApi.confirm(id);
      return salesOrderApi.cancel(id, 'Cancelled from UI');
    },
    onSuccess: (so) => {
      invalidate();
      setSelectedSo(so);
      setCancelSo(null);
      setError(null);
      setFeedback(
        so.status === 'CONFIRMED'
          ? `Sales order ${so.soNumber} confirmed — stock reserved (on-hand unchanged).`
          : `Sales order ${so.soNumber} is now ${so.status}.`,
      );
    },
    onError: (err) => {
      setCancelSo(null);
      setError(err);
    },
  });

  const fulfilMutation = useMutation({
    mutationFn: () => {
      if (!fulfilSo) throw new Error('No sales order selected');
      const items = fulfilSo.items
        .map((item) => ({
          productId: item.productId,
          quantity: fulfilQtyMap[item.productId] ?? 0,
        }))
        .filter((i) => i.quantity > 0);
      return salesOrderApi.fulfil(fulfilSo.id, {
        fulfilmentDate: todayIsoDate(),
        idempotencyKey: `ui-ful-${fulfilSo.id}-${Date.now()}`,
        items,
      });
    },
    onSuccess: (so) => {
      invalidate();
      setFulfilSo(null);
      setSelectedSo(so);
      setError(null);
      setFeedback(`Fulfilment recorded for ${so.soNumber}. Status: ${so.status}.`);
    },
    onError: (err) => setError(err),
  });

  const openFulfil = (so: SalesOrderResponse) => {
    const map: Record<number, number> = {};
    so.items.forEach((item) => {
      map[item.productId] = item.remainingToFulfilQty;
    });
    setFulfilQtyMap(map);
    setError(null);
    setFulfilSo(so);
  };

  return (
    <div>
      <PageHeader
        title="Sales Orders"
        subtitle="Confirming an order reserves stock without reducing on-hand. Fulfilment deducts both on-hand and reserved."
        actions={
          canWrite && (
            <Button
              onClick={() => {
                setSoNumber(`SO-${Date.now().toString().slice(-6)}`);
                setError(null);
                setCreateOpen(true);
              }}
            >
              <Plus className="h-4 w-4" />
              New Sales Order
            </Button>
          )
        }
      />

      <SuccessBanner message={feedback} />
      <ErrorBanner error={listQuery.error || error} />

      <Card>
        {listQuery.isLoading ? (
          <LoadingState />
        ) : !listQuery.data || listQuery.data.content.length === 0 ? (
          <EmptyState title="No sales orders yet" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Order #</th>
                    <th className="px-4 py-3">Customer</th>
                    <th className="px-4 py-3">Warehouse</th>
                    <th className="px-4 py-3">Order Date</th>
                    <th className="px-4 py-3 text-right">Total</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((so) => (
                    <tr key={so.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs font-medium">{so.soNumber}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{so.customerName}</td>
                      <td className="px-4 py-3 text-slate-600">{so.warehouseCode}</td>
                      <td className="px-4 py-3 text-slate-600">{formatDate(so.orderDate)}</td>
                      <td className="px-4 py-3 text-right font-medium">{formatCurrency(so.totalAmount)}</td>
                      <td className="px-4 py-3"><StatusBadge status={so.status} /></td>
                      <td className="px-4 py-3 text-right space-x-1 whitespace-nowrap">
                        <Button variant="secondary" size="sm" onClick={() => setSelectedSo(so)}>Details</Button>
                        {canWrite && so.status === 'DRAFT' && (
                          <Button size="sm" loading={actionMutation.isPending} onClick={() => actionMutation.mutate({ action: 'submit', id: so.id })}>
                            Submit
                          </Button>
                        )}
                        {canWrite && so.status === 'PENDING_CONFIRMATION' && (
                          <Button size="sm" loading={actionMutation.isPending} onClick={() => actionMutation.mutate({ action: 'confirm', id: so.id })}>
                            Confirm &amp; Reserve
                          </Button>
                        )}
                        {canWrite && (so.status === 'CONFIRMED' || so.status === 'PARTIALLY_FULFILLED') && (
                          <Button size="sm" onClick={() => openFulfil(so)}>Fulfil</Button>
                        )}
                        {canWrite && so.status !== 'FULFILLED' && so.status !== 'CANCELLED' && (
                          <Button variant="danger" size="sm" onClick={() => setCancelSo(so)}>Cancel</Button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={listQuery.data.page}
              totalPages={listQuery.data.totalPages}
              totalElements={listQuery.data.totalElements}
              onPageChange={setPage}
            />
          </>
        )}
      </Card>

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create Sales Order" size="lg">
        <ErrorBanner error={error} />
        <form onSubmit={(e) => { e.preventDefault(); createMutation.mutate(); }} className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Order Number</label>
            <input required value={soNumber} onChange={(e) => setSoNumber(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Customer</label>
            <select required value={customerId} onChange={(e) => setCustomerId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value={0}>Select customer...</option>
              {customersQuery.data?.content.map((c) => <option key={c.id} value={c.id}>{c.code} — {c.name}</option>)}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Warehouse</label>
            <select required value={warehouseId} onChange={(e) => setWarehouseId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value={0}>Select warehouse...</option>
              {warehousesQuery.data?.content.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Product</label>
            <select required value={productId} onChange={(e) => setProductId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value={0}>Select product...</option>
              {productsQuery.data?.content.map((p) => <option key={p.id} value={p.id}>{p.sku} — {p.name}</option>)}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Quantity</label>
            <input type="number" min={1} required value={orderedQty} onChange={(e) => setOrderedQty(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Unit Selling Price</label>
            <input type="number" step="0.01" min={0} required value={unitSellingPrice} onChange={(e) => setUnitSellingPrice(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Discount</label>
            <input type="number" step="0.01" min={0} value={discountAmount} onChange={(e) => setDiscountAmount(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Tax Rate (%)</label>
            <input type="number" step="0.01" min={0} max={100} value={taxRate} onChange={(e) => setTaxRate(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2 sm:col-span-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button type="submit" loading={createMutation.isPending}>Create Sales Order</Button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(selectedSo)} onClose={() => setSelectedSo(null)} title={`Order ${selectedSo?.soNumber ?? ''}`} size="lg">
        {selectedSo && (
          <div className="space-y-4 text-sm">
            <div className="flex items-center justify-between">
              <span className="text-slate-600">{selectedSo.customerName} ({selectedSo.warehouseCode})</span>
              <StatusBadge status={selectedSo.status} />
            </div>
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-3 py-2">SKU</th>
                  <th className="px-3 py-2 text-right">Ordered</th>
                  <th className="px-3 py-2 text-right">Reserved</th>
                  <th className="px-3 py-2 text-right">Fulfilled</th>
                  <th className="px-3 py-2 text-right">Line Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {selectedSo.items.map((item) => (
                  <tr key={item.id}>
                    <td className="px-3 py-2 font-mono text-xs">{item.productSku}</td>
                    <td className="px-3 py-2 text-right">{item.orderedQty}</td>
                    <td className="px-3 py-2 text-right text-amber-700">{item.reservedQty}</td>
                    <td className="px-3 py-2 text-right font-semibold">{item.fulfilledQty}</td>
                    <td className="px-3 py-2 text-right">{formatCurrency(item.lineTotal)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="text-right font-semibold">Total: {formatCurrency(selectedSo.totalAmount)}</div>
          </div>
        )}
      </Modal>

      <Modal open={Boolean(fulfilSo)} onClose={() => setFulfilSo(null)} title={`Fulfil Order ${fulfilSo?.soNumber ?? ''}`}>
        <ErrorBanner error={error} />
        {fulfilSo && (
          <form onSubmit={(e) => { e.preventDefault(); fulfilMutation.mutate(); }} className="space-y-4">
            {fulfilSo.items.map((item) => (
              <div key={item.id} className="flex items-center justify-between gap-4 rounded-lg border border-slate-200 p-3">
                <div>
                  <p className="text-sm font-medium">{item.productSku}</p>
                  <p className="text-xs text-slate-500">Remaining to fulfil: {item.remainingToFulfilQty}</p>
                </div>
                <input
                  type="number"
                  min={0}
                  max={item.remainingToFulfilQty}
                  value={fulfilQtyMap[item.productId] ?? 0}
                  onChange={(e) => setFulfilQtyMap((prev) => ({ ...prev, [item.productId]: Number(e.target.value) }))}
                  className="w-24 rounded-lg border border-slate-300 px-2 py-1 text-right text-sm"
                />
              </div>
            ))}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="secondary" onClick={() => setFulfilSo(null)}>Cancel</Button>
              <Button type="submit" loading={fulfilMutation.isPending}>Confirm Fulfilment</Button>
            </div>
          </form>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(cancelSo)}
        title="Cancel Sales Order"
        description={`Cancel sales order ${cancelSo?.soNumber}? Any unfulfilled stock reservations will be released; already fulfilled units remain deducted.`}
        confirmLabel="Cancel Order"
        variant="danger"
        loading={actionMutation.isPending}
        onCancel={() => setCancelSo(null)}
        onConfirm={() => {
          if (cancelSo) actionMutation.mutate({ action: 'cancel', id: cancelSo.id });
        }}
      />
    </div>
  );
}
