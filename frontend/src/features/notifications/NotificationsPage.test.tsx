import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { NotificationsPage } from './NotificationsPage';
import { notificationApi } from '../../lib/api/services';

vi.mock('../../lib/api/services', () => ({
  notificationApi: {
    list: vi.fn(),
    listUnread: vi.fn(),
    markRead: vi.fn(),
    markAllRead: vi.fn(),
  },
}));

describe('NotificationsPage', () => {
  it('renders current user notifications and unread badge state', async () => {
    vi.mocked(notificationApi.list).mockResolvedValueOnce({
      content: [
        {
          id: 1,
          notificationType: 'TRANSFER_DISPATCHED',
          title: 'Transfer dispatched: TR-100',
          message: 'Stock is in transit.',
          read: false,
          createdAt: '2026-12-24T00:00:00Z',
        },
      ],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });

    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <NotificationsPage />
      </QueryClientProvider>,
    );

    expect(await screen.findByText('Transfer dispatched: TR-100')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /mark read/i })).toBeInTheDocument();
  });

  it('shows empty state when user has no notifications', async () => {
    vi.mocked(notificationApi.list).mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 15,
      totalElements: 0,
      totalPages: 0,
      first: true,
      last: true,
    });

    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    render(
      <QueryClientProvider client={qc}>
        <NotificationsPage />
      </QueryClientProvider>,
    );

    expect(await screen.findByText(/all caught up/i)).toBeInTheDocument();
  });
});
