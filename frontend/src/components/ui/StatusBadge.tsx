import {
  Badge as FluentBadge,
  type BadgeProps as FluentBadgeProps,
} from '@fluentui/react-components';
import type { ReactNode } from 'react';

export type BadgeTone = 'success' | 'danger' | 'warning' | 'neutral' | 'info';

export interface StatusBadgeProps {
  tone: BadgeTone;
  size?: FluentBadgeProps['size'];
  children: ReactNode;
  className?: string;
}

const FLUENT_COLOR_BY_TONE: Record<BadgeTone, FluentBadgeProps['color']> = {
  success: 'success',
  danger: 'danger',
  warning: 'warning',
  neutral: 'subtle',
  info: 'brand',
};

export function StatusBadge({
  tone,
  size = 'small',
  children,
  className = '',
}: StatusBadgeProps) {
  return (
    <FluentBadge
      appearance="tint"
      shape="rounded"
      size={size}
      color={FLUENT_COLOR_BY_TONE[tone]}
      className={className}
    >
      {children}
    </FluentBadge>
  );
}
