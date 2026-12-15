import type { components } from '../../api/generated/tfx-v1';

export type AuditEvent = components['schemas']['AuditEventResponse'];
export type AuditEventPage = components['schemas']['AuditEventPageResponse'];

export interface ListAuditEventsParams {
  resourceType?: string;
  resourceId?: string;
  actorId?: string;
  action?: string;
  page?: number;
  size?: number;
}
