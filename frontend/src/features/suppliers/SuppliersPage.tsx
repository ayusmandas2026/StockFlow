import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Search } from 'lucide-react';
import { supplierApi } from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import type { SupplierResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

const supplierSchema = z.object({
  code: z.string().trim().min(2).max(50),
  companyName: z.string().trim().min(2).max(200),
  contactPerson: z.string().max(150).optional(),
  email: z.string().trim().email('Valid email is required'),
  phone: z.string().max(50).optional(),
  city: z.string().max(100).optional(),
  paymentTerms: z.string().max(150).optional(),
  active: z.boolean().default(true),
});

type SupplierForm = z.infer<typeof supplierSchema>;

export function SuppliersPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.suppliersWrite);
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<SupplierResponse | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const listQuery = useQuery({
    queryKey: ['suppliers', page, search],
    queryFn: () => supplierApi.list({ search: search || undefined, page, size: 15 }),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<SupplierForm>({
    resolver: zodResolver(supplierSchema),
    defaultValues: { code: '', companyName: '', contactPerson: '', email: '', phone: '', city: '', paymentTerms: '', active: true },
  });

  const saveMutation = useMutation({
    mutationFn: (values: SupplierForm) =>
      editing ? supplierApi.update(editing.id, values) : supplierApi.create(values),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['suppliers'] });
      setModalOpen(false);
      setEditing(null);
      setError(null);
      setFeedback(editing ? 'Supplier updated.' : 'Supplier created.');
    },
    onError: (err) => setError(err),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      supplierApi.updateStatus(id, active),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['suppliers'] });
      setFeedback('Supplier status updated.');
    },
    onError: (err) => setError(err),
  });

  const openCreate = () => {
    setEditing(null);
    setError(null);
    reset({ code: '', companyName: '', contactPerson: '', email: '', phone: '', city: '', paymentTerms: 'Net 30', active: true });
    setModalOpen(true);
  };

  const openEdit = (s: SupplierResponse) => {
    setEditing(s);
    setError(null);
    reset({
      code: s.code,
      companyName: s.companyName,
      contactPerson: s.contactPerson ?? '',
      email: s.email,
      phone: s.phone ?? '',
      city: s.city ?? '',
      paymentTerms: s.paymentTerms ?? '',
      active: s.active,
    });
    setModalOpen(true);
  };

  return (
    <div>
      <PageHeader
        title="Suppliers"
        subtitle="Manage vendor directory and procurement status."
        actions={
          canWrite && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              New Supplier
            </Button>
          )
        }
      />

      <SuccessBanner message={feedback} />
      <ErrorBanner error={listQuery.error || error} />

      <Card className="mb-4 p-4">
        <div className="relative max-w-md">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            type="text"
            placeholder="Search by supplier name or code..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm"
          />
        </div>
      </Card>

      <Card>
        {listQuery.isLoading ? (
          <LoadingState />
        ) : !listQuery.data || listQuery.data.content.length === 0 ? (
          <EmptyState title="No suppliers found" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Code</th>
                    <th className="px-4 py-3">Company</th>
                    <th className="px-4 py-3">Email</th>
                    <th className="px-4 py-3">Terms</th>
                    <th className="px-4 py-3">Status</th>
                    {canWrite && <th className="px-4 py-3 text-right">Actions</th>}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((s) => (
                    <tr key={s.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs font-medium">{s.code}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{s.companyName}</td>
                      <td className="px-4 py-3 text-slate-600">{s.email}</td>
                      <td className="px-4 py-3 text-slate-600">{s.paymentTerms || '—'}</td>
                      <td className="px-4 py-3">
                        <StatusBadge status={s.active ? 'ACTIVE' : 'INACTIVE'} />
                      </td>
                      {canWrite && (
                        <td className="px-4 py-3 text-right space-x-2">
                          <Button variant="secondary" size="sm" onClick={() => openEdit(s)}>
                            Edit
                          </Button>
                          <Button
                            variant="ghost"
                            size="sm"
                            loading={toggleMutation.isPending}
                            onClick={() => toggleMutation.mutate({ id: s.id, active: !s.active })}
                          >
                            {s.active ? 'Deactivate' : 'Activate'}
                          </Button>
                        </td>
                      )}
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

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Supplier' : 'Create Supplier'}>
        <ErrorBanner error={error} />
        <form onSubmit={handleSubmit((values) => saveMutation.mutate(values))} className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="sup-code" className="mb-1 block text-sm font-medium text-slate-700">Code</label>
            <input id="sup-code" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('code')} />
            {errors.code && <p className="mt-1 text-xs text-rose-600">{errors.code.message}</p>}
          </div>
          <div>
            <label htmlFor="sup-name" className="mb-1 block text-sm font-medium text-slate-700">Company Name</label>
            <input id="sup-name" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('companyName')} />
            {errors.companyName && <p className="mt-1 text-xs text-rose-600">{errors.companyName.message}</p>}
          </div>
          <div>
            <label htmlFor="sup-email" className="mb-1 block text-sm font-medium text-slate-700">Email</label>
            <input id="sup-email" type="email" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('email')} />
            {errors.email && <p className="mt-1 text-xs text-rose-600">{errors.email.message}</p>}
          </div>
          <div>
            <label htmlFor="sup-phone" className="mb-1 block text-sm font-medium text-slate-700">Phone</label>
            <input id="sup-phone" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('phone')} />
          </div>
          <div>
            <label htmlFor="sup-contact" className="mb-1 block text-sm font-medium text-slate-700">Contact Person</label>
            <input id="sup-contact" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('contactPerson')} />
          </div>
          <div>
            <label htmlFor="sup-terms" className="mb-1 block text-sm font-medium text-slate-700">Payment Terms</label>
            <input id="sup-terms" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('paymentTerms')} />
          </div>
          <div className="flex justify-end gap-2 sm:col-span-2">
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit" loading={saveMutation.isPending}>{editing ? 'Save Changes' : 'Create Supplier'}</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
