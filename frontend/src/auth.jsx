import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, getToken, onUnauthorized, setToken } from './api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [me, setMe] = useState(null);
  const [loading, setLoading] = useState(Boolean(getToken()));

  const logout = useCallback(async () => {
    setToken(null);
    setMe(null);
    // Forget cached API responses so the next person on this phone can't see them offline
    if ('caches' in window) {
      try {
        await caches.delete('api');
      } catch {
        // ignore
      }
    }
  }, []);

  const refreshMe = useCallback(async () => {
    const data = await api('/api/me');
    setMe(data);
    return data;
  }, []);

  useEffect(() => {
    onUnauthorized(() => logout());
    if (!getToken()) return;
    refreshMe()
      .catch(() => logout())
      .finally(() => setLoading(false));
  }, [logout, refreshMe]);

  const finishAuth = useCallback((res) => {
    setToken(res.token);
    setMe(res.me);
    return res.me;
  }, []);

  const login = useCallback(
    async (email, password) => finishAuth(await api('/api/auth/login', { method: 'POST', body: { email, password }, auth: false })),
    [finishAuth],
  );

  const register = useCallback(
    async (kind, body) => finishAuth(await api(`/api/auth/register/${kind}`, { method: 'POST', body, auth: false })),
    [finishAuth],
  );

  const value = useMemo(
    () => ({ me, loading, login, register, logout, refreshMe, setMe }),
    [me, loading, login, register, logout, refreshMe],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}

export function homePathFor(me) {
  if (!me) return '/';
  if (me.role === 'STUDENT') return '/student';
  if (me.role === 'BUSINESS') return '/business';
  return '/admin';
}
