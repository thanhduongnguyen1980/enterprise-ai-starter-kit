import {
  Input as FluentInput,
  Spinner,
  makeStyles,
  tokens,
} from '@fluentui/react-components';
import {
  Eye20Regular,
  EyeOff20Regular,
  Person20Regular,
  ShieldCheckmark20Regular,
} from '@fluentui/react-icons';
import { useEffect, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ErrorBanner } from '../../../components/ui/ErrorBanner';
import { Input } from '../../../components/ui/Input';
import {
  ApiProblemError,
  createNetworkProblem,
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

const useStyles = makeStyles({
  brandMark: {
    backgroundColor: tokens.colorBrandBackground,
    color: tokens.colorNeutralForegroundOnBrand,
    borderRadius: tokens.borderRadiusSmall,
  },
  card: {
    backgroundColor: tokens.colorNeutralBackground1,
    borderTopColor: tokens.colorNeutralStroke2,
    borderRightColor: tokens.colorNeutralStroke2,
    borderBottomColor: tokens.colorNeutralStroke2,
    borderLeftColor: tokens.colorNeutralStroke2,
  },
  fullWidthInput: {
    width: '100%',
  },
});

export function LoginForm({ onSubmit, notice }: LoginFormProps) {
  const styles = useStyles();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isSlowResponse, setIsSlowResponse] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<ValidationErrors>({});
  const [serverProblem, setServerProblem] = useState<ProblemDetailPayload | null>(null);

  useEffect(() => {
    if (!isSubmitting) {
      setIsSlowResponse(false);
      return;
    }
    const timer = setTimeout(() => {
      setIsSlowResponse(true);
    }, 4000);
    return () => {
      clearTimeout(timer);
    };
  }, [isSubmitting]);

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
        if (
          error.problem.errorCode === 'REQUEST_TIMEOUT' ||
          error.problem.errorCode === 'GATEWAY_TIMEOUT' ||
          error.problem.status === 504
        ) {
          setServerProblem({
            ...error.problem,
            title: 'User Authentication Timed Out',
            detail:
              'Timed out while authenticating user with the backend server. The server may still be starting up — please wait a moment and try again.',
          });
        } else if (
          error.problem.errorCode === 'SERVICE_UNAVAILABLE' ||
          error.problem.status === 502 ||
          error.problem.status === 503
        ) {
          setServerProblem({
            ...error.problem,
            title: 'Authentication Server Unavailable',
            detail:
              'Unable to complete user authentication because the backend server is starting up or temporarily unreachable. Please try again shortly.',
          });
        } else {
          setServerProblem(error.problem);
          const mapped = mapFieldErrors(error.problem.errors);
          if (mapped.username || mapped.password) {
            setFieldErrors({
              username: mapped.username,
              password: mapped.password,
            });
          }
        }
      } else {
        setServerProblem(
          createNetworkProblem(
            'Authentication Connection Error',
            'Unable to reach the authentication server while authenticating user. Verify the backend service is running and try again.',
            '/api/v1/auth/login',
          ),
        );
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col justify-center bg-slate-50 px-4 py-12 sm:px-6 lg:px-8">
      <div className="mx-auto w-full max-w-md">
        <div className="mb-6 text-center">
          <div
            className={`${styles.brandMark} mx-auto mb-3 flex h-10 w-10 items-center justify-center text-sm font-bold tracking-tight`}
          >
            TFX
          </div>
          <h1 className="text-xl font-semibold tracking-tight text-slate-900">
            Treasury FX Engine
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Sign in with your institutional credentials
          </p>
        </div>

        <div className={`${styles.card} border p-6 sm:p-8`}>
          {isSubmitting && (
            <div
              role="status"
              className="mb-5 flex items-start gap-2.5 rounded border border-blue-200 bg-blue-50 px-4 py-3 text-sm text-blue-900"
            >
              <Spinner size="tiny" aria-hidden="true" className="mt-0.5 shrink-0" />
              <span>
                {isSlowResponse
                  ? 'Still authenticating user — waiting for the backend server to respond (it may be waking up)...'
                  : 'Authenticating user with the backend server...'}
              </span>
            </div>
          )}

          {notice && !isSubmitting && (
            <div
              role="status"
              className="mb-5 rounded border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900"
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
              contentBefore={<Person20Regular aria-hidden="true" />}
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
                  className="inline-flex items-center gap-1 text-xs font-medium text-blue-700 hover:text-blue-800 focus-visible:outline-none focus-visible:underline disabled:opacity-60"
                >
                  {showPassword ? (
                    <>
                      <EyeOff20Regular aria-hidden="true" />
                      <span>Hide</span>
                    </>
                  ) : (
                    <>
                      <Eye20Regular aria-hidden="true" />
                      <span>Show</span>
                    </>
                  )}
                </button>
              </div>
              <FluentInput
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
                className={styles.fullWidthInput}
              />
              {fieldErrors.password && (
                <p id="login-password-error" role="alert" className="text-xs font-medium text-red-700">
                  {fieldErrors.password}
                </p>
              )}
            </div>

            <Button
              type="submit"
              variant="primary"
              fullWidth
              disabled={isSubmitting}
              icon={isSubmitting ? <Spinner size="tiny" aria-hidden="true" /> : undefined}
            >
              {isSubmitting ? 'Signing in...' : 'Sign in'}
            </Button>
          </form>

          <div className="mt-6 flex items-start gap-2 border-t border-slate-200 pt-4 text-xs text-slate-600">
            <ShieldCheckmark20Regular aria-hidden="true" className="mt-0.5 shrink-0 text-blue-700" />
            <span>
              Protected by ISO/IEC 27001 session controls: RS256 in-memory access tokens, rotating
              HttpOnly cookies, and automated lockout after repeated failed attempts.
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
