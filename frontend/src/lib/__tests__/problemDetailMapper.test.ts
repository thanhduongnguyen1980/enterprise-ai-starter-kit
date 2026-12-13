import { describe, expect, it } from 'vitest';
import { mapFieldErrors, parseProblemDetail } from '../problemDetailMapper';

describe('problemDetailMapper', () => {
  it('parses canonical RFC 7807 payload with field errors and traceId', () => {
    const parsed = parseProblemDetail(
      {
        type: 'https://errors.enterprise.internal/validation-failed',
        title: 'Validation Failed',
        status: 400,
        detail: 'One or more fields failed validation.',
        instance: '/api/v1/fx-deals',
        errorCode: 'VALIDATION_ERROR',
        traceId: '4bf92f3577b34da6a3ce929d0e0e4736',
        errors: [{ field: 'baseAmount', message: 'must be greater than 0' }],
      },
      400,
      '/api/v1/fx-deals',
    );

    expect(parsed.errorCode).toBe('VALIDATION_ERROR');
    expect(parsed.traceId).toBe('4bf92f3577b34da6a3ce929d0e0e4736');
    expect(mapFieldErrors(parsed.errors)).toEqual({
      baseAmount: 'must be greater than 0',
    });
  });

  it('produces safe fallback ProblemDetail when response is non-JSON', () => {
    const parsed = parseProblemDetail(null, 502, '/api/v1/fx-deals', 'abc123');
    expect(parsed.status).toBe(502);
    expect(parsed.errorCode).toBe('INTERNAL_SERVER_ERROR');
    expect(parsed.traceId).toBe('abc123');
    expect(parsed.errors).toEqual([]);
  });
});
