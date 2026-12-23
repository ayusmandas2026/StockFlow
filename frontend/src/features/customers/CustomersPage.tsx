import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Search } from 'lucide-react';
import { customerApi } from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import type { CustomerResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

const customerSchema = z.object({
  code: z.string().trim().min(2).max(50),
  name: z.string().trim().min(2).max(200),
  customerType: z.enum(['INDIVIDUAL', 'BUSINESS']),
  email: z.string().trim().email('Valid email is required'),
  phone: z.string().max(50).optional(),
  city: z.string().max(100).optional(),
  active: z.boolean().default(true),
});

type CustomerForm = z.infer<typeof customerSchema>;

export function CustomersPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.salesWrite);
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<CustomerResponse | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const listQuery = useQuery({
    queryKey: ['customers', page, search],
    queryFn: () => customerApi.list({ search: search || undefined, page, size: 15 }),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<CustomerForm>({
    resolver: zodResolver(customerSchema),
    defaultValues: { code: '', name: '', customerType: 'BUSINESS', email: '', phone: '', city: '', active: true },
  });

  const saveMutation = useMutation({
    mutationFn: (values: CustomerForm) =>
      editing ? customerApi.update(editing.id, values) : customerApi.create(values),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      setModalOpen(false);
      setEditing(null);
      setError(null);
      setFeedback(editing ? 'Customer updated.' : 'Customer created.');
    },
    onError: (err) => setError(err),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      customerApi.updateStatus(id, active),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['customers'] });
      setFeedback('Customer status updated.');
    },
    onError: (err) => setError(err),
  });

  const openCreate = () => {
    setEditing(null);
    setError(null);
    reset({ code: '', name: '', customerType: 'BUSINESS', email: '', phone: '', city: '', active: true });
    setModalOpen(true);
  };

  const openEdit = (c: CustomerResponse) => {
    setEditing(c);
    setError(null);
    reset({
      code: c.code,
      name: c.name,
      customerType: c.customerType,
      email: c.email,
      phone: c.phone ?? '',
      city: c.city ?? '',
      active: c.active,
    });
    setModalOpen(true);
  };

  return (
    <div>
      <PageHeader
        title="Customers"
        subtitle="Manage individual and business customer accounts."
        actions={
          canWrite && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              New Customer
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
            placeholder="Search by name, code, email or phone..."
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
          <EmptyState title="No customers found" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Code</th>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Type</th>
                    <th className="px-4 py-3">Email</th>
                    <th className="px-4 py-3">Status</th>
                    {canWrite && <th className="px-4 py-3 text-right">Actions</th>}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((c) => (
                    <tr key={c.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs font-medium">{c.code}</td>
                      <td className="px-4 py-3 font-medium text-slate-900">{c.name}</td>
                      <td className="px-4 py-3 text-slate-600">{c.customerType}</td>
                      <td className="px-4 py-3 text-slate-600">{c.email}</td>
                      <td className="px-4 py-3">
                        <StatusBadge status={c.active ? 'ACTIVE' : 'INACTIVE'} />
                      </td>
                      {canWrite && (
                        <td className="px-4 py-3 text-right space-x-2">
                          <Button variant="secondary" size="sm" onClick={() => openEdit(c)}>Edit</Button>
                          <Button
                            variant="ghost"
                            size="sm"
                            loading={toggleMutation.isPending}
                            onClick={() => toggleMutation.mutate({ id: c.id, active: !c.active })}
                          >
                            {c.active ? 'Deactivate' : 'Activate'}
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

      <Modal open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Customer' : 'Create Customer'}>
        <ErrorBanner error={error} />
        <form onSubmit={handleSubmit((values) => saveMutation.mutate(values))} className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label htmlFor="cust-code" className="mb-1 block text-sm font-medium text-slate-700">Code</label>
            <input id="cust-code" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('code')} />
            {errors.code && <p className="mt-1 text-xs text-rose-600">{errors.code.message}</p>}
          </div>
          <div>
            <label htmlFor="cust-name" className="mb-1 block text-sm font-medium text-slate-700">Name</label>
            <input id="cust-name" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('name')} />
            {errors.name && <p className="mt-1 text-xs text-rose-600">{errors.name.message}</p>}
          </div>
          <div>
            <label htmlFor="cust-type" className="mb-1 block text-sm font-medium text-slate-700">Type</label>
            <select id="cust-type" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('customerType')}>
              <option value="BUSINESS">Business</option>
              <option value="INDIVIDUAL">Individual</option>
            </select>
          </div>
          <div>
            <label htmlFor="cust-email" className="mb-1 block text-sm font-medium text-slate-700">Email</label>
            <input id="cust-email" type="email" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('email')} />
            {errors.email && <p className="mt-1 text-xs text-rose-600">{errors.email.message}</p>}
          </div>
          <div>
            <label htmlFor="cust-phone" className="mb-1 block text-sm font-medium text-slate-700">Phone</label>
            <input id="cust-phone" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('phone')} />
          </div>
          <div>
            <label htmlFor="cust-city" className="mb-1 block text-sm font-medium text-slate-700">City</label>
            <input id="cust-city" className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" {...register('city')} />
          </div>
          <div className="flex justify-end gap-2 sm:col-span-2">
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>Cancel</Button>
            <Button type="submit" loading={saveMutation.isPending}>{editing ? 'Save Changes' : 'Create Customer'}</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
