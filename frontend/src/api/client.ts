import { ApiProblemError, parseProblemDetail } from '../lib/problemDetailMapper';

export interface ApiRequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  idempotencyKey?: string;
  signal?: AbortSignal;
  skipAuthRefresh?: boolean;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';

// In-memory access token holder (ADR-0002 / frontend/AGENTS.md: never persist tokens in localStorage).
let inMemoryAccessToken: string | null = null;
let accessTokenRefresher: (() => Promise<string | null>) | null = null;
let inFlightTokenRefresh: Promise<string | null> | null = null;

export function setInMemoryAccessToken(token: string | null): void {
  inMemoryAccessToken = token;
}

export function getInMemoryAccessToken(): string | null {
  return inMemoryAccessToken;
}

export function registerAccessTokenRefresher(refresher: (() => Promise<string | null>) | null): void {
  accessTokenRefresher = refresher;
  inFlightTokenRefresh = null;
}

function randomHex(byteLength: number): string {
  const bytes = new Uint8Array(byteLength);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

export function generateW3cTraceparent(): { traceparent: string; traceId: string } {
  const traceId = randomHex(16);
  const spanId = randomHex(8);
  return {
    traceId,
    traceparent: `00-${traceId}-${spanId}-01`,
  };
}

function isAuthBootstrapPath(path: string): boolean {
  return path.startsWith('/api/v1/auth/login') || path.startsWith('/api/v1/auth/refresh');
}

async function runSingleFlightRefresh(): Promise<string | null> {
  if (!accessTokenRefresher) {
    return null;
  }
  if (!inFlightTokenRefresh) {
    inFlightTokenRefresh = accessTokenRefresher().finally(() => {
      inFlightTokenRefresh = null;
    });
  }
  return inFlightTokenRefresh;
}

async function executeFetch(path: string, options: ApiRequestOptions): Promise<{
  response: Response;
  traceId: string;
}> {
  const { traceparent, traceId } = generateW3cTraceparent();
  const headers = new Headers();
  headers.set('Accept', 'application/json, application/problem+json');
  headers.set('traceparent', traceparent);

  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json');
  }
  if (inMemoryAccessToken) {
    headers.set('Authorization', `Bearer ${inMemoryAccessToken}`);
  }
  if (options.idempotencyKey) {
    headers.set('Idempotency-Key', options.idempotencyKey);
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method ?? 'GET',
    headers,
    credentials: 'include',
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    signal: options.signal,
  });

  return { response, traceId };
}

export async function apiFetch<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  let { response, traceId } = await executeFetch(path, options);

  if (
    response.status === 401 &&
    !options.skipAuthRefresh &&
    !isAuthBootstrapPath(path) &&
    accessTokenRefresher
  ) {
    const refreshedToken = await runSingleFlightRefresh();
    if (refreshedToken) {
      ({ response, traceId } = await executeFetch(path, { ...options, skipAuthRefresh: true }));
    }
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  const responseTraceId = response.headers.get('X-Trace-Id') ?? traceId;

  if (!response.ok) {
    let rawError: unknown = null;
    if (contentType.includes('json')) {
      try {
        rawError = await response.json();
      } catch {
        rawError = null;
      }
    }
    throw new ApiProblemError(parseProblemDetail(rawError, response.status, path, responseTraceId));
  }

  if (contentType.includes('json')) {
    return (await response.json()) as T;
  }
  return undefined as T;
}
