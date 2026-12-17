import { Checkbox, makeStyles, mergeClasses, tokens } from '@fluentui/react-components';
import type { ReactNode } from 'react';
import type { DeskDetail, RoleSummary } from '../types';

const useStyles = makeStyles({
  row: {
    borderLeftWidth: '2px',
    borderLeftStyle: 'solid',
    borderLeftColor: 'transparent',
    backgroundColor: tokens.colorNeutralBackground1,
    ':hover': {
      backgroundColor: tokens.colorSubtleBackgroundHover,
    },
  },
  rowChecked: {
    borderLeftColor: tokens.colorBrandStroke1,
    backgroundColor: tokens.colorNeutralBackground2,
  },
});

export interface RoleSelectorProps {
  roles: RoleSummary[];
  selectedRoles: string[];
  onToggle: (roleCode: string) => void;
  legend: ReactNode;
  disabled?: boolean;
  readOnly?: boolean;
  error?: string;
}

export function RoleSelector({
  roles,
  selectedRoles,
  onToggle,
  legend,
  disabled = false,
  readOnly = false,
  error,
}: RoleSelectorProps) {
  const styles = useStyles();

  return (
    <fieldset className="space-y-2">
      <legend className="text-sm font-medium text-ink">{legend}</legend>
      <div className="grid grid-cols-1 border-t border-stroke sm:grid-cols-2">
        {roles.map((role) => {
          const checked = selectedRoles.includes(role.code);
          return (
            <div
              key={role.roleId}
              className={mergeClasses(
                'flex min-w-0 items-start border-b border-stroke px-2.5 py-2 text-sm transition-colors',
                styles.row,
                checked && styles.rowChecked,
                readOnly && 'opacity-75',
              )}
            >
              <Checkbox
                checked={checked}
                onChange={() => onToggle(role.code)}
                disabled={disabled || readOnly}
                label={
                  <span className="min-w-0 break-words">
                    <span className="block font-mono text-xs font-semibold text-ink">
                      {role.code}
                    </span>
                    <span className="block text-xs text-ink-muted">{role.name}</span>
                  </span>
                }
              />
            </div>
          );
        })}
      </div>
      {error && (
        <p role="alert" className="text-xs font-medium text-status-danger-fg">
          {error}
        </p>
      )}
    </fieldset>
  );
}

export interface DeskSelectorProps {
  desks: DeskDetail[];
  selectedDesks: string[];
  onToggle: (deskId: string) => void;
  legend: ReactNode;
  disabled?: boolean;
  readOnly?: boolean;
  compact?: boolean;
  error?: string;
}

export function DeskSelector({
  desks,
  selectedDesks,
  onToggle,
  legend,
  disabled = false,
  readOnly = false,
  compact = false,
  error,
}: DeskSelectorProps) {
  const styles = useStyles();
  const activeDesks = desks.filter((d) => d.status === 'ACTIVE');

  return (
    <fieldset className="space-y-2">
      <legend className="text-sm font-medium text-ink">{legend}</legend>
      {compact ? (
        <div className="flex flex-wrap gap-x-5 gap-y-1.5 border-y border-stroke py-2">
          {activeDesks.map((desk) => {
            const checked = selectedDesks.includes(desk.deskId);
            return (
              <Checkbox
                key={desk.deskId}
                checked={checked}
                disabled={disabled || readOnly}
                onChange={() => onToggle(desk.deskId)}
                label={<span className="font-mono text-xs font-semibold text-ink">{desk.code}</span>}
              />
            );
          })}
        </div>
      ) : (
        <div className="grid grid-cols-1 border-t border-stroke sm:grid-cols-2">
          {activeDesks.map((desk) => {
            const checked = selectedDesks.includes(desk.deskId);
            return (
              <div
                key={desk.deskId}
                className={mergeClasses(
                  'flex min-w-0 items-start border-b border-stroke px-2.5 py-2 text-sm transition-colors',
                  styles.row,
                  checked && styles.rowChecked,
                  readOnly && 'opacity-75',
                )}
              >
                <Checkbox
                  checked={checked}
                  onChange={() => onToggle(desk.deskId)}
                  disabled={disabled || readOnly}
                  label={
                    <span className="min-w-0 break-words">
                      <span className="block font-mono text-xs font-semibold text-ink">
                        {desk.code}
                      </span>
                      <span className="block text-xs text-ink-muted">{desk.name}</span>
                    </span>
                  }
                />
              </div>
            );
          })}
        </div>
      )}
      {error && (
        <p role="alert" className="text-xs font-medium text-status-danger-fg">
          {error}
        </p>
      )}
    </fieldset>
  );
}
