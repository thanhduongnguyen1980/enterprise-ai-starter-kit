import {
  MessageBar,
  MessageBarActions,
  MessageBarBody,
  type MessageBarIntent,
} from '@fluentui/react-components';
import type { ReactNode } from 'react';

export type StatusBannerTone = 'info' | 'warning' | 'success' | 'danger';

export interface StatusBannerProps {
  tone: StatusBannerTone;
  children: ReactNode;
  role?: 'status' | 'alert' | 'note';
  ariaLive?: 'polite' | 'assertive' | 'off';
  action?: ReactNode;
  className?: string;
}

const INTENT_BY_TONE: Record<StatusBannerTone, MessageBarIntent> = {
  info: 'info',
  warning: 'warning',
  success: 'success',
  danger: 'error',
};

/**
 * Official Fluent 2 MessageBar wrapper preserving accessible status/alert semantics.
 */
export function StatusBanner({
  tone,
  children,
  role = 'status',
  ariaLive,
  action,
  className = '',
}: StatusBannerProps) {
  return (
    <MessageBar
      intent={INTENT_BY_TONE[tone]}
      layout="multiline"
      role={role}
      aria-live={ariaLive}
      className={className}
    >
      <MessageBarBody>{children}</MessageBarBody>
      {action ? <MessageBarActions>{action}</MessageBarActions> : null}
    </MessageBar>
  );
}
