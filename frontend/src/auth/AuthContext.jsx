import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import * as authApi from '../api/auth';
import { clearSession, loadSession, saveSession } from './session';

// Current user and role for the whole app (SDD Section 2.4).
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => loadSession());

  const login = useCallback(async (username, password) => {
    const data = await authApi.login(username, password);
    saveSession(data);
    setSession(data);
    return data.user;
  }, []);

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  const value = useMemo(() => {
    const user = session?.user ?? null;
    return {
      user,
      isAuthenticated: !!user,
      hasRole: (...roles) => !!user && roles.includes(user.role),
      login,
      logout,
    };
  }, [session, login, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}
