import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { userApi } from '../../lib/api/services';
import type { RoleName, UserResponse } from '../../types/api';
import { formatDateTime } from '../../lib/utils/format';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Modal } from '../../components/ui/Modal';
import { Pagination } from '../../components/ui/Pagination';
import { Badge, StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

const ALL_ROLES: RoleName[] = [
  'ADMIN',
  'INVENTORY_MANAGER',
  'PROCUREMENT_MANAGER',
  'SALES_MANAGER',
];

export function UsersPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [createOpen, setCreateOpen] = useState(false);
  const [roleUser, setRoleUser] = useState<UserResponse | null>(null);
  const [selectedRoles, setSelectedRoles] = useState<RoleName[]>(['SALES_MANAGER']);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [newRole, setNewRole] = useState<RoleName>('SALES_MANAGER');

  const listQuery = useQuery({
    queryKey: ['users', page],
    queryFn: () => userApi.list(page, 15),
  });

  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['users'] });

  const createMutation = useMutation({
    mutationFn: () =>
      userApi.create({ fullName, email, password, roles: [newRole], enabled: true }),
    onSuccess: (u) => {
      invalidate();
      setCreateOpen(false);
      setFullName('');
      setEmail('');
      setPassword('');
      setError(null);
      setFeedback(`User ${u.email} created.`);
    },
    onError: (err) => setError(err),
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) =>
      userApi.updateStatus(id, enabled),
    onSuccess: () => {
      invalidate();
      setFeedback('User account status updated.');
    },
    onError: (err) => setError(err),
  });

  const rolesMutation = useMutation({
    mutationFn: ({ id, roles }: { id: number; roles: RoleName[] }) =>
      userApi.updateRoles(id, roles),
    onSuccess: () => {
      invalidate();
      setRoleUser(null);
      setFeedback('User roles updated.');
    },
    onError: (err) => setError(err),
  });

  const toggleRoleSelection = (role: RoleName) => {
    setSelectedRoles((prev) =>
      prev.includes(role) ? prev.filter((r) => r !== role) : [...prev, role],
    );
  };

  return (
    <div>
      <PageHeader
        title="User Management"
        subtitle="ADMIN-only user provisioning, account status and role assignment."
        actions={
          <Button onClick={() => { setError(null); setCreateOpen(true); }}>
            <Plus className="h-4 w-4" />
            New User
          </Button>
        }
      />

      <SuccessBanner message={feedback} />
      <ErrorBanner error={listQuery.error || error} />

      <Card>
        {listQuery.isLoading ? (
          <LoadingState />
        ) : !listQuery.data || listQuery.data.content.length === 0 ? (
          <EmptyState title="No users found" />
        ) : (
          <>
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50 text-left text-xs font-medium uppercase text-slate-500">
                  <tr>
                    <th className="px-4 py-3">Name</th>
                    <th className="px-4 py-3">Email</th>
                    <th className="px-4 py-3">Roles</th>
                    <th className="px-4 py-3">Status</th>
                    <th className="px-4 py-3">Created</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {listQuery.data.content.map((u) => (
                    <tr key={u.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3 font-medium text-slate-900">{u.fullName}</td>
                      <td className="px-4 py-3 text-slate-600">{u.email}</td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap gap-1">
                          {u.roles.map((r) => (
                            <Badge key={r} label={r} tone="blue" />
                          ))}
                        </div>
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={u.enabled ? 'ACTIVE' : 'INACTIVE'} />
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-500">
                        {formatDateTime(u.createdAt)}
                      </td>
                      <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                        <Button
                          variant="secondary"
                          size="sm"
                          onClick={() => {
                            setRoleUser(u);
                            setSelectedRoles(u.roles);
                          }}
                        >
                          Roles
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          loading={statusMutation.isPending}
                          onClick={() => statusMutation.mutate({ id: u.id, enabled: !u.enabled })}
                        >
                          {u.enabled ? 'Deactivate' : 'Activate'}
                        </Button>
                      </td>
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

      <Modal open={createOpen} onClose={() => setCreateOpen(false)} title="Create User">
        <ErrorBanner error={error} />
        <form onSubmit={(e) => { e.preventDefault(); createMutation.mutate(); }} className="space-y-4">
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Full Name</label>
            <input required value={fullName} onChange={(e) => setFullName(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Email</label>
            <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Password</label>
            <input type="password" minLength={8} required value={password} onChange={(e) => setPassword(e.target.value)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm" />
          </div>
          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Role</label>
            <select value={newRole} onChange={(e) => setNewRole(e.target.value as RoleName)} className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm">
              {ALL_ROLES.map((r) => <option key={r} value={r}>{r}</option>)}
            </select>
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>Cancel</Button>
            <Button type="submit" loading={createMutation.isPending}>Create User</Button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(roleUser)} onClose={() => setRoleUser(null)} title={`Assign Roles — ${roleUser?.email ?? ''}`}>
        <div className="space-y-3">
          {ALL_ROLES.map((role) => (
            <label key={role} className="flex items-center gap-2 text-sm text-slate-700">
              <input
                type="checkbox"
                checked={selectedRoles.includes(role)}
                onChange={() => toggleRoleSelection(role)}
                className="rounded border-slate-300"
              />
              {role}
            </label>
          ))}
        </div>
        <div className="mt-6 flex justify-end gap-2">
          <Button variant="secondary" onClick={() => setRoleUser(null)}>Cancel</Button>
          <Button
            disabled={selectedRoles.length === 0}
            loading={rolesMutation.isPending}
            onClick={() => {
              if (roleUser) rolesMutation.mutate({ id: roleUser.id, roles: selectedRoles });
            }}
          >
            Save Roles
          </Button>
        </div>
      </Modal>
    </div>
  );
}
