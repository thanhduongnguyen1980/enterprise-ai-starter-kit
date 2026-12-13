import type { ProblemDetailPayload } from '../../lib/problemDetailMapper';

export interface ErrorBannerProps {
  problem: ProblemDetailPayload;
}

export function ErrorBanner({ problem }: ErrorBannerProps) {
  return (
    <div
      role="alert"
      style={{
        border: '1px solid #b91c1c',
        backgroundColor: '#fef2f2',
        color: '#7f1d1d',
        borderRadius: '6px',
        padding: '12px 16px',
      }}
    >
      <div style={{ fontWeight: 600 }}>{problem.title}</div>
      <p style={{ margin: '4px 0' }}>{problem.detail}</p>
      {problem.errors.length > 0 && (
        <ul style={{ margin: '8px 0 4px 18px', padding: 0 }}>
          {problem.errors.map((err) => (
            <li key={`${err.field}-${err.message}`}>
              <strong>{err.field}:</strong> {err.message}
            </li>
          ))}
        </ul>
      )}
      <div style={{ fontSize: '0.85rem', marginTop: '6px' }}>
        Error Code: <code>{problem.errorCode}</code> | Trace ID: <code>{problem.traceId}</code>
      </div>
    </div>
  );
}
