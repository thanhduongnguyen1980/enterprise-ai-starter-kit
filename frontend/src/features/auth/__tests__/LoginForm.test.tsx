import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { ApiProblemError } from '../../../lib/problemDetailMapper';
import { LoginForm } from '../components/LoginForm';

describe('LoginForm', () => {
  it('validates required and minimum-length credentials before submitting', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<LoginForm onSubmit={onSubmit} />);

    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText('Username is required.')).toBeInTheDocument();
    expect(screen.getByText('Password is required.')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'ab' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'secret' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText('Username must be between 3 and 64 characters.')).toBeInTheDocument();
  });

  it('shows loading state while submitting and trims username', async () => {
    let resolveSubmit: (() => void) | undefined;
    const onSubmit = vi.fn(
      () =>
        new Promise<void>((resolve) => {
          resolveSubmit = resolve;
        }),
    );

    render(<LoginForm onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText('Username'), { target: { value: '  trader_hcm01  ' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'Synthetic#2026Login!' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    const submittingButton = screen.getByRole('button', { name: /Signing in.../i });
    expect(submittingButton).toBeDisabled();
    expect(screen.getByLabelText('Username')).toBeDisabled();
    expect(screen.getByRole('status')).toHaveTextContent(
      'Authenticating user with the backend server...',
    );
    expect(onSubmit).toHaveBeenCalledWith({
      username: 'trader_hcm01',
      password: 'Synthetic#2026Login!',
    });

    resolveSubmit?.();
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Sign in' })).not.toBeDisabled();
    });
  });

  it('renders a clear authentication timeout banner on 504 / REQUEST_TIMEOUT failures', async () => {
    const onSubmit = vi.fn().mockRejectedValueOnce(
      new ApiProblemError({
        type: 'https://errors.enterprise.internal/request-timeout',
        title: 'Backend Request Timed Out',
        status: 504,
        detail: 'Request timed out.',
        instance: '/api/v1/auth/login',
        errorCode: 'REQUEST_TIMEOUT',
        traceId: 'client-timeout',
        errors: [],
      }),
    );

    render(<LoginForm onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader_hcm01' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'Synthetic#2026Login!' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('User Authentication Timed Out');
    expect(alert).toHaveTextContent('Timed out while authenticating user with the backend server.');
    expect(alert).toHaveTextContent('REQUEST_TIMEOUT');
  });

  it('renders RFC 7807 error banner with errorCode and traceId on 401 and 423 failures', async () => {
    const onSubmit = vi.fn().mockRejectedValueOnce(
      new ApiProblemError({
        type: 'https://errors.enterprise.internal/auth-account-locked',
        title: 'Account Locked',
        status: 423,
        detail: 'Account is temporarily locked due to repeated failed login attempts.',
        instance: '/api/v1/auth/login',
        errorCode: 'AUTH_ACCOUNT_LOCKED',
        traceId: 'trace-lock-423',
        errors: [],
      }),
    );

    render(<LoginForm onSubmit={onSubmit} />);

    fireEvent.change(screen.getByLabelText('Username'), { target: { value: 'trader_hcm01' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'WrongPassword#1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Account Locked');
    expect(alert).toHaveTextContent('AUTH_ACCOUNT_LOCKED');
    expect(alert).toHaveTextContent('trace-lock-423');
  });

  it('toggles password visibility accessibly', () => {
    render(<LoginForm onSubmit={vi.fn().mockResolvedValue(undefined)} />);

    const passwordInput = screen.getByLabelText('Password');
    const toggle = screen.getByRole('button', { name: 'Show password' });

    expect(passwordInput).toHaveAttribute('type', 'password');
    fireEvent.click(toggle);
    expect(passwordInput).toHaveAttribute('type', 'text');
    expect(screen.getByRole('button', { name: 'Hide password' })).toHaveAttribute('aria-pressed', 'true');
  });
});
