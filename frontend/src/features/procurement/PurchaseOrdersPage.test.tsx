import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { PurchaseOrdersPage } from './PurchaseOrdersPage';
import { goodsReceiptApi, purchaseOrderApi } from '../../lib/api/services';
import type { PurchaseOrderResponse } from '../../types/api';

const mockHasRole = vi.fn(() => true);

vi.mock('../../app/providers/AuthProvider', () => ({
  useAuth: () => ({
    hasRole: mockHasRole,
  }),
}));

vi.mock('../../lib/api/services', () => ({
  purchaseOrderApi: {
    list: vi.fn(),
    create: vi.fn(),
    submit: vi.fn(),
    approve: vi.fn(),
    reject: vi.fn(),
    cancel: vi.fn(),
  },
  goodsReceiptApi: {
    create: vi.fn(),
  },
  supplierApi: { list: vi.fn() },
  warehouseApi: { list: vi.fn() },
  productApi: { list: vi.fn() },
}));

function makePo(overrides: Partial<PurchaseOrderResponse>): PurchaseOrderResponse {
  return {
    id: 1,
    poNumber: 'PO-1001',
    supplierId: 10,
    supplierName: 'Acme Supply',
    supplierCode: 'SUP-1',
    warehouseId: 20,
    warehouseCode: 'WH-A',
    warehouseName: 'Warehouse A',
    orderDate: '2026-12-24',
    status: 'DRAFT',
    subtotal: 100,
    taxAmount: 10,
    totalAmount: 110,
    items: [
      {
        id: 101,
        productId: 50,
        productSku: 'SKU-50',
        productName: 'Widget',
        orderedQty: 10,
        receivedQty: 0,
        outstandingQty: 10,
        unitPrice: 10,
        taxRate: 10,
        lineTotal: 110,
      },
    ],
    createdByEmail: 'proc@test.local',
    createdAt: '',
    updatedAt: '',
    ...overrides,
  };
}

function renderPage() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <PurchaseOrdersPage />
    </QueryClientProvider>,
  );
}

describe('PurchaseOrdersPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockHasRole.mockReturnValue(true);
  });

  it('submits a draft PO and shows updated status', async () => {
    vi.mocked(purchaseOrderApi.list).mockResolvedValue({
      content: [makePo({ id: 1, poNumber: 'PO-1001', status: 'DRAFT' })],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(purchaseOrderApi.submit).mockResolvedValueOnce(
      makePo({ id: 1, poNumber: 'PO-1001', status: 'PENDING_APPROVAL' }),
    );

    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /^submit$/i }));
    await waitFor(() => {
      expect(purchaseOrderApi.submit).toHaveBeenCalledWith(1);
    });
    expect(await screen.findByRole('status')).toHaveTextContent('PENDING_APPROVAL');
  });

  it('approves and rejects a pending purchase order', async () => {
    vi.mocked(purchaseOrderApi.list).mockResolvedValue({
      content: [makePo({ id: 2, poNumber: 'PO-2002', status: 'PENDING_APPROVAL' })],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(purchaseOrderApi.reject).mockResolvedValueOnce(
      makePo({ id: 2, poNumber: 'PO-2002', status: 'REJECTED' }),
    );

    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /^reject$/i }));
    expect(purchaseOrderApi.reject).not.toHaveBeenCalled();

    const textarea = await screen.findByRole('textbox');
    await user.type(textarea, 'Price too high');
    await user.click(screen.getByRole('button', { name: /reject po/i }));

    await waitFor(() => {
      expect(purchaseOrderApi.reject).toHaveBeenCalledWith(2, 'Price too high');
    });
    expect(await screen.findByRole('status')).toHaveTextContent('REJECTED');
  });

  it('records a partial goods receipt against an approved PO', async () => {
    vi.mocked(purchaseOrderApi.list).mockResolvedValue({
      content: [makePo({ id: 3, poNumber: 'PO-3003', status: 'APPROVED' })],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(goodsReceiptApi.create).mockResolvedValueOnce({
      id: 99,
      receiptNumber: 'GR-PO-3003-01',
      purchaseOrderId: 3,
      poNumber: 'PO-3003',
      warehouseId: 20,
      warehouseCode: 'WH-A',
      receivedDate: '2026-12-24',
      receivedByEmail: 'admin@test.local',
      items: [],
      createdAt: '',
    });

    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /receive goods/i }));
    const qtyInput = await screen.findByRole('spinbutton');
    await user.clear(qtyInput);
    await user.type(qtyInput, '4');
    await user.click(screen.getByRole('button', { name: /confirm receipt/i }));

    await waitFor(() => {
      expect(goodsReceiptApi.create).toHaveBeenCalledWith(
        expect.objectContaining({
          purchaseOrderId: 3,
          items: [{ productId: 50, receivedQty: 4 }],
        }),
      );
    });
    expect(await screen.findByRole('status')).toHaveTextContent('GR-PO-3003-01');
  });
});
