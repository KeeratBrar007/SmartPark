import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { tokenStore, UNAUTHORIZED_EVENT } from "../api/client";
import { authApi } from "../api/services";

const AuthContext = createContext(null);

/**
 * Holds the signed-in user. The role here only decides which screens to SHOW;
 * the backend re-checks the role and account status on every request.
 */
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  // Restore the session on reload: the token alone is not trusted, /me confirms it.
  useEffect(() => {
    if (!tokenStore.get()) {
      setReady(true);
      return;
    }
    authApi
      .me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setReady(true));
  }, []);

  useEffect(() => {
    const onUnauthorized = () => setUser(null);
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  }, []);

  const login = useCallback(async (email, password) => {
    const res = await authApi.login(email, password);
    tokenStore.set(res.accessToken);
    setUser(res.user);
    return res.user;
  }, []);

  /** Used after customer self-registration, which returns a token directly. */
  const acceptToken = useCallback((token, u) => {
    tokenStore.set(token);
    setUser(u);
  }, []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  /** Refresh display fields (e.g. after a profile edit). Role/status changes always come from the server. */
  const updateUser = useCallback((patch) => setUser((u) => (u ? { ...u, ...patch } : u)), []);

  const value = useMemo(
    () => ({ user, ready, login, logout, acceptToken, updateUser }),
    [user, ready, login, logout, acceptToken, updateUser],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside <AuthProvider>");
  return ctx;
}

export function homeFor(role) {
  if (role === "CUSTOMER") return "/my";
  return "/dashboard";
}
