import { useCallback, useEffect, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { listSessionsApi } from './authApi';
import type { UserSession } from '../types';

export interface UseSessionsResult {
  sessions: UserSession[];
  loading: boolean;
  error: ProblemDetailPayload | null;
  setError: (problem: ProblemDetailPayload | null) => void;
  reload: () => Promise<void>;
}

export function useSessions(): UseSessionsResult {
  const [sessions, setSessions] = useState<UserSession[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await listSessionsApi();
      setSessions(data);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Unable to Load Sessions',
          'Could not fetch active sessions.',
          '/api/v1/auth/sessions',
        ),
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  return {
    sessions,
    loading,
    error,
    setError,
    reload,
  };
}
