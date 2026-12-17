import { MessageBar, MessageBarBody, MessageBarTitle } from '@fluentui/react-components';
import type { ProblemDetailPayload } from '../../lib/problemDetailMapper';

export interface ErrorBannerProps {
  problem: ProblemDetailPayload;
}

export function ErrorBanner({ problem }: ErrorBannerProps) {
  return (
    <MessageBar intent="error" layout="multiline" role="alert">
      <MessageBarBody>
        <MessageBarTitle>{problem.title}</MessageBarTitle>
        <p className="mt-1 text-ink-secondary">{problem.detail}</p>
        {problem.errors.length > 0 && (
          <ul className="mt-2 list-disc space-y-1 pl-5 text-ink-secondary">
            {problem.errors.map((err) => (
              <li key={`${err.field}-${err.message}`}>
                <strong className="font-semibold text-ink">{err.field}:</strong> {err.message}
              </li>
            ))}
          </ul>
        )}
        <div className="mt-2 flex flex-wrap gap-x-3 gap-y-1 border-t border-status-danger-border pt-1.5 text-xs text-ink-muted">
          <span className="min-w-0 break-all">
            Error Code: <code className="font-mono font-medium text-ink">{problem.errorCode}</code>
          </span>
          <span className="min-w-0 break-all">
            Trace ID: <code className="font-mono font-medium text-ink">{problem.traceId}</code>
          </span>
        </div>
      </MessageBarBody>
    </MessageBar>
  );
}
