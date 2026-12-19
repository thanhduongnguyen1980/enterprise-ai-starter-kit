import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';

export interface NavigateOptions {
  replace?: boolean;
  redirectAfterLogin?: string;
}

export interface RouterContextValue {
  pathname: string;
  search: string;
  redirectAfterLogin: string | null;
  navigate: (to: string, options?: NavigateOptions) => void;
  consumeRedirectAfterLogin: () => string;
}

const RouterContext = createContext<RouterContextValue | null>(null);

export function sanitizeInternalPath(path: string | null | undefined): string {
  if (!path || !path.startsWith('/') || path.startsWith('//') || path.startsWith('/\\')) {
    return '/';
  }
  return path;
}

function splitPathAndSearch(target: string): { pathname: string; search: string } {
  const safe = sanitizeInternalPath(target);
  const queryIdx = safe.indexOf('?');
  if (queryIdx === -1) {
    return { pathname: safe, search: '' };
  }
  return { pathname: safe.slice(0, queryIdx) || '/', search: safe.slice(queryIdx) };
}

export interface RouterProviderProps {
  children: ReactNode;
  initialPath?: string;
}

export function RouterProvider({ children, initialPath }: RouterProviderProps) {
  const isMemoryMode = initialPath !== undefined;
  const [locationState, setLocationState] = useState<{ pathname: string; search: string }>(() =>
    splitPathAndSearch(initialPath ?? `${window.location.pathname}${window.location.search}`),
  );
  const [redirectAfterLogin, setRedirectAfterLogin] = useState<string | null>(null);

  useEffect(() => {
    if (isMemoryMode) {
      return;
    }
    const handlePopState = () => {
      setLocationState(splitPathAndSearch(`${window.location.pathname}${window.location.search}`));
    };
    window.addEventListener('popstate', handlePopState);
    return () => {
      window.removeEventListener('popstate', handlePopState);
    };
  }, [isMemoryMode]);

  const navigate = useCallback(
    (to: string, options: NavigateOptions = {}) => {
      const safeTarget = sanitizeInternalPath(to);
      if (options.redirectAfterLogin !== undefined) {
        const safeRedirect = sanitizeInternalPath(options.redirectAfterLogin);
        setRedirectAfterLogin(safeRedirect === '/login' ? '/' : safeRedirect);
      }
      if (!isMemoryMode && `${window.location.pathname}${window.location.search}` !== safeTarget) {
        if (options.replace) {
          window.history.replaceState(null, '', safeTarget);
        } else {
          window.history.pushState(null, '', safeTarget);
        }
      }
      setLocationState(splitPathAndSearch(safeTarget));
    },
    [isMemoryMode],
  );

  const consumeRedirectAfterLogin = useCallback((): string => {
    const target = sanitizeInternalPath(redirectAfterLogin);
    setRedirectAfterLogin(null);
    return target === '/login' ? '/' : target;
  }, [redirectAfterLogin]);

  const value = useMemo<RouterContextValue>(
    () => ({
      pathname: locationState.pathname,
      search: locationState.search,
      redirectAfterLogin,
      navigate,
      consumeRedirectAfterLogin,
    }),
    [locationState.pathname, locationState.search, redirectAfterLogin, navigate, consumeRedirectAfterLogin],
  );

  return <RouterContext.Provider value={value}>{children}</RouterContext.Provider>;
}

export function useRouter(): RouterContextValue {
  const ctx = useContext(RouterContext);
  if (!ctx) {
    throw new Error('useRouter must be used within a RouterProvider');
  }
  return ctx;
}
