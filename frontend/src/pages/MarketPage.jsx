import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  BellPlus,
  Compass,
  Filter,
  MapPin,
  Search,
  Sparkles,
  Store,
  Users,
  X,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { CATEGORIES, DISTRICTS, GRADES } from '../i18n/translations';
import { api, toQuery } from '../api/client';
import {
  ListingCard,
  PersonCard,
  PriceInsightBar,
  QualityNotice,
  RequirementCard,
} from '../components/MarketCards';

export default function MarketPage() {
  const { t, tDistrict, tCategory, categoryEmoji, tGrade, tError } = useI18n();
  const { user, showToast } = useAuth();
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();

  const [tab, setTab] = useState(params.get('tab') || 'listings');
  const [q, setQ] = useState(params.get('q') || '');
  const [category, setCategory] = useState(params.get('category') || '');
  const [district, setDistrict] = useState(params.get('district') || '');
  const [city, setCity] = useState('');
  const [minQty, setMinQty] = useState('');
  const [maxPrice, setMaxPrice] = useState('');
  const [grade, setGrade] = useState('');
  const [sort, setSort] = useState('newest');
  const [directoryRole, setDirectoryRole] = useState('FARMER');

  const [listings, setListings] = useState([]);
  const [requirements, setRequirements] = useState([]);
  const [people, setPeople] = useState([]);
  const [nearby, setNearby] = useState([]);
  const [insight, setInsight] = useState(null);
  const [loading, setLoading] = useState(false);

  // Farmer -> Buyer Requirement Offer Modal
  const [offerReq, setOfferReq] = useState(null);
  const [myListings, setMyListings] = useState([]);
  const [offerForm, setOfferForm] = useState({
    listingId: '',
    quantity: '',
    pricePerKg: '',
    deliveryLocation: '',
    agreedDate: '',
    message: '',
    inspectionAgreed: true,
  });

  // Quick Message Modal from People/Nearby cards
  const [msgTarget, setMsgTarget] = useState(null);
  const [msgBody, setMsgBody] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    try {
      if (tab === 'listings') {
        const res = await api(
          `/api/listings${toQuery({ q, category, district, city, minQty, maxPrice, grade, sort, size: 24 })}`
        );
        setListings(res?.items || []);
        if (q.trim().length >= 2) {
          api(`/api/insights/price${toQuery({ product: q.trim(), district })}`)
            .then(setInsight)
            .catch(() => setInsight(null));
        } else {
          setInsight(null);
        }
      } else if (tab === 'requirements') {
        const res = await api(
          `/api/requirements${toQuery({ q, category, district, city, minQty, minPrice: maxPrice, grade, size: 24 })}`
        );
        setRequirements(res?.items || []);
      } else if (tab === 'nearby') {
        if (!user) {
          setNearby([]);
        } else {
          const endpoint = user.role === 'FARMER' ? '/api/nearby/buyers' : '/api/nearby/farmers';
          const res = await api(`${endpoint}${toQuery({ district })}`);
          setNearby(res || []);
        }
      } else if (tab === 'directory') {
        const endpoint = directoryRole === 'FARMER' ? '/api/farmers' : '/api/buyers';
        const res = await api(
          `${endpoint}${toQuery({ product: q, district, city, minQty, maxPrice, grade, size: 24 })}`
        );
        setPeople(res?.items || []);
      }
    } catch {
      /* ignore */
    } finally {
      setLoading(false);
    }
  }, [tab, q, category, district, city, minQty, maxPrice, grade, sort, directoryRole, user]);

  useEffect(() => {
    load();
  }, [load]);

  const switchTab = (next) => {
    setTab(next);
    setParams(next === 'listings' ? {} : { tab: next });
  };

  const saveSearchAlert = async () => {
    if (!user) return navigate('/login');
    if (!q.trim()) return showToast('Enter a crop name in search first', 'error');
    try {
      await api('/api/me/saved-searches', {
        method: 'POST',
        body: { productName: q.trim(), district: district || null },
      });
      showToast(`Alert saved for "${q.trim()}"`);
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const openOfferForRequirement = async (req) => {
    if (!user) return navigate('/login');
    setOfferReq(req);
    try {
      const mine = await api('/api/listings/mine');
      const active = (mine || []).filter((l) => l.status === 'ACTIVE');
      setMyListings(active);
      const matching = active.find(
        (l) => l.category === req.category && Number(l.availableQty) >= Number(req.quantity)
      );
      setOfferForm({
        listingId: matching?.id || active[0]?.id || '',
        quantity: String(req.quantity),
        pricePerKg: req.maxPrice ? String(req.maxPrice) : matching ? String(matching.pricePerKg) : '',
        deliveryLocation: req.city ? `${req.city}, ${req.district}` : req.district,
        agreedDate: req.requiredDate || '',
        message: '',
        inspectionAgreed: true,
      });
    } catch {
      setMyListings([]);
    }
  };

  const submitRequirementOffer = async (e) => {
    e.preventDefault();
    try {
      const created = await api('/api/offers', {
        method: 'POST',
        body: {
          listingId: Number(offerForm.listingId),
          requirementId: offerReq.id,
          quantity: Number(offerForm.quantity),
          pricePerKg: Number(offerForm.pricePerKg),
          deliveryLocation: offerForm.deliveryLocation || null,
          agreedDate: offerForm.agreedDate || null,
          message: offerForm.message || null,
          inspectionAgreed: offerForm.inspectionAgreed,
        },
      });
      showToast('Offer sent to buyer!');
      setOfferReq(null);
      navigate(`/offers/${created.id}`);
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const sendDirectMessage = async (e) => {
    e.preventDefault();
    try {
      const conv = await api('/api/conversations', {
        method: 'POST',
        body: { otherUserId: msgTarget.id, message: msgBody },
      });
      setMsgTarget(null);
      setMsgBody('');
      navigate(`/chat/${conv.id}`);
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6">
      {/* Two-Way Mode Tabs */}
      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <div className="flex gap-1.5 overflow-x-auto pb-1">
          {[
            { id: 'listings', icon: Store, label: t('tabListings') },
            { id: 'requirements', icon: Sparkles, label: t('tabRequirements') },
            { id: 'nearby', icon: Compass, label: t('tabNearby') },
            { id: 'directory', icon: Users, label: t('tabDirectory') },
          ].map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => switchTab(item.id)}
              className={`shrink-0 inline-flex items-center gap-2 px-4 py-2.5 rounded-2xl text-sm font-bold transition ${
                tab === item.id
                  ? 'bg-leaf text-white shadow-sm'
                  : 'bg-white dark:bg-canopy-card border border-parchment dark:border-canopy-border text-soil dark:text-stone-200'
              }`}
            >
              <item.icon className="w-4 h-4" /> {item.label}
            </button>
          ))}
        </div>
      </div>

      {/* Search & Filters Panel */}
      <div className="card p-4 sm:p-5 mb-5 space-y-3">
        {tab !== 'nearby' && (
          <div className="flex flex-col sm:flex-row gap-2.5">
            <div className="relative flex-1">
              <Search className="w-4 h-4 text-bark absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="search"
                value={q}
                onChange={(e) => setQ(e.target.value)}
                placeholder={t('searchPlaceholder')}
                className="field !pl-10"
              />
            </div>
            {q.trim() && (
              <button type="button" onClick={saveSearchAlert} className="btn-harvest shrink-0 text-xs sm:text-sm">
                <BellPlus className="w-4 h-4" /> {t('saveAlert')}
              </button>
            )}
          </div>
        )}

        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2.5">
          {tab === 'directory' && (
            <select
              value={directoryRole}
              onChange={(e) => setDirectoryRole(e.target.value)}
              className="field text-xs sm:text-sm font-semibold"
            >
              <option value="FARMER">🌾 Find Farmers</option>
              <option value="BUYER">🛒 Find Buyers</option>
            </select>
          )}

          {(tab === 'listings' || tab === 'requirements') && (
            <select value={category} onChange={(e) => setCategory(e.target.value)} className="field text-xs sm:text-sm">
              <option value="">{t('allCategories')}</option>
              {Object.keys(CATEGORIES).map((c) => (
                <option key={c} value={c}>
                  {categoryEmoji(c)} {tCategory(c)}
                </option>
              ))}
            </select>
          )}

          <select value={district} onChange={(e) => setDistrict(e.target.value)} className="field text-xs sm:text-sm">
            <option value="">{tab === 'nearby' ? '📍 My Registered District' : t('allDistricts')}</option>
            {Object.keys(DISTRICTS).map((d) => (
              <option key={d} value={d}>
                {tDistrict(d)}
              </option>
            ))}
          </select>

          {tab !== 'nearby' && (
            <>
              <input
                type="text"
                value={city}
                onChange={(e) => setCity(e.target.value)}
                placeholder={t('cityPlaceholder')}
                className="field text-xs sm:text-sm"
              />
              <input
                type="number"
                min="0"
                value={minQty}
                onChange={(e) => setMinQty(e.target.value)}
                placeholder={t('minQty')}
                className="field text-xs sm:text-sm"
              />
              <input
                type="number"
                min="0"
                value={maxPrice}
                onChange={(e) => setMaxPrice(e.target.value)}
                placeholder={tab === 'requirements' ? 'Min Rs./kg' : t('maxPrice')}
                className="field text-xs sm:text-sm"
              />
              <select value={grade} onChange={(e) => setGrade(e.target.value)} className="field text-xs sm:text-sm">
                <option value="">{t('allGrades')}</option>
                {Object.keys(GRADES).map((g) => (
                  <option key={g} value={g}>
                    {tGrade(g)}
                  </option>
                ))}
              </select>
            </>
          )}

          {tab === 'listings' && (
            <select value={sort} onChange={(e) => setSort(e.target.value)} className="field text-xs sm:text-sm">
              <option value="newest">{t('sortNewest')}</option>
              <option value="priceAsc">{t('sortPriceAsc')}</option>
              <option value="priceDesc">{t('sortPriceDesc')}</option>
              <option value="qtyDesc">{t('sortQtyDesc')}</option>
            </select>
          )}
        </div>
      </div>

      {tab === 'listings' && insight && (
        <div className="mb-5">
          <PriceInsightBar insight={insight} />
        </div>
      )}

      {tab === 'listings' && (
        <div className="mb-4">
          <QualityNotice />
        </div>
      )}

      {/* Content */}
      {loading ? (
        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {[1, 2, 3, 4, 5, 6].map((n) => (
            <div key={n} className="card h-64 animate-pulse bg-parchment/50 dark:bg-canopy-card" />
          ))}
        </div>
      ) : tab === 'listings' ? (
        listings.length === 0 ? (
          <div className="card p-10 text-center text-sm text-bark dark:text-stone-400">
            No matching harvest listings found. Try clearing filters or saving an alert above!
          </div>
        ) : (
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4 sm:gap-5">
            {listings.map((l) => (
              <ListingCard key={l.id} listing={l} />
            ))}
          </div>
        )
      ) : tab === 'requirements' ? (
        requirements.length === 0 ? (
          <div className="card p-10 text-center text-sm text-bark dark:text-stone-400">
            No open buying requirements match your filters right now.
          </div>
        ) : (
          <div className="grid md:grid-cols-2 gap-4">
            {requirements.map((r) => (
              <RequirementCard key={r.id} req={r} onOffer={openOfferForRequirement} />
            ))}
          </div>
        )
      ) : tab === 'nearby' ? (
        !user ? (
          <div className="card p-10 text-center space-y-3">
            <MapPin className="w-10 h-10 text-leaf mx-auto" />
            <h3 className="font-bold text-lg">Sign in to see Nearby Farmers & Buyers</h3>
            <p className="text-sm text-bark dark:text-stone-400 max-w-md mx-auto">
              We match you with active counterparts in your own city/area, your district, and neighbouring Sri Lankan districts without exposing private street addresses.
            </p>
            <button type="button" onClick={() => navigate('/login')} className="btn-primary">
              {t('signIn')}
            </button>
          </div>
        ) : (
          <div className="space-y-5">
            <div className="rounded-2xl bg-leaf-soft/70 dark:bg-emerald-950/40 border border-leaf/20 p-4 flex flex-wrap items-center justify-between gap-3 text-xs sm:text-sm">
              <div>
                <strong className="text-leaf-dark dark:text-emerald-300">
                  {user.role === 'FARMER' ? 'Nearby Buyers around you' : 'Nearby Farmers around you'}
                </strong>
                <p className="text-bark dark:text-stone-300">
                  Privacy-safe district & area adjacency matching (exact personal addresses stay hidden; GPS live map reserved for Phase 2).
                </p>
              </div>
            </div>
            {nearby.length === 0 ? (
              <div className="card p-10 text-center text-sm text-bark dark:text-stone-400">
                No active counterparts found in this district cluster yet. Try choosing another district above.
              </div>
            ) : (
              <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-4">
                {nearby.map((p) => (
                  <PersonCard
                    key={p.user.id}
                    person={p}
                    onMessage={user.role !== 'ADMIN' ? (u) => setMsgTarget(u) : null}
                  />
                ))}
              </div>
            )}
          </div>
        )
      ) : people.length === 0 ? (
        <div className="card p-10 text-center text-sm text-bark dark:text-stone-400">
          No matching profiles with active stock/requirements right now.
        </div>
      ) : (
        <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-4">
          {people.map((p) => (
            <PersonCard
              key={p.user.id}
              person={p}
              onMessage={
                user && user.role !== 'ADMIN' && user.role !== p.user.role ? (u) => setMsgTarget(u) : null
              }
            />
          ))}
        </div>
      )}

      {/* Farmer -> Buyer Requirement Offer Modal */}
      {offerReq && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4" onClick={() => setOfferReq(null)}>
          <div className="card max-w-lg w-full p-6 space-y-4 max-h-[90vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-start justify-between">
              <div>
                <h3 className="font-extrabold text-lg">Send Harvest Offer to {offerReq.buyer?.name}</h3>
                <p className="text-xs text-bark dark:text-stone-400">
                  Requirement: {offerReq.productName} · {Number(offerReq.quantity).toLocaleString()} kg
                </p>
              </div>
              <button type="button" onClick={() => setOfferReq(null)} className="p-1 rounded-lg hover:bg-parchment">
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-3 rounded-xl bg-harvest-soft text-amber-950 text-xs font-medium">
              {t('singleFarmerRuleNote')}
            </div>

            {myListings.length === 0 ? (
              <div className="text-sm space-y-3">
                <p>You need an active harvest listing first before sending an offer.</p>
                <button type="button" onClick={() => navigate('/dashboard')} className="btn-primary w-full">
                  Add Harvest Listing Now
                </button>
              </div>
            ) : (
              <form onSubmit={submitRequirementOffer} className="space-y-3">
                <div>
                  <label className="block text-xs font-bold mb-1">Select Your Harvest Listing *</label>
                  <select
                    required
                    value={offerForm.listingId}
                    onChange={(e) => setOfferForm({ ...offerForm, listingId: e.target.value })}
                    className="field text-sm"
                  >
                    {myListings.map((l) => (
                      <option key={l.id} value={l.id}>
                        {l.productName} — {Number(l.availableQty).toLocaleString()} kg available (Rs. {l.pricePerKg}/kg)
                      </option>
                    ))}
                  </select>
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Quantity (kg) *</label>
                    <input
                      type="number"
                      step="0.01"
                      required
                      value={offerForm.quantity}
                      onChange={(e) => setOfferForm({ ...offerForm, quantity: e.target.value })}
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Your Offer (Rs./kg) *</label>
                    <input
                      type="number"
                      step="0.01"
                      required
                      value={offerForm.pricePerKg}
                      onChange={(e) => setOfferForm({ ...offerForm, pricePerKg: e.target.value })}
                      className="field"
                    />
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Collection / Delivery Area</label>
                    <input
                      type="text"
                      value={offerForm.deliveryLocation}
                      onChange={(e) => setOfferForm({ ...offerForm, deliveryLocation: e.target.value })}
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Agreed Date</label>
                    <input
                      type="date"
                      value={offerForm.agreedDate}
                      onChange={(e) => setOfferForm({ ...offerForm, agreedDate: e.target.value })}
                      className="field"
                    />
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Note (Quality / Sample / Packaging)</label>
                  <textarea
                    rows={2}
                    value={offerForm.message}
                    onChange={(e) => setOfferForm({ ...offerForm, message: e.target.value })}
                    className="field"
                  />
                </div>
                <label className="flex items-center gap-2 text-xs font-semibold cursor-pointer">
                  <input
                    type="checkbox"
                    checked={offerForm.inspectionAgreed}
                    onChange={(e) => setOfferForm({ ...offerForm, inspectionAgreed: e.target.checked })}
                    className="w-4 h-4 accent-leaf"
                  />
                  <span>{t('preDeliveryInspect')}</span>
                </label>
                <button type="submit" className="btn-primary w-full">
                  Send Offer
                </button>
              </form>
            )}
          </div>
        </div>
      )}

      {/* Quick Direct Message Modal */}
      {msgTarget && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4" onClick={() => setMsgTarget(null)}>
          <form
            onSubmit={sendDirectMessage}
            onClick={(e) => e.stopPropagation()}
            className="card max-w-md w-full p-5 space-y-3"
          >
            <div className="flex items-center justify-between">
              <h3 className="font-bold">Message {msgTarget.name}</h3>
              <button type="button" onClick={() => setMsgTarget(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <textarea
              rows={3}
              required
              value={msgBody}
              onChange={(e) => setMsgBody(e.target.value)}
              placeholder="Discuss crop availability, sample inspection, or pickup date..."
              className="field"
            />
            <button type="submit" className="btn-primary w-full">
              Send Message
            </button>
          </form>
        </div>
      )}
    </div>
  );
}
