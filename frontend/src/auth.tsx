import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, setUnauthorizedHandler, tokenStore } from './api';
import type { Role, User } from './types';

interface AuthState {
  user: User | null;
  /** Açılışta kayıtlı token doğrulanırken true. */
  loading: boolean;
  /** Kullanıcı kendisi çıkış yaptıysa true; sonraki giriş, bırakılan sayfadan değil baştan başlar. */
  signedOut: boolean;
  /** Giriş formunda seçilen rol; yalnızca ilk açılacak sayfayı belirler, yetki vermez. */
  chosenRole: Role | null;
  login: (email: string, password: string, chosenRole?: Role) => Promise<User>;
  logout: () => void;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);
  const [signedOut, setSignedOut] = useState(false);
  const [chosenRole, setChosenRole] = useState<Role | null>(null);

  const logout = useCallback(() => {
    tokenStore.clear();
    setSignedOut(true);
    setUser(null);
  }, []);

  const refreshUser = useCallback(async () => {
    setUser(await api.me());
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => setUser(null));
    if (!tokenStore.get()) {
      setLoading(false);
      return;
    }
    api.me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setLoading(false));
  }, []);

  const login = useCallback(async (email: string, password: string, chosen: Role | null = null) => {
    tokenStore.set(await api.login(email, password));
    const me = await api.me();
    setSignedOut(false);
    setChosenRole(chosen);
    setUser(me);
    return me;
  }, []);

  const value = useMemo(() => ({ user, loading, signedOut, chosenRole, login, logout, refreshUser }),
    [user, loading, signedOut, chosenRole, login, logout, refreshUser]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth, AuthProvider içinde kullanılmalı');
  return context;
}
