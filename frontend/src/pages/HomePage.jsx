import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Handshake,
  Lock,
  MapPin,
  ShieldCheck,
  ShoppingBasket,
  Sparkles,
  Sprout,
  Tractor,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { CATEGORIES } from '../i18n/translations';
import { api } from '../api/client';
import { ListingCard, RequirementCard } from '../components/MarketCards';

export default function HomePage() {
  const { t, tCategory } = useI18n();
  const { user } = useAuth();
  const navigate = useNavigate();

  const [listings, setListings] = useState([]);
  const [requirements, setRequirements] = useState([]);

  useEffect(() => {
    api('/api/listings?size=6')
      .then((res) => setListings(res?.items || []))
      .catch(() => {});
    api('/api/requirements?size=4')
      .then((res) => setRequirements(res?.items || []))
      .catch(() => {});
  }, []);

  return (
    <div>
      {/* Creative Harvest Green Hero */}
      <section className="harvest-pattern border-b border-parchment dark:border-canopy-border">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-10 sm:py-16">
          <div className="max-w-3xl">
            <span className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-leaf-soft dark:bg-emerald-950/80 text-leaf-dark dark:text-emerald-300 text-xs font-bold border border-leaf/20">
              <ShieldCheck className="w-4 h-4" />
              {t('heroBadge')}
            </span>
            <h1 className="mt-4 text-3xl sm:text-5xl font-extrabold tracking-tight text-soil dark:text-white leading-[1.15]">
              {t('heroTitle')}
            </h1>
            <p className="mt-4 text-base sm:text-lg text-bark dark:text-stone-300 leading-relaxed">
              {t('heroSub')}
            </p>
          </div>

          {/* Two-Door Entry Cards: Farmer vs Buyer */}
          <div className="mt-8 grid md:grid-cols-2 gap-4 sm:gap-6">
            <Link
              to={user?.role === 'FARMER' ? '/dashboard' : user ? '/market?tab=requirements' : '/register?role=FARMER'}
              className="group relative overflow-hidden rounded-3xl p-6 sm:p-7 bg-gradient-to-br from-leaf to-leaf-dark text-white shadow-harvest hover:-translate-y-1 transition duration-200"
            >
              <div className="flex items-start justify-between gap-4">
                <div>
                  <span className="inline-block px-3 py-1 rounded-full bg-white/15 text-xs font-bold tracking-wider">
                    🌾 {t('doorFarmerTag')}
                  </span>
                  <h2 className="mt-3 text-xl sm:text-2xl font-extrabold">{t('doorFarmerTitle')}</h2>
                  <p className="mt-2 text-sm text-emerald-50/90 leading-relaxed">{t('doorFarmerDesc')}</p>
                </div>
                <div className="w-14 h-14 rounded-2xl bg-white/15 flex items-center justify-center shrink-0">
                  <Tractor className="w-7 h-7" />
                </div>
              </div>
              <div className="mt-5 inline-flex items-center gap-2 text-sm font-bold text-harvest-soft group-hover:translate-x-1 transition">
                <span>{user?.role === 'FARMER' ? t('navDashboard') : t('joinNow')}</span>
                <ArrowRight className="w-4 h-4" />
              </div>
            </Link>

            <Link
              to={user?.role === 'BUYER' ? '/dashboard' : user ? '/market' : '/register?role=BUYER'}
              className="group relative overflow-hidden rounded-3xl p-6 sm:p-7 bg-white dark:bg-canopy-card border-2 border-harvest/50 hover:border-harvest shadow-card hover:-translate-y-1 transition duration-200"
            >
              <div className="flex items-start justify-between gap-4">
                <div>
                  <span className="inline-block px-3 py-1 rounded-full bg-harvest-soft dark:bg-amber-950 text-amber-900 dark:text-amber-300 text-xs font-bold tracking-wider">
                    🛒 {t('doorBuyerTag')}
                  </span>
                  <h2 className="mt-3 text-xl sm:text-2xl font-extrabold text-soil dark:text-white">
                    {t('doorBuyerTitle')}
                  </h2>
                  <p className="mt-2 text-sm text-bark dark:text-stone-300 leading-relaxed">
                    {t('doorBuyerDesc')}
                  </p>
                </div>
                <div className="w-14 h-14 rounded-2xl bg-harvest-soft dark:bg-amber-950/70 text-amber-800 dark:text-amber-300 flex items-center justify-center shrink-0">
                  <ShoppingBasket className="w-7 h-7" />
                </div>
              </div>
              <div className="mt-5 inline-flex items-center gap-2 text-sm font-bold text-leaf dark:text-emerald-400 group-hover:translate-x-1 transition">
                <span>{user?.role === 'BUYER' ? t('navDashboard') : t('tabListings')}</span>
                <ArrowRight className="w-4 h-4" />
              </div>
            </Link>
          </div>

          {/* Privacy Guarantee Strip */}
          <div className="mt-6 rounded-2xl bg-white/85 dark:bg-canopy-card/90 border border-leaf/20 p-4 sm:p-5 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3">
            <div className="flex items-start gap-3">
              <div className="w-10 h-10 rounded-xl bg-leaf-soft dark:bg-emerald-950 text-leaf flex items-center justify-center shrink-0">
                <Lock className="w-5 h-5" />
              </div>
              <div>
                <h3 className="font-bold text-sm sm:text-base text-soil dark:text-white">
                  {t('privacyGuaranteeTitle')}
                </h3>
                <p className="text-xs sm:text-sm text-bark dark:text-stone-300">{t('privacyGuaranteeDesc')}</p>
              </div>
            </div>
            <Link to="/privacy" className="text-xs font-bold text-leaf dark:text-emerald-400 hover:underline shrink-0">
              Security & PDPA Policy →
            </Link>
          </div>
        </div>
      </section>

      {/* Illustrated Category Chips */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 pt-8">
        <div className="flex gap-2.5 overflow-x-auto pb-2 no-scrollbar">
          {Object.entries(CATEGORIES).map(([code, meta]) => (
            <button
              key={code}
              type="button"
              onClick={() => navigate(`/market?category=${code}`)}
              className="shrink-0 inline-flex items-center gap-2 px-4 py-2.5 rounded-2xl bg-white dark:bg-canopy-card border border-parchment dark:border-canopy-border hover:border-leaf hover:shadow-sm transition text-sm font-semibold"
            >
              <span className="text-xl">{meta.emoji}</span>
              <span>{tCategory(code)}</span>
            </button>
          ))}
        </div>
      </section>

      {/* Fresh Ready Harvest */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 pt-8">
        <div className="flex items-center justify-between mb-4">
          <h2 className="text-xl sm:text-2xl font-extrabold flex items-center gap-2">
            <Sprout className="w-6 h-6 text-leaf" /> {t('freshHarvest')}
          </h2>
          <Link to="/market" className="text-sm font-bold text-leaf dark:text-emerald-400 hover:underline">
            {t('viewAll')} →
          </Link>
        </div>
        {listings.length === 0 ? (
          <div className="card p-8 text-center text-sm text-bark dark:text-stone-400">
            No active harvest listings yet — sign in as a Farmer to publish the first harvest!
          </div>
        ) : (
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4 sm:gap-5">
            {listings.map((l) => (
              <ListingCard key={l.id} listing={l} />
            ))}
          </div>
        )}
      </section>

      {/* Active Buying Requirements */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 pt-10">
        <div className="flex items-center justify-between mb-4">
          <h2 className="text-xl sm:text-2xl font-extrabold flex items-center gap-2">
            <Sparkles className="w-6 h-6 text-harvest" /> {t('openRequirements')}
          </h2>
          <Link
            to="/market?tab=requirements"
            className="text-sm font-bold text-leaf dark:text-emerald-400 hover:underline"
          >
            {t('viewAll')} →
          </Link>
        </div>
        {requirements.length === 0 ? (
          <div className="card p-8 text-center text-sm text-bark dark:text-stone-400">
            No open buyer requirements yet — sign in as a Buyer to post what produce you need!
          </div>
        ) : (
          <div className="grid md:grid-cols-2 gap-4">
            {requirements.map((r) => (
              <RequirementCard key={r.id} req={r} onOffer={() => navigate('/market?tab=requirements')} />
            ))}
          </div>
        )}
      </section>

      {/* 4-Step How It Works */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 py-12">
        <h2 className="text-xl sm:text-2xl font-extrabold mb-5">{t('howTitle')}</h2>
        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {[
            { icon: Sprout, title: t('how1Title'), desc: t('how1Desc') },
            { icon: MapPin, title: t('how2Title'), desc: t('how2Desc') },
            { icon: Handshake, title: t('how3Title'), desc: t('how3Desc') },
            { icon: ShieldCheck, title: t('how4Title'), desc: t('how4Desc') },
          ].map((step) => (
            <div key={step.title} className="card p-5">
              <div className="w-10 h-10 rounded-xl bg-leaf-soft dark:bg-emerald-950 text-leaf flex items-center justify-center mb-3">
                <step.icon className="w-5 h-5" />
              </div>
              <h3 className="font-bold text-base text-soil dark:text-white">{step.title}</h3>
              <p className="mt-1.5 text-xs sm:text-sm text-bark dark:text-stone-300 leading-relaxed">
                {step.desc}
              </p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
