import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckCheck } from 'lucide-react';
import { notificationApi } from '../../lib/api/services';
import { cn, formatDateTime } from '../../lib/utils/format';
import { Card, PageHeader } from '../../components/ui/Card';
import { Button } from '../../components/ui/Button';
import { Pagination } from '../../components/ui/Pagination';
import { StatusBadge } from '../../components/ui/Badge';
import { EmptyState, ErrorBanner, LoadingState, SuccessBanner } from '../../components/feedback/Feedback';

export function NotificationsPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const listQuery = useQuery({
    queryKey: ['notifications', 'list', unreadOnly, page],
    queryFn: () =>
      unreadOnly
        ? notificationApi.listUnread({ page, size: 15 })
        : notificationApi.list({ page, size: 15 }),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const markReadMutation = useMutation({
    mutationFn: (id: number) => notificationApi.markRead(id),
    onSuccess: invalidate,
  });

  const markAllMutation = useMutation({
    mutationFn: notificationApi.markAllRead,
    onSuccess: (res) => {
      invalidate();
      setFeedback(`Marked ${res.updated} notification(s) as read.`);
    },
  });

  return (
    <div>
      <PageHeader
        title="Notifications"
        subtitle="Strictly private to your signed-in account."
        actions={
          <div className="flex items-center gap-2">
            <Button
              variant={unreadOnly ? 'primary' : 'secondary'}
              size="sm"
              onClick={() => {
                setUnreadOnly((v) => !v);
                setPage(0);
              }}
            >
              {unreadOnly ? 'Showing Unread' : 'Show Unread Only'}
            </Button>
            <Button
              variant="secondary"
              size="sm"
              loading={markAllMutation.isPending}
              onClick={() => markAllMutation.mutate()}
            >
              <CheckCheck className="h-3.5 w-3.5" />
              Mark All Read
            </Button>
          </div>
        }
      />

      <SuccessBanner message={feedback} />
      <ErrorBanner error={listQuery.error || markReadMutation.error || markAllMutation.error} />

      <Card>
        {listQuery.isLoading ? (
          <LoadingState />
        ) : !listQuery.data || listQuery.data.content.length === 0 ? (
          <EmptyState
            title="You're all caught up"
            description="No notifications match the current filter."
          />
        ) : (
          <>
            <ul className="divide-y divide-slate-200">
              {listQuery.data.content.map((n) => (
                <li
                  key={n.id}
                  className={cn(
                    'flex flex-col gap-3 px-5 py-4 sm:flex-row sm:items-center sm:justify-between',
                    !n.read && 'bg-brand-50/40',
                  )}
                >
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-semibold text-slate-900">{n.title}</span>
                      <StatusBadge status={n.notificationType} />
                    </div>
                    <p className="text-sm text-slate-600">{n.message}</p>
                    <p className="text-xs text-slate-400">{formatDateTime(n.createdAt)}</p>
                  </div>
                  {!n.read && (
                    <Button
                      variant="secondary"
                      size="sm"
                      loading={markReadMutation.isPending}
                      onClick={() => markReadMutation.mutate(n.id)}
                    >
                      Mark Read
                    </Button>
                  )}
                </li>
              ))}
            </ul>
            <Pagination
              page={listQuery.data.page}
              totalPages={listQuery.data.totalPages}
              totalElements={listQuery.data.totalElements}
              onPageChange={setPage}
            />
          </>
        )}
      </Card>
    </div>
  );
}
