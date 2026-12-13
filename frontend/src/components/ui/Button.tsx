import type { ButtonHTMLAttributes } from 'react';

export type ButtonVariant = 'primary' | 'secondary' | 'danger';

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
}

const VARIANT_STYLES: Record<ButtonVariant, { background: string; color: string; border: string }> = {
  primary: { background: '#1d4ed8', color: '#ffffff', border: '1px solid #1d4ed8' },
  secondary: { background: '#ffffff', color: '#111827', border: '1px solid #d1d5db' },
  danger: { background: '#b91c1c', color: '#ffffff', border: '1px solid #b91c1c' },
};

export function Button({ variant = 'primary', style, type = 'button', ...rest }: ButtonProps) {
  const theme = VARIANT_STYLES[variant];
  return (
    <button
      type={type}
      style={{
        padding: '8px 14px',
        borderRadius: '6px',
        fontWeight: 600,
        cursor: rest.disabled ? 'not-allowed' : 'pointer',
        opacity: rest.disabled ? 0.6 : 1,
        ...theme,
        ...style,
      }}
      {...rest}
    />
  );
}
