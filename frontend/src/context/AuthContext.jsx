import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api, registerAuthClearListener, setAccessToken, silentRefresh } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [booting, setBooting] = useState(true);
  const [unreadCount, setUnreadCount] = useState(0);
  const [toast, setToast] = useState(null);
  const [installEvent, setInstallEvent] = useState(null);

  const [darkMode, setDarkMode] = useState(() => localStorage.getItem('aswenna_dark') === '1');
  const [lowData, setLowData] = useState(() => localStorage.getItem('aswenna_lowdata') === '1');

  useEffect(() => {
    document.documentElement.classList.toggle('dark', darkMode);
    localStorage.setItem('aswenna_dark', darkMode ? '1' : '0');
  }, [darkMode]);

  useEffect(() => {
    localStorage.setItem('aswenna_lowdata', lowData ? '1' : '0');
  }, [lowData]);

  useEffect(() => {
    const handler = (e) => {
      e.preventDefault();
      setInstallEvent(e);
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  const showToast = useCallback((message, tone = 'success') => {
    setToast({ message, tone, id: Date.now() });
    setTimeout(() => setToast((cur) => (cur && Date.now() - cur.id >= 3800 ? null : cur)), 4000);
  }, []);

  const refreshUnread = useCallback(async () => {
    try {
      const res = await api('/api/notifications/unread-count');
      setUnreadCount(res?.count ?? 0);
    } catch {
      /* ignore */
    }
  }, []);

  useEffect(() => {
    registerAuthClearListener(() => {
      setUser(null);
      setUnreadCount(0);
    });
    silentRefresh()
      .then((data) => {
        if (data?.user) setUser(data.user);
      })
      .finally(() => setBooting(false));
  }, []);

  useEffect(() => {
    if (!user) return;
    refreshUnread();
    const timer = setInterval(refreshUnread, 25000);
    return () => clearInterval(timer);
  }, [user, refreshUnread]);

  const applySession = (data) => {
    setAccessToken(data.accessToken);
    setUser(data.user);
  };

  const login = async (phone, password) => {
    const data = await api('/api/auth/login', { method: 'POST', body: { phone, password } });
    applySession(data);
    return data.user;
  };

  const verifyOtp = async (phone, code) => {
    const data = await api('/api/auth/verify-otp', { method: 'POST', body: { phone, code } });
    applySession(data);
    return data.user;
  };

  const logout = async () => {
    try {
      await api('/api/auth/logout', { method: 'POST' });
    } catch {
      /* ignore */
    }
    setAccessToken(null);
    setUser(null);
    setUnreadCount(0);
  };

  const reloadMe = async () => {
    const me = await api('/api/me');
    setUser(me);
    return me;
  };

  const promptInstall = async () => {
    if (!installEvent) return;
    installEvent.prompt();
    await installEvent.userChoice;
    setInstallEvent(null);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        booting,
        unreadCount,
        refreshUnread,
        login,
        verifyOtp,
        logout,
        reloadMe,
        darkMode,
        setDarkMode,
        lowData,
        setLowData,
        toast,
        showToast,
        canInstall: Boolean(installEvent),
        promptInstall,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
