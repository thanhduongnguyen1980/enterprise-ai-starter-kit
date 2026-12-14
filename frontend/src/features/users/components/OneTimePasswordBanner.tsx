import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import type { OneTimeCredentialNotice } from '../types';

export interface OneTimePasswordBannerProps {
  notice: OneTimeCredentialNotice;
  onDismiss: () => void;
}

export function OneTimePasswordBanner({ notice, onDismiss }: OneTimePasswordBannerProps) {
  const [copied, setCopied] = useState(false);

  async function handleCopy() {
    try {
      if (navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(notice.temporaryPassword);
        setCopied(true);
      }
    } catch {
      setCopied(false);
    }
  }

  return (
    <div
      role="status"
      aria-live="polite"
      className="rounded-xl border border-amber-300 bg-amber-50 p-5 text-sm text-amber-950 shadow-sm"
    >
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="space-y-1">
          <div className="flex items-center gap-2">
            <span className="rounded-full bg-amber-200 px-2.5 py-0.5 text-xs font-bold uppercase tracking-wide text-amber-950">
              One-Time Credential
            </span>
            <h3 className="font-bold text-amber-950">
              {notice.context === 'CREATED'
                ? `Temporary password issued for new user "${notice.username}"`
                : `Password reset completed for "${notice.username}"`}
            </h3>
          </div>
          <p className="text-amber-900">
            Copy and deliver this temporary password through an approved secure channel. It is shown{' '}
            <strong>once only</strong>, is never stored in plaintext, and requires a mandatory
            password change on next sign-in.
          </p>
        </div>
        <Button variant="secondary" onClick={onDismiss}>
          Dismiss
        </Button>
      </div>

      <div className="mt-4 flex flex-wrap items-center gap-3 rounded-lg border border-amber-200 bg-white px-4 py-3">
        <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
          Temporary Password:
        </span>
        <code
          data-testid="one-time-temporary-password"
          className="select-all rounded bg-slate-100 px-2.5 py-1 font-mono text-sm font-bold text-slate-900"
        >
          {notice.temporaryPassword}
        </code>
        <Button variant="secondary" onClick={() => void handleCopy()}>
          {copied ? 'Copied' : 'Copy'}
        </Button>
      </div>

      <div className="mt-3 flex flex-wrap gap-x-6 gap-y-1 text-xs text-amber-900">
        <span>
          Expires (UTC):{' '}
          <strong className="font-mono tabular-nums">
            {formatUtcDateTime(notice.expiresAtUtc)}
          </strong>
        </span>
        {notice.revokedSessionsCount !== undefined && (
          <span>
            Revoked active sessions: <strong>{notice.revokedSessionsCount}</strong>
          </span>
        )}
      </div>
    </div>
  );
}
