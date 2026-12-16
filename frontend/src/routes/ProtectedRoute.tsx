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
        className="flex min-h-screen items-center justify-center bg-white px-4 text-sm text-slate-600"
      >
        <div className="flex items-start gap-3 rounded border border-slate-200 bg-slate-50 px-5 py-3">
          <span
            aria-hidden="true"
            className="mt-0.5 h-4 w-4 shrink-0 animate-spin rounded-full border-2 border-blue-600/30 border-t-blue-700"
          />
          <div>
            <p className="font-medium text-slate-800">Authenticating user...</p>
            <p className="mt-0.5 text-xs text-slate-600">
              Verifying session with the backend server.
            </p>
          </div>
        </div>
      </div>
    );
  }

  if (status !== 'authenticated') {
    return null;
  }

  return <>{children}</>;
}
