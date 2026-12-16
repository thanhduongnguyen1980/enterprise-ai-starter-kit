import { Checkbox, makeStyles, mergeClasses, tokens } from '@fluentui/react-components';
import type { ReactNode } from 'react';
import type { DeskDetail, RoleSummary } from '../types';

const useStyles = makeStyles({
  card: {
    borderTopColor: tokens.colorNeutralStroke2,
    borderRightColor: tokens.colorNeutralStroke2,
    borderBottomColor: tokens.colorNeutralStroke2,
    borderLeftColor: tokens.colorNeutralStroke2,
    backgroundColor: tokens.colorNeutralBackground1,
    borderRadius: tokens.borderRadiusMedium,
  },
  cardChecked: {
    borderTopColor: tokens.colorBrandStroke1,
    borderRightColor: tokens.colorBrandStroke1,
    borderBottomColor: tokens.colorBrandStroke1,
    borderLeftColor: tokens.colorBrandStroke1,
    backgroundColor: tokens.colorBrandBackground2,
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
      <legend className="text-sm font-medium text-slate-700">{legend}</legend>
      <div className="grid gap-2 sm:grid-cols-2">
        {roles.map((role) => {
          const checked = selectedRoles.includes(role.code);
          return (
            <div
              key={role.roleId}
              className={mergeClasses(
                'flex items-start border p-2 text-sm transition-colors',
                styles.card,
                checked && styles.cardChecked,
                readOnly && 'opacity-75',
              )}
            >
              <Checkbox
                checked={checked}
                onChange={() => onToggle(role.code)}
                disabled={disabled || readOnly}
                label={
                  <span>
                    <span className="block font-semibold text-slate-900">{role.code}</span>
                    <span className="block text-xs text-slate-600">{role.name}</span>
                  </span>
                }
              />
            </div>
          );
        })}
      </div>
      {error && (
        <p role="alert" className="text-xs font-medium text-red-700">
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
      <legend className="text-sm font-medium text-slate-700">{legend}</legend>
      {compact ? (
        <div className="flex flex-wrap gap-2">
          {activeDesks.map((desk) => {
            const checked = selectedDesks.includes(desk.deskId);
            return (
              <div
                key={desk.deskId}
                className={mergeClasses(
                  'inline-flex items-center border px-2 py-1 text-xs font-semibold',
                  styles.card,
                  checked && styles.cardChecked,
                )}
              >
                <Checkbox
                  checked={checked}
                  disabled={disabled || readOnly}
                  onChange={() => onToggle(desk.deskId)}
                  label={desk.code}
                />
              </div>
            );
          })}
        </div>
      ) : (
        <div className="grid gap-2 sm:grid-cols-2">
          {activeDesks.map((desk) => {
            const checked = selectedDesks.includes(desk.deskId);
            return (
              <div
                key={desk.deskId}
                className={mergeClasses(
                  'flex items-start border p-2 text-sm transition-colors',
                  styles.card,
                  checked && styles.cardChecked,
                  readOnly && 'opacity-75',
                )}
              >
                <Checkbox
                  checked={checked}
                  onChange={() => onToggle(desk.deskId)}
                  disabled={disabled || readOnly}
                  label={
                    <span>
                      <span className="block font-semibold text-slate-900">{desk.code}</span>
                      <span className="block text-xs text-slate-600">{desk.name}</span>
                    </span>
                  }
                />
              </div>
            );
          })}
        </div>
      )}
      {error && (
        <p role="alert" className="text-xs font-medium text-red-700">
          {error}
        </p>
      )}
    </fieldset>
  );
}
