import { useCallback, useEffect, useRef, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import type { PendingApprovalSummary } from '../types';
import { getPendingApprovals } from './fxDealsApi';

export const FX_DEALS_UPDATED_EVENT = 'tfx:fx-deals-updated';
export const DEFAULT_POLL_INTERVAL_MS = 30_000;

/**
 * Lightweight event seam so mutations (and future SSE listeners) can invalidate
 * both the header pending-approval badge and any open FX Spot blotter view.
 */
export function notifyFxDealsUpdated(): void {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent(FX_DEALS_UPDATED_EVENT));
  }
}

export interface UsePendingApprovalsOptions {
  enabled: boolean;
  limit?: number;
  pollIntervalMs?: number;
}

export function usePendingApprovals({
  enabled,
  limit = 5,
  pollIntervalMs = DEFAULT_POLL_INTERVAL_MS,
}: UsePendingApprovalsOptions) {
  const [data, setData] = useState<PendingApprovalSummary>({ pendingCount: 0, items: [] });
  const [loading, setLoading] = useState<boolean>(enabled);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);
  const activeAbortRef = useRef<AbortController | null>(null);
  const hasLoadedRef = useRef(false);

  const refresh = useCallback(
    async (options?: { background?: boolean }) => {
      if (!enabled) {
        return;
      }
      activeAbortRef.current?.abort();
      const controller = new AbortController();
      activeAbortRef.current = controller;

      if (!options?.background || !hasLoadedRef.current) {
        setLoading(true);
      }
      setError(null);

      try {
        const result = await getPendingApprovals(limit, controller.signal);
        if (!controller.signal.aborted) {
          hasLoadedRef.current = true;
          setData(result);
        }
      } catch (err) {
        if (!controller.signal.aborted) {
          setError(
            toProblemDetail(
              err,
              'Failed to Load Pending Approvals',
              'Could not retrieve 4-eyes pending approvals from the server.',
              '/api/v1/fx-deals/pending-approvals',
            ),
          );
        }
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
        }
      }
    },
    [enabled, limit],
  );

  useEffect(() => {
    if (!enabled) {
      activeAbortRef.current?.abort();
      hasLoadedRef.current = false;
      setData({ pendingCount: 0, items: [] });
      setLoading(false);
      setError(null);
      return;
    }

    void refresh();

    const intervalId = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        void refresh({ background: true });
      }
    }, pollIntervalMs);

    const handleFocus = () => {
      if (document.visibilityState === 'visible') {
        void refresh({ background: true });
      }
    };

    const handleDealsUpdated = () => {
      void refresh({ background: true });
    };

    window.addEventListener('focus', handleFocus);
    document.addEventListener('visibilitychange', handleFocus);
    window.addEventListener(FX_DEALS_UPDATED_EVENT, handleDealsUpdated);

    return () => {
      activeAbortRef.current?.abort();
      window.clearInterval(intervalId);
      window.removeEventListener('focus', handleFocus);
      document.removeEventListener('visibilitychange', handleFocus);
      window.removeEventListener(FX_DEALS_UPDATED_EVENT, handleDealsUpdated);
    };
  }, [enabled, pollIntervalMs, refresh]);

  return {
    pendingCount: data.pendingCount,
    items: data.items,
    loading,
    error,
    refresh,
  };
}
