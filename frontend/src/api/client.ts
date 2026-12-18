import {
  ApiProblemError,
  createTimeoutProblem,
  parseProblemDetail,
} from '../lib/problemDetailMapper';

export interface ApiRequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  idempotencyKey?: string;
  signal?: AbortSignal;
  skipAuthRefresh?: boolean;
  timeoutMs?: number;
}

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '';

// In-memory access token holder (ADR-0002 / frontend/AGENTS.md: never persist tokens in localStorage).
let inMemoryAccessToken: string | null = null;
let accessTokenRefresher: (() => Promise<string | null>) | null = null;
let inFlightTokenRefresh: Promise<string | null> | null = null;

// Auth epoch for stale-token detection (increments on login, logout, password change, role change).
let authEpoch = 0;
let lastKnownAuthEpoch = 0;
const authEpochListeners = new Set<() => void>();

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

// Auth epoch for stale-token detection
export function getAuthEpoch(): number {
  return authEpoch;
}

export function registerAuthEpochListener(listener: () => void): () => void {
  authEpochListeners.add(listener);
  return () => authEpochListeners.delete(listener);
}

function bumpAuthEpoch(): void {
  authEpoch += 1;
  authEpochListeners.forEach((listener) => listener());
}

export function bumpAuthEpochFromProvider(): void {
  bumpAuthEpoch();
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

  const hasTimeout = typeof options.timeoutMs === 'number' && options.timeoutMs > 0;
  const controller = hasTimeout ? new AbortController() : null;
  let timedOut = false;
  let timeoutId: ReturnType<typeof setTimeout> | undefined;

  const onCallerAbort = () => {
    controller?.abort();
  };

  if (controller) {
    if (options.signal?.aborted) {
      controller.abort();
    } else if (options.signal) {
      options.signal.addEventListener('abort', onCallerAbort, { once: true });
    }
    timeoutId = setTimeout(() => {
      timedOut = true;
      controller.abort();
    }, options.timeoutMs);
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method: options.method ?? 'GET',
      headers,
      credentials: 'include',
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      signal: controller ? controller.signal : options.signal,
    });
  } catch (error) {
    if (timedOut) {
      throw new ApiProblemError(
        createTimeoutProblem(
          'Backend Request Timed Out',
          'The backend server took too long to respond and timed out. Please wait a moment and try again.',
          path,
        ),
      );
    }
    throw error;
  } finally {
    if (timeoutId !== undefined) {
      clearTimeout(timeoutId);
    }
    options.signal?.removeEventListener('abort', onCallerAbort);
  }

  // Update last known auth epoch on successful requests
  if (response.ok) {
    lastKnownAuthEpoch = authEpoch;
  }
  return { response, traceId };
}

export async function apiFetch<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  let { response, traceId } = await executeFetch(path, options);

  // Stale-token check: if we got 401 and auth epoch has changed since last successful request,
  // force a token refresh attempt
  if (
    response.status === 401 &&
    !options.skipAuthRefresh &&
    !isAuthBootstrapPath(path) &&
    accessTokenRefresher &&
    authEpoch !== lastKnownAuthEpoch
  ) {
    const refreshedToken = await runSingleFlightRefresh();
    if (refreshedToken) {
      ({ response, traceId } = await executeFetch(path, { ...options, skipAuthRefresh: true }));
    }
  } else if (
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
