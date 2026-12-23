import React, { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  BadgeCheck,
  Calendar,
  Camera,
  Flag,
  Handshake,
  Lock,
  MapPin,
  MessageSquare,
  Scale,
  Star,
  X,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { api, toQuery } from '../api/client';
import { PriceInsightBar, QualityNotice, StatusBadge } from '../components/MarketCards';

export default function ListingDetailPage() {
  const { id } = useParams();
  const { t, tDistrict, tCategory, categoryEmoji, tGrade, tError } = useI18n();
  const { user, lowData, showToast } = useAuth();
  const navigate = useNavigate();

  const [listing, setListing] = useState(null);
  const [insight, setInsight] = useState(null);
  const [activeImg, setActiveImg] = useState(0);
  const [showImages, setShowImages] = useState(!lowData);
  const [loading, setLoading] = useState(true);

  const [offerOpen, setOfferOpen] = useState(false);
  const [offer, setOffer] = useState({
    quantity: '',
    pricePerKg: '',
    deliveryLocation: '',
    agreedDate: '',
    message: '',
    inspectionAgreed: true,
  });

  const [chatOpen, setChatOpen] = useState(false);
  const [chatMsg, setChatMsg] = useState('');

  const [reportOpen, setReportOpen] = useState(false);
  const [reportReason, setReportReason] = useState('WRONG_INFORMATION');
  const [reportDetails, setReportDetails] = useState('');

  useEffect(() => {
    setLoading(true);
    api(`/api/listings/${id}`)
      .then((data) => {
        setListing(data);
        setOffer((o) => ({
          ...o,
          quantity: String(Math.min(100, Number(data.availableQty))),
          pricePerKg: String(data.pricePerKg),
          deliveryLocation: `${data.city}, ${data.district}`,
        }));
        api(`/api/insights/price${toQuery({ product: data.productName, district: data.district })}`)
          .then(setInsight)
          .catch(() => {});
      })
      .catch(() => navigate('/market'))
      .finally(() => setLoading(false));
  }, [id, navigate]);

  if (loading || !listing) {
    return (
      <div className="max-w-5xl mx-auto px-4 py-10">
        <div className="card h-80 animate-pulse" />
      </div>
    );
  }

  const isOwner = user && listing.farmer?.id === user.id;
  const canBuy = !isOwner && (!user || user.role === 'BUYER');

  const submitOffer = async (e) => {
    e.preventDefault();
    if (!user) return navigate('/login');
    try {
      const created = await api('/api/offers', {
        method: 'POST',
        body: {
          listingId: listing.id,
          quantity: Number(offer.quantity),
          pricePerKg: Number(offer.pricePerKg),
          deliveryLocation: offer.deliveryLocation || null,
          agreedDate: offer.agreedDate || null,
          message: offer.message || null,
          inspectionAgreed: offer.inspectionAgreed,
        },
      });
      showToast('Offer sent to farmer!');
      setOfferOpen(false);
      navigate(`/offers/${created.id}`);
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const openChatPreset = (preset) => {
    if (!user) return navigate('/login');
    setChatMsg(preset);
    setChatOpen(true);
  };

  const submitChat = async (e) => {
    e.preventDefault();
    try {
      const conv = await api('/api/conversations', {
        method: 'POST',
        body: {
          otherUserId: listing.farmer.id,
          listingId: listing.id,
          message: chatMsg,
        },
      });
      setChatOpen(false);
      navigate(`/chat/${conv.id}`);
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const submitReport = async (e) => {
    e.preventDefault();
    if (!user) return navigate('/login');
    try {
      await api('/api/reports', {
        method: 'POST',
        body: { targetListingId: listing.id, reason: reportReason, details: reportDetails || null },
      });
      showToast('Report submitted for admin review');
      setReportOpen(false);
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const totalPreview =
    Number(offer.quantity) > 0 && Number(offer.pricePerKg) > 0
      ? (Number(offer.quantity) * Number(offer.pricePerKg)).toLocaleString(undefined, { maximumFractionDigits: 2 })
      : '0';

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 space-y-5">
      <Link to="/market" className="inline-flex items-center gap-1.5 text-sm font-bold text-leaf hover:underline">
        <ArrowLeft className="w-4 h-4" /> Back to Marketplace
      </Link>

      <div className="grid lg:grid-cols-12 gap-6">
        {/* Image Gallery */}
        <div className="lg:col-span-6 space-y-3">
          <div className="card overflow-hidden aspect-[4/3] bg-gradient-to-br from-leaf/15 via-parchment to-harvest/20 flex items-center justify-center">
            {listing.images?.length > 0 && showImages ? (
              <img
                src={listing.images[activeImg] || listing.images[0]}
                alt={listing.productName}
                className="w-full h-full object-cover"
              />
            ) : listing.images?.length > 0 && !showImages ? (
              <button type="button" onClick={() => setShowImages(true)} className="btn-secondary text-xs">
                <Camera className="w-4 h-4 text-leaf" /> Load {listing.images.length} harvest photo(s)
              </button>
            ) : (
              <div className="text-center">
                <span className="text-7xl block">{categoryEmoji(listing.category)}</span>
                <span className="text-sm font-semibold text-bark mt-2 block">{tCategory(listing.category)}</span>
              </div>
            )}
          </div>
          {listing.images?.length > 1 && showImages && (
            <div className="flex gap-2 overflow-x-auto">
              {listing.images.map((src, idx) => (
                <button
                  key={src}
                  type="button"
                  onClick={() => setActiveImg(idx)}
                  className={`w-16 h-16 rounded-xl overflow-hidden border-2 shrink-0 ${
                    idx === activeImg ? 'border-leaf' : 'border-transparent opacity-70'
                  }`}
                >
                  <img src={src} alt="" className="w-full h-full object-cover" />
                </button>
              ))}
            </div>
          )}

          <QualityNotice />
        </div>

        {/* Details & Deal Actions */}
        <div className="lg:col-span-6 space-y-4">
          <div className="card p-5 sm:p-6 space-y-4">
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="text-xs font-bold text-leaf uppercase tracking-wider">
                  {categoryEmoji(listing.category)} {tCategory(listing.category)}
                </span>
                <h1 className="text-2xl sm:text-3xl font-extrabold mt-0.5">{listing.productName}</h1>
              </div>
              <StatusBadge status={listing.status} />
            </div>

            <div className="p-4 rounded-2xl bg-leaf-soft/70 dark:bg-emerald-950/60 border border-leaf/20 flex items-baseline justify-between">
              <div>
                <span className="text-xs font-semibold text-bark dark:text-stone-300 block">Farmer Asking Price</span>
                <span className="text-3xl font-extrabold text-leaf-dark dark:text-emerald-300">
                  Rs. {Number(listing.pricePerKg).toLocaleString()}
                </span>
                <span className="text-sm font-semibold text-bark"> {t('perKg')}</span>
              </div>
              <div className="text-right">
                <span className="text-xs text-bark dark:text-stone-300 block">{t('available')}</span>
                <strong className="text-lg font-extrabold flex items-center gap-1 justify-end">
                  <Scale className="w-4 h-4 text-leaf" /> {Number(listing.availableQty).toLocaleString()} kg
                </strong>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3 text-xs sm:text-sm">
              <div className="p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
                <span className="text-bark dark:text-stone-400 block text-xs">General Location</span>
                <strong className="inline-flex items-center gap-1 mt-0.5">
                  <MapPin className="w-3.5 h-3.5 text-leaf" /> {tDistrict(listing.district)} · {listing.city}
                </strong>
              </div>
              <div className="p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
                <span className="text-bark dark:text-stone-400 block text-xs">Harvest Available From</span>
                <strong className="inline-flex items-center gap-1 mt-0.5">
                  <Calendar className="w-3.5 h-3.5 text-harvest-dark" /> {listing.availableDate}
                </strong>
              </div>
            </div>

            {listing.grade && (
              <div className="text-xs sm:text-sm">
                <span className="text-bark dark:text-stone-400">Declared Quality: </span>
                <strong className="px-2.5 py-1 rounded-lg bg-harvest-soft dark:bg-amber-950/60 text-amber-900 dark:text-amber-300">
                  {tGrade(listing.grade)}
                </strong>
              </div>
            )}

            {listing.description && (
              <p className="text-sm text-soil/90 dark:text-stone-200 whitespace-pre-line leading-relaxed">
                {listing.description}
              </p>
            )}

            {canBuy && listing.status === 'ACTIVE' && (
              <div className="pt-2 space-y-2.5">
                <button
                  type="button"
                  onClick={() => (user ? setOfferOpen(true) : navigate('/login'))}
                  className="btn-primary w-full text-base"
                >
                  <Handshake className="w-5 h-5" /> {t('makeOffer')} / Negotiate Price
                </button>
                <div className="grid sm:grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      openChatPreset(`Hi, could you share additional close-up photos of your ${listing.productName} batch?`)
                    }
                    className="btn-secondary text-xs"
                  >
                    <Camera className="w-4 h-4 text-leaf" /> Request More Photos
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      openChatPreset(`Hi, I am interested in ${listing.productName}. Can we discuss sample quality & pickup?`)
                    }
                    className="btn-secondary text-xs"
                  >
                    <MessageSquare className="w-4 h-4 text-leaf" /> Discuss Sample / Quality
                  </button>
                </div>
              </div>
            )}

            {isOwner && (
              <Link to="/dashboard" className="btn-secondary w-full">
                Manage This Listing in Your Workspace
              </Link>
            )}
          </div>

          <PriceInsightBar insight={insight} currentPrice={listing.pricePerKg} />

          {/* Farmer Trust & Privacy Card */}
          {listing.farmer && (
            <div className="card p-5 space-y-3">
              <div className="flex items-center justify-between">
                <Link to={`/users/${listing.farmer.id}`} className="flex items-center gap-3 group">
                  <div className="w-12 h-12 rounded-2xl bg-leaf text-white font-extrabold text-lg flex items-center justify-center">
                    {listing.farmer.name?.[0] || 'F'}
                  </div>
                  <div>
                    <div className="flex items-center gap-1.5">
                      <strong className="group-hover:text-leaf">{listing.farmer.name}</strong>
                      {listing.farmer.phoneVerified && <BadgeCheck className="w-4 h-4 text-leaf" />}
                    </div>
                    <span className="text-xs text-bark dark:text-stone-400">
                      {tDistrict(listing.farmer.district)} · {listing.farmer.city} · {listing.farmer.completedOrders} completed orders
                    </span>
                  </div>
                </Link>
                {listing.farmer.avgRating && (
                  <span className="inline-flex items-center gap-1 font-bold text-amber-600 text-sm">
                    <Star className="w-4 h-4 fill-current" /> {listing.farmer.avgRating}
                  </span>
                )}
              </div>

              <div className="p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg flex items-center justify-between text-xs text-bark dark:text-stone-300">
                <span className="inline-flex items-center gap-1.5">
                  <Lock className="w-4 h-4 text-leaf shrink-0" />
                  {t('contactLocked')}
                </span>
                {!isOwner && user && user.role !== 'ADMIN' && (
                  <button
                    type="button"
                    onClick={() => setReportOpen(true)}
                    className="inline-flex items-center gap-1 text-chilli font-semibold hover:underline shrink-0 ml-2"
                  >
                    <Flag className="w-3.5 h-3.5" /> Report
                  </button>
                )}
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Buyer Make Offer Modal */}
      {offerOpen && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4" onClick={() => setOfferOpen(false)}>
          <form
            onSubmit={submitOffer}
            onClick={(e) => e.stopPropagation()}
            className="card max-w-lg w-full p-6 space-y-4 max-h-[90vh] overflow-y-auto"
          >
            <div className="flex items-start justify-between">
              <div>
                <h3 className="font-extrabold text-lg">Send Offer · {listing.productName}</h3>
                <p className="text-xs text-bark">
                  Listed at Rs. {listing.pricePerKg}/kg · Up to {listing.availableQty} kg from {listing.farmer?.name}
                </p>
              </div>
              <button type="button" onClick={() => setOfferOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-bold mb-1">Quantity (kg) *</label>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  max={listing.availableQty}
                  required
                  value={offer.quantity}
                  onChange={(e) => setOffer({ ...offer, quantity: e.target.value })}
                  className="field"
                />
              </div>
              <div>
                <label className="block text-xs font-bold mb-1">Your Price (Rs./kg) *</label>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  value={offer.pricePerKg}
                  onChange={(e) => setOffer({ ...offer, pricePerKg: e.target.value })}
                  className="field"
                />
              </div>
            </div>

            <div className="p-3 rounded-xl bg-leaf-soft/70 dark:bg-emerald-950/50 flex items-center justify-between text-sm">
              <span className="font-semibold">Estimated Order Total (Single Farmer):</span>
              <strong className="text-lg text-leaf-dark dark:text-emerald-300">Rs. {totalPreview}</strong>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-bold mb-1">Delivery / Collection Point</label>
                <input
                  type="text"
                  value={offer.deliveryLocation}
                  onChange={(e) => setOffer({ ...offer, deliveryLocation: e.target.value })}
                  className="field"
                />
              </div>
              <div>
                <label className="block text-xs font-bold mb-1">Target Collection Date</label>
                <input
                  type="date"
                  value={offer.agreedDate}
                  onChange={(e) => setOffer({ ...offer, agreedDate: e.target.value })}
                  className="field"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-bold mb-1">Message to Farmer</label>
              <textarea
                rows={2}
                value={offer.message}
                onChange={(e) => setOffer({ ...offer, message: e.target.value })}
                placeholder="Packaging preference, transport timing, sample discussion..."
                className="field"
              />
            </div>

            <label className="flex items-center gap-2 text-xs font-semibold cursor-pointer">
              <input
                type="checkbox"
                checked={offer.inspectionAgreed}
                onChange={(e) => setOffer({ ...offer, inspectionAgreed: e.target.checked })}
                className="w-4 h-4 accent-leaf"
              />
              <span>{t('preDeliveryInspect')}</span>
            </label>

            <button type="submit" className="btn-primary w-full">
              Submit Offer
            </button>
          </form>
        </div>
      )}

      {/* Inquiry / Photo Request Modal */}
      {chatOpen && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4" onClick={() => setChatOpen(false)}>
          <form onSubmit={submitChat} onClick={(e) => e.stopPropagation()} className="card max-w-md w-full p-5 space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="font-bold">Message {listing.farmer?.name}</h3>
              <button type="button" onClick={() => setChatOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <textarea
              rows={3}
              required
              value={chatMsg}
              onChange={(e) => setChatMsg(e.target.value)}
              className="field"
            />
            <button type="submit" className="btn-primary w-full">
              Send Inquiry
            </button>
          </form>
        </div>
      )}

      {/* Report Modal */}
      {reportOpen && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4" onClick={() => setReportOpen(false)}>
          <form onSubmit={submitReport} onClick={(e) => e.stopPropagation()} className="card max-w-md w-full p-5 space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-chilli">Report Listing</h3>
              <button type="button" onClick={() => setReportOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <select value={reportReason} onChange={(e) => setReportReason(e.target.value)} className="field text-sm">
              <option value="WRONG_INFORMATION">Wrong or misleading information</option>
              <option value="FAKE_LISTING">Suspected fake listing</option>
              <option value="SPAM">Spam / duplicate</option>
              <option value="ILLEGAL_CONTENT">Prohibited item</option>
              <option value="OTHER">Other</option>
            </select>
            <textarea
              rows={3}
              value={reportDetails}
              onChange={(e) => setReportDetails(e.target.value)}
              placeholder="Tell our moderators what is wrong..."
              className="field"
            />
            <button type="submit" className="btn-danger w-full">
              Submit Report
            </button>
          </form>
        </div>
      )}
    </div>
  );
}
