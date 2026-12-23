import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Search } from 'lucide-react';
import { categoryApi, productApi } from '../../lib/api/services';
import { useAuth } from '../../app/providers/AuthProvider';
import { PERMISSIONS } from '../../lib/constants/permissions';
import { formatCurrency } from '../../lib/utils/format';
import type { ProductResponse } from '../../types/api';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

const productSchema = z.object({
  sku: z.string().trim().min(2, 'SKU must be at least 2 characters').max(64),
  name: z.string().trim().min(2, 'Name must be at least 2 characters').max(200),
  description: z.string().max(1000).optional(),
  categoryId: z.coerce.number().int().positive('Category is required'),
  unitOfMeasure: z.string().trim().min(1, 'Unit of measure is required').max(30),
  costPrice: z.coerce.number().min(0, 'Cost price cannot be negative'),
  sellingPrice: z.coerce.number().min(0, 'Selling price cannot be negative'),
  reorderLevel: z.coerce.number().int().min(0, 'Reorder level cannot be negative'),
  active: z.boolean().default(true),
});

type ProductForm = z.infer<typeof productSchema>;

export function ProductsPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole(PERMISSIONS.catalogWrite);
  const queryClient = useQueryClient();

  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<ProductResponse | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const productsQuery = useQuery({
    queryKey: ['products', page, search, categoryFilter],
    queryFn: () =>
      productApi.list({
        search: search || undefined,
        categoryId: categoryFilter ? Number(categoryFilter) : undefined,
        page,
        size: 15,
      }),
  });

  const categoriesQuery = useQuery({
    queryKey: ['categories', 'all'],
    queryFn: () => categoryApi.list({ page: 0, size: 100 }),
  });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<ProductForm>({
    resolver: zodResolver(productSchema),
    defaultValues: {
      sku: '',
      name: '',
      description: '',
      categoryId: 0,
      unitOfMeasure: 'PCS',
      costPrice: 0,
      sellingPrice: 0,
      reorderLevel: 0,
      active: true,
    },
  });

  const saveMutation = useMutation({
    mutationFn: (values: ProductForm) =>
      editing ? productApi.update(editing.id, values) : productApi.create(values),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['products'] });
      setModalOpen(false);
      setEditing(null);
      setError(null);
      setFeedback(editing ? 'Product updated.' : 'Product created.');
    },
    onError: (err) => setError(err),
  });

  const toggleMutation = useMutation({
    mutationFn: ({ id, active }: { id: number; active: boolean }) =>
      productApi.updateStatus(id, active),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['products'] });
      setFeedback('Product status updated.');
    },
    onError: (err) => setError(err),
  });

  const openCreate = () => {
    setEditing(null);
    setError(null);
    reset({
      sku: '',
      name: '',
      description: '',
      categoryId: categoriesQuery.data?.content[0]?.id ?? 0,
      unitOfMeasure: 'PCS',
      costPrice: 0,
      sellingPrice: 0,
      reorderLevel: 5,
      active: true,
    });
    setModalOpen(true);
  };

  const openEdit = (p: ProductResponse) => {
    setEditing(p);
    setError(null);
    reset({
      sku: p.sku,
      name: p.name,
      description: p.description ?? '',
      categoryId: p.categoryId,
      unitOfMeasure: p.unitOfMeasure,
      costPrice: p.costPrice,
      sellingPrice: p.sellingPrice,
      reorderLevel: p.reorderLevel,
      active: p.active,
    });
    setModalOpen(true);
  };

  return (
    <div>
      <PageHeader
        title="Products"
        subtitle="Manage SKUs, pricing, reorder levels and catalog status."
        actions={
          canWrite && (
            <Button onClick={openCreate}>
              <Plus className="h-4 w-4" />
              New Product
            </Button>
          )
        }
      />

      <SuccessBanner message={feedback} />
      <ErrorBanner error={productsQuery.error || error} />

      <Card className="mb-4 p-4">
        <div className="flex flex-col gap-3 sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search by product name or SKU..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm"
            />
          </div>
          <select
            aria-label="Filter by category"
            value={categoryFilter}
            onChange={(e) => {
              setCategoryFilter(e.target.value);
              setPage(0);
            }}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="">All Categories</option>
            {categoriesQuery.data?.content.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </div>
      </Card>

      <Card>
        {productsQuery.isLoading ? (
          <LoadingState />
        ) : !productsQuery.data || productsQuery.data.content.length === 0 ? (
          <EmptyState title="No products found" description="Create a product or adjust your search filters." />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">SKU</th>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Category</th>
                    <th className="px-4 py-3 text-right">Cost</th>
                    <th className="px-4 py-3 text-right">Price</th>
                    <th className="px-4 py-3 text-right">Reorder</th>
                    <th className="px-4 py-3">Status</th>
                    {canWrite && <th className="px-4 py-3 text-right">Actions</th>}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {productsQuery.data.content.map((p) => (
                    <tr key={p.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-mono text-xs font-medium text-slate-900">
                        {p.sku}
                      </td>
                      <td className="px-4 py-3 font-medium text-slate-900">{p.name}</td>
                      <td className="px-4 py-3 text-slate-600">{p.categoryName}</td>
                      <td className="px-4 py-3 text-right text-slate-600">
                        {formatCurrency(p.costPrice)}
                      </td>
                      <td className="px-4 py-3 text-right font-medium text-slate-900">
                        {formatCurrency(p.sellingPrice)}
                      </td>
                      <td className="px-4 py-3 text-right text-slate-600">{p.reorderLevel}</td>
                      <td className="px-4 py-3">
                        <StatusBadge status={p.active ? 'ACTIVE' : 'INACTIVE'} />
                      </td>
                      {canWrite && (
                        <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                          <Button variant="secondary" size="sm" onClick={() => openEdit(p)}>
                            Edit
                          </Button>
                          <Button
                            variant="ghost"
                            size="sm"
                            loading={toggleMutation.isPending}
                            onClick={() => toggleMutation.mutate({ id: p.id, active: !p.active })}
                          >
                            {p.active ? 'Deactivate' : 'Activate'}
                          </Button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={productsQuery.data.page}
              totalPages={productsQuery.data.totalPages}
              totalElements={productsQuery.data.totalElements}
              onPageChange={setPage}
            />
          </>
        )}
      </Card>

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editing ? 'Edit Product' : 'Create Product'}
        size="lg"
      >
        <ErrorBanner error={error} />
        <form
          onSubmit={handleSubmit((values) => saveMutation.mutate(values))}
          className="grid grid-cols-1 gap-4 sm:grid-cols-2"
          noValidate
        >
          <div>
            <label htmlFor="prod-sku" className="mb-1 block text-sm font-medium text-slate-700">
              SKU
            </label>
            <input
              id="prod-sku"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('sku')}
            />
            {errors.sku && <p className="mt-1 text-xs text-rose-600">{errors.sku.message}</p>}
          </div>
          <div>
            <label htmlFor="prod-name" className="mb-1 block text-sm font-medium text-slate-700">
              Name
            </label>
            <input
              id="prod-name"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('name')}
            />
            {errors.name && <p className="mt-1 text-xs text-rose-600">{errors.name.message}</p>}
          </div>
          <div>
            <label htmlFor="prod-cat" className="mb-1 block text-sm font-medium text-slate-700">
              Category
            </label>
            <select
              id="prod-cat"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('categoryId')}
            >
              <option value={0}>Select category...</option>
              {categoriesQuery.data?.content.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
            {errors.categoryId && (
              <p className="mt-1 text-xs text-rose-600">{errors.categoryId.message}</p>
            )}
          </div>
          <div>
            <label htmlFor="prod-uom" className="mb-1 block text-sm font-medium text-slate-700">
              Unit of Measure
            </label>
            <input
              id="prod-uom"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('unitOfMeasure')}
            />
            {errors.unitOfMeasure && (
              <p className="mt-1 text-xs text-rose-600">{errors.unitOfMeasure.message}</p>
            )}
          </div>
          <div>
            <label htmlFor="prod-cost" className="mb-1 block text-sm font-medium text-slate-700">
              Cost Price
            </label>
            <input
              id="prod-cost"
              type="number"
              step="0.01"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('costPrice')}
            />
            {errors.costPrice && (
              <p className="mt-1 text-xs text-rose-600">{errors.costPrice.message}</p>
            )}
          </div>
          <div>
            <label htmlFor="prod-price" className="mb-1 block text-sm font-medium text-slate-700">
              Selling Price
            </label>
            <input
              id="prod-price"
              type="number"
              step="0.01"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('sellingPrice')}
            />
            {errors.sellingPrice && (
              <p className="mt-1 text-xs text-rose-600">{errors.sellingPrice.message}</p>
            )}
          </div>
          <div>
            <label htmlFor="prod-reorder" className="mb-1 block text-sm font-medium text-slate-700">
              Reorder Level
            </label>
            <input
              id="prod-reorder"
              type="number"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('reorderLevel')}
            />
            {errors.reorderLevel && (
              <p className="mt-1 text-xs text-rose-600">{errors.reorderLevel.message}</p>
            )}
          </div>
          <div className="sm:col-span-2">
            <label htmlFor="prod-desc" className="mb-1 block text-sm font-medium text-slate-700">
              Description
            </label>
            <textarea
              id="prod-desc"
              rows={2}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              {...register('description')}
            />
          </div>
          <div className="flex justify-end gap-2 sm:col-span-2">
            <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={saveMutation.isPending}>
              {editing ? 'Save Changes' : 'Create Product'}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
