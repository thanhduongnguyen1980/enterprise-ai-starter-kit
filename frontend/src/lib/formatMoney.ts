const VALID_DECIMAL_PATTERN = /^(-)?([0-9]+)(?:\.([0-9]+))?$/;

/**
 * Formats a backend monetary string without converting to IEEE-754 JS Number.
 * Preserves exact precision for high-value FX amounts (e.g., VND/USD/EUR).
 */
export function formatMoneyString(amount: string, currency?: string): string {
  const trimmed = amount.trim();
  const match = VALID_DECIMAL_PATTERN.exec(trimmed);
  if (!match) {
    return currency ? `${trimmed} ${currency}` : trimmed;
  }
  const sign = match[1] ?? '';
  const rawInteger = match[2] ?? '0';
  const fraction = match[3];
  const normalizedInteger = rawInteger.replace(/^0+(?=\d)/, '');
  const groupedInteger = normalizedInteger.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  const formatted = fraction !== undefined ? `${sign}${groupedInteger}.${fraction}` : `${sign}${groupedInteger}`;
  return currency ? `${formatted} ${currency}` : formatted;
}
