import { useEffect, type ReactNode } from 'react';
import { useAuth } from '../features/auth/context/AuthProvider';
import { useRouter } from './RouterContext';

export interface ProtectedRouteProps {
  children: ReactNode;
}

export function ProtectedRoute({ children }: ProtectedRouteProps) {
  const { status } = useAuth();
  const { pathname, navigate } = useRouter();

  useEffect(() => {
    if (status === 'unauthenticated') {
      navigate('/login', { replace: true, redirectAfterLogin: pathname });
    }
  }, [status, pathname, navigate]);

  if (status === 'initializing') {
    return (
      <div
        role="status"
        className="flex min-h-screen items-center justify-center bg-slate-50 px-4 text-sm text-slate-600"
      >
        <div className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white px-5 py-4 shadow-sm">
          <span
            aria-hidden="true"
            className="h-4 w-4 animate-spin rounded-full border-2 border-blue-600/30 border-t-blue-700"
          />
          <span>Restoring secure session...</span>
        </div>
      </div>
    );
  }

  if (status !== 'authenticated') {
    return null;
  }

  return <>{children}</>;
}
