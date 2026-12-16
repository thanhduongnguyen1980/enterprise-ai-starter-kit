import { useState } from 'react';
import { Button } from '../../components/ui/Button';
import { CommandBar } from '../../components/ui/CommandBar';
import { ErrorBanner } from '../../components/ui/ErrorBanner';
import { PageHeader } from '../../components/ui/PageHeader';
import { StatusBadge } from '../../components/ui/StatusBadge';
import {
  createClientValidationProblem,
  createNetworkProblem,
  type ProblemDetailPayload,
} from '../../lib/problemDetailMapper';

type AsyncDemoState = 'loading' | 'empty' | 'error-network' | 'error-validation' | 'success';

const VALIDATION_PROBLEM: ProblemDetailPayload = createClientValidationProblem(
  'Spot rate deviates beyond ±200 bps tolerance for USD/VND.',
  '/api/v1/fx-deals',
  [
    { field: 'spotRate', message: 'Rate 26500.00 exceeds reference rate band [24906.70 .. 25923.30].' },
    { field: 'valueDate', message: '2026-12-20 is not a valid T+2 settlement business day.' },
  ],
);

const NETWORK_PROBLEM: ProblemDetailPayload = createNetworkProblem(
  'Service Unavailable',
  'Unable to reach FX Deal service. Verify connection and reference Trace ID if retrying.',
  '/api/v1/fx-deals',
);

export function AsyncStatesPlaygroundPage() {
  const [state, setState] = useState<AsyncDemoState>('error-validation');

  return (
    <div className="space-y-6">
      <PageHeader
        title="Async States: Loading, Empty, Error (RFC 7807) & Success"
        subtitle="Mandatory 4-state coverage required by api-error-security.md §3 for every asynchronous view."
        actions={<StatusBadge tone="info">State: {state}</StatusBadge>}
      />

      <CommandBar>
        <Button variant={state === 'loading' ? 'primary' : 'secondary'} onClick={() => setState('loading')}>
          Loading
        </Button>
        <Button variant={state === 'empty' ? 'primary' : 'secondary'} onClick={() => setState('empty')}>
          Empty
        </Button>
        <Button
          variant={state === 'error-validation' ? 'primary' : 'secondary'}
          onClick={() => setState('error-validation')}
        >
          RFC 7807 Validation
        </Button>
        <Button
          variant={state === 'error-network' ? 'primary' : 'secondary'}
          onClick={() => setState('error-network')}
        >
          Network Problem
        </Button>
        <Button variant={state === 'success' ? 'primary' : 'secondary'} onClick={() => setState('success')}>
          Success
        </Button>
      </CommandBar>

      {state === 'loading' && (
        <div role="status" aria-label="Loading deals" className="divide-y divide-slate-200 border-y border-slate-200">
          {[1, 2, 3, 4].map((idx) => (
            <div key={idx} className="flex h-10 items-center justify-between gap-4 px-2">
              <div className="h-3.5 w-32 animate-pulse rounded bg-slate-200" />
              <div className="h-3.5 w-24 animate-pulse rounded bg-slate-100" />
              <div className="h-3.5 w-28 animate-pulse rounded bg-slate-200" />
            </div>
          ))}
        </div>
      )}

      {state === 'empty' && (
        <div className="border-y border-slate-200 bg-white px-4 py-10 text-center">
          <h3 className="text-sm font-semibold text-slate-900">No FX Spot Deals Match Filter</h3>
          <p className="mt-1 text-xs text-slate-600">
            Clear desk or status filters, or capture a new FX Spot deal.
          </p>
          <div className="mt-4">
            <Button variant="secondary" onClick={() => setState('success')}>
              Reset Filters
            </Button>
          </div>
        </div>
      )}

      {state === 'error-validation' && <ErrorBanner problem={VALIDATION_PROBLEM} />}
      {state === 'error-network' && <ErrorBanner problem={NETWORK_PROBLEM} />}

      {state === 'success' && (
        <div
          role="status"
          className="flex flex-wrap items-center justify-between gap-3 rounded border border-emerald-300 bg-emerald-50 px-4 py-3 text-sm text-emerald-900"
        >
          <div>
            <span className="font-semibold text-emerald-950">Deal Submitted Successfully</span>
            <p className="mt-0.5 text-xs text-emerald-800">
              Deal <code className="font-mono font-semibold">FX-2026-0148</code> routed to 4-Eyes
              Checker queue (Desk <code className="font-mono">FX_HCM</code>).
            </p>
          </div>
          <StatusBadge tone="success">PENDING_APPROVAL</StatusBadge>
        </div>
      )}
    </div>
  );
}
