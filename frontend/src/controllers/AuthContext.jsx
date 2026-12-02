import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import {
  ApiError,
  apiFetch,
  clearStoredTokens,
  getStoredTokens,
  storeTokens,
} from './httpClient';
import { toAuthUser } from '../models/auth';
import { normalizeProblemDetails } from '../models/problem';

const AuthContext = createContext(undefined);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [sessionError, setSessionError] = useState(null);
  const clearSessionError = useCallback(() => setSessionError(null), []);

  const loadUser = useCallback(async () => {
    const tokens = getStoredTokens();
    if (!tokens?.accessToken) {
      setUser(null);
      setSessionError(null);
      setIsLoading(false);
      return;
    }
    try {
      const profile = await apiFetch('/api/v1/auth/me');
      setUser(toAuthUser(profile));
      setSessionError(null);
    } catch (error) {
      setUser(null);
      if (error instanceof ApiError && error.status === 401) {
        clearStoredTokens();
        setSessionError(null);
      } else {
        setSessionError(
          error instanceof ApiError
            ? error.problem
            : normalizeProblemDetails({
                title: 'Session indisponible',
              detail: error instanceof Error ? error.message : 'Impossible de vérifier la session.',
                status: 503,
              }),
        );
      }
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadUser();
    const expireSession = () => {
      setUser(null);
      setIsLoading(false);
    };
    window.addEventListener('medgrid:session-expired', expireSession);
    return () => window.removeEventListener('medgrid:session-expired', expireSession);
  }, [loadUser]);

  const login = useCallback(async (username, password) => {
    const response = await apiFetch('/api/v1/auth/login', {
      method: 'POST',
      body: { username, password },
      skipAuth: true,
    });
    storeTokens(response);
    try {
      const profile = await apiFetch('/api/v1/auth/me');
      setUser(toAuthUser(profile));
      setSessionError(null);
    } catch (error) {
      clearStoredTokens();
      setUser(null);
      throw error;
    }
  }, []);

  const logout = useCallback(async () => {
    const tokens = getStoredTokens();
    if (tokens?.refreshToken) {
      try {
        await apiFetch('/api/v1/auth/logout', {
          method: 'POST',
          body: { refreshToken: tokens.refreshToken },
          skipAuth: true,
        });
      } catch {
        // Clear the local session even if the server is unreachable.
      }
    }
    clearStoredTokens();
    setUser(null);
  }, []);

  const hasRole = useCallback(
    (...roles) =>
      Array.isArray(user?.roles) &&
      roles.some((role) => user.roles.includes(role)),
    [user],
  );

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: user !== null,
      isLoading,
      sessionError,
      clearSessionError,
      login,
      logout,
      hasRole,
    }),
    [user, isLoading, sessionError, clearSessionError, login, logout, hasRole],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
