import type { ReactNode } from 'react';

export type BadgeTone = 'success' | 'danger' | 'warning' | 'neutral' | 'info';

export interface StatusBadgeProps {
  tone: BadgeTone;
  size?: 'small' | 'medium';
  children: ReactNode;
  className?: string;
}

const SURFACE_BY_TONE: Record<BadgeTone, string> = {
  success: 'border-stroke bg-surface-subtle text-ink',
  neutral: 'border-stroke bg-surface-subtle text-ink-secondary',
  info: 'border-stroke bg-surface-subtle text-ink',
  warning: 'border-status-warning-border bg-status-warning-bg text-ink',
  danger: 'border-status-danger-border bg-status-danger-bg text-ink',
};

const DOT_BY_TONE: Record<BadgeTone, string> = {
  success: 'bg-status-success-fg',
  neutral: 'bg-ink-subtle',
  info: 'bg-brand',
  warning: 'bg-status-warning-fg',
  danger: 'bg-status-danger-fg',
};

/**
 * Microsoft Fluent 2 flat status indicator: 1px hairline border, neutral/whisper-quiet surface,
 * crisp 6px semantic dot, and high-contrast neutral ink — avoids saturated Bootstrap .badge pills.
 */
export function StatusBadge({
  tone,
  size = 'small',
  children,
  className = '',
}: StatusBadgeProps) {
  const sizeClass = size === 'medium' ? 'px-2.5 py-0.5 text-xs' : 'px-2 py-0.5 text-[11px]';

  return (
    <span
      className={`inline-flex max-w-full shrink-0 items-center gap-1.5 whitespace-nowrap rounded border font-medium leading-4 ${sizeClass} ${SURFACE_BY_TONE[tone]} ${className}`.trim()}
    >
      <span aria-hidden="true" className={`h-1.5 w-1.5 shrink-0 rounded-full ${DOT_BY_TONE[tone]}`} />
      <span>{children}</span>
    </span>
  );
}
