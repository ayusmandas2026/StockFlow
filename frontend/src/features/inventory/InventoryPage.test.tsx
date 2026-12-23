import { describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { InventoryPage } from './InventoryPage';
import { inventoryApi, productApi, warehouseApi } from '../../lib/api/services';
import type { RoleName } from '../../types/api';

let mockRoles: RoleName[] = ['INVENTORY_MANAGER'];

vi.mock('../../app/providers/AuthProvider', () => ({
  useAuth: () => ({
    hasRole: (allowed: RoleName[]) => allowed.some((r) => mockRoles.includes(r)),
  }),
}));

vi.mock('../../lib/api/services', () => ({
  inventoryApi: {
    list: vi.fn(),
    lowStock: vi.fn(),
    movements: vi.fn(),
    reservations: vi.fn(),
    adjust: vi.fn(),
  },
  productApi: {
    list: vi.fn(),
  },
  warehouseApi: {
    list: vi.fn(),
  },
}));

function renderInventory() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <InventoryPage />
    </QueryClientProvider>,
  );
}

describe('InventoryPage', () => {
  it('hides adjustment button for read-only SALES_MANAGER', async () => {
    mockRoles = ['SALES_MANAGER'];
    vi.mocked(inventoryApi.list).mockResolvedValueOnce({
      content: [], page: 0, size: 15, totalElements: 0, totalPages: 0, first: true, last: true,
    });
    vi.mocked(warehouseApi.list).mockResolvedValueOnce({
      content: [], page: 0, size: 100, totalElements: 0, totalPages: 0, first: true, last: true,
    });

    renderInventory();

    await screen.findByText(/no inventory balances yet/i);
    expect(screen.queryByRole('button', { name: /adjust stock/i })).not.toBeInTheDocument();
  });

  it('requires confirmation before calling inventoryApi.adjust and shows updated result', async () => {
    mockRoles = ['INVENTORY_MANAGER'];
    vi.mocked(inventoryApi.list).mockResolvedValue({
      content: [], page: 0, size: 15, totalElements: 0, totalPages: 0, first: true, last: true,
    });
    vi.mocked(warehouseApi.list).mockResolvedValue({
      content: [{ id: 1, code: 'WH-1', name: 'Main', active: true, createdAt: '', updatedAt: '' }],
      page: 0, size: 100, totalElements: 1, totalPages: 1, first: true, last: true,
    });
    vi.mocked(productApi.list).mockResolvedValue({
      content: [{
        id: 10, sku: 'SKU-10', name: 'Sensor', categoryId: 1, categoryName: 'Parts',
        unitOfMeasure: 'PCS', costPrice: 10, sellingPrice: 20, reorderLevel: 5, active: true, createdAt: '', updatedAt: '',
      }],
      page: 0, size: 100, totalElements: 1, totalPages: 1, first: true, last: true,
    });
    vi.mocked(inventoryApi.adjust).mockResolvedValueOnce({
      id: 50, productId: 10, productSku: 'SKU-10', productName: 'Sensor',
      warehouseId: 1, warehouseCode: 'WH-1', warehouseName: 'Main',
      movementType: 'ADJUSTMENT_IN', quantity: 5, previousOnHandQty: 10, newOnHandQty: 15,
      reason: 'Cycle count', performedByEmail: 'inv@test.local', createdAt: '',
    });

    const user = userEvent.setup();
    renderInventory();

    await user.click(screen.getByRole('button', { name: /adjust stock/i }));
    await user.selectOptions(await screen.findByLabelText(/product/i), '10');
    await user.clear(screen.getByLabelText(/quantity/i));
    await user.type(screen.getByLabelText(/quantity/i), '5');
    await user.type(screen.getByLabelText(/reason/i), 'Cycle count');
    await user.click(screen.getByRole('button', { name: /review & confirm/i }));

    expect(inventoryApi.adjust).not.toHaveBeenCalled();
    await user.click(await screen.findByRole('button', { name: /apply adjustment/i }));

    await waitFor(() => {
      expect(inventoryApi.adjust).toHaveBeenCalledWith(expect.objectContaining({
        productId: 10,
        warehouseId: 1,
        quantity: 5,
        reason: 'Cycle count',
      }));
    });
    expect(await screen.findByRole('status')).toHaveTextContent('10 → 15');
  });
});
