import { describe, expect, it } from 'vitest';
import { formatMoneyString } from '../formatMoney';

describe('formatMoneyString', () => {
  it('formats large VND and decimal USD amounts purely from strings without float precision loss', () => {
    expect(formatMoneyString('25000000000', 'VND')).toBe('25,000,000,000 VND');
    expect(formatMoneyString('1000000.00', 'USD')).toBe('1,000,000.00 USD');
    expect(formatMoneyString('9007199254740993.1234')).toBe('9,007,199,254,740,993.1234');
  });
});
