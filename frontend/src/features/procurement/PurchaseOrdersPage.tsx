import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import {
  goodsReceiptApi,
  productApi,
  purchaseOrderApi,
  supplierApi,
  warehouseApi,
} from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { formatCurrency, formatDate, todayIsoDate } from '../../lib/utils/format';
import type { PurchaseOrderResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

export function PurchaseOrdersPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.procurementWrite);
  const canApprove = hasRole(PERMISSIONS.procurementApprove);
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [selectedPo, setSelectedPo] = useState<PurchaseOrderResponse | null>(null);
  const [receivePo, setReceivePo] = useState<PurchaseOrderResponse | null>(null);
  const [rejectPo, setRejectPo] = useState<PurchaseOrderResponse | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  // Create PO state
  const [poNumber, setPoNumber] = useState('');
  const [supplierId, setSupplierId] = useState(0);
  const [warehouseId, setWarehouseId] = useState(0);
  const [productId, setProductId] = useState(0);
  const [orderedQty, setOrderedQty] = useState(10);
  const [unitPrice, setUnitPrice] = useState(10);
  const [taxRate, setTaxRate] = useState(0);

  // Goods receipt state
  const [receiptNumber, setReceiptNumber] = useState('');
  const [receiveQtyMap, setReceiveQtyMap] = useState<Record<number, number>>({});

  const listQuery = useQuery({
    queryKey: ['purchase-orders', page],
    queryFn: () => purchaseOrderApi.list({ page, size: 15 }),
  });
  const suppliersQuery = useQuery({
    queryKey: ['suppliers', 'select'],
    queryFn: () => supplierApi.list({ active: true, page: 0, size: 100 }),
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
    queryClient.invalidateQueries({ queryKey: ['purchase-orders'] });
    queryClient.invalidateQueries({ queryKey: ['inventory'] });
    queryClient.invalidateQueries({ queryKey: ['analytics'] });
  };

  const createMutation = useMutation({
    mutationFn: () =>
      purchaseOrderApi.create({
        poNumber,
        supplierId,
        warehouseId,
        orderDate: todayIsoDate(),
        items: [{ productId, orderedQty, unitPrice, taxRate }],
      }),
    onSuccess: (po) => {
      invalidate();
      setCreateOpen(false);
      setError(null);
      setFeedback(`Purchase order ${po.poNumber} created as DRAFT (inventory unchanged).`);
    },
    onError: (err) => setError(err),
  });

  const actionMutation = useMutation({
    mutationFn: ({ action, id, reason }: { action: 'submit' | 'approve' | 'reject' | 'cancel'; id: number; reason?: string }) => {
      if (action === 'submit') return purchaseOrderApi.submit(id);
      if (action === 'approve') return purchaseOrderApi.approve(id);
      if (action === 'reject') return purchaseOrderApi.reject(id, reason || 'Rejected');
      return purchaseOrderApi.cancel(id, reason);
    },
    onSuccess: (po) => {
      invalidate();
      setSelectedPo(po);
      setRejectPo(null);
      setRejectReason('');
      setError(null);
      setFeedback(`Purchase order ${po.poNumber} is now ${po.status}.`);
    },
    onError: (err) => setError(err),
  });

  const receiptMutation = useMutation({
    mutationFn: () => {
      if (!receivePo) throw new Error('No PO selected');
      const items = receivePo.items
        .map((item) => ({
          productId: item.productId,
          receivedQty: receiveQtyMap[item.productId] ?? 0,
        }))
        .filter((i) => i.receivedQty > 0);
      return goodsReceiptApi.create({
        receiptNumber,
        purchaseOrderId: receivePo.id,
        receivedDate: todayIsoDate(),
        idempotencyKey: receiptNumber,
        items,
      });
    },
    onSuccess: (gr) => {
      invalidate();
      setReceivePo(null);
      setSelectedPo(null);
      setError(null);
      setFeedback(`Goods receipt ${gr.receiptNumber} recorded and inventory updated.`);
    },
    onError: (err) => setError(err),
  });

  const openReceive = (po: PurchaseOrderResponse) => {
    const initial: Record<number, number> = {};
    po.items.forEach((item) => {
      initial[item.productId] = item.outstandingQty;
    });
    setReceiveQtyMap(initial);
    setReceiptNumber(`GR-${po.poNumber}-${Date.now().toString().slice(-4)}`);
    setError(null);
    setReceivePo(po);
  };

  return (
    <div>
      <PageHeader
        title="Purchase Orders"
        subtitle="Creating or approving a PO does not increase stock. Inventory increases only upon confirmed goods receipt."
        actions={
          canWrite && (
            <Button
              onClick={() => {
                setPoNumber(`PO-${Date.now().toString().slice(-6)}`);
                setError(null);
                setCreateOpen(true);
              }}
            >
              <Plus className="h-4 w-4" />
              New Purchase Order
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
          <EmptyState title="No purchase orders yet" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">PO Number</th>
                    <th className="px-4 py-3">Supplier</th>
                    <th className="px-4 py-3">Warehouse</th>
                    <th className="px-4 py-3">Order Date</th>
                    <th className="px-4 py-3 text-right">Total</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((po) => (
                    <tr key={po.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs font-medium">{po.poNumber}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{po.supplierName}</td>
                      <td className="px-4 py-3 text-slate-600">{po.warehouseCode}</td>
                      <td className="px-4 py-3 text-slate-600">{formatDate(po.orderDate)}</td>
                      <td className="px-4 py-3 text-right font-medium">
                        {formatCurrency(po.totalAmount)}
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={po.status} />
                      </td>
                      <td className="px-4 py-3 text-right space-x-1 whitespace-nowrap">
                        <Button variant="secondary" size="sm" onClick={() => setSelectedPo(po)}>
                          Details
                        </Button>
                        {canWrite && po.status === 'DRAFT' && (
                          <Button
                            size="sm"
                            loading={actionMutation.isPending}
                            onClick={() => actionMutation.mutate({ action: 'submit', id: po.id })}
                          >
                            Submit
                          </Button>
                        )}
                        {canApprove && po.status === 'PENDING_APPROVAL' && (
                          <>
                            <Button
                              size="sm"
                              loading={actionMutation.isPending}
                              onClick={() => actionMutation.mutate({ action: 'approve', id: po.id })}
                            >
                              Approve
                            </Button>
                            <Button
                              variant="danger"
                              size="sm"
                              onClick={() => setRejectPo(po)}
                            >
                              Reject
                            </Button>
                          </>
                        )}
                        {canWrite &&
                          (po.status === 'APPROVED' || po.status === 'PARTIALLY_RECEIVED') && (
                            <Button size="sm" onClick={() => openReceive(po)}>
                              Receive Goods
                            </Button>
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

      {/* Create PO Modal */}
      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create Purchase Order" size="lg">
        <ErrorBanner error={error} />
        <form
          onSubmit={(e) => {
            e.preventDefault();
            createMutation.mutate();
          }}
          className="grid grid-cols-1 gap-4 sm:grid-cols-2"
        >
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">PO Number</label>
            <input
              required
              value={poNumber}
              onChange={(e) => setPoNumber(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Supplier</label>
            <select
              required
              value={supplierId}
              onChange={(e) => setSupplierId(Number(e.target.value))}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value={0}>Select supplier...</option>
              {suppliersQuery.data?.content.map((s) => (
                <option key={s.id} value={s.id}>{s.code} — {s.companyName}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Warehouse</label>
            <select
              required
              value={warehouseId}
              onChange={(e) => setWarehouseId(Number(e.target.value))}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value={0}>Select warehouse...</option>
              {warehousesQuery.data?.content.map((w) => (
                <option key={w.id} value={w.id}>{w.code} — {w.name}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Product</label>
            <select
              required
              value={productId}
              onChange={(e) => setProductId(Number(e.target.value))}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            >
              <option value={0}>Select product...</option>
              {productsQuery.data?.content.map((p) => (
                <option key={p.id} value={p.id}>{p.sku} — {p.name}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Ordered Quantity</label>
            <input type="number" min={1} required value={orderedQty} onChange={(e) => setOrderedQty(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Unit Price</label>
            <input type="number" step="0.01" min={0} required value={unitPrice} onChange={(e) => setUnitPrice(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Tax Rate (%)</label>
            <input type="number" step="0.01" min={0} max={100} value={taxRate} onChange={(e) => setTaxRate(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2 sm:col-span-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button type="submit" loading={createMutation.isPending}>Create PO</Button>
          </div>
        </form>
      </Modal>

      {/* Details Modal */}
      <Modal open={Boolean(selectedPo)} onClose={() => setSelectedPo(null)} title={`PO ${selectedPo?.poNumber ?? ''}`} size="lg">
        {selectedPo && (
          <div className="space-y-4 text-sm">
            <div className="flex items-center justify-between">
              <span className="text-slate-600">{selectedPo.supplierName} → {selectedPo.warehouseCode}</span>
              <StatusBadge status={selectedPo.status} />
            </div>
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-3 py-2">SKU</th>
                  <th className="px-3 py-2 text-right">Ordered</th>
                  <th className="px-3 py-2 text-right">Received</th>
                  <th className="px-3 py-2 text-right">Outstanding</th>
                  <th className="px-3 py-2 text-right">Line Total</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {selectedPo.items.map((item) => (
                  <tr key={item.id}>
                    <td className="px-3 py-2 font-mono text-xs">{item.productSku}</td>
                    <td className="px-3 py-2 text-right">{item.orderedQty}</td>
                    <td className="px-3 py-2 text-right">{item.receivedQty}</td>
                    <td className="px-3 py-2 text-right font-semibold">{item.outstandingQty}</td>
                    <td className="px-3 py-2 text-right">{formatCurrency(item.lineTotal)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="text-right font-semibold text-slate-900">
              Total: {formatCurrency(selectedPo.totalAmount)}
            </div>
          </div>
        )}
      </Modal>

      {/* Goods Receipt Modal */}
      <Modal open={Boolean(receivePo)} onClose={() => setReceivePo(null)} title={`Receive Goods — ${receivePo?.poNumber ?? ''}`}>
        <ErrorBanner error={error} />
        {receivePo && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              receiptMutation.mutate();
            }}
            className="space-y-4"
          >
            <div>
              <label className="mb-1 block text-sm font-medium text-slate-700">Receipt Number</label>
              <input required value={receiptNumber} onChange={(e) => setReceiptNumber(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
            </div>
            {receivePo.items.map((item) => (
              <div key={item.id} className="flex items-center justify-between gap-4 rounded-lg border border-slate-200 p-3">
                <div>
                  <p className="text-sm font-medium">{item.productSku}</p>
                  <p className="text-xs text-slate-500">Outstanding: {item.outstandingQty}</p>
                </div>
                <input
                  type="number"
                  min={0}
                  max={item.outstandingQty}
                  value={receiveQtyMap[item.productId] ?? 0}
                  onChange={(e) =>
                    setReceiveQtyMap((prev) => ({
                      ...prev,
                      [item.productId]: Number(e.target.value),
                    }))
                  }
                  className="w-24 rounded-lg border border-slate-300 px-2 py-1 text-right text-sm"
                />
              </div>
            ))}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="secondary" onClick={() => setReceivePo(null)}>Cancel</Button>
              <Button type="submit" loading={receiptMutation.isPending}>Confirm Receipt</Button>
            </div>
          </form>
        )}
      </Modal>

      {/* Reject PO Modal */}
      <Modal open={Boolean(rejectPo)} onClose={() => setRejectPo(null)} title={`Reject PO ${rejectPo?.poNumber ?? ''}`}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (rejectPo) {
              actionMutation.mutate({ action: 'reject', id: rejectPo.id, reason: rejectReason });
            }
          }}
          className="space-y-4"
        >
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Rejection Reason</label>
            <textarea required rows={3} value={rejectReason} onChange={(e) => setRejectReason(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setRejectPo(null)}>Cancel</Button>
            <Button type="submit" variant="danger" loading={actionMutation.isPending}>Reject PO</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
