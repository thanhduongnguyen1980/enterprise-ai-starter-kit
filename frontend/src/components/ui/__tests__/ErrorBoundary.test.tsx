import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ErrorBoundary } from '../ErrorBoundary';

describe('ErrorBoundary', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders fallback alert without leaking raw error stack and allows retrying view', () => {
    vi.spyOn(console, 'error').mockImplementation(() => {});

    let shouldThrow = true;
    function ThrowingComponent() {
      if (shouldThrow) {
        throw new Error('Synthetic render failure');
      }
      return <div>Healthy View Content</div>;
    }

    render(
      <ErrorBoundary>
        <ThrowingComponent />
      </ErrorBoundary>,
    );

    const alert = screen.getByRole('alert');
    expect(alert).toHaveTextContent('Unexpected Application Error');
    expect(alert).not.toHaveTextContent('Synthetic render failure');

    shouldThrow = false;
    fireEvent.click(screen.getByRole('button', { name: 'Retry View' }));

    expect(screen.getByText('Healthy View Content')).toBeInTheDocument();
  });
});
