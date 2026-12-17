import {
  Button as FluentButton,
  type ButtonProps as FluentButtonProps,
  makeStyles,
  mergeClasses,
  tokens,
} from '@fluentui/react-components';
import type { ButtonHTMLAttributes } from 'react';

export type ButtonVariant = 'primary' | 'secondary' | 'danger' | 'ghost';

export interface ButtonProps
  extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'color' | 'size'> {
  variant?: ButtonVariant;
  size?: FluentButtonProps['size'];
  fullWidth?: boolean;
  icon?: FluentButtonProps['icon'];
}

const useStyles = makeStyles({
  base: {
    maxWidth: '100%',
    fontWeight: tokens.fontWeightSemibold,
  },
  fullWidth: {
    width: '100%',
  },
  /**
   * Fluent 2 flat destructive control: flat white surface with 1px danger hairline
   * and crimson ink, shifting to whisper-quiet tint on hover — avoids saturated Bootstrap .btn-danger.
   */
  danger: {
    backgroundColor: tokens.colorNeutralBackground1,
    borderTopColor: tokens.colorStatusDangerBorder1,
    borderRightColor: tokens.colorStatusDangerBorder1,
    borderBottomColor: tokens.colorStatusDangerBorder1,
    borderLeftColor: tokens.colorStatusDangerBorder1,
    color: tokens.colorStatusDangerForeground1,
    ':hover': {
      backgroundColor: tokens.colorStatusDangerBackground1,
      borderTopColor: tokens.colorStatusDangerBorder2,
      borderRightColor: tokens.colorStatusDangerBorder2,
      borderBottomColor: tokens.colorStatusDangerBorder2,
      borderLeftColor: tokens.colorStatusDangerBorder2,
      color: tokens.colorStatusDangerForeground1,
    },
    ':hover:active': {
      backgroundColor: tokens.colorStatusDangerBackground2,
      borderTopColor: tokens.colorStatusDangerBorder2,
      borderRightColor: tokens.colorStatusDangerBorder2,
      borderBottomColor: tokens.colorStatusDangerBorder2,
      borderLeftColor: tokens.colorStatusDangerBorder2,
      color: tokens.colorStatusDangerForeground2,
    },
    ':focus-visible': {
      borderTopColor: tokens.colorStrokeFocus2,
      borderRightColor: tokens.colorStrokeFocus2,
      borderBottomColor: tokens.colorStrokeFocus2,
      borderLeftColor: tokens.colorStrokeFocus2,
      boxShadow: `0 0 0 ${tokens.strokeWidthThin} ${tokens.colorStrokeFocus2} inset`,
    },
    ':disabled': {
      backgroundColor: tokens.colorNeutralBackgroundDisabled,
      borderTopColor: tokens.colorNeutralStrokeDisabled,
      borderRightColor: tokens.colorNeutralStrokeDisabled,
      borderBottomColor: tokens.colorNeutralStrokeDisabled,
      borderLeftColor: tokens.colorNeutralStrokeDisabled,
      color: tokens.colorNeutralForegroundDisabled,
    },
    ':disabled:hover': {
      backgroundColor: tokens.colorNeutralBackgroundDisabled,
      borderTopColor: tokens.colorNeutralStrokeDisabled,
      borderRightColor: tokens.colorNeutralStrokeDisabled,
      borderBottomColor: tokens.colorNeutralStrokeDisabled,
      borderLeftColor: tokens.colorNeutralStrokeDisabled,
      color: tokens.colorNeutralForegroundDisabled,
    },
  },
});

const APPEARANCE_BY_VARIANT: Record<ButtonVariant, FluentButtonProps['appearance']> = {
  primary: 'primary',
  secondary: 'secondary',
  danger: 'secondary',
  ghost: 'subtle',
};

export function Button({
  variant = 'primary',
  size = 'medium',
  fullWidth = false,
  className = '',
  type = 'button',
  icon,
  children,
  ...rest
}: ButtonProps) {
  const styles = useStyles();

  return (
    <FluentButton
      type={type}
      size={size}
      appearance={APPEARANCE_BY_VARIANT[variant]}
      icon={icon}
      className={mergeClasses(
        styles.base,
        fullWidth && styles.fullWidth,
        variant === 'danger' && styles.danger,
        className,
      )}
      {...rest}
    >
      {children}
    </FluentButton>
  );
}
