import { describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { TransfersPage } from './TransfersPage';
import { transferApi } from '../../lib/api/services';

vi.mock('../../app/providers/AuthProvider', () => ({
  useAuth: () => ({
    hasRole: () => true,
  }),
}));

vi.mock('../../lib/api/services', () => ({
  transferApi: {
    list: vi.fn(),
    create: vi.fn(),
    submit: vi.fn(),
    approve: vi.fn(),
    dispatch: vi.fn(),
    receive: vi.fn(),
    cancel: vi.fn(),
  },
  warehouseApi: { list: vi.fn() },
  productApi: { list: vi.fn() },
}));

describe('TransfersPage', () => {
  it('requires confirmation dialog before dispatching an approved transfer', async () => {
    vi.mocked(transferApi.list).mockResolvedValue({
      content: [{
        id: 7, transferNumber: 'TR-7',
        sourceWarehouseId: 1, sourceWarehouseCode: 'WH-A', sourceWarehouseName: 'A',
        destinationWarehouseId: 2, destinationWarehouseCode: 'WH-B', destinationWarehouseName: 'B',
        status: 'APPROVED', requestedByEmail: 'inv@test.local', transferDate: '2026-12-24',
        items: [{
          id: 1, productId: 10, productSku: 'SKU-1', productName: 'Widget',
          requestedQty: 10, dispatchedQty: 0, receivedQty: 0, inTransitQty: 0, remainingToDispatchQty: 10,
        }],
        createdAt: '', updatedAt: '',
      }],
      page: 0, size: 15, totalElements: 1, totalPages: 1, first: true, last: true,
    });
    vi.mocked(transferApi.dispatch).mockResolvedValueOnce({
      id: 7, transferNumber: 'TR-7',
      sourceWarehouseId: 1, sourceWarehouseCode: 'WH-A', sourceWarehouseName: 'A',
      destinationWarehouseId: 2, destinationWarehouseCode: 'WH-B', destinationWarehouseName: 'B',
      status: 'IN_TRANSIT', requestedByEmail: 'inv@test.local', transferDate: '2026-12-24',
      items: [], createdAt: '', updatedAt: '',
    });

    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const user = userEvent.setup();
    render(
      <QueryClientProvider client={qc}>
        <TransfersPage />
      </QueryClientProvider>,
    );

    await user.click(await screen.findByRole('button', { name: /^dispatch$/i }));
    expect(transferApi.dispatch).not.toHaveBeenCalled();

    await user.click(await screen.findByRole('button', { name: /dispatch transfer/i }));
    await waitFor(() => {
      expect(transferApi.dispatch).toHaveBeenCalledWith(7, expect.objectContaining({ actionDate: expect.any(String) }));
    });
    expect(await screen.findByRole('status')).toHaveTextContent('IN_TRANSIT');
  });
});
