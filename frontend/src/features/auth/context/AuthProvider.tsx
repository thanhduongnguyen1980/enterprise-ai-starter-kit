import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  bumpAuthEpochFromProvider,
  getAuthEpoch,
  registerAccessTokenRefresher,
  setInMemoryAccessToken,
} from '../../../api/client';
import { ApiProblemError, isBackendTimeoutOrUnavailable } from '../../../lib/problemDetailMapper';
import {
  changePasswordApi,
  getCurrentUserApi,
  loginApi,
  logoutAllApi,
  logoutApi,
  refreshSessionApi,
} from '../api/authApi';
import type {
  AuthStatus,
  ChangePasswordRequest,
  LoginRequest,
  LoginResponse,
  UserProfile,
} from '../types';

export interface AuthContextValue {
  status: AuthStatus;
  user: UserProfile | null;
  sessionNotice: string | null;
  hasAuthority: (authority: string) => boolean;
  clearSession: (notice?: string | null) => void;
  clearSessionNotice: () => void;
  login: (credentials: LoginRequest) => Promise<LoginResponse>;
  logout: () => Promise<void>;
  logoutAll: () => Promise<void>;
  changePassword: (payload: ChangePasswordRequest) => Promise<void>;
  refreshProfile: () => Promise<UserProfile>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

// Non-sensitive UX hint only (never stores tokens, PII, or secrets; zero Web Storage writes).
// Prevents blocking first-time visitors on /login waiting for /api/v1/auth/refresh when no session existed.
const SESSION_HINT_COOKIE = 'tfx_session_hint';
const SESSION_HINT_MAX_AGE_SECONDS = 8 * 60 * 60;

export function hasSessionHint(): boolean {
  if (typeof document === 'undefined') {
    return false;
  }
  return document.cookie.split(';').some((part) => part.trim() === `${SESSION_HINT_COOKIE}=1`);
}

export function setSessionHint(active: boolean): void {
  if (typeof document === 'undefined') {
    return;
  }
  const secure = window.location.protocol === 'https:' ? '; Secure' : '';
  if (active) {
    document.cookie = `${SESSION_HINT_COOKIE}=1; Path=/; Max-Age=${SESSION_HINT_MAX_AGE_SECONDS}; SameSite=Lax${secure}`;
  } else {
    document.cookie = `${SESSION_HINT_COOKIE}=; Path=/; Max-Age=0; SameSite=Lax${secure}`;
  }
}

function resolveSessionFailureNotice(error: unknown, defaultNotice: string | null): string | null {
  if (error instanceof ApiProblemError) {
    if (error.problem.errorCode === 'AUTH_TOKEN_REUSE_DETECTED') {
      return 'Security alert: your session was terminated due to token reuse detection. Please sign in again.';
    }
    if (isBackendTimeoutOrUnavailable(error.problem)) {
      return 'Authentication timed out while connecting to the backend server. The server may still be waking up — please sign in again.';
    }
  }
  return defaultNotice;
}

// Single-flight guard prevents React 18 StrictMode double-mount from sending duplicate rotating refresh cookies.
let activeRefreshRequest: Promise<LoginResponse> | null = null;

function singleFlightRefresh(): Promise<LoginResponse> {
  if (!activeRefreshRequest) {
    activeRefreshRequest = refreshSessionApi().finally(() => {
      activeRefreshRequest = null;
    });
  }
  return activeRefreshRequest;
}

export interface AuthProviderProps {
  children: ReactNode;
  initialUser?: UserProfile | null;
  skipInitialRefresh?: boolean;
}

export function AuthProvider({
  children,
  initialUser = null,
  skipInitialRefresh = false,
}: AuthProviderProps) {
  const [status, setStatus] = useState<AuthStatus>(() => {
    if (initialUser) {
      return 'authenticated';
    }
    if (skipInitialRefresh || !hasSessionHint()) {
      return 'unauthenticated';
    }
    return 'initializing';
  });
  const [user, setUser] = useState<UserProfile | null>(initialUser);
  const [sessionNotice, setSessionNotice] = useState<string | null>(null);

  const clearAuthState = useCallback((notice: string | null = null) => {
    bumpAuthEpochFromProvider();
    activeRefreshRequest = null;
    setSessionHint(false);
    setInMemoryAccessToken(null);
    setUser(null);
    setStatus('unauthenticated');
    setSessionNotice(notice);
  }, []);

  const performSilentRefresh = useCallback(async (): Promise<string | null> => {
    const epochAtStart = getAuthEpoch();
    try {
      const response = await singleFlightRefresh();
      if (getAuthEpoch() !== epochAtStart) {
        return null;
      }
      setSessionHint(true);
      setInMemoryAccessToken(response.accessToken);
      setUser(response.user);
      setStatus('authenticated');
      setSessionNotice(null);
      return response.accessToken;
    } catch (error) {
      if (getAuthEpoch() !== epochAtStart) {
        return null;
      }
      clearAuthState(resolveSessionFailureNotice(error, 'Your session has expired. Please sign in again.'));
      return null;
    }
  }, [clearAuthState]);

  useEffect(() => {
    registerAccessTokenRefresher(performSilentRefresh);
    return () => {
      registerAccessTokenRefresher(null);
    };
  }, [performSilentRefresh]);

  useEffect(() => {
    if (initialUser || skipInitialRefresh || !hasSessionHint()) {
      return;
    }

    let cancelled = false;
    const epochAtStart = getAuthEpoch();
    void singleFlightRefresh()
      .then((response) => {
        if (cancelled || getAuthEpoch() !== epochAtStart) {
          return;
        }
        setSessionHint(true);
        setInMemoryAccessToken(response.accessToken);
        setUser(response.user);
        setStatus('authenticated');
      })
      .catch((error: unknown) => {
        if (cancelled || getAuthEpoch() !== epochAtStart) {
          return;
        }
        clearAuthState(resolveSessionFailureNotice(error, null));
      });

    return () => {
      cancelled = true;
    };
  }, [initialUser, skipInitialRefresh, clearAuthState]);

  const login = useCallback(async (credentials: LoginRequest): Promise<LoginResponse> => {
    const response = await loginApi(credentials);
    bumpAuthEpochFromProvider();
    activeRefreshRequest = null;
    setSessionHint(true);
    setInMemoryAccessToken(response.accessToken);
    setUser(response.user);
    setStatus('authenticated');
    setSessionNotice(null);
    return response;
  }, []);

  const logout = useCallback(async (): Promise<void> => {
    try {
      await logoutApi();
    } finally {
      clearAuthState(null);
    }
  }, [clearAuthState]);

  const logoutAll = useCallback(async (): Promise<void> => {
    try {
      await logoutAllApi();
      // Only show success notice on true 204 (handled by apiFetch returning undefined)
      clearAuthState('All active sessions across your devices have been signed out.');
    } catch (error) {
      // On error, clear auth state immediately but with error notice
      const notice = error instanceof ApiProblemError
        ? `Failed to sign out all sessions: ${error.problem.detail}`
        : 'Failed to sign out all sessions. Please try again.';
      clearAuthState(notice);
      throw error;
    }
  }, [clearAuthState]);

  const changePassword = useCallback(
    async (payload: ChangePasswordRequest): Promise<void> => {
      try {
        await changePasswordApi(payload);
        clearAuthState('Password changed successfully. Please sign in with your new password.');
      } catch (error) {
        const notice = error instanceof ApiProblemError
          ? `Failed to change password: ${error.problem.detail}`
          : 'Failed to change password. Please try again.';
        setSessionNotice(notice);
        throw error;
      }
    },
    [clearAuthState],
  );

  const refreshProfile = useCallback(async (): Promise<UserProfile> => {
    const profile = await getCurrentUserApi();
    setUser(profile);
    return profile;
  }, []);

  const clearSessionNotice = useCallback(() => {
    setSessionNotice(null);
  }, []);

  const hasAuthority = useCallback(
    (authority: string) => user?.authorities.includes(authority) ?? false,
    [user],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      user,
      sessionNotice,
      hasAuthority,
      clearSession: clearAuthState,
      clearSessionNotice,
      login,
      logout,
      logoutAll,
      changePassword,
      refreshProfile,
    }),
    [
      status,
      user,
      sessionNotice,
      hasAuthority,
      clearAuthState,
      clearSessionNotice,
      login,
      logout,
      logoutAll,
      changePassword,
      refreshProfile,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
