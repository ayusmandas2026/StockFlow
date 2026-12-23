import { cn } from '../../lib/utils/format';

type BadgeTone = 'slate' | 'blue' | 'emerald' | 'amber' | 'rose' | 'indigo';

const toneClasses: Record<BadgeTone, string> = {
  slate: 'bg-slate-100 text-slate-700 ring-slate-200',
  blue: 'bg-blue-50 text-blue-700 ring-blue-200',
  emerald: 'bg-emerald-50 text-emerald-700 ring-emerald-200',
  amber: 'bg-amber-50 text-amber-700 ring-amber-200',
  rose: 'bg-rose-50 text-rose-700 ring-rose-200',
  indigo: 'bg-indigo-50 text-indigo-700 ring-indigo-200',
};

export function Badge({
  label,
  tone = 'slate',
  className,
}: {
  label: string;
  tone?: BadgeTone;
  className?: string;
}) {
  return (
    <span
      className={cn(
        'inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium ring-1 ring-inset whitespace-nowrap',
        toneClasses[tone],
        className,
      )}
    >
      {label}
    </span>
  );
}

export function StatusBadge({ status }: { status: string }) {
  const toneMap: Record<string, BadgeTone> = {
    ACTIVE: 'emerald',
    APPROVED: 'blue',
    CONFIRMED: 'blue',
    IN_TRANSIT: 'indigo',
    RECEIVED: 'emerald',
    FULFILLED: 'emerald',
    COMPLETED: 'emerald',
    PARTIALLY_RECEIVED: 'amber',
    PARTIALLY_FULFILLED: 'amber',
    PENDING_APPROVAL: 'amber',
    PENDING_CONFIRMATION: 'amber',
    DRAFT: 'slate',
    RELEASED: 'slate',
    REJECTED: 'rose',
    CANCELLED: 'rose',
    INACTIVE: 'rose',
    LOW_STOCK: 'amber',
    OUT_OF_STOCK: 'rose',
  };
  return <Badge label={status.replaceAll('_', ' ')} tone={toneMap[status] ?? 'slate'} />;
}
