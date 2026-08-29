import { createContext, useCallback, useContext, useState, type ReactNode } from 'react';
import { authApi } from '../api/authApi';
import type { AuthResponse } from '../api/types';

export interface AuthState {
  token: string;
  userId: number;
  username: string;
}

interface AuthContextValue {
  auth: AuthState | null;
  login: (username: string, password: string) => Promise<void>;
  register: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

// localStorage keeps the token across refreshes with minimal code, at the
// well-known cost of being readable by any script on the page (XSS risk).
// An httpOnly cookie would close that gap but needs the backend to set/read
// it and CSRF protection re-enabled -- a reasonable next step, not done here
// to keep the auth flow (and this being a portfolio project) simple.
const STORAGE_KEY = 'drawguess.auth';

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

function loadStoredAuth(): AuthState | null {
  const raw = localStorage.getItem(STORAGE_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthState;
  } catch {
    return null;
  }
}

function toAuthState(response: AuthResponse): AuthState {
  return { token: response.token, userId: response.userId, username: response.username };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [auth, setAuth] = useState<AuthState | null>(loadStoredAuth);

  const persist = useCallback((state: AuthState | null) => {
    setAuth(state);
    if (state) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } else {
      localStorage.removeItem(STORAGE_KEY);
    }
  }, []);

  const login = useCallback(
    async (username: string, password: string) => {
      persist(toAuthState(await authApi.login(username, password)));
    },
    [persist],
  );

  const register = useCallback(
    async (username: string, password: string) => {
      persist(toAuthState(await authApi.register(username, password)));
    },
    [persist],
  );

  const logout = useCallback(() => persist(null), [persist]);

  return <AuthContext.Provider value={{ auth, login, register, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
