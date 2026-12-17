import {
  MessageBar,
  MessageBarActions,
  MessageBarBody,
  MessageBarTitle,
} from '@fluentui/react-components';
import { Checkmark20Regular, Copy20Regular, Dismiss20Regular } from '@fluentui/react-icons';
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
    <MessageBar intent="warning" layout="multiline" role="status" aria-live="polite">
      <MessageBarBody>
        <MessageBarTitle>
          {notice.context === 'CREATED'
            ? `One-Time Credential Issued for "${notice.username}"`
            : `Password Reset Completed for "${notice.username}"`}
        </MessageBarTitle>
        <p className="mt-1 text-ink-secondary">
          Copy and deliver this temporary password through an approved secure channel. It is shown{' '}
          <strong>once only</strong>, is never stored in plaintext, and requires a mandatory
          password change on next sign-in.
        </p>

        <div className="mt-3 flex flex-wrap items-center gap-3 border-y border-stroke bg-surface px-3 py-2">
          <span className="text-xs font-semibold text-ink-muted">Temporary Password:</span>
          <code
            data-testid="one-time-temporary-password"
            className="min-w-0 select-all break-all rounded bg-surface-subtle px-2 py-0.5 font-mono text-sm font-bold text-ink"
          >
            {notice.temporaryPassword}
          </code>
          <Button
            variant="secondary"
            size="small"
            icon={copied ? <Checkmark20Regular /> : <Copy20Regular />}
            onClick={() => void handleCopy()}
          >
            {copied ? 'Copied' : 'Copy'}
          </Button>
        </div>

        <div className="mt-2 flex flex-wrap gap-x-6 gap-y-1 text-xs text-ink-muted">
          <span>
            Expires (UTC):{' '}
            <strong className="font-mono tabular-nums text-ink">
              {formatUtcDateTime(notice.expiresAtUtc)}
            </strong>
          </span>
          {notice.revokedSessionsCount !== undefined && (
            <span>
              Revoked active sessions:{' '}
              <strong className="tabular-nums text-ink">{notice.revokedSessionsCount}</strong>
            </span>
          )}
        </div>
      </MessageBarBody>
      <MessageBarActions
        containerAction={
          <Button
            variant="ghost"
            size="small"
            icon={<Dismiss20Regular />}
            onClick={onDismiss}
          >
            Dismiss
          </Button>
        }
      />
    </MessageBar>
  );
}
