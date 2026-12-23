import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Bell,
  Camera,
  Edit3,
  Plus,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { CATEGORIES, DISTRICTS, GRADES } from '../i18n/translations';
import { api, compressImage, toQuery } from '../api/client';
import {
  ListingCard,
  PriceInsightBar,
  RequirementCard,
  StatusBadge,
} from '../components/MarketCards';

export default function DashboardPage() {
  const { t, tDistrict, tCategory, categoryEmoji, tGrade, tError } = useI18n();
  const { user, showToast } = useAuth();
  const navigate = useNavigate();

  const isFarmer = user?.role === 'FARMER';

  const [items, setItems] = useState([]);
  const [matches, setMatches] = useState([]);
  const [savedSearches, setSavedSearches] = useState([]);
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [insight, setInsight] = useState(null);
  const [busy, setBusy] = useState(false);

  const today = new Date().toISOString().slice(0, 10);

  const [listingForm, setListingForm] = useState({
    productName: '',
    category: 'VEGETABLES',
    availableQty: '',
    pricePerKg: '',
    grade: 'GRADE_A',
    district: user?.district || 'ANURADHAPURA',
    city: user?.city || '',
    availableDate: today,
    description: '',
  });
  const [photoFiles, setPhotoFiles] = useState([]);

  const [reqForm, setReqForm] = useState({
    productName: '',
    category: 'VEGETABLES',
    quantity: '',
    maxPrice: '',
    grade: 'GRADE_A',
    district: user?.district || 'COLOMBO',
    city: user?.city || '',
    requiredDate: today,
    description: '',
  });

  const loadAll = useCallback(async () => {
    if (!user) return;
    try {
      const [mine, matchData, alerts] = await Promise.all([
        api(isFarmer ? '/api/listings/mine' : '/api/requirements/mine'),
        api('/api/matches'),
        api('/api/me/saved-searches'),
      ]);
      setItems(mine || []);
      setMatches(isFarmer ? matchData?.requirements || [] : matchData?.listings || []);
      setSavedSearches(alerts || []);
    } catch {
      /* ignore */
    }
  }, [user, isFarmer]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  useEffect(() => {
    if (!modalOpen || !isFarmer || listingForm.productName.trim().length < 2) {
      setInsight(null);
      return;
    }
    const timer = setTimeout(() => {
      api(`/api/insights/price${toQuery({ product: listingForm.productName.trim(), district: listingForm.district })}`)
        .then(setInsight)
        .catch(() => setInsight(null));
    }, 350);
    return () => clearTimeout(timer);
  }, [modalOpen, isFarmer, listingForm.productName, listingForm.district]);

  const openNew = () => {
    setEditing(null);
    setPhotoFiles([]);
    if (isFarmer) {
      setListingForm({
        productName: '',
        category: 'VEGETABLES',
        availableQty: '',
        pricePerKg: '',
        grade: 'GRADE_A',
        district: user.district,
        city: user.city,
        availableDate: today,
        description: '',
      });
    } else {
      setReqForm({
        productName: '',
        category: 'VEGETABLES',
        quantity: '',
        maxPrice: '',
        grade: 'GRADE_A',
        district: user.district,
        city: user.city,
        requiredDate: today,
        description: '',
      });
    }
    setModalOpen(true);
  };

  const openEdit = (item) => {
    setEditing(item);
    setPhotoFiles([]);
    if (isFarmer) {
      setListingForm({
        productName: item.productName,
        category: item.category,
        availableQty: String(item.availableQty),
        pricePerKg: String(item.pricePerKg),
        grade: item.grade || 'GRADE_A',
        district: item.district,
        city: item.city,
        availableDate: item.availableDate,
        description: item.description || '',
      });
    } else {
      setReqForm({
        productName: item.productName,
        category: item.category,
        quantity: String(item.quantity),
        maxPrice: item.maxPrice ? String(item.maxPrice) : '',
        grade: item.grade || 'GRADE_A',
        district: item.district,
        city: item.city || '',
        requiredDate: item.requiredDate,
        description: item.description || '',
      });
    }
    setModalOpen(true);
  };

  const saveListing = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const payload = {
        ...listingForm,
        availableQty: Number(listingForm.availableQty),
        pricePerKg: Number(listingForm.pricePerKg),
        grade: listingForm.grade || null,
        description: listingForm.description.trim() || null,
      };
      let saved = editing
        ? await api(`/api/listings/${editing.id}`, { method: 'PUT', body: payload })
        : await api('/api/listings', { method: 'POST', body: payload });

      for (const raw of photoFiles.slice(0, 6)) {
        const compressed = await compressImage(raw);
        const fd = new FormData();
        fd.append('file', compressed);
        saved = await api(`/api/listings/${saved.id}/images`, { method: 'POST', body: fd });
      }
      showToast(editing ? 'Harvest listing updated' : 'Harvest published to marketplace!');
      setModalOpen(false);
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const saveRequirement = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const payload = {
        ...reqForm,
        quantity: Number(reqForm.quantity),
        maxPrice: reqForm.maxPrice ? Number(reqForm.maxPrice) : null,
        grade: reqForm.grade || null,
        city: reqForm.city.trim() || null,
        description: reqForm.description.trim() || null,
      };
      if (editing) {
        await api(`/api/requirements/${editing.id}`, { method: 'PUT', body: payload });
      } else {
        await api('/api/requirements', { method: 'POST', body: payload });
      }
      showToast(editing ? 'Requirement updated' : 'Buying requirement posted!');
      setModalOpen(false);
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const quickUpdatePrice = async (item) => {
    const val = window.prompt(`New price per kg (Rs.) for ${item.productName}:`, item.pricePerKg);
    if (!val) return;
    try {
      await api(`/api/listings/${item.id}/price`, { method: 'PATCH', body: { pricePerKg: Number(val) } });
      showToast('Price updated');
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const quickUpdateQty = async (item) => {
    const val = window.prompt(`Update available stock (kg) for ${item.productName}:`, item.availableQty);
    if (val === null || val === '') return;
    try {
      await api(`/api/listings/${item.id}/quantity`, { method: 'PATCH', body: { availableQty: Number(val) } });
      showToast('Available quantity updated');
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const toggleListingStatus = async (item, status) => {
    try {
      await api(`/api/listings/${item.id}/status`, { method: 'PATCH', body: { status } });
      showToast(`Status changed to ${status}`);
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const uploadSinglePhoto = async (item, file) => {
    if (!file) return;
    try {
      const compressed = await compressImage(file);
      const fd = new FormData();
      fd.append('file', compressed);
      await api(`/api/listings/${item.id}/images`, { method: 'POST', body: fd });
      showToast('Photo uploaded (EXIF/GPS stripped for privacy)');
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const removeItem = async (item) => {
    if (!window.confirm(`Remove "${item.productName}"?`)) return;
    try {
      await api(isFarmer ? `/api/listings/${item.id}` : `/api/requirements/${item.id}`, { method: 'DELETE' });
      showToast('Removed');
      loadAll();
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const deleteAlert = async (id) => {
    await api(`/api/me/saved-searches/${id}`, { method: 'DELETE' });
    loadAll();
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 space-y-8">
      {/* Header Banner */}
      <div className="rounded-3xl p-6 sm:p-7 bg-gradient-to-r from-leaf to-leaf-dark text-white flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-harvest">
        <div>
          <span className="text-xs font-bold uppercase tracking-wider text-emerald-200">
            {isFarmer ? '🌾 Farmer Workspace' : '🛒 Buyer Workspace'} · {tDistrict(user?.district)}
          </span>
          <h1 className="text-2xl sm:text-3xl font-extrabold mt-1">Welcome, {user?.name}</h1>
          <p className="text-xs sm:text-sm text-emerald-100 mt-1">
            {isFarmer
              ? 'Manage ready harvest stock, check fair district prices, and answer nearby buyer demands.'
              : 'Post buying requirements, compare single-farmer suppliers, and track active negotiations.'}
          </p>
        </div>
        <div className="flex flex-wrap gap-2.5">
          <button type="button" onClick={openNew} className="btn-harvest">
            <Plus className="w-5 h-5" /> {isFarmer ? t('addListing') : t('addRequirement')}
          </button>
          <Link to="/deals" className="btn-secondary !bg-white/15 !text-white hover:!bg-white/25">
            View Offers & Orders
          </Link>
        </div>
      </div>

      {/* My Listings / My Buying Requirements */}
      <section className="space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-extrabold">{isFarmer ? t('myListings') : t('myRequirements')}</h2>
          <span className="text-xs font-semibold text-bark">{items.length} total</span>
        </div>

        {items.length === 0 ? (
          <div className="card p-10 text-center space-y-3">
            <p className="text-sm text-bark dark:text-stone-400">
              {isFarmer
                ? 'You have not posted any ready harvest yet.'
                : 'You have not posted any buying requirements yet.'}
            </p>
            <button type="button" onClick={openNew} className="btn-primary">
              <Plus className="w-4 h-4" /> {isFarmer ? t('addListing') : t('addRequirement')}
            </button>
          </div>
        ) : (
          <div className="grid md:grid-cols-2 gap-4">
            {items.map((item) => (
              <div key={item.id} className="card p-5 flex flex-col justify-between gap-4">
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    {isFarmer && item.images?.[0] ? (
                      <img src={item.images[0]} alt="" className="w-16 h-16 rounded-2xl object-cover" />
                    ) : (
                      <div className="w-14 h-14 rounded-2xl bg-parchment dark:bg-canopy-bg flex items-center justify-center text-2xl">
                        {categoryEmoji(item.category)}
                      </div>
                    )}
                    <div>
                      <Link
                        to={isFarmer ? `/market/${item.id}` : '/market?tab=requirements'}
                        className="font-bold text-lg hover:text-leaf"
                      >
                        {item.productName}
                      </Link>
                      <p className="text-xs text-bark dark:text-stone-400">
                        {tDistrict(item.district)}
                        {item.city ? ` · ${item.city}` : ''}
                      </p>
                      <p className="text-sm font-extrabold text-leaf dark:text-emerald-400 mt-1">
                        {isFarmer
                          ? `${Number(item.availableQty).toLocaleString()} kg · Rs. ${Number(item.pricePerKg).toLocaleString()}/kg`
                          : `${Number(item.quantity).toLocaleString()} kg needed by ${item.requiredDate}`}
                      </p>
                    </div>
                  </div>
                  <StatusBadge status={item.status} />
                </div>

                <div className="pt-3 border-t border-parchment dark:border-canopy-border flex flex-wrap items-center gap-2 text-xs">
                  <button type="button" onClick={() => openEdit(item)} className="btn-secondary !min-h-[36px] !px-3 !py-1">
                    <Edit3 className="w-3.5 h-3.5" /> Edit
                  </button>

                  {isFarmer && (
                    <>
                      <button
                        type="button"
                        onClick={() => quickUpdateQty(item)}
                        className="btn-secondary !min-h-[36px] !px-3 !py-1"
                      >
                        Update Qty
                      </button>
                      <button
                        type="button"
                        onClick={() => quickUpdatePrice(item)}
                        className="btn-secondary !min-h-[36px] !px-3 !py-1"
                      >
                        Update Rs./kg
                      </button>
                      <label className="btn-secondary !min-h-[36px] !px-3 !py-1 cursor-pointer">
                        <Camera className="w-3.5 h-3.5 text-leaf" /> Photo
                        <input
                          type="file"
                          accept="image/jpeg,image/png"
                          className="hidden"
                          onChange={(e) => uploadSinglePhoto(item, e.target.files?.[0])}
                        />
                      </label>
                      {item.status === 'ACTIVE' ? (
                        <button
                          type="button"
                          onClick={() => toggleListingStatus(item, 'UNAVAILABLE')}
                          className="btn-secondary !min-h-[36px] !px-3 !py-1"
                        >
                          Mark Unavailable
                        </button>
                      ) : (
                        Number(item.availableQty) > 0 && (
                          <button
                            type="button"
                            onClick={() => toggleListingStatus(item, 'ACTIVE')}
                            className="btn-secondary !min-h-[36px] !px-3 !py-1"
                          >
                            Reactivate
                          </button>
                        )
                      )}
                    </>
                  )}

                  {!isFarmer && item.status === 'OPEN' && (
                    <button
                      type="button"
                      onClick={async () => {
                        await api(`/api/requirements/${item.id}/status`, {
                          method: 'PATCH',
                          body: { status: 'FULFILLED' },
                        });
                        loadAll();
                      }}
                      className="btn-secondary !min-h-[36px] !px-3 !py-1"
                    >
                      Mark Fulfilled
                    </button>
                  )}

                  <button
                    type="button"
                    onClick={() => removeItem(item)}
                    className="ml-auto p-2 rounded-xl text-chilli hover:bg-chilli-soft"
                    title="Delete"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Smart Match Engine Feed */}
      <section className="space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-extrabold flex items-center gap-2">
            <Sparkles className="w-5 h-5 text-harvest" /> {t('matchesForYou')}
          </h2>
          <Link
            to={isFarmer ? '/market?tab=requirements' : '/market'}
            className="text-xs font-bold text-leaf hover:underline"
          >
            Browse all →
          </Link>
        </div>
        {matches.length === 0 ? (
          <div className="card p-6 text-xs sm:text-sm text-bark dark:text-stone-400">
            Post active {isFarmer ? 'harvest listings' : 'buying requirements'} to receive automatic smart matches by crop and nearby districts.
          </div>
        ) : isFarmer ? (
          <div className="grid md:grid-cols-2 gap-4">
            {matches.map((r) => (
              <RequirementCard key={r.id} req={r} onOffer={() => navigate('/market?tab=requirements')} />
            ))}
          </div>
        ) : (
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {matches.map((l) => (
              <ListingCard key={l.id} listing={l} />
            ))}
          </div>
        )}
      </section>

      {/* Saved Search Alerts */}
      {savedSearches.length > 0 && (
        <section className="space-y-3">
          <h3 className="font-bold text-base flex items-center gap-2">
            <Bell className="w-4 h-4 text-leaf" /> {t('savedAlerts')}
          </h3>
          <div className="flex flex-wrap gap-2">
            {savedSearches.map((s) => (
              <span
                key={s.id}
                className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-white dark:bg-canopy-card border border-parchment dark:border-canopy-border text-xs font-semibold"
              >
                <span>
                  {s.productName} {s.district ? `(${tDistrict(s.district)})` : '(All districts)'}
                </span>
                <button type="button" onClick={() => deleteAlert(s.id)} className="text-chilli font-bold">
                  ×
                </button>
              </span>
            ))}
          </div>
        </section>
      )}

      {/* Create / Edit Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4" onClick={() => setModalOpen(false)}>
          <div
            className="card max-w-xl w-full p-6 space-y-4 max-h-[90vh] overflow-y-auto"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="font-extrabold text-lg">
                {editing
                  ? `Edit ${editing.productName}`
                  : isFarmer
                  ? t('addListing')
                  : t('addRequirement')}
              </h3>
              <button type="button" onClick={() => setModalOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>

            {isFarmer ? (
              <form onSubmit={saveListing} className="space-y-3.5">
                <div className="p-3 rounded-xl bg-harvest-soft text-amber-950 text-xs font-semibold">
                  {t('onlyCurrentStockNote')}
                </div>

                <div className="grid sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Product Name *</label>
                    <input
                      type="text"
                      required
                      value={listingForm.productName}
                      onChange={(e) => setListingForm({ ...listingForm, productName: e.target.value })}
                      placeholder="e.g. Green Chilli"
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Category *</label>
                    <select
                      value={listingForm.category}
                      onChange={(e) => setListingForm({ ...listingForm, category: e.target.value })}
                      className="field"
                    >
                      {Object.keys(CATEGORIES).map((c) => (
                        <option key={c} value={c}>
                          {categoryEmoji(c)} {tCategory(c)}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                {insight && <PriceInsightBar insight={insight} currentPrice={listingForm.pricePerKg} />}

                <div className="grid sm:grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Available Qty (kg) *</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0.01"
                      required
                      value={listingForm.availableQty}
                      onChange={(e) => setListingForm({ ...listingForm, availableQty: e.target.value })}
                      placeholder="1200"
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Price per kg (Rs.) *</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0.01"
                      required
                      value={listingForm.pricePerKg}
                      onChange={(e) => setListingForm({ ...listingForm, pricePerKg: e.target.value })}
                      placeholder="250"
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Declared Quality</label>
                    <select
                      value={listingForm.grade}
                      onChange={(e) => setListingForm({ ...listingForm, grade: e.target.value })}
                      className="field text-xs"
                    >
                      {Object.keys(GRADES).map((g) => (
                        <option key={g} value={g}>
                          {tGrade(g)}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="grid sm:grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">District *</label>
                    <select
                      value={listingForm.district}
                      onChange={(e) => setListingForm({ ...listingForm, district: e.target.value })}
                      className="field text-xs"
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
                      value={listingForm.city}
                      onChange={(e) => setListingForm({ ...listingForm, city: e.target.value })}
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Available Date *</label>
                    <input
                      type="date"
                      required
                      value={listingForm.availableDate}
                      onChange={(e) => setListingForm({ ...listingForm, availableDate: e.target.value })}
                      className="field"
                    />
                  </div>
                </div>

                <div>
                  <label className="block text-xs font-bold mb-1">Harvest Photos (JPEG/PNG · GPS stripped automatically)</label>
                  <input
                    type="file"
                    accept="image/jpeg,image/png"
                    multiple
                    onChange={(e) => setPhotoFiles(Array.from(e.target.files || []))}
                    className="field text-xs py-2"
                  />
                </div>

                <div>
                  <label className="block text-xs font-bold mb-1">Additional Description</label>
                  <textarea
                    rows={2}
                    value={listingForm.description}
                    onChange={(e) => setListingForm({ ...listingForm, description: e.target.value })}
                    placeholder="Harvest freshness, sack weight, collection readiness..."
                    className="field"
                  />
                </div>

                <button type="submit" disabled={busy} className="btn-primary w-full">
                  {busy ? 'Saving...' : editing ? 'Save Changes' : 'Publish Ready Harvest'}
                </button>
              </form>
            ) : (
              <form onSubmit={saveRequirement} className="space-y-3.5">
                <div className="grid sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Product Required *</label>
                    <input
                      type="text"
                      required
                      value={reqForm.productName}
                      onChange={(e) => setReqForm({ ...reqForm, productName: e.target.value })}
                      placeholder="e.g. Green Chilli"
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Category *</label>
                    <select
                      value={reqForm.category}
                      onChange={(e) => setReqForm({ ...reqForm, category: e.target.value })}
                      className="field"
                    >
                      {Object.keys(CATEGORIES).map((c) => (
                        <option key={c} value={c}>
                          {categoryEmoji(c)} {tCategory(c)}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="grid sm:grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Required Qty (kg) *</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0.01"
                      required
                      value={reqForm.quantity}
                      onChange={(e) => setReqForm({ ...reqForm, quantity: e.target.value })}
                      placeholder="1000"
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Expected / Max Rs./kg</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0.01"
                      value={reqForm.maxPrice}
                      onChange={(e) => setReqForm({ ...reqForm, maxPrice: e.target.value })}
                      placeholder="250"
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Preferred Quality</label>
                    <select
                      value={reqForm.grade}
                      onChange={(e) => setReqForm({ ...reqForm, grade: e.target.value })}
                      className="field text-xs"
                    >
                      {Object.keys(GRADES).map((g) => (
                        <option key={g} value={g}>
                          {tGrade(g)}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>

                <div className="grid sm:grid-cols-3 gap-3">
                  <div>
                    <label className="block text-xs font-bold mb-1">Preferred District *</label>
                    <select
                      value={reqForm.district}
                      onChange={(e) => setReqForm({ ...reqForm, district: e.target.value })}
                      className="field text-xs"
                    >
                      {Object.keys(DISTRICTS).map((d) => (
                        <option key={d} value={d}>
                          {tDistrict(d)}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">City / Area</label>
                    <input
                      type="text"
                      value={reqForm.city}
                      onChange={(e) => setReqForm({ ...reqForm, city: e.target.value })}
                      className="field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold mb-1">Required By Date *</label>
                    <input
                      type="date"
                      required
                      min={today}
                      value={reqForm.requiredDate}
                      onChange={(e) => setReqForm({ ...reqForm, requiredDate: e.target.value })}
                      className="field"
                    />
                  </div>
                </div>

                <div>
                  <label className="block text-xs font-bold mb-1">Additional Specifications</label>
                  <textarea
                    rows={2}
                    value={reqForm.description}
                    onChange={(e) => setReqForm({ ...reqForm, description: e.target.value })}
                    placeholder="Sorting, moisture, delivery or farm-gate collection details..."
                    className="field"
                  />
                </div>

                <button type="submit" disabled={busy} className="btn-primary w-full">
                  {busy ? 'Posting...' : editing ? 'Update Requirement' : 'Publish Buying Requirement'}
                </button>
              </form>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
