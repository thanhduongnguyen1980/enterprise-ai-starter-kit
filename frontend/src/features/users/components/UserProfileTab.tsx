import { LockClosed20Regular, Save20Regular } from '@fluentui/react-icons';
import { useEffect, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { Input } from '../../../components/ui/Input';
import { formatUtcDateTime } from '../../../lib/formatUtcDate';
import {
  ApiProblemError,
  mapFieldErrors,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { updateUserApi } from '../api/usersApi';
import type { AdminUserDetail, DeskDetail } from '../types';
import { DeskSelector } from './RoleDeskSelector';

export interface UserProfileTabProps {
  detail: AdminUserDetail;
  desks: DeskDetail[];
  canAdmin: boolean;
  busy: boolean;
  onBusyChange: (busy: boolean) => void;
  onError: (problem: ProblemDetailPayload | null) => void;
  onSuccess: (message: string | null) => void;
  onUpdated: (user: AdminUserDetail) => void;
}

export function UserProfileTab({
  detail,
  desks,
  canAdmin,
  busy,
  onBusyChange,
  onError,
  onSuccess,
  onUpdated,
}: UserProfileTabProps) {
  const [fullName, setFullName] = useState(detail.fullName);
  const [email, setEmail] = useState(detail.email);
  const [selectedDesks, setSelectedDesks] = useState<string[]>(() =>
    detail.desks.map((d) => d.deskId),
  );
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    setFullName(detail.fullName);
    setEmail(detail.email);
    setSelectedDesks(detail.desks.map((d) => d.deskId));
  }, [detail]);

  const isDisabled = detail.status === 'DISABLED';

  function toggleDesk(deskId: string) {
    setSelectedDesks((prev) =>
      prev.includes(deskId) ? prev.filter((id) => id !== deskId) : [...prev, deskId],
    );
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);
    onSuccess(null);
    setFieldErrors({});
    onBusyChange(true);
    try {
      const updated = await updateUserApi(detail.userId, {
        fullName: fullName.trim(),
        email: email.trim().toLowerCase(),
        deskIds: selectedDesks,
        expectedVersion: detail.version,
      });
      onUpdated(updated);
      onSuccess('User profile updated successfully.');
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Profile Update Failed',
          'Could not save profile changes. Verify connectivity and try again.',
          `/api/v1/users/${detail.userId}`,
        ),
      );
      if (err instanceof ApiProblemError) {
        setFieldErrors(mapFieldErrors(err.problem.errors));
      }
    } finally {
      onBusyChange(false);
    }
  }

  return (
    <div className="space-y-6">
      {detail.lockedReason && (
        <div className="flex items-start gap-2.5 rounded border border-red-200 bg-red-50 p-4 text-sm text-red-900">
          <LockClosed20Regular aria-hidden="true" className="mt-0.5 shrink-0 text-red-700" />
          <div>
            <div className="font-semibold">Administrative Lock Metadata</div>
            <p className="mt-1">Reason: {detail.lockedReason}</p>
            <p className="mt-1 font-mono text-xs tabular-nums text-red-800">
              Locked At: {detail.lockedAtUtc ? formatUtcDateTime(detail.lockedAtUtc) : '—'} · Locked
              By: {detail.lockedBy ?? '—'}
            </p>
          </div>
        </div>
      )}

      <dl className="grid grid-cols-1 divide-y divide-slate-200 border-y border-slate-200 bg-white text-xs sm:grid-cols-3 sm:divide-x sm:divide-y-0">
        <div className="py-3 sm:pr-4">
          <dt className="font-semibold uppercase text-slate-600">Last Login (UTC)</dt>
          <dd className="mt-1 font-mono tabular-nums text-slate-900">
            {detail.lastLoginAtUtc ? formatUtcDateTime(detail.lastLoginAtUtc) : 'Never'}
          </dd>
        </div>
        <div className="py-3 sm:px-4">
          <dt className="font-semibold uppercase text-slate-600">Created (UTC)</dt>
          <dd className="mt-1 font-mono tabular-nums text-slate-900">
            {formatUtcDateTime(detail.createdAtUtc)}
          </dd>
        </div>
        <div className="py-3 sm:pl-4">
          <dt className="font-semibold uppercase text-slate-600">Password Updated (UTC)</dt>
          <dd className="mt-1 font-mono tabular-nums text-slate-900">
            {detail.passwordChangedAtUtc
              ? formatUtcDateTime(detail.passwordChangedAtUtc)
              : 'Initial / Seeded'}
          </dd>
        </div>
      </dl>

      <form className="space-y-4" onSubmit={handleSubmit} noValidate>
        <div className="grid grid-cols-1 gap-x-8 gap-y-4 md:grid-cols-2">
          <Input
            id="edit-fullname"
            label="Full Name"
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            error={fieldErrors.fullName}
            disabled={!canAdmin || isDisabled || busy}
          />
          <Input
            id="edit-email"
            label="Work Email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            error={fieldErrors.email}
            disabled={!canAdmin || isDisabled || busy}
          />
        </div>

        <DeskSelector
          desks={desks}
          selectedDesks={selectedDesks}
          onToggle={toggleDesk}
          legend="Assigned Desks (Anti-IDOR)"
          disabled={busy}
          readOnly={!canAdmin || isDisabled}
        />

        {canAdmin && (
          <div className="flex justify-end">
            <Button type="submit" icon={<Save20Regular />} disabled={busy || isDisabled}>
              {busy ? 'Saving...' : 'Save Profile Changes'}
            </Button>
          </div>
        )}
      </form>
    </div>
  );
}
