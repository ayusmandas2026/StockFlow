import { AlertCircle, Inbox } from 'lucide-react';
import type { ReactNode } from 'react';
import { parseApiError } from '../../lib/api/errors';

export function LoadingState({ message = 'Loading...' }: { message?: string }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-12 text-slate-500">
      <div
        className="h-6 w-6 animate-spin rounded-full border-2 border-brand-600 border-t-transparent"
        aria-hidden="true"
      />
      <p className="text-sm">{message}</p>
    </div>
  );
}

export function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description?: string;
  action?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 py-12 text-center">
      <div className="rounded-full bg-slate-100 p-3 text-slate-400">
        <Inbox className="h-5 w-5" />
      </div>
      <h3 className="text-sm font-medium text-slate-900">{title}</h3>
      {description && <p className="max-w-sm text-xs text-slate-500">{description}</p>}
      {action && <div className="mt-2">{action}</div>}
    </div>
  );
}

export function ErrorBanner({ error }: { error: unknown }) {
  if (!error) {
    return null;
  }
  const parsed = parseApiError(error);
  return (
    <div
      role="alert"
      className="mb-4 flex items-start gap-2.5 rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
    >
      <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" />
      <div className="space-y-1">
        <p className="font-medium">{parsed.message}</p>
        {parsed.fieldErrors.length > 0 && (
          <ul className="list-disc space-y-0.5 pl-4 text-xs text-rose-700">
            {parsed.fieldErrors.map((fe) => (
              <li key={`${fe.field}-${fe.message}`}>
                <span className="font-medium">{fe.field}</span>: {fe.message}
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}

export function SuccessBanner({ message }: { message: string | null }) {
  if (!message) {
    return null;
  }
  return (
    <div
      role="status"
      className="mb-4 rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-sm font-medium text-emerald-800"
    >
      {message}
    </div>
  );
}
