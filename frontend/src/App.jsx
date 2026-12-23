import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { I18nProvider } from './i18n/I18nContext';
import { AuthProvider, useAuth } from './context/AuthContext';
import Layout from './components/Layout';
import HomePage from './pages/HomePage';
import { LoginPage, RegisterPage } from './pages/AuthPages';
import MarketPage from './pages/MarketPage';
import ListingDetailPage from './pages/ListingDetailPage';
import DashboardPage from './pages/DashboardPage';
import { DealsListPage, OfferThreadPage, OrderDetailPage } from './pages/DealsPages';
import ChatPage from './pages/ChatPage';
import { MyAccountPage, PrivacyPolicyPage, PublicProfilePage } from './pages/ProfilePages';
import AdminPage from './pages/AdminPage';

function RequireAuth({ roles, children }) {
  const { user, booting } = useAuth();
  if (booting) {
    return (
      <div className="max-w-xl mx-auto px-4 py-20 text-center text-sm text-bark">
        Loading secure session...
      </div>
    );
  }
  if (!user) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role)) {
    return <Navigate to={user.role === 'ADMIN' ? '/admin' : '/dashboard'} replace />;
  }
  return children;
}

export default function App() {
  return (
    <I18nProvider>
      <AuthProvider>
        <BrowserRouter>
          <Layout>
            <Routes>
              <Route path="/" element={<HomePage />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/market" element={<MarketPage />} />
              <Route path="/market/:id" element={<ListingDetailPage />} />
              <Route path="/users/:id" element={<PublicProfilePage />} />
              <Route path="/privacy" element={<PrivacyPolicyPage />} />

              <Route
                path="/dashboard"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER']}>
                    <DashboardPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/deals"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER']}>
                    <DealsListPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/offers/:id"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER']}>
                    <OfferThreadPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/orders/:id"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER']}>
                    <OrderDetailPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/chat"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER']}>
                    <ChatPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/chat/:id"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER']}>
                    <ChatPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/profile"
                element={
                  <RequireAuth roles={['FARMER', 'BUYER', 'ADMIN']}>
                    <MyAccountPage />
                  </RequireAuth>
                }
              />
              <Route
                path="/admin"
                element={
                  <RequireAuth roles={['ADMIN']}>
                    <AdminPage />
                  </RequireAuth>
                }
              />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </Layout>
        </BrowserRouter>
      </AuthProvider>
    </I18nProvider>
  );
}
