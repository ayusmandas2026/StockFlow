import { describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ReportsPage } from './ReportsPage';
import { downloadCsv } from '../../lib/api/download';
import type { RoleName } from '../../types/api';

let mockRoles: RoleName[] = ['ADMIN'];

vi.mock('../../app/providers/AuthProvider', () => ({
  useAuth: () => ({
    hasRole: (allowed: RoleName[]) => allowed.some((r) => mockRoles.includes(r)),
  }),
}));

vi.mock('../../lib/api/download', () => ({
  downloadCsv: vi.fn(),
}));

describe('ReportsPage', () => {
  it('shows only permitted reports for SALES_MANAGER', () => {
    mockRoles = ['SALES_MANAGER'];
    render(<ReportsPage />);

    expect(screen.getByText('Sales Orders')).toBeInTheDocument();
    expect(screen.getByText('Sales Performance')).toBeInTheDocument();
    expect(screen.queryByText('Purchase Orders')).not.toBeInTheDocument();
    expect(screen.queryByText('Warehouse Transfers')).not.toBeInTheDocument();
  });

  it('triggers backend CSV download with date filters and shows success banner', async () => {
    mockRoles = ['ADMIN'];
    vi.mocked(downloadCsv).mockResolvedValueOnce(undefined);
    const user = userEvent.setup();
    render(<ReportsPage />);

    const dateInputs = document.querySelectorAll('input[type="date"]');
    await user.type(dateInputs[0], '2026-01-01');
    await user.type(dateInputs[1], '2026-12-31');

    const buttons = screen.getAllByRole('button', { name: /export csv/i });
    await user.click(buttons[4]); // Sales Orders report

    await waitFor(() => {
      expect(downloadCsv).toHaveBeenCalledWith('/reports/sales-orders', 'sales-orders.csv', {
        fromDate: '2026-01-01',
        toDate: '2026-12-31',
      });
    });
    expect(await screen.findByRole('status')).toHaveTextContent('Downloaded sales-orders.csv.');
  });

  it('displays error banner when CSV export fails', async () => {
    mockRoles = ['ADMIN'];
    vi.mocked(downloadCsv).mockRejectedValueOnce(new Error('Export forbidden'));
    const user = userEvent.setup();
    render(<ReportsPage />);

    await user.click(screen.getAllByRole('button', { name: /export csv/i })[0]);

    expect(await screen.findByRole('alert')).toHaveTextContent('Export forbidden');
  });
});
