import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { productApi, transferApi, warehouseApi } from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { formatDate, todayIsoDate } from '../../lib/utils/format';
import type { TransferResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

export function TransfersPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.transfersWrite);
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [selected, setSelected] = useState<TransferResponse | null>(null);
  const [confirmAction, setConfirmAction] = useState<{ action: 'dispatch' | 'receive'; transfer: TransferResponse } | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const [transferNumber, setTransferNumber] = useState('');
  const [sourceWarehouseId, setSourceWarehouseId] = useState(0);
  const [destinationWarehouseId, setDestinationWarehouseId] = useState(0);
  const [productId, setProductId] = useState(0);
  const [requestedQty, setRequestedQty] = useState(5);

  const listQuery = useQuery({
    queryKey: ['transfers', page],
    queryFn: () => transferApi.list({ page, size: 15 }),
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
    queryClient.invalidateQueries({ queryKey: ['transfers'] });
    queryClient.invalidateQueries({ queryKey: ['inventory'] });
    queryClient.invalidateQueries({ queryKey: ['analytics'] });
    queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const createMutation = useMutation({
    mutationFn: () =>
      transferApi.create({
        transferNumber,
        sourceWarehouseId,
        destinationWarehouseId,
        transferDate: todayIsoDate(),
        items: [{ productId, requestedQty }],
      }),
    onSuccess: (t) => {
      invalidate();
      setCreateOpen(false);
      setError(null);
      setFeedback(`Transfer ${t.transferNumber} created as DRAFT.`);
    },
    onError: (err) => setError(err),
  });

  const actionMutation = useMutation({
    mutationFn: ({ action, id }: { action: 'submit' | 'approve' | 'dispatch' | 'receive' | 'cancel'; id: number }) => {
      if (action === 'submit') return transferApi.submit(id);
      if (action === 'approve') return transferApi.approve(id);
      if (action === 'dispatch') return transferApi.dispatch(id, { actionDate: todayIsoDate() });
      if (action === 'receive') return transferApi.receive(id, { actionDate: todayIsoDate() });
      return transferApi.cancel(id, 'Cancelled from UI');
    },
    onSuccess: (t) => {
      invalidate();
      setSelected(t);
      setConfirmAction(null);
      setError(null);
      setFeedback(`Transfer ${t.transferNumber} is now ${t.status}.`);
    },
    onError: (err) => {
      setConfirmAction(null);
      setError(err);
    },
  });

  return (
    <div>
      <PageHeader
        title="Warehouse Transfers"
        subtitle="Dispatched units remain in transit until received at the destination warehouse."
        actions={
          canWrite && (
            <Button
              onClick={() => {
                setTransferNumber(`TR-${Date.now().toString().slice(-6)}`);
                setError(null);
                setCreateOpen(true);
              }}
            >
              <Plus className="h-4 w-4" />
              New Transfer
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
          <EmptyState title="No warehouse transfers yet" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Transfer #</th>
                    <th className="px-4 py-3">Route</th>
                    <th className="px-4 py-3">Date</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((t) => (
                    <tr key={t.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs font-medium">{t.transferNumber}</td>
                      <td className="px-4 py-3 text-slate-700">
                        {t.sourceWarehouseCode} → {t.destinationWarehouseCode}
                      </td>
                      <td className="px-4 py-3 text-slate-600">{formatDate(t.transferDate)}</td>
                      <td className="px-4 py-3"><StatusBadge status={t.status} /></td>
                      <td className="px-4 py-3 text-right space-x-1 whitespace-nowrap">
                        <Button variant="secondary" size="sm" onClick={() => setSelected(t)}>Details</Button>
                        {canWrite && t.status === 'DRAFT' && (
                          <Button size="sm" loading={actionMutation.isPending} onClick={() => actionMutation.mutate({ action: 'submit', id: t.id })}>
                            Submit
                          </Button>
                        )}
                        {canWrite && t.status === 'PENDING_APPROVAL' && (
                          <Button size="sm" loading={actionMutation.isPending} onClick={() => actionMutation.mutate({ action: 'approve', id: t.id })}>
                            Approve
                          </Button>
                        )}
                        {canWrite && t.status === 'APPROVED' && (
                          <Button size="sm" onClick={() => setConfirmAction({ action: 'dispatch', transfer: t })}>
                            Dispatch
                          </Button>
                        )}
                        {canWrite && (t.status === 'IN_TRANSIT' || t.status === 'PARTIALLY_RECEIVED') && (
                          <Button size="sm" onClick={() => setConfirmAction({ action: 'receive', transfer: t })}>
                            Receive All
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

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create Warehouse Transfer">
        <ErrorBanner error={error} />
        <form onSubmit={(e) => { e.preventDefault(); createMutation.mutate(); }} className="space-y-4">
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Transfer Number</label>
            <input required value={transferNumber} onChange={(e) => setTransferNumber(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <label className="mb-1 block text-sm font-medium text-slate-700">Source Warehouse</label>
              <select required value={sourceWarehouseId} onChange={(e) => setSourceWarehouseId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
                <option value={0}>Select...</option>
                {warehousesQuery.data?.content.map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-sm font-medium text-slate-700">Destination Warehouse</label>
              <select required value={destinationWarehouseId} onChange={(e) => setDestinationWarehouseId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
                <option value={0}>Select...</option>
                {warehousesQuery.data?.content.map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}
              </select>
            </div>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Product</label>
            <select required value={productId} onChange={(e) => setProductId(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              <option value={0}>Select product...</option>
              {productsQuery.data?.content.map((p) => <option key={p.id} value={p.id}>{p.sku} — {p.name}</option>)}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Requested Quantity</label>
            <input type="number" min={1} required value={requestedQty} onChange={(e) => setRequestedQty(Number(e.target.value))} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button type="submit" loading={createMutation.isPending}>Create Transfer</Button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(selected)} onClose={() => setSelected(null)} title={`Transfer ${selected?.transferNumber ?? ''}`} size="lg">
        {selected && (
          <div className="space-y-4 text-sm">
            <div className="flex items-center justify-between">
              <span>{selected.sourceWarehouseName} → {selected.destinationWarehouseName}</span>
              <StatusBadge status={selected.status} />
            </div>
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-3 py-2">SKU</th>
                  <th className="px-3 py-2 text-right">Requested</th>
                  <th className="px-3 py-2 text-right">Dispatched</th>
                  <th className="px-3 py-2 text-right">In Transit</th>
                  <th className="px-3 py-2 text-right">Received</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {selected.items.map((item) => (
                  <tr key={item.id}>
                    <td className="px-3 py-2 font-mono text-xs">{item.productSku}</td>
                    <td className="px-3 py-2 text-right">{item.requestedQty}</td>
                    <td className="px-3 py-2 text-right">{item.dispatchedQty}</td>
                    <td className="px-3 py-2 text-right font-semibold text-indigo-700">{item.inTransitQty}</td>
                    <td className="px-3 py-2 text-right">{item.receivedQty}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(confirmAction)}
        title={confirmAction?.action === 'dispatch' ? 'Confirm Dispatch' : 'Confirm Receipt'}
        description={
          confirmAction?.action === 'dispatch'
            ? `Dispatch all requested items for ${confirmAction.transfer.transferNumber}? Source warehouse stock will be reduced immediately.`
            : `Receive all in-transit items for ${confirmAction?.transfer.transferNumber}? Destination warehouse stock will be increased.`
        }
        confirmLabel={confirmAction?.action === 'dispatch' ? 'Dispatch Transfer' : 'Receive Transfer'}
        loading={actionMutation.isPending}
        onCancel={() => setConfirmAction(null)}
        onConfirm={() => {
          if (confirmAction) {
            actionMutation.mutate({ action: confirmAction.action, id: confirmAction.transfer.id });
          }
        }}
      />
    </div>
  );
}
