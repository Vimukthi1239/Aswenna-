import React, { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { KeyRound, Lock, Phone, ShieldCheck, ShoppingBasket, Tractor } from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { BUSINESS_TYPES, DISTRICTS } from '../i18n/translations';
import { api } from '../api/client';

export function LoginPage() {
  const { t, tError } = useI18n();
  const { login, showToast } = useAuth();
  const navigate = useNavigate();

  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [needsOtp, setNeedsOtp] = useState(false);
  const [otpCode, setOtpCode] = useState('');
  const [devOtp, setDevOtp] = useState(null);
  const { verifyOtp } = useAuth();

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const u = await login(phone, password);
      showToast(`Welcome back, ${u.name}!`);
      navigate(u.role === 'ADMIN' ? '/admin' : '/dashboard');
    } catch (err) {
      if (err.code === 'PHONE_NOT_VERIFIED') {
        setNeedsOtp(true);
        const r = await api('/api/auth/resend-otp', { method: 'POST', body: { phone } });
        if (r?.devOtp) setDevOtp(r.devOtp);
      } else {
        setError(tError(err));
      }
    } finally {
      setBusy(false);
    }
  };

  const confirmOtp = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const u = await verifyOtp(phone, otpCode);
      showToast(`Phone verified — welcome, ${u.name}!`);
      navigate('/dashboard');
    } catch (err) {
      setError(tError(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="max-w-md mx-auto px-4 py-10">
      <div className="card p-6 sm:p-8 animate-sprout">
        <div className="flex items-center gap-3 mb-5">
          <div className="w-11 h-11 rounded-2xl bg-leaf-soft dark:bg-emerald-950 text-leaf flex items-center justify-center">
            <KeyRound className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold">{t('signIn')}</h1>
            <p className="text-xs text-bark dark:text-stone-400">Encrypted session · Sri Lankan phone login</p>
          </div>
        </div>

        {error && (
          <div className="mb-4 p-3 rounded-xl bg-chilli-soft text-chilli text-xs font-semibold">{error}</div>
        )}

        {!needsOtp ? (
          <form onSubmit={submit} className="space-y-4">
            <div>
              <label className="block text-xs font-bold mb-1">Phone Number</label>
              <input
                type="tel"
                required
                autoComplete="tel"
                placeholder="071 234 5678"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className="field"
              />
            </div>
            <div>
              <label className="block text-xs font-bold mb-1">Password</label>
              <input
                type="password"
                required
                autoComplete="current-password"
                placeholder="••••••••"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="field"
              />
            </div>
            <button type="submit" disabled={busy} className="btn-primary w-full">
              {busy ? 'Signing in...' : t('signIn')}
            </button>
          </form>
        ) : (
          <form onSubmit={confirmOtp} className="space-y-4">
            <p className="text-sm text-bark dark:text-stone-300">
              Enter the 6-digit verification code sent to <strong>{phone}</strong>.
            </p>
            {devOtp && (
              <div className="p-3 rounded-xl bg-harvest-soft text-amber-950 text-xs font-semibold flex items-center justify-between">
                <span>Dev Mode OTP: <strong>{devOtp}</strong></span>
                <button type="button" onClick={() => setOtpCode(devOtp)} className="underline font-bold">
                  Fill
                </button>
              </div>
            )}
            <input
              type="text"
              inputMode="numeric"
              pattern="\d{6}"
              maxLength={6}
              required
              placeholder="6-digit OTP"
              value={otpCode}
              onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, ''))}
              className="field text-center tracking-[0.4em] font-extrabold text-xl"
            />
            <button type="submit" disabled={busy} className="btn-primary w-full">
              Verify & Continue
            </button>
          </form>
        )}

        <p className="mt-6 text-center text-xs text-bark dark:text-stone-400">
          New to {t('brand')}?{' '}
          <Link to="/register" className="text-leaf dark:text-emerald-400 font-bold hover:underline">
            {t('joinNow')}
          </Link>
        </p>
      </div>
    </div>
  );
}

export function RegisterPage() {
  const { lang, t, tDistrict, tBusiness, tError } = useI18n();
  const { verifyOtp, showToast } = useAuth();
  const [params] = useSearchParams();
  const navigate = useNavigate();

  const initialRole = params.get('role') === 'BUYER' ? 'BUYER' : 'FARMER';
  const [step, setStep] = useState('FORM'); // FORM | OTP
  const [form, setForm] = useState({
    role: initialRole,
    fullName: '',
    phone: '',
    email: '',
    password: '',
    district: 'ANURADHAPURA',
    city: '',
    businessType: 'WHOLESALE',
    address: '',
    profileDetails: '',
    preferredLang: lang,
    consent: false,
  });
  const [otp, setOtp] = useState('');
  const [devOtp, setDevOtp] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const update = (k, v) => setForm((f) => ({ ...f, [k]: v }));

  const submitForm = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const payload = {
        ...form,
        email: form.email.trim() || null,
        businessType: form.role === 'BUYER' ? form.businessType : null,
        address: form.address.trim() || null,
        profileDetails: form.profileDetails.trim() || null,
      };
      const res = await api('/api/auth/register', { method: 'POST', body: payload });
      if (res?.devOtp) setDevOtp(res.devOtp);
      setStep('OTP');
    } catch (err) {
      setError(tError(err));
    } finally {
      setBusy(false);
    }
  };

  const submitOtp = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const u = await verifyOtp(form.phone, otp);
      showToast(`Account verified — welcome, ${u.name}!`);
      navigate('/dashboard');
    } catch (err) {
      setError(tError(err));
    } finally {
      setBusy(false);
    }
  };

  const resend = async () => {
    const r = await api('/api/auth/resend-otp', { method: 'POST', body: { phone: form.phone } });
    if (r?.devOtp) setDevOtp(r.devOtp);
    showToast('New verification code sent');
  };

  return (
    <div className="max-w-xl mx-auto px-4 py-8">
      <div className="card p-6 sm:p-8 animate-sprout">
        {step === 'FORM' ? (
          <>
            <h1 className="text-2xl font-extrabold">{t('joinNow')}</h1>
            <p className="mt-1 text-xs sm:text-sm text-bark dark:text-stone-400">
              Choose your role on the marketplace. Personal contact details are AES-256 encrypted.
            </p>

            {/* Role Selector */}
            <div className="mt-5 grid grid-cols-2 gap-3">
              <button
                type="button"
                onClick={() => update('role', 'FARMER')}
                className={`p-4 rounded-2xl border-2 text-left transition flex items-center gap-3 ${
                  form.role === 'FARMER'
                    ? 'border-leaf bg-leaf-soft/70 dark:bg-emerald-950/60'
                    : 'border-parchment dark:border-canopy-border'
                }`}
              >
                <Tractor className="w-6 h-6 text-leaf shrink-0" />
                <div>
                  <strong className="block text-sm">Farmer</strong>
                  <span className="text-[11px] text-bark dark:text-stone-400">Sell ready harvest</span>
                </div>
              </button>
              <button
                type="button"
                onClick={() => update('role', 'BUYER')}
                className={`p-4 rounded-2xl border-2 text-left transition flex items-center gap-3 ${
                  form.role === 'BUYER'
                    ? 'border-harvest bg-harvest-soft/70 dark:bg-amber-950/40'
                    : 'border-parchment dark:border-canopy-border'
                }`}
              >
                <ShoppingBasket className="w-6 h-6 text-harvest-dark shrink-0" />
                <div>
                  <strong className="block text-sm">Buyer</strong>
                  <span className="text-[11px] text-bark dark:text-stone-400">Source produce</span>
                </div>
              </button>
            </div>

            {error && (
              <div className="mt-4 p-3 rounded-xl bg-chilli-soft text-chilli text-xs font-semibold">{error}</div>
            )}

            <form onSubmit={submitForm} className="mt-5 space-y-4">
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">
                    {form.role === 'BUYER' ? 'Full Name / Business Name *' : 'Full Name *'}
                  </label>
                  <input
                    type="text"
                    required
                    maxLength={150}
                    value={form.fullName}
                    onChange={(e) => update('fullName', e.target.value)}
                    placeholder={form.role === 'BUYER' ? 'e.g. Rajarata Super Mart' : 'e.g. Sunil Bandara'}
                    className="field"
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Phone Number (OTP Login) *</label>
                  <input
                    type="tel"
                    required
                    value={form.phone}
                    onChange={(e) => update('phone', e.target.value)}
                    placeholder="071 234 5678"
                    className="field"
                  />
                </div>
              </div>

              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">
                    Email {form.role === 'FARMER' ? '(Optional)' : '(Optional / Business)'}
                  </label>
                  <input
                    type="email"
                    value={form.email}
                    onChange={(e) => update('email', e.target.value)}
                    placeholder="name@example.lk"
                    className="field"
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Password (8+ letters & digits) *</label>
                  <input
                    type="password"
                    required
                    minLength={8}
                    value={form.password}
                    onChange={(e) => update('password', e.target.value)}
                    placeholder="At least 8 characters"
                    className="field"
                  />
                </div>
              </div>

              {form.role === 'BUYER' && (
                <div>
                  <label className="block text-xs font-bold mb-1">Business Type *</label>
                  <select
                    value={form.businessType}
                    onChange={(e) => update('businessType', e.target.value)}
                    className="field"
                  >
                    {Object.keys(BUSINESS_TYPES).map((bt) => (
                      <option key={bt} value={bt}>
                        {tBusiness(bt)}
                      </option>
                    ))}
                  </select>
                </div>
              )}

              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">District *</label>
                  <select
                    value={form.district}
                    onChange={(e) => update('district', e.target.value)}
                    className="field"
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
                    maxLength={100}
                    value={form.city}
                    onChange={(e) => update('city', e.target.value)}
                    placeholder="e.g. Thambuttegama"
                    className="field"
                  />
                </div>
              </div>

              <div>
                <label className="flex items-center justify-between text-xs font-bold mb-1">
                  <span>Private Address (Optional)</span>
                  <span className="inline-flex items-center gap-1 text-leaf font-semibold">
                    <Lock className="w-3 h-3" /> Encrypted · Never shown publicly
                  </span>
                </label>
                <input
                  type="text"
                  maxLength={300}
                  value={form.address}
                  onChange={(e) => update('address', e.target.value)}
                  placeholder="Kept strictly private"
                  className="field"
                />
              </div>

              <div>
                <label className="block text-xs font-bold mb-1">
                  {form.role === 'FARMER' ? 'Farm & Crops Summary (Optional)' : 'Buying Profile Details (Optional)'}
                </label>
                <textarea
                  rows={2}
                  maxLength={1000}
                  value={form.profileDetails}
                  onChange={(e) => update('profileDetails', e.target.value)}
                  placeholder={
                    form.role === 'FARMER'
                      ? 'Crops grown, farm area, typical harvest size...'
                      : 'Weekly volume, collection preference...'
                  }
                  className="field"
                />
              </div>

              <label className="flex items-start gap-2.5 p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg text-xs cursor-pointer">
                <input
                  type="checkbox"
                  required
                  checked={form.consent}
                  onChange={(e) => update('consent', e.target.checked)}
                  className="mt-0.5 w-4 h-4 accent-leaf"
                />
                <span>
                  I agree to the{' '}
                  <Link to="/privacy" target="_blank" className="text-leaf font-bold underline">
                    Privacy & Personal Data Protection Policy
                  </Link>
                  . My phone & address remain encrypted and hidden until I accept an offer.
                </span>
              </label>

              <button type="submit" disabled={busy} className="btn-primary w-full">
                {busy ? 'Creating secure account...' : 'Continue & Verify Phone'}
              </button>
            </form>
          </>
        ) : (
          <div className="space-y-4">
            <div className="flex items-center gap-3">
              <div className="w-11 h-11 rounded-2xl bg-leaf-soft text-leaf flex items-center justify-center">
                <Phone className="w-5 h-5" />
              </div>
              <div>
                <h2 className="text-xl font-extrabold">Verify Your Phone Number</h2>
                <p className="text-xs text-bark dark:text-stone-400">Code sent to {form.phone}</p>
              </div>
            </div>

            {devOtp && (
              <div className="p-3.5 rounded-xl bg-harvest-soft border border-harvest text-amber-950 text-xs font-semibold flex items-center justify-between">
                <span>
                  <ShieldCheck className="w-4 h-4 inline mr-1 text-leaf" />
                  Development OTP preview: <strong className="text-base tracking-wider">{devOtp}</strong>
                </span>
                <button
                  type="button"
                  onClick={() => setOtp(devOtp)}
                  className="px-2.5 py-1 rounded-lg bg-leaf text-white font-bold"
                >
                  Auto-fill
                </button>
              </div>
            )}

            {error && (
              <div className="p-3 rounded-xl bg-chilli-soft text-chilli text-xs font-semibold">{error}</div>
            )}

            <form onSubmit={submitOtp} className="space-y-4">
              <input
                type="text"
                inputMode="numeric"
                pattern="\d{6}"
                maxLength={6}
                required
                placeholder="000000"
                value={otp}
                onChange={(e) => setOtp(e.target.value.replace(/\D/g, ''))}
                className="field text-center tracking-[0.45em] font-extrabold text-2xl"
              />
              <button type="submit" disabled={busy} className="btn-primary w-full">
                {busy ? 'Verifying...' : 'Verify & Open Workspace'}
              </button>
            </form>

            <div className="flex items-center justify-between text-xs">
              <button type="button" onClick={() => setStep('FORM')} className="text-bark hover:underline">
                ← Edit details
              </button>
              <button type="button" onClick={resend} className="text-leaf font-bold hover:underline">
                Resend OTP
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
