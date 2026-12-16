import { ErrorCircle20Regular } from '@fluentui/react-icons';
import type { ProblemDetailPayload } from '../../lib/problemDetailMapper';

export interface ErrorBannerProps {
  problem: ProblemDetailPayload;
}

export function ErrorBanner({ problem }: ErrorBannerProps) {
  return (
    <div
      role="alert"
      className="rounded border border-red-300 bg-red-50 px-4 py-3 text-sm text-red-900"
    >
      <div className="flex items-start gap-2.5">
        <ErrorCircle20Regular aria-hidden="true" className="mt-0.5 shrink-0 text-red-700" />
        <div className="min-w-0 flex-1">
          <div className="font-semibold text-red-950">{problem.title}</div>
          <p className="mt-1 text-red-800">{problem.detail}</p>
          {problem.errors.length > 0 && (
            <ul className="mt-2 list-disc space-y-1 pl-5 text-red-800">
              {problem.errors.map((err) => (
                <li key={`${err.field}-${err.message}`}>
                  <strong className="font-semibold">{err.field}:</strong> {err.message}
                </li>
              ))}
            </ul>
          )}
          <div className="mt-2 flex flex-wrap gap-x-3 gap-y-1 border-t border-red-200 pt-2 text-xs text-red-700">
            <span>
              Error Code: <code className="font-mono font-medium">{problem.errorCode}</code>
            </span>
            <span>
              Trace ID: <code className="font-mono font-medium">{problem.traceId}</code>
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
