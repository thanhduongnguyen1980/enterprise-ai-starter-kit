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
    fontWeight: tokens.fontWeightSemibold,
  },
  fullWidth: {
    width: '100%',
  },
  danger: {
    backgroundColor: tokens.colorStatusDangerBackground3,
    borderTopColor: tokens.colorStatusDangerBackground3,
    borderRightColor: tokens.colorStatusDangerBackground3,
    borderBottomColor: tokens.colorStatusDangerBackground3,
    borderLeftColor: tokens.colorStatusDangerBackground3,
    color: tokens.colorNeutralForegroundOnBrand,
    ':hover': {
      backgroundColor: tokens.colorStatusDangerBackground3Hover,
      borderTopColor: tokens.colorStatusDangerBackground3Hover,
      borderRightColor: tokens.colorStatusDangerBackground3Hover,
      borderBottomColor: tokens.colorStatusDangerBackground3Hover,
      borderLeftColor: tokens.colorStatusDangerBackground3Hover,
      color: tokens.colorNeutralForegroundOnBrand,
    },
    ':hover:active': {
      backgroundColor: tokens.colorStatusDangerBackground3Pressed,
      borderTopColor: tokens.colorStatusDangerBackground3Pressed,
      borderRightColor: tokens.colorStatusDangerBackground3Pressed,
      borderBottomColor: tokens.colorStatusDangerBackground3Pressed,
      borderLeftColor: tokens.colorStatusDangerBackground3Pressed,
      color: tokens.colorNeutralForegroundOnBrand,
    },
  },
});

const APPEARANCE_BY_VARIANT: Record<ButtonVariant, FluentButtonProps['appearance']> = {
  primary: 'primary',
  secondary: 'secondary',
  danger: 'primary',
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
