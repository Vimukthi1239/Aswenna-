import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  Clock,
  Handshake,
  Lock,
  PackageCheck,
  PhoneCall,
  RefreshCw,
  ShieldCheck,
  Star,
  XCircle,
} from 'lucide-react';
import { useI18n } from '../i18n/I18nContext';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { StatusBadge } from '../components/MarketCards';
import OrderPaymentPanel from '../components/OrderPaymentPanel';
import ShipmentTracker from '../components/ShipmentTracker';

export function DealsListPage() {
  const { t } = useI18n();
  const [tab, setTab] = useState('offers');
  const [offers, setOffers] = useState([]);
  const [orders, setOrders] = useState([]);

  useEffect(() => {
    api('/api/offers').then((r) => setOffers(r || [])).catch(() => {});
    api('/api/orders').then((r) => setOrders(r || [])).catch(() => {});
  }, []);

  return (
    <div className="max-w-5xl mx-auto px-4 sm:px-6 py-6 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-extrabold">{t('navDeals')}</h1>
        <div className="inline-flex rounded-2xl bg-parchment/80 dark:bg-canopy-card p-1">
          <button
            type="button"
            onClick={() => setTab('offers')}
            className={`px-4 py-2 rounded-xl text-sm font-bold transition ${
              tab === 'offers' ? 'bg-leaf text-white' : 'text-soil dark:text-stone-300'
            }`}
          >
            {t('offersTab')} ({offers.length})
          </button>
          <button
            type="button"
            onClick={() => setTab('orders')}
            className={`px-4 py-2 rounded-xl text-sm font-bold transition ${
              tab === 'orders' ? 'bg-leaf text-white' : 'text-soil dark:text-stone-300'
            }`}
          >
            {t('ordersTab')} ({orders.length})
          </button>
        </div>
      </div>

      {tab === 'offers' ? (
        offers.length === 0 ? (
          <div className="card p-10 text-center text-sm text-bark dark:text-stone-400">
            No price negotiations yet. Browse the marketplace to send or receive offers!
          </div>
        ) : (
          <div className="space-y-3">
            {offers.map((o) => (
              <Link
                key={o.id}
                to={`/offers/${o.id}`}
                className="card p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 hover:border-leaf transition"
              >
                <div>
                  <div className="flex items-center gap-2">
                    <strong className="text-lg">{o.productName}</strong>
                    <StatusBadge status={o.status} />
                    {o.canRespond && (
                      <span className="chip bg-chilli text-white animate-pulse">Action needed</span>
                    )}
                  </div>
                  <p className="text-xs sm:text-sm text-bark dark:text-stone-300 mt-1">
                    {Number(o.quantity).toLocaleString()} kg × <strong>Rs. {Number(o.pricePerKg).toLocaleString()}/kg</strong> ={' '}
                    <strong className="text-leaf dark:text-emerald-400">
                      Rs. {Number(o.totalAmount).toLocaleString()}
                    </strong>
                  </p>
                  <p className="text-xs text-bark dark:text-stone-400 mt-0.5">
                    Farmer: {o.farmer?.name} · Buyer: {o.buyer?.name}
                  </p>
                </div>
                <span className="text-xs font-bold text-leaf shrink-0">Open Timeline →</span>
              </Link>
            ))}
          </div>
        )
      ) : orders.length === 0 ? (
        <div className="card p-10 text-center text-sm text-bark dark:text-stone-400">
          No orders yet. Once an offer is accepted, an order is created automatically.
        </div>
      ) : (
        <div className="space-y-3">
          {orders.map((ord) => (
            <Link
              key={ord.id}
              to={`/orders/${ord.id}`}
              className="card p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 hover:border-leaf transition"
            >
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-mono text-xs font-bold px-2 py-0.5 rounded bg-parchment dark:bg-canopy-border">
                    {ord.orderNo}
                  </span>
                  <strong className="text-lg">{ord.productName}</strong>
                  <StatusBadge status={ord.status} />
                </div>
                <p className="text-xs sm:text-sm text-bark dark:text-stone-300 mt-1">
                  {Number(ord.quantity).toLocaleString()} kg × Rs. {Number(ord.pricePerKg).toLocaleString()}/kg ={' '}
                  <strong className="text-leaf dark:text-emerald-400">
                    Rs. {Number(ord.totalAmount).toLocaleString()}
                  </strong>
                </p>
                <p className="text-xs text-bark dark:text-stone-400 mt-0.5">
                  Single Supplier: {ord.farmer?.name} ↔ Buyer: {ord.buyer?.name}
                </p>
              </div>
              <span className="text-xs font-bold text-leaf shrink-0">Manage Order →</span>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}

export function OfferThreadPage() {
  const { id } = useParams();
  const { t, tError } = useI18n();
  const { showToast } = useAuth();
  const navigate = useNavigate();

  const [thread, setThread] = useState([]);
  const [counterOpen, setCounterOpen] = useState(false);
  const [counter, setCounter] = useState({ quantity: '', pricePerKg: '', message: '' });
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    api(`/api/offers/${id}/thread`)
      .then((list) => {
        setThread(list || []);
        const latest = list?.[list.length - 1];
        if (latest) {
          setCounter({
            quantity: String(latest.quantity),
            pricePerKg: String(latest.pricePerKg),
            message: '',
          });
        }
      })
      .catch(() => navigate('/deals'));
  }, [id, navigate]);

  useEffect(() => {
    load();
  }, [load]);

  const latest = thread[thread.length - 1];
  if (!latest) return null;

  const act = async (action) => {
    setBusy(true);
    try {
      const res = await api(`/api/offers/${latest.id}/${action}`, { method: 'POST' });
      showToast(action === 'accept' ? 'Offer accepted! Order created.' : 'Offer declined');
      if (action === 'accept' && res?.orderId) {
        navigate(`/orders/${res.orderId}`);
      } else {
        load();
      }
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const submitCounter = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const res = await api(`/api/offers/${latest.id}/counter`, {
        method: 'POST',
        body: {
          quantity: Number(counter.quantity),
          pricePerKg: Number(counter.pricePerKg),
          message: counter.message || null,
        },
      });
      showToast('Counter-offer sent!');
      setCounterOpen(false);
      navigate(`/offers/${res.id}`, { replace: true });
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="max-w-3xl mx-auto px-4 sm:px-6 py-6 space-y-5">
      <Link to="/deals" className="inline-flex items-center gap-1.5 text-sm font-bold text-leaf hover:underline">
        <ArrowLeft className="w-4 h-4" /> Back to Deals
      </Link>

      {/* Summary Header */}
      <div className="card p-5 sm:p-6 space-y-3">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <span className="text-xs font-bold text-leaf uppercase">Price Negotiation Timeline</span>
            <h1 className="text-2xl font-extrabold">{latest.productName}</h1>
            <p className="text-xs text-bark dark:text-stone-400">
              Listed price: Rs. {Number(latest.listedPricePerKg).toLocaleString()}/kg · Farmer: {latest.farmer?.name} · Buyer:{' '}
              {latest.buyer?.name}
            </p>
          </div>
          <StatusBadge status={latest.status} />
        </div>

        {latest.inspectionAgreed && (
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-xl bg-leaf-soft text-leaf-dark text-xs font-semibold">
            <ShieldCheck className="w-4 h-4" /> Pre-delivery quality inspection agreed
          </div>
        )}

        {/* Privacy / Contact Unlock Card */}
        {latest.counterpartPhone ? (
          <div className="p-4 rounded-2xl bg-leaf text-white flex flex-wrap items-center justify-between gap-3">
            <div>
              <span className="text-xs uppercase font-bold text-emerald-200 block">{t('contactUnlocked')}</span>
              <strong className="text-lg">{latest.counterpartPhone}</strong>
            </div>
            <a href={`tel:${latest.counterpartPhone}`} className="btn-harvest !min-h-[40px] text-xs">
              <PhoneCall className="w-4 h-4" /> Call Counterpart
            </a>
          </div>
        ) : (
          <div className="p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg text-xs flex items-center gap-2 text-bark dark:text-stone-300">
            <Lock className="w-4 h-4 text-leaf shrink-0" />
            <span>{t('contactLocked')}</span>
          </div>
        )}

        {latest.orderId && (
          <Link to={`/orders/${latest.orderId}`} className="btn-primary w-full">
            <PackageCheck className="w-5 h-5" /> Open Order #{latest.orderId}
          </Link>
        )}
      </div>

      {/* Step-by-step Negotiation Timeline */}
      <div className="space-y-3">
        {thread.map((step, idx) => (
          <div
            key={step.id}
            className={`card p-4 sm:p-5 border-l-4 ${
              step.madeBy === 'FARMER' ? 'border-l-leaf' : 'border-l-harvest'
            }`}
          >
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-bark dark:text-stone-400">
              <span className="font-bold text-soil dark:text-white">
                Step {idx + 1} · {step.madeBy === 'FARMER' ? `🌾 ${step.farmer?.name}` : `🛒 ${step.buyer?.name}`}
              </span>
              <div className="flex items-center gap-2">
                <span>{new Date(step.createdAt).toLocaleString()}</span>
                <StatusBadge status={step.status} />
              </div>
            </div>

            <div className="mt-2 flex flex-wrap items-baseline gap-4">
              <span className="text-2xl font-extrabold text-leaf-dark dark:text-emerald-300">
                Rs. {Number(step.pricePerKg).toLocaleString()}/kg
              </span>
              <span className="text-sm font-semibold">
                × {Number(step.quantity).toLocaleString()} kg = Rs. {Number(step.totalAmount).toLocaleString()}
              </span>
            </div>

            {step.message && (
              <p className="mt-2 text-sm text-soil/90 dark:text-stone-200 bg-parchment/40 dark:bg-canopy-bg p-3 rounded-xl">
                “{step.message}”
              </p>
            )}

            {step.status === 'PENDING' && (
              <p className="mt-2 text-[11px] text-bark flex items-center gap-1">
                <Clock className="w-3.5 h-3.5" /> Expires: {new Date(step.expiresAt).toLocaleString()}
              </p>
            )}
          </div>
        ))}
      </div>

      {/* Response Controls (only for the receiving party of a PENDING offer) */}
      {latest.canRespond && (
        <div className="card p-5 space-y-4">
          <h3 className="font-bold text-base">Respond to Offer</h3>
          <div className="grid sm:grid-cols-3 gap-2.5">
            <button type="button" disabled={busy} onClick={() => act('accept')} className="btn-primary">
              <CheckCircle2 className="w-4 h-4" /> Accept & Create Order
            </button>
            <button
              type="button"
              disabled={busy}
              onClick={() => setCounterOpen(!counterOpen)}
              className="btn-harvest"
            >
              <RefreshCw className="w-4 h-4" /> Counter Offer
            </button>
            <button type="button" disabled={busy} onClick={() => act('reject')} className="btn-danger">
              <XCircle className="w-4 h-4" /> Decline
            </button>
          </div>

          {counterOpen && (
            <form onSubmit={submitCounter} className="pt-3 border-t border-parchment space-y-3">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">Quantity (kg) *</label>
                  <input
                    type="number"
                    step="0.01"
                    required
                    value={counter.quantity}
                    onChange={(e) => setCounter({ ...counter, quantity: e.target.value })}
                    className="field"
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Counter Price (Rs./kg) *</label>
                  <input
                    type="number"
                    step="0.01"
                    required
                    value={counter.pricePerKg}
                    onChange={(e) => setCounter({ ...counter, pricePerKg: e.target.value })}
                    className="field"
                  />
                </div>
              </div>
              <input
                type="text"
                value={counter.message}
                onChange={(e) => setCounter({ ...counter, message: e.target.value })}
                placeholder="Optional note explaining your counter price..."
                className="field"
              />
              <button type="submit" disabled={busy} className="btn-primary w-full">
                Send Counter Offer
              </button>
            </form>
          )}
        </div>
      )}
    </div>
  );
}

export function OrderDetailPage() {
  const { id } = useParams();
  const { t, tError } = useI18n();
  const { user, showToast } = useAuth();
  const navigate = useNavigate();

  const [order, setOrder] = useState(null);
  const [paymentSummary, setPaymentSummary] = useState(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    Promise.all([api(`/api/orders/${id}`), api(`/api/orders/${id}/payments`).catch(() => null)])
      .then(([ord, pay]) => {
        setOrder(ord);
        setPaymentSummary(pay);
      })
      .catch(() => navigate('/deals'));
  }, [id, navigate]);

  useEffect(() => {
    load();
  }, [load]);

  if (!order) return null;

  const isFarmer = user?.id === order.farmer?.id;
  const isBuyer = user?.id === order.buyer?.id;

  const stepIndex = {
    PENDING_CONFIRMATION: 0,
    CONFIRMED: 1,
    PROCESSING: 2,
    COMPLETED: 3,
  }[order.status];

  const transition = async (action) => {
    setBusy(true);
    try {
      const updated = await api(`/api/orders/${order.id}/${action}`, { method: 'POST' });
      setOrder(updated);
      api(`/api/orders/${order.id}/payments`).then(setPaymentSummary).catch(() => {});
      showToast(`Order updated: ${updated.status}`);
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const submitReview = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      await api(`/api/orders/${order.id}/review`, {
        method: 'POST',
        body: { rating, comment: comment.trim() || null },
      });
      showToast('Thank you for reviewing this partner!');
      load();
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="max-w-3xl mx-auto px-4 sm:px-6 py-6 space-y-5">
      <Link to="/deals" className="inline-flex items-center gap-1.5 text-sm font-bold text-leaf hover:underline">
        <ArrowLeft className="w-4 h-4" /> Back to Orders
      </Link>

      <div className="card p-5 sm:p-6 space-y-5">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <span className="font-mono text-xs font-bold px-2.5 py-1 rounded-lg bg-parchment dark:bg-canopy-border">
              {order.orderNo}
            </span>
            <h1 className="text-2xl font-extrabold mt-2">{order.productName}</h1>
            <p className="text-xs text-bark dark:text-stone-400">
              Single-Farmer Order · Farmer: <strong>{order.farmer?.name}</strong> · Buyer:{' '}
              <strong>{order.buyer?.name}</strong>
            </p>
          </div>
          <StatusBadge status={order.status} />
        </div>

        {/* Visual Order Stepper */}
        {stepIndex !== undefined && (
          <div className="grid grid-cols-4 gap-2 pt-2">
            {['Pending', 'Confirmed & Reserved', 'Preparing', 'Completed'].map((label, idx) => (
              <div key={label} className="text-center">
                <div
                  className={`h-2 rounded-full ${
                    idx <= stepIndex ? 'bg-leaf' : 'bg-parchment dark:bg-canopy-border'
                  }`}
                />
                <span
                  className={`block mt-1.5 text-[11px] font-bold ${
                    idx <= stepIndex ? 'text-leaf dark:text-emerald-400' : 'text-bark'
                  }`}
                >
                  {label}
                </span>
              </div>
            ))}
          </div>
        )}

        {/* Order Totals */}
        <div className="grid sm:grid-cols-3 gap-3 text-sm">
          <div className="p-3.5 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
            <span className="text-xs text-bark block">Quantity</span>
            <strong className="text-lg">{Number(order.quantity).toLocaleString()} kg</strong>
            {order.qtyReserved && (
              <span className="block text-[11px] text-leaf font-bold">✔ Reserved from stock</span>
            )}
          </div>
          <div className="p-3.5 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
            <span className="text-xs text-bark block">Agreed Price</span>
            <strong className="text-lg">Rs. {Number(order.pricePerKg).toLocaleString()}/kg</strong>
          </div>
          <div className="p-3.5 rounded-xl bg-leaf-soft dark:bg-emerald-950/60">
            <span className="text-xs text-bark dark:text-stone-300 block">Total Amount</span>
            <strong className="text-xl text-leaf-dark dark:text-emerald-300">
              Rs. {Number(order.totalAmount).toLocaleString()}
            </strong>
          </div>
        </div>

        <div className="flex flex-wrap gap-3 text-xs text-bark dark:text-stone-300">
          {order.deliveryLocation && <span>📍 Handover: <strong>{order.deliveryLocation}</strong></span>}
          {order.agreedDate && <span>📅 Agreed Date: <strong>{order.agreedDate}</strong></span>}
          {order.inspectionAgreed && (
            <span className="text-leaf font-bold">✔ Pre-delivery inspection agreed</span>
          )}
        </div>

        {/* Unlocked Contact Card */}
        {order.counterpartPhone && (
          <div className="p-4 rounded-2xl bg-leaf text-white flex flex-wrap items-center justify-between gap-3">
            <div>
              <span className="text-xs uppercase font-bold text-emerald-200 block">{t('contactUnlocked')}</span>
              <strong className="text-lg">{order.counterpartPhone}</strong>
            </div>
            <a href={`tel:${order.counterpartPhone}`} className="btn-harvest !min-h-[40px] text-xs">
              <PhoneCall className="w-4 h-4" /> Call Partner
            </a>
          </div>
        )}

        {/* Lifecycle Action Buttons */}
        <div className="flex flex-wrap gap-2.5 pt-2">
          {isFarmer && order.status === 'PENDING_CONFIRMATION' && (
            <button type="button" disabled={busy} onClick={() => transition('confirm')} className="btn-primary">
              <CheckCircle2 className="w-4 h-4" /> Confirm & Reserve Stock
            </button>
          )}
          {isFarmer && order.status === 'CONFIRMED' && (
            <button
              type="button"
              disabled={busy || (paymentSummary && !paymentSummary.depositSatisfied)}
              onClick={() => transition('processing')}
              title={
                paymentSummary && !paymentSummary.depositSatisfied
                  ? '40% deposit must be paid & confirmed before packing'
                  : ''
              }
              className="btn-primary"
            >
              {paymentSummary && !paymentSummary.depositSatisfied
                ? '🔒 Start Packing (Needs 40% Deposit)'
                : 'Start Packing / Preparing Batch'}
            </button>
          )}
          {isBuyer && (order.status === 'CONFIRMED' || order.status === 'PROCESSING') && (
            <button
              type="button"
              disabled={busy || (paymentSummary && !paymentSummary.fullyPaid)}
              onClick={() => transition('complete')}
              className="btn-primary"
            >
              <Handshake className="w-4 h-4" />{' '}
              {paymentSummary && !paymentSummary.fullyPaid
                ? '🔒 Complete Order (Needs 100% Paid)'
                : 'Confirm Handover & Complete'}
            </button>
          )}
          {['PENDING_CONFIRMATION', 'CONFIRMED', 'PROCESSING'].includes(order.status) &&
            (!paymentSummary || Number(paymentSummary.verifiedPaidAmount) === 0) && (
              <button type="button" disabled={busy} onClick={() => transition('cancel')} className="btn-secondary">
                Cancel Order {order.qtyReserved ? '(Restores Stock)' : ''}
              </button>
            )}
          {['CONFIRMED', 'PROCESSING'].includes(order.status) && (
            <button type="button" disabled={busy} onClick={() => transition('dispute')} className="btn-danger">
              <AlertTriangle className="w-4 h-4" /> Raise Dispute
            </button>
          )}
        </div>
      </div>

      {/* Payments, 40% Packing Deposit & Courier Fee */}
      {['CONFIRMED', 'PROCESSING', 'COMPLETED', 'DISPUTED'].includes(order.status) && (
        <OrderPaymentPanel order={order} summary={paymentSummary} onSummaryChange={setPaymentSummary} />
      )}

      {/* Delivery tracking */}
      {['CONFIRMED', 'PROCESSING', 'COMPLETED', 'DISPUTED'].includes(order.status) && (
        <ShipmentTracker order={order} paymentSummary={paymentSummary} onOrderUpdated={load} />
      )}

      {/* Post-Completion Rating & Review */}
      {order.status === 'COMPLETED' && !order.reviewed && (isBuyer || isFarmer) && (
        <form onSubmit={submitReview} className="card p-5 space-y-3">
          <h3 className="font-bold text-base">Rate Your Experience</h3>
          <div className="flex items-center gap-2">
            {[1, 2, 3, 4, 5].map((n) => (
              <button
                key={n}
                type="button"
                onClick={() => setRating(n)}
                className={`p-2 rounded-xl ${n <= rating ? 'text-amber-500' : 'text-stone-300'}`}
              >
                <Star className="w-6 h-6 fill-current" />
              </button>
            ))}
          </div>
          <textarea
            rows={2}
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            placeholder="Share honest feedback on produce freshness, punctuality, or communication..."
            className="field"
          />
          <button type="submit" disabled={busy} className="btn-primary">
            Submit Review
          </button>
        </form>
      )}
    </div>
  );
}
