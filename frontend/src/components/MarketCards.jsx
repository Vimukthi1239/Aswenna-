import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BadgeCheck,
  Calendar,
  Eye,
  Lock,
  MapPin,
  Scale,
  ShieldAlert,
  Sparkles,
  Star,
  Store,
  TrendingUp,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';

export function StatusBadge({ status }) {
  const { tStatus } = useI18n();
  const styles = {
    ACTIVE: 'bg-leaf-soft text-leaf-dark dark:bg-emerald-950/70 dark:text-emerald-300',
    OPEN: 'bg-leaf-soft text-leaf-dark dark:bg-emerald-950/70 dark:text-emerald-300',
    ACCEPTED: 'bg-leaf-soft text-leaf-dark dark:bg-emerald-950/70 dark:text-emerald-300',
    CONFIRMED: 'bg-leaf-soft text-leaf-dark dark:bg-emerald-950/70 dark:text-emerald-300',
    COMPLETED: 'bg-emerald-600 text-white',
    PENDING: 'bg-harvest-soft text-amber-900 dark:bg-amber-950/60 dark:text-amber-300',
    PENDING_CONFIRMATION: 'bg-harvest-soft text-amber-900 dark:bg-amber-950/60 dark:text-amber-300',
    COUNTER_OFFERED: 'bg-amber-100 text-amber-900 dark:bg-amber-950/60 dark:text-amber-300',
    PROCESSING: 'bg-sky-100 text-sky-900 dark:bg-sky-950/60 dark:text-sky-300',
    REJECTED: 'bg-chilli-soft text-chilli dark:bg-red-950/60 dark:text-red-300',
    CANCELLED: 'bg-stone-200 text-stone-700 dark:bg-stone-800 dark:text-stone-300',
    DISPUTED: 'bg-chilli text-white',
    SOLD: 'bg-stone-200 text-stone-700 dark:bg-stone-800 dark:text-stone-300',
    EXPIRED: 'bg-stone-200 text-stone-600 dark:bg-stone-800 dark:text-stone-400',
  };
  return (
    <span className={`chip ${styles[status] || 'bg-parchment text-soil'}`}>
      {tStatus(status)}
    </span>
  );
}

export function PriceInsightBar({ insight, currentPrice }) {
  const { tDistrict } = useI18n();
  if (!insight || (!insight.avgPerKg && !insight.minPerKg)) return null;
  return (
    <div className="rounded-2xl bg-gradient-to-r from-leaf-soft via-cream to-harvest-soft dark:from-emerald-950/50 dark:via-canopy-card dark:to-amber-950/40 border border-leaf/20 p-3.5 text-xs sm:text-sm">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 font-bold text-leaf-dark dark:text-emerald-300">
          <TrendingUp className="w-4 h-4" />
          <span>Fair Price Insight · {insight.product}</span>
        </div>
        <div className="flex flex-wrap items-center gap-3 text-soil dark:text-stone-200">
          {insight.avgPerKg && (
            <span>
              Island avg: <strong>Rs. {Number(insight.avgPerKg).toLocaleString()}/kg</strong>
            </span>
          )}
          {insight.avgInDistrict && (
            <span className="px-2 py-0.5 rounded-lg bg-white/80 dark:bg-canopy-bg font-semibold">
              District avg: Rs. {Number(insight.avgInDistrict).toLocaleString()}/kg
            </span>
          )}
          {insight.minPerKg && insight.maxPerKg && (
            <span className="text-bark dark:text-stone-400">
              Range: Rs. {Number(insight.minPerKg).toLocaleString()} – {Number(insight.maxPerKg).toLocaleString()}
            </span>
          )}
        </div>
      </div>
      {currentPrice && insight.avgPerKg && (
        <p className="mt-1.5 text-xs text-bark dark:text-stone-400">
          {Number(currentPrice) <= Number(insight.avgPerKg)
            ? '✔ Competitive price — at or below current platform average.'
            : 'ℹ Above platform average — highlight freshness or organic care in your description.'}
        </p>
      )}
    </div>
  );
}

export function ListingCard({ listing }) {
  const { t, tDistrict, tCategory, categoryEmoji, tGrade } = useI18n();
  const { lowData } = useAuth();
  const [revealImg, setRevealImg] = useState(false);
  const hasImage = listing.images && listing.images.length > 0;
  const showImage = hasImage && (!lowData || revealImg);

  return (
    <Link
      to={`/market/${listing.id}`}
      className="card group overflow-hidden flex flex-col hover:shadow-harvest hover:-translate-y-0.5 transition duration-200 animate-sprout"
    >
      <div className="relative h-44 bg-gradient-to-br from-leaf/15 via-parchment to-harvest/20 dark:from-emerald-950 dark:via-canopy-card dark:to-amber-950/40 flex items-center justify-center overflow-hidden">
        {showImage ? (
          <img
            src={listing.images[0]}
            alt={listing.productName}
            loading="lazy"
            className="w-full h-full object-cover group-hover:scale-105 transition duration-300"
          />
        ) : hasImage && lowData ? (
          <button
            type="button"
            onClick={(e) => {
              e.preventDefault();
              setRevealImg(true);
            }}
            className="px-3 py-2 rounded-xl bg-white/90 dark:bg-canopy-bg text-xs font-semibold flex items-center gap-1.5 shadow"
          >
            <Eye className="w-4 h-4 text-leaf" /> Tap to load photo (Lite mode)
          </button>
        ) : (
          <div className="text-center select-none">
            <span className="text-5xl block mb-1">{categoryEmoji(listing.category)}</span>
            <span className="text-xs font-semibold text-bark dark:text-stone-400">
              {tCategory(listing.category)}
            </span>
          </div>
        )}

        <div className="absolute top-3 left-3 flex flex-wrap gap-1.5">
          <span className="chip bg-white/95 dark:bg-canopy-bg/95 text-soil dark:text-stone-100 shadow-sm">
            <MapPin className="w-3.5 h-3.5 text-leaf" />
            {tDistrict(listing.district)} · {listing.city}
          </span>
        </div>

        <div className="absolute bottom-3 right-3 px-3 py-1.5 rounded-xl bg-leaf text-white font-extrabold text-base shadow-md">
          Rs. {Number(listing.pricePerKg).toLocaleString()}
          <span className="text-xs font-normal opacity-90"> {t('perKg')}</span>
        </div>
      </div>

      <div className="p-4 flex-1 flex flex-col justify-between gap-3">
        <div>
          <div className="flex items-start justify-between gap-2">
            <h3 className="font-bold text-lg text-soil dark:text-white group-hover:text-leaf dark:group-hover:text-emerald-400 transition line-clamp-1">
              {listing.productName}
            </h3>
            <StatusBadge status={listing.status} />
          </div>

          <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-bark dark:text-stone-300">
            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-parchment/70 dark:bg-canopy-border/60 font-semibold text-soil dark:text-stone-100">
              <Scale className="w-3.5 h-3.5 text-leaf" />
              {Number(listing.availableQty).toLocaleString()} kg {t('available')}
            </span>
            {listing.grade && (
              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-harvest-soft dark:bg-amber-950/50 text-amber-900 dark:text-amber-300 font-medium">
                {tGrade(listing.grade)}
              </span>
            )}
          </div>
        </div>

        {listing.farmer && (
          <div className="pt-2.5 border-t border-parchment dark:border-canopy-border flex items-center justify-between text-xs text-bark dark:text-stone-400">
            <div className="flex items-center gap-1.5 truncate">
              <span className="w-6 h-6 rounded-full bg-leaf-soft dark:bg-emerald-900 text-leaf-dark dark:text-emerald-200 font-bold inline-flex items-center justify-center">
                {listing.farmer.name?.[0] || 'F'}
              </span>
              <span className="font-semibold text-soil dark:text-stone-200 truncate">{listing.farmer.name}</span>
              {listing.farmer.phoneVerified && (
                <BadgeCheck className="w-4 h-4 text-leaf shrink-0" title="Phone verified" />
              )}
            </div>
            <div className="flex items-center gap-2 shrink-0">
              {listing.farmer.avgRating && (
                <span className="inline-flex items-center gap-0.5 font-semibold text-amber-600 dark:text-amber-400">
                  <Star className="w-3.5 h-3.5 fill-current" /> {listing.farmer.avgRating}
                </span>
              )}
              <span>{listing.farmer.completedOrders || 0} deals</span>
            </div>
          </div>
        )}
      </div>
    </Link>
  );
}

export function RequirementCard({ req, onOffer }) {
  const { t, tDistrict, tCategory, categoryEmoji, tGrade, tBusiness } = useI18n();
  const { user } = useAuth();

  return (
    <div className="card p-4 sm:p-5 flex flex-col justify-between gap-3 border-l-4 border-l-harvest hover:shadow-harvest transition animate-sprout">
      <div>
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <span className="text-3xl">{categoryEmoji(req.category)}</span>
            <div>
              <h3 className="font-bold text-lg text-soil dark:text-white">{req.productName}</h3>
              <p className="text-xs text-bark dark:text-stone-400">{tCategory(req.category)}</p>
            </div>
          </div>
          <StatusBadge status={req.status} />
        </div>

        <div className="mt-3 grid grid-cols-2 gap-2 text-xs sm:text-sm">
          <div className="p-2.5 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
            <span className="text-bark dark:text-stone-400 block text-xs">Required Qty</span>
            <strong className="text-soil dark:text-white text-base">
              {Number(req.quantity).toLocaleString()} kg
            </strong>
          </div>
          <div className="p-2.5 rounded-xl bg-harvest-soft/80 dark:bg-amber-950/40">
            <span className="text-bark dark:text-stone-400 block text-xs">{t('maxBudget')}</span>
            <strong className="text-amber-900 dark:text-amber-300 text-base">
              {req.maxPrice ? `Rs. ${Number(req.maxPrice).toLocaleString()}/kg` : 'Negotiable'}
            </strong>
          </div>
        </div>

        <div className="mt-3 flex flex-wrap items-center gap-2 text-xs text-bark dark:text-stone-300">
          <span className="inline-flex items-center gap-1">
            <MapPin className="w-3.5 h-3.5 text-leaf" />
            {tDistrict(req.district)}
            {req.city ? ` · ${req.city}` : ''}
          </span>
          <span>•</span>
          <span className="inline-flex items-center gap-1">
            <Calendar className="w-3.5 h-3.5 text-harvest-dark" />
            {t('neededBy')}: <strong>{req.requiredDate}</strong>
          </span>
          {req.grade && (
            <span className="px-2 py-0.5 rounded-md bg-parchment dark:bg-canopy-border text-xs">
              {tGrade(req.grade)}
            </span>
          )}
        </div>

        {req.description && (
          <p className="mt-2.5 text-xs sm:text-sm text-bark dark:text-stone-300 line-clamp-2">{req.description}</p>
        )}
      </div>

      <div className="pt-3 border-t border-parchment dark:border-canopy-border flex flex-wrap items-center justify-between gap-2">
        <Link
          to={`/users/${req.buyer?.id}`}
          className="flex items-center gap-2 text-xs hover:underline text-soil dark:text-stone-200"
        >
          <Store className="w-4 h-4 text-harvest-dark" />
          <span className="font-semibold">{req.buyer?.name}</span>
          {req.buyer?.businessType && (
            <span className="text-bark dark:text-stone-400">({tBusiness(req.buyer.businessType)})</span>
          )}
          {req.buyer?.phoneVerified && <BadgeCheck className="w-4 h-4 text-leaf" />}
        </Link>

        {user?.role === 'FARMER' && onOffer && (
          <button type="button" onClick={() => onOffer(req)} className="btn-primary !min-h-[40px] !px-3.5 !py-1.5 text-xs">
            <Sparkles className="w-3.5 h-3.5" /> {t('sendOfferToBuyer')}
          </button>
        )}
      </div>
    </div>
  );
}

export function PersonCard({ person, onMessage }) {
  const { tDistrict, tBusiness } = useI18n();
  const u = person.user;
  const proxLabel = {
    SAME_AREA: '📍 Same City / Area',
    SAME_DISTRICT: '🗺️ In Your District',
    NEIGHBOUR_DISTRICT: '🧭 Neighbouring District',
  }[person.proximity];

  return (
    <div className="card p-4 flex flex-col justify-between gap-3 animate-sprout">
      <div>
        <div className="flex items-start justify-between gap-2">
          <Link to={`/users/${u.id}`} className="flex items-center gap-3 group">
            {u.photoUrl ? (
              <img src={u.photoUrl} alt={u.name} className="w-12 h-12 rounded-2xl object-cover" />
            ) : (
              <div className="w-12 h-12 rounded-2xl bg-leaf-soft dark:bg-emerald-900 text-leaf-dark dark:text-emerald-200 font-extrabold text-lg flex items-center justify-center">
                {u.name?.[0] || 'U'}
              </div>
            )}
            <div>
              <div className="flex items-center gap-1.5">
                <h4 className="font-bold text-soil dark:text-white group-hover:text-leaf">{u.name}</h4>
                {u.phoneVerified && <BadgeCheck className="w-4 h-4 text-leaf" title="Phone verified" />}
              </div>
              <p className="text-xs text-bark dark:text-stone-400">
                {u.role === 'FARMER' ? '🌾 Farmer' : `🛒 ${tBusiness(u.businessType) || 'Buyer'}`}
              </p>
            </div>
          </Link>
          {proxLabel && (
            <span className="chip bg-leaf-soft text-leaf-dark dark:bg-emerald-950 dark:text-emerald-300">
              {proxLabel}
            </span>
          )}
        </div>

        <div className="mt-3 flex flex-wrap items-center gap-3 text-xs text-bark dark:text-stone-300">
          <span className="inline-flex items-center gap-1">
            <MapPin className="w-3.5 h-3.5 text-leaf" />
            {tDistrict(u.district)} · {u.city}
          </span>
          {u.avgRating && (
            <span className="inline-flex items-center gap-0.5 font-semibold text-amber-600">
              <Star className="w-3.5 h-3.5 fill-current" /> {u.avgRating} ({u.reviewCount})
            </span>
          )}
          <span>{u.completedOrders} completed orders</span>
        </div>

        {person.products && person.products.length > 0 && (
          <div className="mt-2.5 flex flex-wrap gap-1.5">
            {person.products.slice(0, 5).map((p) => (
              <span
                key={p}
                className="px-2.5 py-0.5 rounded-full text-xs font-medium bg-parchment dark:bg-canopy-border text-soil dark:text-stone-200"
              >
                {p}
              </span>
            ))}
          </div>
        )}
      </div>

      <div className="pt-2.5 border-t border-parchment dark:border-canopy-border flex items-center justify-between gap-2 text-xs">
        <span className="inline-flex items-center gap-1 text-bark dark:text-stone-400">
          <Lock className="w-3.5 h-3.5 text-leaf" /> Contact private until deal
        </span>
        <div className="flex items-center gap-2">
          <Link to={`/users/${u.id}`} className="btn-secondary !min-h-[36px] !px-3 !py-1 text-xs">
            Profile
          </Link>
          {onMessage && (
            <button
              type="button"
              onClick={() => onMessage(u)}
              className="btn-primary !min-h-[36px] !px-3 !py-1 text-xs"
            >
              Message
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

export function QualityNotice() {
  const { t } = useI18n();
  return (
    <div className="rounded-xl bg-amber-50/90 dark:bg-amber-950/40 border border-amber-300/60 dark:border-amber-800 p-3 flex items-start gap-2.5 text-xs text-amber-950 dark:text-amber-200">
      <ShieldAlert className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
      <span>{t('qualityDisclaimer')}</span>
    </div>
  );
}
