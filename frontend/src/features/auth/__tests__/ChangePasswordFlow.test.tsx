import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { getInMemoryAccessToken, setInMemoryAccessToken } from '../../../api/client';
import { AppRoutes } from '../../../routes/AppRoutes';
import { RouterProvider } from '../../../routes/RouterContext';
import { AuthProvider } from '../context/AuthProvider';
import type { UserProfile } from '../types';

const MUST_CHANGE_USER: UserProfile = {
  userId: '30000000-0000-4000-8000-000000000055',
  username: 'new_trader01',
  fullName: 'New Synthetic Trader',
  roles: ['FO_TRADER'],
  authorities: ['FX_DEAL_READ'],
  desks: [],
  mustChangePassword: true,
};

describe('Mandatory Change Password Flow', () => {
  afterEach(() => {
    setInMemoryAccessToken(null);
    vi.restoreAllMocks();
  });

  it('forces users with mustChangePassword=true into ChangePasswordForm and signs out on success', async () => {
    setInMemoryAccessToken('temp.jwt.token');
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(null, { status: 204 }),
    );

    render(
      <RouterProvider initialPath="/">
        <AuthProvider initialUser={MUST_CHANGE_USER} skipInitialRefresh>
          <AppRoutes />
        </AuthProvider>
      </RouterProvider>,
    );

    expect(screen.getByText('Action Required')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'User Management' })).not.toBeInTheDocument();
    expect(screen.queryByText('Active Sessions')).not.toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Current Password'), {
      target: { value: 'Temp#2026Password!' },
    });
    fireEvent.change(screen.getByLabelText('New Password'), {
      target: { value: 'Permanent#2026Strong!' },
    });
    fireEvent.change(screen.getByLabelText('Confirm New Password'), {
      target: { value: 'Permanent#2026Strong!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Update Password' }));

    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Sign in' })).toBeInTheDocument();
    });

    expect(getInMemoryAccessToken()).toBeNull();
    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/v1/auth/change-password',
      expect.objectContaining({ method: 'POST', credentials: 'include' }),
    );
    expect(
      screen.getByText('Password changed successfully. Please sign in with your new password.'),
    ).toBeInTheDocument();
  });
});
