import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { registerAccessTokenRefresher, setInMemoryAccessToken } from '../../../api/client';
import { ApiProblemError } from '../../../lib/problemDetailMapper';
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
    return skipInitialRefresh ? 'unauthenticated' : 'initializing';
  });
  const [user, setUser] = useState<UserProfile | null>(initialUser);
  const [sessionNotice, setSessionNotice] = useState<string | null>(null);

  const clearAuthState = useCallback((notice: string | null = null) => {
    setInMemoryAccessToken(null);
    setUser(null);
    setStatus('unauthenticated');
    setSessionNotice(notice);
  }, []);

  const performSilentRefresh = useCallback(async (): Promise<string | null> => {
    try {
      const response = await singleFlightRefresh();
      setInMemoryAccessToken(response.accessToken);
      setUser(response.user);
      setStatus('authenticated');
      setSessionNotice(null);
      return response.accessToken;
    } catch (error) {
      if (error instanceof ApiProblemError && error.problem.errorCode === 'AUTH_TOKEN_REUSE_DETECTED') {
        clearAuthState(
          'Security alert: your session was terminated due to token reuse detection. Please sign in again.',
        );
      } else {
        clearAuthState('Your session has expired. Please sign in again.');
      }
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
    if (initialUser || skipInitialRefresh) {
      return;
    }

    let cancelled = false;
    void singleFlightRefresh()
      .then((response) => {
        if (cancelled) {
          return;
        }
        setInMemoryAccessToken(response.accessToken);
        setUser(response.user);
        setStatus('authenticated');
      })
      .catch(() => {
        if (cancelled) {
          return;
        }
        setInMemoryAccessToken(null);
        setUser(null);
        setStatus('unauthenticated');
      });

    return () => {
      cancelled = true;
    };
  }, [initialUser, skipInitialRefresh]);

  const login = useCallback(async (credentials: LoginRequest): Promise<LoginResponse> => {
    const response = await loginApi(credentials);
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
    } finally {
      clearAuthState('All active sessions across your devices have been signed out.');
    }
  }, [clearAuthState]);

  const changePassword = useCallback(
    async (payload: ChangePasswordRequest): Promise<void> => {
      await changePasswordApi(payload);
      clearAuthState('Password changed successfully. Please sign in with your new password.');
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
