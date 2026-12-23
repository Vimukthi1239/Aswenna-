import React, { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  BadgeCheck,
  Camera,
  Download,
  Flag,
  KeyRound,
  Lock,
  MapPin,
  ShieldCheck,
  Star,
  Trash2,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useI18n } from '../i18n/I18nContext';
import { BUSINESS_TYPES, DISTRICTS } from '../i18n/translations';
import { api, compressImage } from '../api/client';
import { ListingCard } from '../components/MarketCards';

export function MyAccountPage() {
  const { user, reloadMe, logout, showToast } = useAuth();
  const { setLang, tDistrict, tBusiness, tError } = useI18n();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    fullName: user?.name || '',
    email: user?.email || '',
    district: user?.district || 'COLOMBO',
    city: user?.city || '',
    businessType: user?.businessType || 'WHOLESALE',
    address: user?.address || '',
    profileDetails: user?.profileDetails || '',
    preferredLang: user?.preferredLang || 'si',
    bankName: user?.bankName || '',
    bankBranch: user?.bankBranch || '',
    bankHolder: user?.bankHolder || '',
    bankAccount: user?.bankAccount || '',
  });
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '' });
  const [delPassword, setDelPassword] = useState('');
  const [blocks, setBlocks] = useState([]);

  useEffect(() => {
    if (!user) return;
    setForm({
      fullName: user.name || '',
      email: user.email || '',
      district: user.district || 'COLOMBO',
      city: user.city || '',
      businessType: user.businessType || 'WHOLESALE',
      address: user.address || '',
      profileDetails: user.profileDetails || '',
      preferredLang: user.preferredLang || 'si',
      bankName: user.bankName || '',
      bankBranch: user.bankBranch || '',
      bankHolder: user.bankHolder || '',
      bankAccount: user.bankAccount || '',
    });
    api('/api/me/blocks').then((b) => setBlocks(b || [])).catch(() => {});
  }, [user]);

  const saveProfile = async (e) => {
    e.preventDefault();
    try {
      await api('/api/me', {
        method: 'PUT',
        body: {
          ...form,
          email: form.email.trim() || null,
          businessType: user.role === 'BUYER' ? form.businessType : null,
          address: form.address.trim() || null,
          profileDetails: form.profileDetails.trim() || null,
          bankName: user.role === 'FARMER' ? form.bankName.trim() || null : null,
          bankBranch: user.role === 'FARMER' ? form.bankBranch.trim() || null : null,
          bankHolder: user.role === 'FARMER' ? form.bankHolder.trim() || null : null,
          bankAccount: user.role === 'FARMER' ? form.bankAccount.trim() || null : null,
        },
      });
      setLang(form.preferredLang);
      await reloadMe();
      showToast('Profile saved securely');
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const uploadAvatar = async (file) => {
    if (!file) return;
    try {
      const compressed = await compressImage(file, 600);
      const fd = new FormData();
      fd.append('file', compressed);
      await api('/api/me/photo', { method: 'POST', body: fd });
      await reloadMe();
      showToast('Profile photo updated (metadata stripped)');
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const changePw = async (e) => {
    e.preventDefault();
    try {
      await api('/api/me/password', { method: 'POST', body: pw });
      setPw({ currentPassword: '', newPassword: '' });
      showToast('Password updated across all devices');
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const exportData = async () => {
    try {
      const data = await api('/api/me/export');
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'my-aswenna-personal-data.json';
      a.click();
      URL.revokeObjectURL(url);
      showToast('Personal data export downloaded');
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const deleteAccount = async (e) => {
    e.preventDefault();
    if (!window.confirm('Permanently anonymize and delete your account? This cannot be undone.')) return;
    try {
      await api('/api/me/delete', { method: 'POST', body: { password: delPassword } });
      await logout();
      showToast('Your personal data has been erased');
      navigate('/');
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  if (!user) return null;

  return (
    <div className="max-w-4xl mx-auto px-4 sm:px-6 py-6 space-y-6">
      {/* Header Card */}
      <div className="card p-6 flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-4">
          <div className="relative">
            {user.photoUrl ? (
              <img src={user.photoUrl} alt={user.name} className="w-16 h-16 rounded-2xl object-cover" />
            ) : (
              <div className="w-16 h-16 rounded-2xl bg-leaf text-white font-extrabold text-2xl flex items-center justify-center">
                {user.name?.[0] || 'U'}
              </div>
            )}
            <label className="absolute -bottom-1 -right-1 w-7 h-7 rounded-full bg-harvest text-soil flex items-center justify-center cursor-pointer shadow">
              <Camera className="w-3.5 h-3.5" />
              <input
                type="file"
                accept="image/jpeg,image/png"
                className="hidden"
                onChange={(e) => uploadAvatar(e.target.files?.[0])}
              />
            </label>
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-xl font-extrabold">{user.name}</h1>
              {user.phoneVerified && <BadgeCheck className="w-5 h-5 text-leaf" />}
            </div>
            <p className="text-xs text-bark dark:text-stone-400">
              {user.role} · Encrypted Phone: <strong>{user.phone}</strong> (visible only to you & accepted deals)
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={async () => {
            await logout();
            navigate('/');
          }}
          className="btn-secondary text-xs"
        >
          Sign Out
        </button>
      </div>

      {/* Edit Profile */}
      <form onSubmit={saveProfile} className="card p-6 space-y-4">
        <h2 className="font-bold text-lg">Account & Privacy Details</h2>
        <div className="grid sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-xs font-bold mb-1">Full / Business Name *</label>
            <input
              type="text"
              required
              value={form.fullName}
              onChange={(e) => setForm({ ...form, fullName: e.target.value })}
              className="field"
            />
          </div>
          <div>
            <label className="block text-xs font-bold mb-1">Email (Encrypted · Private)</label>
            <input
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              className="field"
            />
          </div>
        </div>

        <div className="grid sm:grid-cols-3 gap-3">
          <div>
            <label className="block text-xs font-bold mb-1">District *</label>
            <select
              value={form.district}
              onChange={(e) => setForm({ ...form, district: e.target.value })}
              className="field text-sm"
            >
              {Object.keys(DISTRICTS).map((d) => (
                <option key={d} value={d}>
                  {tDistrict(d)}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-bold mb-1">City / Area *</label>
            <input
              type="text"
              required
              value={form.city}
              onChange={(e) => setForm({ ...form, city: e.target.value })}
              className="field"
            />
          </div>
          <div>
            <label className="block text-xs font-bold mb-1">Preferred Language</label>
            <select
              value={form.preferredLang}
              onChange={(e) => setForm({ ...form, preferredLang: e.target.value })}
              className="field text-sm"
            >
              <option value="si">සිංහල (Sinhala)</option>
              <option value="ta">தமிழ் (Tamil)</option>
              <option value="en">English</option>
            </select>
          </div>
        </div>

        {user.role === 'BUYER' && (
          <div>
            <label className="block text-xs font-bold mb-1">Business Type</label>
            <select
              value={form.businessType}
              onChange={(e) => setForm({ ...form, businessType: e.target.value })}
              className="field text-sm"
            >
              {Object.keys(BUSINESS_TYPES).map((bt) => (
                <option key={bt} value={bt}>
                  {tBusiness(bt)}
                </option>
              ))}
            </select>
          </div>
        )}

        <div>
          <label className="flex items-center justify-between text-xs font-bold mb-1">
            <span>Private Street Address</span>
            <span className="inline-flex items-center gap-1 text-leaf">
              <Lock className="w-3.5 h-3.5" /> AES-256 Encrypted · Hidden from public
            </span>
          </label>
          <input
            type="text"
            value={form.address}
            onChange={(e) => setForm({ ...form, address: e.target.value })}
            className="field"
          />
        </div>

        <div>
          <label className="block text-xs font-bold mb-1">Public Bio / Farm or Buying Info</label>
          <textarea
            rows={2}
            value={form.profileDetails}
            onChange={(e) => setForm({ ...form, profileDetails: e.target.value })}
            className="field"
          />
        </div>

        {user.role === 'FARMER' && (
          <div className="p-4 rounded-2xl bg-leaf-soft/50 dark:bg-emerald-950/30 border border-leaf/25 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <strong className="text-sm">Farmer Bank Payout Account (for Online Transfers)</strong>
              <span className="inline-flex items-center gap-1 text-xs font-semibold text-leaf">
                <Lock className="w-3.5 h-3.5" /> AES-256 Encrypted · Shown only on confirmed orders
              </span>
            </div>
            <div className="grid sm:grid-cols-2 gap-3">
              <input
                type="text"
                placeholder="Bank Name (e.g. Bank of Ceylon / People's Bank)"
                value={form.bankName}
                onChange={(e) => setForm({ ...form, bankName: e.target.value })}
                className="field text-sm"
              />
              <input
                type="text"
                placeholder="Branch (e.g. Thambuttegama)"
                value={form.bankBranch}
                onChange={(e) => setForm({ ...form, bankBranch: e.target.value })}
                className="field text-sm"
              />
              <input
                type="text"
                placeholder="Account Holder Name"
                value={form.bankHolder}
                onChange={(e) => setForm({ ...form, bankHolder: e.target.value })}
                className="field text-sm"
              />
              <input
                type="text"
                placeholder="Account Number"
                value={form.bankAccount}
                onChange={(e) => setForm({ ...form, bankAccount: e.target.value })}
                className="field text-sm font-mono"
              />
            </div>
          </div>
        )}

        <button type="submit" className="btn-primary">
          Save Profile
        </button>
      </form>

      {/* Password & Security */}
      <form onSubmit={changePw} className="card p-6 space-y-3">
        <h2 className="font-bold text-lg flex items-center gap-2">
          <KeyRound className="w-5 h-5 text-leaf" /> Change Password
        </h2>
        <div className="grid sm:grid-cols-2 gap-3">
          <input
            type="password"
            required
            placeholder="Current password"
            value={pw.currentPassword}
            onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })}
            className="field"
          />
          <input
            type="password"
            required
            minLength={8}
            placeholder="New password (8+ letters & numbers)"
            value={pw.newPassword}
            onChange={(e) => setPw({ ...pw, newPassword: e.target.value })}
            className="field"
          />
        </div>
        <button type="submit" className="btn-secondary text-sm">
          Update Password & Revoke Other Sessions
        </button>
      </form>

      {/* Blocked Users */}
      {blocks.length > 0 && (
        <div className="card p-6 space-y-3">
          <h2 className="font-bold text-base">Blocked Accounts</h2>
          <div className="space-y-2">
            {blocks.map((b) => (
              <div key={b.id} className="flex items-center justify-between text-sm p-2.5 rounded-xl bg-parchment/50">
                <span>{b.name}</span>
                <button
                  type="button"
                  onClick={async () => {
                    await api(`/api/users/${b.id}/block`, { method: 'DELETE' });
                    setBlocks((prev) => prev.filter((x) => x.id !== b.id));
                  }}
                  className="text-xs font-bold text-leaf hover:underline"
                >
                  Unblock
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* PDPA Data Portability & Right to Erasure */}
      <div className="card p-6 space-y-4 border-leaf/30">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="font-bold text-lg flex items-center gap-2">
              <ShieldCheck className="w-5 h-5 text-leaf" /> Personal Data Rights (Sri Lanka PDPA)
            </h2>
            <p className="text-xs text-bark dark:text-stone-400">
              Download a full portable JSON copy of your data, or permanently erase your personal details.
            </p>
          </div>
          <button type="button" onClick={exportData} className="btn-secondary text-xs">
            <Download className="w-4 h-4 text-leaf" /> Export My Data (JSON)
          </button>
        </div>

        <form onSubmit={deleteAccount} className="pt-4 border-t border-parchment flex flex-col sm:flex-row gap-2.5">
          <input
            type="password"
            required
            placeholder="Confirm password to delete & anonymize account"
            value={delPassword}
            onChange={(e) => setDelPassword(e.target.value)}
            className="field flex-1 text-sm"
          />
          <button type="submit" className="btn-danger text-xs shrink-0">
            <Trash2 className="w-4 h-4" /> Delete My Account
          </button>
        </form>
      </div>
    </div>
  );
}

export function PublicProfilePage() {
  const { id } = useParams();
  const { tDistrict, tBusiness, tError } = useI18n();
  const { user, showToast } = useAuth();

  const [profile, setProfile] = useState(null);
  const [reviews, setReviews] = useState([]);
  const [listings, setListings] = useState([]);

  useEffect(() => {
    api(`/api/users/${id}`).then(setProfile).catch(() => {});
    api(`/api/users/${id}/reviews`).then((r) => setReviews(r || [])).catch(() => {});
    api(`/api/listings?farmerId=${id}&size=12`).then((r) => setListings(r?.items || [])).catch(() => {});
  }, [id]);

  const reportUser = async () => {
    const details = window.prompt('Describe why you are reporting this account:');
    if (details === null) return;
    try {
      await api('/api/reports', {
        method: 'POST',
        body: { targetUserId: Number(id), reason: 'FAKE_ACCOUNT', details: details || null },
      });
      showToast('Account reported to moderators');
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  if (!profile) return null;

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 space-y-6">
      <div className="card p-6 flex flex-wrap items-start justify-between gap-4">
        <div className="flex items-center gap-4">
          {profile.photoUrl ? (
            <img src={profile.photoUrl} alt={profile.name} className="w-16 h-16 rounded-2xl object-cover" />
          ) : (
            <div className="w-16 h-16 rounded-2xl bg-leaf text-white font-extrabold text-2xl flex items-center justify-center">
              {profile.name?.[0] || 'U'}
            </div>
          )}
          <div>
            <div className="flex items-center gap-2">
              <h1 className="text-2xl font-extrabold">{profile.name}</h1>
              {profile.phoneVerified && <BadgeCheck className="w-5 h-5 text-leaf" title="Phone verified" />}
            </div>
            <p className="text-xs sm:text-sm text-bark dark:text-stone-400">
              {profile.role === 'FARMER' ? '🌾 Farmer' : `🛒 ${tBusiness(profile.businessType) || 'Buyer'}`} ·{' '}
              <MapPin className="w-3.5 h-3.5 inline text-leaf" /> {tDistrict(profile.district)} · {profile.city}
            </p>
            <div className="mt-1.5 flex flex-wrap items-center gap-3 text-xs font-semibold">
              <span>{profile.completedOrders} completed orders</span>
              {profile.avgRating && (
                <span className="inline-flex items-center gap-1 text-amber-600">
                  <Star className="w-3.5 h-3.5 fill-current" /> {profile.avgRating} ({profile.reviewCount} reviews)
                </span>
              )}
              <span className="inline-flex items-center gap-1 text-leaf">
                <Lock className="w-3.5 h-3.5" /> Private contact hidden
              </span>
            </div>
          </div>
        </div>

        {user && user.id !== profile.id && user.role !== 'ADMIN' && (
          <button type="button" onClick={reportUser} className="btn-secondary !min-h-[36px] text-xs text-chilli">
            <Flag className="w-3.5 h-3.5" /> Report User
          </button>
        )}
      </div>

      {profile.profileDetails && (
        <div className="card p-5 text-sm text-soil/90 dark:text-stone-200">{profile.profileDetails}</div>
      )}

      {listings.length > 0 && (
        <section className="space-y-3">
          <h2 className="font-extrabold text-lg">Active Harvest Listings</h2>
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {listings.map((l) => (
              <ListingCard key={l.id} listing={l} />
            ))}
          </div>
        </section>
      )}

      <section className="space-y-3">
        <h2 className="font-extrabold text-lg">Verified Order Reviews ({reviews.length})</h2>
        {reviews.length === 0 ? (
          <div className="card p-6 text-xs text-bark">No reviews yet.</div>
        ) : (
          <div className="space-y-2.5">
            {reviews.map((rv) => (
              <div key={rv.id} className="card p-4">
                <div className="flex items-center justify-between text-xs">
                  <strong>{rv.reviewerName}</strong>
                  <span className="text-amber-600 font-bold">{'★'.repeat(rv.rating)}</span>
                </div>
                {rv.comment && <p className="mt-1.5 text-sm text-bark dark:text-stone-300">{rv.comment}</p>}
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}

export function PrivacyPolicyPage() {
  return (
    <div className="max-w-3xl mx-auto px-4 sm:px-6 py-8">
      <div className="card p-6 sm:p-8 space-y-5">
        <div className="flex items-center gap-3">
          <div className="w-11 h-11 rounded-2xl bg-leaf-soft text-leaf flex items-center justify-center">
            <ShieldCheck className="w-6 h-6" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold">Privacy & Security Architecture</h1>
            <p className="text-xs text-bark">Aligned with Sri Lanka’s Personal Data Protection Act (PDPA)</p>
          </div>
        </div>

        <div className="space-y-3 text-sm text-soil/90 dark:text-stone-200 leading-relaxed">
          <p>
            <strong>1. Field-Level AES-256-GCM Encryption at Rest:</strong> Your phone number, email address and private street address are encrypted with AES-256-GCM before being written to PostgreSQL. Lookups use an HMAC-SHA256 blind index so plaintext contact details are never stored in the database.
          </p>
          <p>
            <strong>2. Strict Contact Hiding by Default:</strong> Public listings, buyer requirements, and nearby searches display only your chosen District and City/Area. Your phone number is unlocked exclusively to the single counterpart of a mutually accepted offer or confirmed order.
          </p>
          <p>
            <strong>3. Safe Image Uploads & EXIF/GPS Stripping:</strong> Every uploaded harvest or profile photo is validated by magic bytes, decoded, and re-encoded into a clean JPEG image—automatically stripping hidden camera EXIF and exact GPS coordinates.
          </p>
          <p>
            <strong>4. Session & Token Hardening:</strong> Passwords use BCrypt (cost 12) with brute-force lockout and sliding-window rate limiting. Short-lived access tokens live only in browser memory (never in localStorage), paired with rotating HttpOnly, SameSite=Strict refresh cookies with reuse theft detection.
          </p>
          <p>
            <strong>5. Your Data Rights:</strong> From your Account page you can export all of your platform data as portable JSON at any time, or permanently erase and anonymize your personal data.
          </p>
        </div>
      </div>
    </div>
  );
}
