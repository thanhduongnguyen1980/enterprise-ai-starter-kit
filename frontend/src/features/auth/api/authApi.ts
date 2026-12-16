import { apiFetch } from '../../../api/client';
import type {
  ChangePasswordRequest,
  LoginRequest,
  LoginResponse,
  UserProfile,
  UserSession,
} from '../types';

export const AUTH_REFRESH_TIMEOUT_MS = 8000;
export const AUTH_LOGIN_TIMEOUT_MS = 90_000;

export function loginApi(payload: LoginRequest): Promise<LoginResponse> {
  return apiFetch<LoginResponse>('/api/v1/auth/login', {
    method: 'POST',
    body: payload,
    skipAuthRefresh: true,
    timeoutMs: AUTH_LOGIN_TIMEOUT_MS,
  });
}

export function refreshSessionApi(): Promise<LoginResponse> {
  return apiFetch<LoginResponse>('/api/v1/auth/refresh', {
    method: 'POST',
    skipAuthRefresh: true,
    timeoutMs: AUTH_REFRESH_TIMEOUT_MS,
  });
}

export function getCurrentUserApi(): Promise<UserProfile> {
  return apiFetch<UserProfile>('/api/v1/auth/me', {
    method: 'GET',
  });
}

export function logoutApi(): Promise<void> {
  return apiFetch<void>('/api/v1/auth/logout', {
    method: 'POST',
    skipAuthRefresh: true,
  });
}

export function logoutAllApi(): Promise<void> {
  return apiFetch<void>('/api/v1/auth/logout-all', {
    method: 'POST',
    skipAuthRefresh: true,
  });
}

export function listSessionsApi(): Promise<UserSession[]> {
  return apiFetch<UserSession[]>('/api/v1/auth/sessions', {
    method: 'GET',
  });
}

export function revokeSessionApi(sessionId: string): Promise<void> {
  return apiFetch<void>(`/api/v1/auth/sessions/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE',
  });
}

export function changePasswordApi(payload: ChangePasswordRequest): Promise<void> {
  return apiFetch<void>('/api/v1/auth/change-password', {
    method: 'POST',
    body: payload,
    skipAuthRefresh: true,
  });
}
