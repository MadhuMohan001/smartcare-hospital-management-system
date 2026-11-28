import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { authApi } from "../api/authApi";
import {
  clearSession,
  getStoredSession,
  saveSession,
  SESSION_EXPIRED_EVENT,
} from "../utils/session";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(getStoredSession);

  const logout = useCallback(() => {
    clearSession();
    setSession(null);
  }, []);

  useEffect(() => {
    window.addEventListener(SESSION_EXPIRED_EVENT, logout);
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, logout);
  }, [logout]);

  const login = useCallback(async (credentials) => {
    const result = await authApi.login(credentials);
    const nextSession = { accessToken: result.accessToken, user: result.user };
    saveSession(nextSession);
    setSession(nextSession);
    return result.user;
  }, []);

  const register = useCallback((details) => authApi.register(details), []);
  const updateUser = useCallback((updates) => {
    setSession((current) => {
      if (!current) return current;
      const nextSession = { ...current, user: { ...current.user, ...updates } };
      saveSession(nextSession);
      return nextSession;
    });
  }, []);

  const value = useMemo(() => ({
    accessToken: session?.accessToken ?? null,
    user: session?.user ?? null,
    isAuthenticated: Boolean(session?.accessToken && session?.user),
    login,
    register,
    logout,
    updateUser,
  }), [session, login, register, logout, updateUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider.");
  return context;
}
