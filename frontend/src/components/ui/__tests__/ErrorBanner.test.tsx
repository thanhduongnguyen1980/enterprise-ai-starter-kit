import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { ErrorBanner } from '../ErrorBanner';

describe('ErrorBanner', () => {
  it('renders RFC 7807 title, detail, field errors, errorCode, and support traceId', () => {
    render(
      <ErrorBanner
        problem={{
          type: 'https://errors.enterprise.internal/validation-failed',
          title: 'Validation Failed',
          status: 400,
          detail: 'One or more fields failed validation.',
          instance: '/api/v1/fx-deals',
          errorCode: 'VALIDATION_ERROR',
          traceId: '4bf92f3577b34da6a3ce929d0e0e4736',
          errors: [{ field: 'dealRate', message: 'must be positive' }],
        }}
      />,
    );

    const alert = screen.getByRole('alert');
    expect(alert).toHaveTextContent('Validation Failed');
    expect(alert).toHaveTextContent('dealRate:');
    expect(alert).toHaveTextContent('must be positive');
    expect(alert).toHaveTextContent('VALIDATION_ERROR');
    expect(alert).toHaveTextContent('4bf92f3577b34da6a3ce929d0e0e4736');
  });
});
