import React, { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  Bell,
  Download,
  Handshake,
  Home,
  LayoutDashboard,
  LogOut,
  MessageSquare,
  Moon,
  PlusCircle,
  ShieldCheck,
  Sprout,
  Store,
  Sun,
  User,
  Wifi,
  X,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';

export default function Layout({ children }) {
  const { lang, setLang, t } = useI18n();
  const {
    user,
    unreadCount,
    refreshUnread,
    logout,
    darkMode,
    setDarkMode,
    lowData,
    setLowData,
    toast,
    canInstall,
    promptInstall,
  } = useAuth();
  const navigate = useNavigate();

  const [drawerOpen, setDrawerOpen] = useState(false);
  const [notifications, setNotifications] = useState([]);

  const openNotifications = async () => {
    setDrawerOpen(true);
    try {
      const list = await api('/api/notifications');
      setNotifications(list || []);
    } catch {
      /* ignore */
    }
  };

  const markAllRead = async () => {
    await api('/api/notifications/read-all', { method: 'POST' });
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
    refreshUnread();
  };

  const clickNotification = async (n) => {
    if (!n.read) {
      await api(`/api/notifications/${n.id}/read`, { method: 'POST' });
      refreshUnread();
    }
    setDrawerOpen(false);
    if (n.link) navigate(n.link);
  };

  const navClass = ({ isActive }) =>
    `inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-sm font-semibold transition ${
      isActive
        ? 'bg-leaf text-white shadow-sm'
        : 'text-soil/80 dark:text-stone-200 hover:bg-parchment/80 dark:hover:bg-canopy-border/60'
    }`;

  return (
    <div className="min-h-screen flex flex-col">
      {/* Top Header */}
      <header className="sticky top-0 z-40 backdrop-blur-md bg-cream/90 dark:bg-canopy-bg/90 border-b border-parchment dark:border-canopy-border">
        <div className="max-w-7xl mx-auto px-3 sm:px-6 h-16 flex items-center justify-between gap-2">
          <Link to="/" className="flex items-center gap-2.5 shrink-0">
            <div className="w-10 h-10 rounded-2xl bg-gradient-to-br from-leaf to-leaf-dark text-white flex items-center justify-center shadow-sm">
              <Sprout className="w-5 h-5" />
            </div>
            <div className="leading-tight">
              <span className="font-extrabold text-lg tracking-tight text-soil dark:text-white block">
                {t('brand')}
              </span>
              <span className="hidden sm:block text-[11px] text-bark dark:text-stone-400">
                {t('brandSub')}
              </span>
            </div>
          </Link>

          {/* Desktop Navigation */}
          <nav className="hidden md:flex items-center gap-1">
            <NavLink to="/" end className={navClass}>
              <Home className="w-4 h-4" /> {t('navHome')}
            </NavLink>
            <NavLink to="/market" className={navClass}>
              <Store className="w-4 h-4" /> {t('navMarket')}
            </NavLink>
            {user && user.role !== 'ADMIN' && (
              <>
                <NavLink to="/dashboard" className={navClass}>
                  <LayoutDashboard className="w-4 h-4" /> {t('navDashboard')}
                </NavLink>
                <NavLink to="/deals" className={navClass}>
                  <Handshake className="w-4 h-4" /> {t('navDeals')}
                </NavLink>
                <NavLink to="/chat" className={navClass}>
                  <MessageSquare className="w-4 h-4" /> {t('navChat')}
                </NavLink>
              </>
            )}
            {user?.role === 'ADMIN' && (
              <NavLink to="/admin" className={navClass}>
                <ShieldCheck className="w-4 h-4" /> {t('navAdmin')}
              </NavLink>
            )}
          </nav>

          {/* Controls: 3-Language Switcher, Lite Mode, Dark Mode, Notifications, Profile */}
          <div className="flex items-center gap-1.5 sm:gap-2">
            {/* Trilingual Switcher (Sinhala / Tamil / English) */}
            <div
              role="group"
              aria-label="Language switcher"
              className="inline-flex rounded-xl bg-parchment/80 dark:bg-canopy-card p-0.5 border border-stone-300/60 dark:border-canopy-border text-xs font-bold"
            >
              {[
                { code: 'si', label: 'සිං' },
                { code: 'ta', label: 'த' },
                { code: 'en', label: 'EN' },
              ].map((l) => (
                <button
                  key={l.code}
                  type="button"
                  onClick={() => setLang(l.code)}
                  className={`px-2 sm:px-2.5 py-1.5 rounded-lg transition ${
                    lang === l.code
                      ? 'bg-leaf text-white shadow-sm'
                      : 'text-soil/75 dark:text-stone-300 hover:text-soil'
                  }`}
                >
                  {l.label}
                </button>
              ))}
            </div>

            <button
              type="button"
              onClick={() => setLowData(!lowData)}
              title="Low-bandwidth data saver mode"
              className={`hidden sm:inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl text-xs font-semibold border transition ${
                lowData
                  ? 'bg-harvest text-soil border-harvest-dark'
                  : 'border-parchment dark:border-canopy-border text-bark dark:text-stone-300'
              }`}
            >
              <Wifi className="w-3.5 h-3.5" /> {t('lowData')}
            </button>

            {canInstall && (
              <button
                type="button"
                onClick={promptInstall}
                className="hidden lg:inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl text-xs font-semibold bg-leaf-soft text-leaf-dark"
              >
                <Download className="w-3.5 h-3.5" /> {t('installApp')}
              </button>
            )}

            <button
              type="button"
              onClick={() => setDarkMode(!darkMode)}
              aria-label="Toggle dark mode"
              className="p-2 rounded-xl hover:bg-parchment dark:hover:bg-canopy-border text-soil dark:text-stone-200"
            >
              {darkMode ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
            </button>

            {user ? (
              <>
                <button
                  type="button"
                  onClick={openNotifications}
                  aria-label="Notifications"
                  className="relative p-2 rounded-xl hover:bg-parchment dark:hover:bg-canopy-border"
                >
                  <Bell className="w-5 h-5" />
                  {unreadCount > 0 && (
                    <span className="absolute -top-0.5 -right-0.5 min-w-[18px] h-[18px] px-1 rounded-full bg-chilli text-white text-[10px] font-bold flex items-center justify-center">
                      {unreadCount > 9 ? '9+' : unreadCount}
                    </span>
                  )}
                </button>

                <Link
                  to={user.role === 'ADMIN' ? '/admin' : '/profile'}
                  className="hidden md:inline-flex items-center gap-2 pl-2 pr-3 py-1.5 rounded-xl bg-parchment/70 dark:bg-canopy-card hover:bg-parchment text-xs font-semibold"
                >
                  <span className="w-6 h-6 rounded-full bg-leaf text-white font-bold flex items-center justify-center">
                    {user.name?.[0] || 'U'}
                  </span>
                  <span className="max-w-[110px] truncate">{user.name}</span>
                </Link>

                <button
                  type="button"
                  onClick={async () => {
                    await logout();
                    navigate('/');
                  }}
                  title={t('signOut')}
                  className="hidden md:inline-flex p-2 rounded-xl hover:bg-chilli-soft text-bark hover:text-chilli"
                >
                  <LogOut className="w-4 h-4" />
                </button>
              </>
            ) : (
              <div className="flex items-center gap-1.5">
                <Link to="/login" className="btn-secondary !min-h-[38px] !px-3 !py-1.5 text-xs sm:text-sm">
                  {t('signIn')}
                </Link>
                <Link to="/register" className="hidden sm:inline-flex btn-primary !min-h-[38px] !px-3.5 !py-1.5 text-xs sm:text-sm">
                  {t('joinNow')}
                </Link>
              </div>
            )}
          </div>
        </div>
      </header>

      {/* Toast */}
      {toast && (
        <div className="fixed top-20 right-4 left-4 sm:left-auto z-50 max-w-sm animate-sprout">
          <div
            className={`px-4 py-3 rounded-2xl shadow-lg font-semibold text-sm flex items-center gap-2 ${
              toast.tone === 'error'
                ? 'bg-chilli text-white'
                : 'bg-soil text-cream dark:bg-emerald-700 dark:text-white'
            }`}
          >
            <span>{toast.tone === 'error' ? '⚠️' : '🌱'}</span>
            <span>{toast.message}</span>
          </div>
        </div>
      )}

      {/* Notification Slide-over Drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-50 bg-black/40 backdrop-blur-sm flex justify-end" onClick={() => setDrawerOpen(false)}>
          <div
            className="w-full max-w-md bg-cream dark:bg-canopy-card h-full shadow-2xl p-4 sm:p-5 flex flex-col"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between pb-3 border-b border-parchment dark:border-canopy-border">
              <h3 className="font-bold text-lg">Notifications</h3>
              <div className="flex items-center gap-2">
                {notifications.some((n) => !n.read) && (
                  <button type="button" onClick={markAllRead} className="text-xs font-semibold text-leaf hover:underline">
                    Mark all read
                  </button>
                )}
                <button type="button" onClick={() => setDrawerOpen(false)} className="p-1.5 rounded-lg hover:bg-parchment">
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>
            <div className="mt-3 flex-1 overflow-y-auto space-y-2">
              {notifications.length === 0 ? (
                <p className="text-sm text-bark dark:text-stone-400 text-center py-12">No notifications yet.</p>
              ) : (
                notifications.map((n) => (
                  <button
                    key={n.id}
                    type="button"
                    onClick={() => clickNotification(n)}
                    className={`w-full text-left p-3 rounded-xl border transition ${
                      n.read
                        ? 'bg-white/60 dark:bg-canopy-bg/40 border-parchment dark:border-canopy-border'
                        : 'bg-leaf-soft/70 dark:bg-emerald-950/50 border-leaf/30 font-semibold'
                    }`}
                  >
                    <p className="text-sm text-soil dark:text-stone-100">{n.text}</p>
                    <span className="text-[11px] text-bark dark:text-stone-400">
                      {new Date(n.createdAt).toLocaleString()}
                    </span>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      {/* Main Content */}
      <main className="flex-1 pb-safe md:pb-12">{children}</main>

      {/* Desktop / Mobile Footer */}
      <footer className="hidden md:block border-t border-parchment dark:border-canopy-border bg-parchment/40 dark:bg-canopy-card/50 py-6">
        <div className="max-w-7xl mx-auto px-6 flex flex-wrap items-center justify-between gap-4 text-xs text-bark dark:text-stone-400">
          <div className="flex items-center gap-2">
            <Sprout className="w-4 h-4 text-leaf" />
            <span>
              <strong>{t('brand')}</strong> — Connecting Sri Lankan Farmers Directly With Buyers
            </span>
          </div>
          <div className="flex items-center gap-4">
            <Link to="/privacy" className="hover:text-leaf font-semibold">
              Privacy & PDPA Data Protection
            </Link>
            <span>AES-256 Encrypted Personal Details · Hidden Contacts Until Deal</span>
          </div>
        </div>
      </footer>

      {/* Mobile Bottom Tab Bar (One-thumb 48px+ ergonomic navigation) */}
      <nav
        aria-label="Mobile navigation"
        className="md:hidden fixed bottom-0 inset-x-0 z-40 bg-white/95 dark:bg-canopy-card/95 backdrop-blur-md border-t border-parchment dark:border-canopy-border px-2 pt-1.5 pb-[calc(0.4rem+env(safe-area-inset-bottom,0px))]"
      >
        <div className="grid grid-cols-5 items-center text-[11px] font-semibold">
          <MobileTab to="/" icon={Home} label={t('navHome')} end />
          <MobileTab to="/market" icon={Store} label={t('navMarket')} />
          <NavLink
            to={user ? (user.role === 'ADMIN' ? '/admin' : '/dashboard') : '/register'}
            className="flex flex-col items-center justify-center -mt-5"
          >
            <span className="w-12 h-12 rounded-2xl bg-leaf text-white shadow-harvest flex items-center justify-center active:scale-95 transition">
              <PlusCircle className="w-6 h-6" />
            </span>
            <span className="mt-0.5 text-leaf dark:text-emerald-400 font-bold">
              {user?.role === 'ADMIN' ? t('navAdmin') : user ? t('navDashboard') : t('joinNow')}
            </span>
          </NavLink>
          <MobileTab to={user ? '/deals' : '/login'} icon={Handshake} label={t('navDeals')} />
          <MobileTab
            to={user ? (user.role === 'ADMIN' ? '/admin' : '/profile') : '/login'}
            icon={User}
            label={user ? t('navProfile') : t('signIn')}
          />
        </div>
      </nav>
    </div>
  );
}

function MobileTab({ to, icon: Icon, label, end }) {
  return (
    <NavLink
      to={to}
      end={end}
      className={({ isActive }) =>
        `flex flex-col items-center justify-center min-h-[48px] rounded-xl transition ${
          isActive ? 'text-leaf dark:text-emerald-400 font-bold' : 'text-bark dark:text-stone-400'
        }`
      }
    >
      <Icon className="w-5 h-5" />
      <span className="truncate max-w-[68px] mt-0.5">{label}</span>
    </NavLink>
  );
}
