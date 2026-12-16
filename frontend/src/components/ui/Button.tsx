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
    backgroundColor: tokens.colorPaletteRedBackground3,
    borderTopColor: tokens.colorPaletteRedBackground3,
    borderRightColor: tokens.colorPaletteRedBackground3,
    borderBottomColor: tokens.colorPaletteRedBackground3,
    borderLeftColor: tokens.colorPaletteRedBackground3,
    color: tokens.colorNeutralForegroundOnBrand,
    ':hover': {
      backgroundColor: '#b91c1c',
      borderTopColor: '#b91c1c',
      borderRightColor: '#b91c1c',
      borderBottomColor: '#b91c1c',
      borderLeftColor: '#b91c1c',
      color: tokens.colorNeutralForegroundOnBrand,
    },
    ':hover:active': {
      backgroundColor: '#991b1b',
      borderTopColor: '#991b1b',
      borderRightColor: '#991b1b',
      borderBottomColor: '#991b1b',
      borderLeftColor: '#991b1b',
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
