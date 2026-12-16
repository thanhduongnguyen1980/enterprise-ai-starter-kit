import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { RouterProvider } from '../../routes/RouterContext';
import PlaygroundShell from '../PlaygroundShell';
import { PLAYGROUND_ENTRIES } from '../registry';

describe('PlaygroundShell (DEV-only living UI reference)', () => {
  it('renders default design-system view and navigates cleanly across all registered templates', () => {
    render(
      <RouterProvider initialPath="/ui-playground">
        <PlaygroundShell />
      </RouterProvider>,
    );

    expect(screen.getByText('TFX UI Playground')).toBeInTheDocument();
    expect(screen.getByText('DEV ONLY • ZERO PROD BUNDLE')).toBeInTheDocument();

    for (const entry of PLAYGROUND_ENTRIES) {
      fireEvent.click(screen.getByRole('button', { name: entry.title }));
      expect(screen.getByRole('main')).not.toBeEmptyDOMElement();
    }

    // Verify interactive page controls on the final Async States page
    fireEvent.click(screen.getByRole('button', { name: 'RFC 7807 Validation' }));
    expect(screen.getByRole('alert')).toHaveTextContent('VALIDATION_ERROR');
  });
});
