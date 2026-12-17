import {
  Input as FluentInput,
  type InputProps as FluentInputProps,
  makeStyles,
  mergeClasses,
  tokens,
} from '@fluentui/react-components';
import type { ChangeEvent, InputHTMLAttributes } from 'react';

export interface InputProps
  extends Omit<
    InputHTMLAttributes<HTMLInputElement>,
    'size' | 'value' | 'defaultValue' | 'onChange' | 'children' | 'color' | 'type'
  > {
  id: string;
  label: string;
  type?: FluentInputProps['type'];
  error?: string;
  hint?: string;
  value?: string;
  defaultValue?: string;
  onChange?: (event: ChangeEvent<HTMLInputElement>) => void;
  contentBefore?: FluentInputProps['contentBefore'];
  contentAfter?: FluentInputProps['contentAfter'];
}

const useStyles = makeStyles({
  root: {
    width: '100%',
  },
  errorBorder: {
    borderBottomColor: tokens.colorStatusDangerBorder2,
  },
});

export function Input({
  id,
  label,
  error,
  hint,
  className = '',
  contentBefore,
  contentAfter,
  onChange,
  ...rest
}: InputProps) {
  const styles = useStyles();
  const errorId = `${id}-error`;
  const hintId = `${id}-hint`;
  const describedBy = error ? errorId : hint ? hintId : undefined;

  return (
    <div className="min-w-0 space-y-1.5">
      <label htmlFor={id} className="block text-sm font-medium text-ink">
        {label}
      </label>
      <FluentInput
        id={id}
        appearance="outline"
        aria-invalid={error ? 'true' : 'false'}
        aria-describedby={describedBy}
        contentBefore={contentBefore}
        contentAfter={contentAfter}
        onChange={onChange ? (event) => onChange(event) : undefined}
        className={mergeClasses(styles.root, error ? styles.errorBorder : undefined, className)}
        {...rest}
      />
      {error ? (
        <p id={errorId} role="alert" className="text-xs font-medium text-status-danger-fg">
          {error}
        </p>
      ) : hint ? (
        <p id={hintId} className="text-xs text-ink-muted">
          {hint}
        </p>
      ) : null}
    </div>
  );
}
