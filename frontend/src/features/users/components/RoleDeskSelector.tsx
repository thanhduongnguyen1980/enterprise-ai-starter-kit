import type { ReactNode } from 'react';
import type { DeskDetail, RoleSummary } from '../types';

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
  return (
    <fieldset className="space-y-2">
      <legend className="text-sm font-medium text-slate-700">{legend}</legend>
      <div className="grid gap-2 sm:grid-cols-2">
        {roles.map((role) => {
          const checked = selectedRoles.includes(role.code);
          return (
            <label
              key={role.roleId}
              className={`flex items-start gap-2.5 rounded-lg border p-3 text-sm transition-colors ${
                checked
                  ? 'border-blue-600 bg-blue-50/70'
                  : 'border-slate-200 bg-white hover:bg-slate-50'
              } ${readOnly ? 'opacity-75' : 'cursor-pointer'}`}
            >
              <input
                type="checkbox"
                checked={checked}
                onChange={() => onToggle(role.code)}
                disabled={disabled || readOnly}
                className="mt-0.5 h-4 w-4 rounded border-slate-300 text-blue-700 focus:ring-blue-600"
              />
              <span>
                <span className="block font-semibold text-slate-900">{role.code}</span>
                <span className="block text-xs text-slate-600">{role.name}</span>
              </span>
            </label>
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
  const activeDesks = desks.filter((d) => d.status === 'ACTIVE');

  return (
    <fieldset className="space-y-2">
      <legend className="text-sm font-medium text-slate-700">{legend}</legend>
      {compact ? (
        <div className="flex flex-wrap gap-3">
          {activeDesks.map((desk) => {
            const checked = selectedDesks.includes(desk.deskId);
            return (
              <label
                key={desk.deskId}
                className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-800"
              >
                <input
                  type="checkbox"
                  checked={checked}
                  disabled={disabled || readOnly}
                  onChange={() => onToggle(desk.deskId)}
                  className="h-4 w-4 rounded border-slate-300 text-emerald-700"
                />
                {desk.code}
              </label>
            );
          })}
        </div>
      ) : (
        <div className="grid gap-2 sm:grid-cols-2">
          {activeDesks.map((desk) => {
            const checked = selectedDesks.includes(desk.deskId);
            return (
              <label
                key={desk.deskId}
                className={`flex items-start gap-2.5 rounded-lg border p-3 text-sm transition-colors ${
                  checked
                    ? 'border-emerald-600 bg-emerald-50/70'
                    : 'border-slate-200 bg-white hover:bg-slate-50'
                } ${readOnly ? 'opacity-75' : 'cursor-pointer'}`}
              >
                <input
                  type="checkbox"
                  checked={checked}
                  onChange={() => onToggle(desk.deskId)}
                  disabled={disabled || readOnly}
                  className="mt-0.5 h-4 w-4 rounded border-slate-300 text-emerald-700 focus:ring-emerald-600"
                />
                <span>
                  <span className="block font-semibold text-slate-900">{desk.code}</span>
                  <span className="block text-xs text-slate-600">{desk.name}</span>
                </span>
              </label>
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
