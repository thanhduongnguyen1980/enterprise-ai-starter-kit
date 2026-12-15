import { useCallback, useEffect, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { getUserApi } from './usersApi';
import type { AdminUserDetail } from '../types';

export interface UseUserDetailResult {
  detail: AdminUserDetail | null;
  setDetail: (user: AdminUserDetail) => void;
  loading: boolean;
  error: ProblemDetailPayload | null;
  setError: (problem: ProblemDetailPayload | null) => void;
  reload: () => Promise<void>;
}

export function useUserDetail(userId: string): UseUserDetailResult {
  const [detail, setDetail] = useState<AdminUserDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getUserApi(userId);
      setDetail(data);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Failed to Load User',
          'Could not retrieve user details.',
          `/api/v1/users/${userId}`,
        ),
      );
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    void reload();
  }, [reload]);

  return {
    detail,
    setDetail,
    loading,
    error,
    setError,
    reload,
  };
}
