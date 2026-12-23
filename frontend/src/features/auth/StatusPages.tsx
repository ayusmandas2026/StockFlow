import { ShieldAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Button } from '../../components/ui/Button';

export function ForbiddenPage() {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-20 text-center">
      <div className="rounded-full bg-rose-50 p-4 text-rose-600">
        <ShieldAlert className="h-8 w-8" />
      </div>
      <h1 className="text-xl font-semibold text-slate-900">Access denied (403)</h1>
      <p className="max-w-md text-sm text-slate-500">
        Your role does not have permission to access this module. Contact an administrator if you require access.
      </p>
      <Link to="/">
        <Button variant="secondary">Return to Dashboard</Button>
      </Link>
    </div>
  );
}

export function NotFoundPage() {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-20 text-center">
      <h1 className="text-xl font-semibold text-slate-900">Page not found (404)</h1>
      <p className="text-sm text-slate-500">The requested route does not exist.</p>
      <Link to="/">
        <Button variant="secondary">Return to Dashboard</Button>
      </Link>
    </div>
  );
}
