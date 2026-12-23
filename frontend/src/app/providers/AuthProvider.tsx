import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { authApi } from '../../lib/api/services';
import { registerUnauthorizedHandler } from '../../lib/api/client';
import { clearAccessToken, setAccessToken } from '../../lib/api/tokenStore';
import type { RoleName, UserResponse } from '../../types/api';

interface AuthContextValue {
  user: UserResponse | null;
  isAuthenticated: boolean;
  sessionExpired: boolean;
  login: (email: string, password: string) => Promise<UserResponse>;
  logout: () => Promise<void>;
  hasRole: (allowed: RoleName[]) => boolean;
  clearSessionExpired: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [sessionExpired, setSessionExpired] = useState(false);
  const queryClient = useQueryClient();

  const clearLocalSession = useCallback(
    (expired: boolean) => {
      clearAccessToken();
      setUser(null);
      setSessionExpired(expired);
      queryClient.clear();
    },
    [queryClient],
  );

  useEffect(() => {
    return registerUnauthorizedHandler(() => {
      clearLocalSession(true);
    });
  }, [clearLocalSession]);

  const login = useCallback(async (email: string, password: string) => {
    const tokenResponse = await authApi.login(email, password);
    setAccessToken(tokenResponse.accessToken, tokenResponse.expiresAt);
    setUser(tokenResponse.user);
    setSessionExpired(false);
    return tokenResponse.user;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      // Clear client session even if token was already expired/revoked on server.
    } finally {
      clearLocalSession(false);
    }
  }, [clearLocalSession]);

  const hasRole = useCallback(
    (allowed: RoleName[]) => {
      if (!user) {
        return false;
      }
      return allowed.some((role) => user.roles.includes(role));
    },
    [user],
  );

  const clearSessionExpired = useCallback(() => {
    setSessionExpired(false);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: Boolean(user),
      sessionExpired,
      login,
      logout,
      hasRole,
      clearSessionExpired,
    }),
    [user, sessionExpired, login, logout, hasRole, clearSessionExpired],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
