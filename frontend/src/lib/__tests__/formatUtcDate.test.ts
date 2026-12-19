import { describe, expect, it } from 'vitest';
import { formatUtcDateTime } from '../formatUtcDate';

describe('formatUtcDateTime', () => {
  it('formats valid ISO-8601 UTC timestamp consistently', () => {
    expect(formatUtcDateTime('2026-12-19T03:45:12.123Z')).toBe('2026-12-19 03:45:12 UTC');
  });

  it('returns original string when timestamp is invalid', () => {
    expect(formatUtcDateTime('not-a-date')).toBe('not-a-date');
  });
});
