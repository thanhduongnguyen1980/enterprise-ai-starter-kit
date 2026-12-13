import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import {
  ApiProblemError,
  mapFieldErrors,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import type { LoginRequest } from '../types';

export interface LoginFormProps {
  onSubmit: (credentials: LoginRequest) => Promise<void>;
  notice?: string | null;
}

interface ValidationErrors {
  username?: string;
  password?: string;
}

function validateCredentials(username: string, password: string): ValidationErrors {
  const errors: ValidationErrors = {};
  const trimmedUsername = username.trim();

  if (!trimmedUsername) {
    errors.username = 'Username is required.';
  } else if (trimmedUsername.length < 3 || trimmedUsername.length > 64) {
    errors.username = 'Username must be between 3 and 64 characters.';
  }

  if (!password) {
    errors.password = 'Password is required.';
  } else if (password.length > 128) {
    errors.password = 'Password must not exceed 128 characters.';
  }

  return errors;
}

export function LoginForm({ onSubmit, notice }: LoginFormProps) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<ValidationErrors>({});
  const [serverProblem, setServerProblem] = useState<ProblemDetailPayload | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerProblem(null);

    const clientErrors = validateCredentials(username, password);
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setFieldErrors({});
    setIsSubmitting(true);
    try {
      await onSubmit({
        username: username.trim(),
        password,
      });
    } catch (error) {
      if (error instanceof ApiProblemError) {
        setServerProblem(error.problem);
        const mapped = mapFieldErrors(error.problem.errors);
        if (mapped.username || mapped.password) {
          setFieldErrors({
            username: mapped.username,
            password: mapped.password,
          });
        }
      } else {
        setServerProblem({
          type: 'https://errors.enterprise.internal/network-error',
          title: 'Connection Error',
          status: 0,
          detail: 'Unable to reach the authentication server. Verify the backend service is running and try again.',
          instance: '/api/v1/auth/login',
          errorCode: 'NETWORK_ERROR',
          traceId: 'client-network',
          errors: [],
        });
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col justify-center bg-slate-100 px-4 py-12 sm:px-6 lg:px-8">
      <div className="mx-auto w-full max-w-md">
        <div className="mb-6 text-center">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-xl bg-blue-700 text-lg font-bold tracking-tight text-white shadow-sm">
            TFX
          </div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Treasury FX Engine
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Sign in with your institutional credentials
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
          {notice && (
            <div
              role="status"
              className="mb-5 rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900"
            >
              {notice}
            </div>
          )}

          {serverProblem && (
            <div className="mb-5">
              <ErrorBanner problem={serverProblem} />
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate className="space-y-5">
            <Input
              id="login-username"
              name="username"
              label="Username"
              type="text"
              autoComplete="username"
              placeholder="e.g. trader_hcm01"
              value={username}
              onChange={(e) => {
                setUsername(e.target.value);
                if (fieldErrors.username) {
                  setFieldErrors((prev) => ({ ...prev, username: undefined }));
                }
              }}
              error={fieldErrors.username}
              disabled={isSubmitting}
              required
            />

            <div className="space-y-1.5">
              <div className="flex items-center justify-between">
                <label htmlFor="login-password" className="block text-sm font-medium text-slate-700">
                  Password
                </label>
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-pressed={showPassword}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  disabled={isSubmitting}
                  className="text-xs font-medium text-blue-700 hover:text-blue-800 focus-visible:outline-none focus-visible:underline disabled:opacity-60"
                >
                  {showPassword ? 'Hide' : 'Show'}
                </button>
              </div>
              <input
                id="login-password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                placeholder="Enter your password"
                value={password}
                onChange={(e) => {
                  setPassword(e.target.value);
                  if (fieldErrors.password) {
                    setFieldErrors((prev) => ({ ...prev, password: undefined }));
                  }
                }}
                aria-invalid={fieldErrors.password ? 'true' : 'false'}
                aria-describedby={fieldErrors.password ? 'login-password-error' : undefined}
                disabled={isSubmitting}
                required
                className={[
                  'block w-full rounded-lg border bg-white px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400',
                  'transition-colors focus:outline-none focus:ring-2 focus:ring-offset-0',
                  'disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-500',
                  fieldErrors.password
                    ? 'border-red-500 focus:border-red-600 focus:ring-red-200'
                    : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100',
                ].join(' ')}
              />
              {fieldErrors.password && (
                <p id="login-password-error" role="alert" className="text-xs font-medium text-red-700">
                  {fieldErrors.password}
                </p>
              )}
            </div>

            <Button type="submit" variant="primary" fullWidth disabled={isSubmitting}>
              {isSubmitting ? (
                <>
                  <span
                    aria-hidden="true"
                    className="h-4 w-4 animate-spin rounded-full border-2 border-white/40 border-t-white"
                  />
                  Signing in...
                </>
              ) : (
                'Sign in'
              )}
            </Button>
          </form>

          <div className="mt-6 border-t border-slate-100 pt-4 text-xs text-slate-500">
            Protected by ISO/IEC 27001 session controls: RS256 in-memory access tokens, rotating
            HttpOnly cookies, and automated lockout after repeated failed attempts.
          </div>
        </div>
      </div>
    </div>
  );
}
