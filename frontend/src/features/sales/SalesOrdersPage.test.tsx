import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { SalesOrdersPage } from './SalesOrdersPage';
import { salesOrderApi } from '../../lib/api/services';
import type { SalesOrderResponse } from '../../types/api';

const mockHasRole = vi.fn(() => true);

vi.mock('../../app/providers/AuthProvider', () => ({
  useAuth: () => ({
    hasRole: mockHasRole,
  }),
}));

vi.mock('../../lib/api/services', () => ({
  salesOrderApi: {
    list: vi.fn(),
    create: vi.fn(),
    submit: vi.fn(),
    confirm: vi.fn(),
    fulfil: vi.fn(),
    cancel: vi.fn(),
  },
  customerApi: { list: vi.fn() },
  warehouseApi: { list: vi.fn() },
  productApi: { list: vi.fn() },
}));

function makeSo(overrides: Partial<SalesOrderResponse>): SalesOrderResponse {
  return {
    id: 1,
    soNumber: 'SO-1001',
    customerId: 10,
    customerCode: 'CUST-1',
    customerName: 'Beta Corp',
    warehouseId: 20,
    warehouseCode: 'WH-A',
    warehouseName: 'Warehouse A',
    orderDate: '2026-12-24',
    status: 'PENDING_CONFIRMATION',
    subtotal: 250,
    discountAmount: 0,
    taxAmount: 0,
    totalAmount: 250,
    items: [
      {
        id: 201,
        productId: 50,
        productSku: 'SKU-50',
        productName: 'Widget',
        orderedQty: 10,
        reservedQty: 10,
        fulfilledQty: 0,
        remainingToFulfilQty: 10,
        unitSellingPrice: 25,
        discountAmount: 0,
        taxRate: 0,
        lineTotal: 250,
      },
    ],
    createdByEmail: 'sales@test.local',
    createdAt: '',
    updatedAt: '',
    ...overrides,
  };
}

function renderPage() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <SalesOrdersPage />
    </QueryClientProvider>,
  );
}

describe('SalesOrdersPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockHasRole.mockReturnValue(true);
  });

  it('confirms a pending sales order and notes stock reservation', async () => {
    vi.mocked(salesOrderApi.list).mockResolvedValue({
      content: [makeSo({ id: 1, soNumber: 'SO-1001', status: 'PENDING_CONFIRMATION' })],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(salesOrderApi.confirm).mockResolvedValueOnce(
      makeSo({ id: 1, soNumber: 'SO-1001', status: 'CONFIRMED' }),
    );

    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /confirm & reserve/i }));
    await waitFor(() => {
      expect(salesOrderApi.confirm).toHaveBeenCalledWith(1);
    });
    expect(await screen.findByRole('status')).toHaveTextContent('stock reserved');
  });

  it('fulfils part of a confirmed sales order', async () => {
    vi.mocked(salesOrderApi.list).mockResolvedValue({
      content: [makeSo({ id: 2, soNumber: 'SO-2002', status: 'CONFIRMED' })],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(salesOrderApi.fulfil).mockResolvedValueOnce(
      makeSo({ id: 2, soNumber: 'SO-2002', status: 'PARTIALLY_FULFILLED' }),
    );

    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /^fulfil$/i }));
    const qtyInput = await screen.findByRole('spinbutton');
    await user.clear(qtyInput);
    await user.type(qtyInput, '6');
    await user.click(screen.getByRole('button', { name: /confirm fulfilment/i }));

    await waitFor(() => {
      expect(salesOrderApi.fulfil).toHaveBeenCalledWith(
        2,
        expect.objectContaining({
          items: [{ productId: 50, quantity: 6 }],
        }),
      );
    });
    expect(await screen.findByRole('status')).toHaveTextContent('PARTIALLY_FULFILLED');
  });

  it('requires confirmation dialog before cancelling a sales order', async () => {
    vi.mocked(salesOrderApi.list).mockResolvedValue({
      content: [makeSo({ id: 3, soNumber: 'SO-3003', status: 'CONFIRMED' })],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(salesOrderApi.cancel).mockResolvedValueOnce(
      makeSo({ id: 3, soNumber: 'SO-3003', status: 'CANCELLED' }),
    );

    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /^cancel$/i }));
    expect(salesOrderApi.cancel).not.toHaveBeenCalled();

    await user.click(await screen.findByRole('button', { name: /cancel order/i }));
    await waitFor(() => {
      expect(salesOrderApi.cancel).toHaveBeenCalledWith(3, 'Cancelled from UI');
    });
    expect(await screen.findByRole('status')).toHaveTextContent('CANCELLED');
  });
});
