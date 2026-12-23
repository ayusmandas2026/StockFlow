import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus } from 'lucide-react';
import { categoryApi } from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import type { CategoryResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

const categorySchema = z.object({
  name: z.string().trim().min(2, 'Name must be at least 2 characters').max(100),
  description: z.string().max(500).optional(),
  active: z.boolean().default(true),
});

type CategoryForm = z.infer<typeof categorySchema>;

export function CategoriesPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.catalogWrite);
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<CategoryResponse | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const listQuery = useQuery({
    queryKey: ['categories', page],
    queryFn: () => categoryApi.list({ page, size: 15 }),
  });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CategoryForm>({
    resolver: zodResolver(categorySchema),
    defaultValues: { name: '', description: '', active: true },
  });

  const saveMutation = useMutation({
    mutationFn: (values: CategoryForm) =>
      editing
        ? categoryApi.update(editing.id, values)
        : categoryApi.create(values),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['categories'] });
      setModalOpen(false);
      setEditing(null);
      setError(null);
      setFeedback(editing ? 'Category updated.' : 'Category created.');
    },
    onError: (err) => setError(err),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      categoryApi.updateStatus(id, active),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['categories'] });
      setFeedback('Category status updated.');
    },
    onError: (err) => setError(err),
  });

  const openCreate = () => {
    setEditing(null);
    setError(null);
    reset({ name: '', description: '', active: true });
    setModalOpen(true);
  };

  const openEdit = (cat: CategoryResponse) => {
    setEditing(cat);
    setError(null);
    reset({ name: cat.name, description: cat.description ?? '', active: cat.active });
    setModalOpen(true);
  };

  return (
    <div>
      <PageHeader
        title="Categories"
        subtitle="Organize products into logical catalog categories."
        actions={
          canWrite && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              New Category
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
          <EmptyState title="No categories found" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Description</th>
                    <th className="px-4 py-3">Status</th>
                    {canWrite && <th className="px-4 py-3 text-right">Actions</th>}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((cat) => (
                    <tr key={cat.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-medium text-slate-900">{cat.name}</td>
                      <td className="px-4 py-3 text-slate-600">{cat.description || '—'}</td>
                      <td className="px-4 py-3">
                        <StatusBadge status={cat.active ? 'ACTIVE' : 'INACTIVE'} />
                      </td>
                      {canWrite && (
                        <td className="px-4 py-3 text-right space-x-2">
                          <Button variant="secondary" size="sm" onClick={() => openEdit(cat)}>
                            Edit
                          </Button>
                          <Button
                            variant="ghost"
                            size="sm"
                            loading={toggleMutation.isPending}
                            onClick={() =>
                              toggleMutation.mutate({ id: cat.id, active: !cat.active })
                            }
                          >
                            {cat.active ? 'Deactivate' : 'Activate'}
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

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Edit Category' : 'Create Category'}
      >
        <ErrorBanner error={error} />
        <form
          onSubmit={handleSubmit((values) => saveMutation.mutate(values))}
          className="space-y-4"
        >
          <div>
            <label htmlFor="cat-name" className="mb-1 block text-sm font-medium text-slate-700">
              Name
            </label>
            <input
              id="cat-name"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('name')}
            />
            {errors.name && <p className="mt-1 text-xs text-rose-600">{errors.name.message}</p>}
          </div>
          <div>
            <label htmlFor="cat-desc" className="mb-1 block text-sm font-medium text-slate-700">
              Description
            </label>
            <textarea
              id="cat-desc"
              rows={3}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('description')}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saveMutation.isPending}>
              {editing ? 'Save Changes' : 'Create Category'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
