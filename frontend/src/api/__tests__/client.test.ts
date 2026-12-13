import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiFetch, setInMemoryAccessToken } from '../client';
import { ApiProblemError } from '../../lib/problemDetailMapper';

describe('apiFetch', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('sends Authorization from RAM, credentials include, traceparent, and Idempotency-Key', async () => {
    setInMemoryAccessToken('test-jwt-token');
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      }),
    );

    const data = await apiFetch<{ ok: boolean }>('/api/v1/fx-deals', {
      method: 'POST',
      body: { currencyPair: 'USD/VND' },
      idempotencyKey: '11111111-1111-4111-8111-111111111111',
    });

    expect(data).toEqual({ ok: true });
    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [, init] = fetchSpy.mock.calls[0]!;
    expect(init?.credentials).toBe('include');
    const headers = init?.headers as Headers;
    expect(headers.get('Authorization')).toBe('Bearer test-jwt-token');
    expect(headers.get('Idempotency-Key')).toBe('11111111-1111-4111-8111-111111111111');
    expect(headers.get('traceparent')).toMatch(/^00-[0-9a-f]{32}-[0-9a-f]{16}-01$/);
  });

  it('throws typed ApiProblemError on RFC 7807 error response', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(
        JSON.stringify({
          type: 'https://errors.enterprise.internal/maker-checker-violation',
          title: 'Maker-Checker Violation',
          status: 403,
          detail: 'Creator cannot approve own deal.',
          instance: '/api/v1/fx-deals/1/approve',
          errorCode: 'MAKER_CHECKER_VIOLATION',
          traceId: 'trace-xyz',
          errors: [],
        }),
        {
          status: 403,
          headers: { 'content-type': 'application/problem+json' },
        },
      ),
    );

    await expect(apiFetch('/api/v1/fx-deals/1/approve', { method: 'POST' })).rejects.toMatchObject({
      name: 'ApiProblemError',
      problem: {
        status: 403,
        errorCode: 'MAKER_CHECKER_VIOLATION',
        traceId: 'trace-xyz',
      },
    });
    await expect(apiFetch('/api/v1/fx-deals/1/approve', { method: 'POST' })).rejects.toBeInstanceOf(
      ApiProblemError,
    );
  });
});
