import { useCallback, useEffect, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { listAuditEventsApi } from './auditApi';
import type { AuditEventPage } from '../types';

export interface UseAuditEventsOptions {
  resourceType: string;
  resourceId: string;
  pageSize?: number;
  enabled?: boolean;
}

export interface UseAuditEventsResult {
  auditPage: AuditEventPage | null;
  page: number;
  setPage: (updater: number | ((prev: number) => number)) => void;
  loading: boolean;
  error: ProblemDetailPayload | null;
  reload: () => Promise<void>;
}

export function useAuditEvents({
  resourceType,
  resourceId,
  pageSize = 15,
  enabled = true,
}: UseAuditEventsOptions): UseAuditEventsResult {
  const [page, setPage] = useState(0);
  const [auditPage, setAuditPage] = useState<AuditEventPage | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  useEffect(() => {
    setPage(0);
  }, [resourceType, resourceId]);

  const reload = useCallback(async () => {
    if (!enabled) {
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const result = await listAuditEventsApi({
        resourceType,
        resourceId,
        page,
        size: pageSize,
      });
      setAuditPage(result);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Unable to Load Audit Events',
          'Could not retrieve audit trail records. Verify connectivity and try again.',
          '/api/v1/audit-events',
        ),
      );
    } finally {
      setLoading(false);
    }
  }, [enabled, page, pageSize, resourceId, resourceType]);

  useEffect(() => {
    if (enabled) {
      void reload();
    }
  }, [enabled, reload]);

  return {
    auditPage,
    page,
    setPage,
    loading,
    error,
    reload,
  };
}
