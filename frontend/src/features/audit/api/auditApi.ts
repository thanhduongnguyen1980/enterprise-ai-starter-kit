import { apiFetch } from '../../../api/client';
import type { AuditEventPage, ListAuditEventsParams } from '../types';

export function listAuditEventsApi(params: ListAuditEventsParams = {}): Promise<AuditEventPage> {
  const search = new URLSearchParams();
  if (params.resourceType?.trim()) {
    search.set('resourceType', params.resourceType.trim());
  }
  if (params.resourceId?.trim()) {
    search.set('resourceId', params.resourceId.trim());
  }
  if (params.actorId?.trim()) {
    search.set('actorId', params.actorId.trim());
  }
  if (params.action?.trim()) {
    search.set('action', params.action.trim());
  }
  if (params.page !== undefined) {
    search.set('page', String(params.page));
  }
  if (params.size !== undefined) {
    search.set('size', String(params.size));
  }
  const qs = search.toString();
  return apiFetch<AuditEventPage>(qs ? `/api/v1/audit-events?${qs}` : '/api/v1/audit-events', {
    method: 'GET',
  });
}
