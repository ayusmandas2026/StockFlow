import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AppShell } from './AppShell';
import type { RoleName } from '../../types/api';

let mockRoles: RoleName[] = ['ADMIN'];

vi.mock('../../app/providers/AuthProvider', () => ({
  useAuth: () => ({
    user: { id: 1, email: 'test@stockflow.local', fullName: 'Test User', enabled: true, roles: mockRoles },
    logout: vi.fn(),
    hasRole: (allowed: RoleName[]) => allowed.some((r) => mockRoles.includes(r)),
  }),
}));

vi.mock('../../lib/api/services', () => ({
  notificationApi: {
    unreadCount: vi.fn().mockResolvedValue({ unreadCount: 3 }),
  },
}));

function renderShell() {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={['/']}>
        <Routes>
          <Route path="/" element={<AppShell />}>
            <Route index element={<div>Home</div>} />
          </Route>
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('AppShell role-aware navigation', () => {
  it('shows Users and all modules for ADMIN', async () => {
    mockRoles = ['ADMIN'];
    renderShell();
    expect(screen.getByRole('link', { name: /users/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /purchase orders/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /sales orders/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /transfers/i })).toBeInTheDocument();
  });

  it('hides Users, Suppliers, Purchase Orders and Transfers for SALES_MANAGER', () => {
    mockRoles = ['SALES_MANAGER'];
    renderShell();
    expect(screen.getByRole('link', { name: /sales orders/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /customers/i })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /^users$/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /purchase orders/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /suppliers/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /transfers/i })).not.toBeInTheDocument();
  });
});
