import React, { useCallback, useEffect, useState } from 'react';
import {
  Bike,
  CheckCircle2,
  ExternalLink,
  Handshake,
  Info,
  MapPin,
  PackageCheck,
  PhoneCall,
  Route,
  Truck,
  User,
} from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useI18n } from '../i18n/I18nContext';

const PROVIDERS = {
  SELF_TRANSPORT: {
    icon: Truck,
    en: 'My own vehicle',
    si: 'මගේම වාහනයෙන්',
    ta: 'என் சொந்த வாகனம்',
  },
  BUYER_PICKUP: {
    icon: Handshake,
    en: 'Buyer collects (farm-gate)',
    si: 'Buyer විසින් රැගෙන යයි',
    ta: 'கொள்வனவாளர் எடுத்துச் செல்வார்',
  },
  PICKME_FLASH: {
    icon: Bike,
    en: 'PickMe Flash',
    si: 'PickMe Flash',
    ta: 'PickMe Flash',
    deepLink: 'https://pickme.lk',
  },
  HELAGO: {
    icon: Bike,
    en: 'HelaGo',
    si: 'HelaGo',
    ta: 'HelaGo',
    deepLink: 'https://www.helagoapp.com',
  },
  OTHER_COURIER: {
    icon: Route,
    en: 'Other courier / lorry',
    si: 'වෙනත් courier / ලොරි',
    ta: 'பிற கூரியர் / லொறி',
  },
};

const STEPS = ['CREATED', 'PICKED_UP', 'IN_TRANSIT', 'OUT_FOR_DELIVERY', 'DELIVERED'];

const STEP_LABEL = {
  CREATED: { en: 'Arranged', si: 'සූදානම්', ta: 'ஏற்பாடு' },
  PICKED_UP: { en: 'Picked up', si: 'රැගෙන ගියා', ta: 'எடுக்கப்பட்டது' },
  IN_TRANSIT: { en: 'On the way', si: 'ගමනේ', ta: 'வழியில்' },
  OUT_FOR_DELIVERY: { en: 'Out for delivery', si: 'බෙදාහැරීමට', ta: 'விநியோகத்தில்' },
  DELIVERED: { en: 'Delivered', si: 'භාර දුන්නා', ta: 'ஒப்படைக்கப்பட்டது' },
  FAILED: { en: 'Problem', si: 'ගැටලුවක්', ta: 'சிக்கல்' },
};

export default function ShipmentTracker({ order, paymentSummary, onOrderUpdated }) {
  const { lang, tError } = useI18n();
  const { user, showToast } = useAuth();
  const [ship, setShip] = useState(undefined); // undefined = loading, null = none
  const [form, setForm] = useState({
    provider: 'SELF_TRANSPORT',
    trackingRef: '',
    trackingUrl: '',
    driverName: '',
    driverPhone: '',
    vehicleNo: '',
    estimatedDate: '',
  });
  const [note, setNote] = useState('');
  const [place, setPlace] = useState('');
  const [busy, setBusy] = useState(false);

  const isFarmer = user?.id === order.farmer?.id;
  const live = ['CONFIRMED', 'PROCESSING'].includes(order.status);

  const load = useCallback(() => {
    api(`/api/orders/${order.id}/shipment`)
      .then((s) => setShip(s || null))
      .catch(() => setShip(null));
  }, [order.id]);

  useEffect(() => {
    load();
  }, [load, order.status]);

  const label = (map, key) => map[key]?.[lang] || map[key]?.en || key;

  const create = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const body = Object.fromEntries(
        Object.entries(form).map(([k, v]) => [k, typeof v === 'string' && v.trim() === '' ? null : v])
      );
      setShip(await api(`/api/orders/${order.id}/shipment`, { method: 'POST', body }));
      showToast('Delivery arranged — buyer notified');
    } catch (err) {
      showToast(err.code === 'INVALID_TRACKING_URL' ? 'Tracking link must start with https://' : tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const milestone = async (status) => {
    setBusy(true);
    try {
      setShip(
        await api(`/api/orders/${order.id}/shipment/events`, {
          method: 'POST',
          body: { status, note: note || null, locationText: place || null },
        })
      );
      setNote('');
      setPlace('');
      showToast('Tracking updated');
      if (onOrderUpdated) onOrderUpdated();
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  if (ship === undefined) return null;
  if (!ship && !(isFarmer && live)) {
    return order.status === 'CANCELLED' ? null : (
      <div className="card p-5 text-sm text-bark dark:text-stone-300 flex items-center gap-2">
        <Truck className="w-4 h-4 text-leaf" /> Delivery has not been arranged yet.
      </div>
    );
  }

  /* ---------------- farmer: arrange delivery ---------------- */
  if (!ship) {
    const depositOk = !paymentSummary || paymentSummary.depositSatisfied;
    const fullOk = !paymentSummary || paymentSummary.fullyPaid;
    if (!depositOk) {
      return (
        <div className="card p-5 text-sm text-amber-950 dark:text-amber-200 bg-harvest-soft/70 dark:bg-amber-950/30 flex items-center gap-2.5">
          <Truck className="w-5 h-5 text-harvest-dark shrink-0" />
          <span>
            <strong>Packing & Delivery Locked:</strong> Waiting for the buyer’s <strong>40% advance deposit</strong> to be paid and confirmed above before packing or arranging transport.
          </span>
        </div>
      );
    }
    const requiresFullForSelected = form.provider !== 'BUYER_PICKUP' && !fullOk;
    return (
      <form onSubmit={create} className="card p-5 space-y-4">
        <h3 className="font-bold text-lg flex items-center gap-2">
          <Truck className="w-5 h-5 text-leaf" /> Arrange Delivery
        </h3>
        {!fullOk && (
          <div className="p-3 rounded-xl bg-harvest-soft text-amber-950 text-xs font-medium">
            ℹ 40% deposit is confirmed (you may pack!). To dispatch via <strong>PickMe Flash, HelaGo, Courier, or Vehicle</strong>, the buyer must complete <strong>100% payment</strong> first — or select <strong>“Buyer collects (farm-gate)”</strong> if meeting in person for Cash-in-Hand balance handover.
          </div>
        )}

        <div className="grid sm:grid-cols-2 gap-2.5">
          {Object.entries(PROVIDERS).map(([key, p]) => (
            <button
              type="button"
              key={key}
              onClick={() => setForm({ ...form, provider: key })}
              className={`p-3 rounded-xl border-2 text-left flex items-center gap-2.5 transition ${
                form.provider === key ? 'border-leaf bg-leaf-soft/70 dark:bg-emerald-950/60' : 'border-parchment dark:border-canopy-border'
              }`}
            >
              <p.icon className="w-5 h-5 text-leaf shrink-0" />
              <span className="text-sm font-semibold">{p[lang] || p.en}</span>
            </button>
          ))}
        </div>

        {PROVIDERS[form.provider].deepLink && (
          <div className="p-3 rounded-xl bg-harvest-soft text-amber-950 text-xs space-y-1.5">
            <p className="flex items-start gap-1.5">
              <Info className="w-4 h-4 shrink-0 mt-0.5" />
              <span>
                Book the rider in the {PROVIDERS[form.provider].en} app, then paste its tracking link / booking
                number below. Live auto-sync needs a business partnership with the provider (not yet connected).
              </span>
            </p>
            <a
              href={PROVIDERS[form.provider].deepLink}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex items-center gap-1 font-bold underline"
            >
              Open {PROVIDERS[form.provider].en} <ExternalLink className="w-3.5 h-3.5" />
            </a>
          </div>
        )}

        {form.provider !== 'BUYER_PICKUP' && (
          <div className="grid sm:grid-cols-2 gap-3">
            <input className="field" placeholder="Booking / tracking number" maxLength={60}
              value={form.trackingRef} onChange={(e) => setForm({ ...form, trackingRef: e.target.value })} />
            <input className="field" type="url" placeholder="Tracking link (https://...)" maxLength={300}
              value={form.trackingUrl} onChange={(e) => setForm({ ...form, trackingUrl: e.target.value })} />
            <input className="field" placeholder="Driver / rider name" maxLength={100}
              value={form.driverName} onChange={(e) => setForm({ ...form, driverName: e.target.value })} />
            <input className="field" type="tel" placeholder="Driver phone (private to this order)" maxLength={20}
              value={form.driverPhone} onChange={(e) => setForm({ ...form, driverPhone: e.target.value })} />
            <input className="field" placeholder="Vehicle number" maxLength={20}
              value={form.vehicleNo} onChange={(e) => setForm({ ...form, vehicleNo: e.target.value })} />
          </div>
        )}
        <div>
          <label className="block text-xs font-bold mb-1">Estimated delivery / collection date</label>
          <input className="field" type="date" min={new Date().toISOString().slice(0, 10)}
            value={form.estimatedDate} onChange={(e) => setForm({ ...form, estimatedDate: e.target.value })} />
        </div>
        <button type="submit" disabled={busy || requiresFullForSelected} className="btn-primary w-full">
          {requiresFullForSelected
            ? '🔒 Waiting for 100% Payment Before Shipping'
            : 'Start Tracking'}
        </button>
      </form>
    );
  }

  /* ---------------- timeline (both parties) ---------------- */
  const prov = PROVIDERS[ship.provider];
  const failed = ship.status === 'FAILED';
  const cur = STEPS.indexOf(ship.status);
  const closed = ship.status === 'DELIVERED' || failed;
  const nextSteps = STEPS.filter((s) => STEPS.indexOf(s) > cur);

  return (
    <div className="card p-5 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="font-bold text-lg flex items-center gap-2">
          <Truck className="w-5 h-5 text-leaf" /> Delivery Tracking
        </h3>
        <span className={`chip ${failed ? 'bg-chilli text-white' : ship.status === 'DELIVERED' ? 'bg-emerald-600 text-white' : 'bg-leaf-soft text-leaf-dark'}`}>
          {label(STEP_LABEL, ship.status)}
        </span>
      </div>

      {/* progress */}
      {!failed && (
        <div className="grid grid-cols-5 gap-1.5">
          {STEPS.map((s, i) => (
            <div key={s} className="text-center">
              <div className={`h-2 rounded-full ${i <= cur ? 'bg-leaf' : 'bg-parchment dark:bg-canopy-border'}`} />
              <span className={`block mt-1 text-[10px] sm:text-[11px] font-bold ${i <= cur ? 'text-leaf dark:text-emerald-400' : 'text-bark'}`}>
                {label(STEP_LABEL, s)}
              </span>
            </div>
          ))}
        </div>
      )}

      <div className="grid sm:grid-cols-2 gap-3 text-sm">
        <div className="p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
          <span className="text-xs text-bark block">Carrier</span>
          <strong className="inline-flex items-center gap-1.5">
            {prov && <prov.icon className="w-4 h-4 text-leaf" />} {prov?.[lang] || prov?.en || ship.provider}
          </strong>
          {ship.trackingRef && <span className="block text-xs font-mono mt-0.5">Ref: {ship.trackingRef}</span>}
          {ship.estimatedDate && <span className="block text-xs mt-0.5">📅 ETA: {ship.estimatedDate}</span>}
        </div>
        {(ship.driverName || ship.vehicleNo || ship.driverPhone) && (
          <div className="p-3 rounded-xl bg-parchment/60 dark:bg-canopy-bg">
            <span className="text-xs text-bark block">Driver</span>
            {ship.driverName && (
              <strong className="inline-flex items-center gap-1.5">
                <User className="w-4 h-4 text-leaf" /> {ship.driverName}
              </strong>
            )}
            {ship.vehicleNo && <span className="block text-xs mt-0.5">🚚 {ship.vehicleNo}</span>}
            {ship.driverPhone && (
              <a href={`tel:${ship.driverPhone}`} className="inline-flex items-center gap-1 text-xs font-bold text-leaf mt-1">
                <PhoneCall className="w-3.5 h-3.5" /> {ship.driverPhone}
              </a>
            )}
          </div>
        )}
      </div>

      {ship.trackingUrl && (
        <a
          href={ship.trackingUrl}
          target="_blank"
          rel="noopener noreferrer nofollow"
          className="btn-harvest w-full"
        >
          <ExternalLink className="w-4 h-4" /> Open live tracking page
        </a>
      )}

      {!ship.providerApiConnected && ['PICKME_FLASH', 'HELAGO'].includes(ship.provider) && (
        <p className="text-[11px] text-bark dark:text-stone-400 flex items-start gap-1.5">
          <Info className="w-3.5 h-3.5 shrink-0 mt-0.5" /> Milestones below are updated by the farmer. Automatic
          sync with this provider is not connected yet.
        </p>
      )}

      {/* event log */}
      <ol className="space-y-2.5 border-l-2 border-leaf/30 pl-4">
        {[...ship.events].reverse().map((ev, i) => (
          <li key={i} className="relative">
            <span className="absolute -left-[22px] top-1 w-3 h-3 rounded-full bg-leaf" />
            <div className="text-sm font-semibold flex items-center gap-1.5">
              {ev.status === 'DELIVERED' ? <PackageCheck className="w-4 h-4 text-leaf" /> : <CheckCircle2 className="w-4 h-4 text-leaf" />}
              {label(STEP_LABEL, ev.status)}
              {ev.locationText && (
                <span className="text-xs font-normal text-bark inline-flex items-center gap-0.5">
                  <MapPin className="w-3 h-3" /> {ev.locationText}
                </span>
              )}
            </div>
            {ev.note && <p className="text-xs text-bark dark:text-stone-300">{ev.note}</p>}
            <span className="text-[11px] text-bark/80">{new Date(ev.createdAt).toLocaleString()}</span>
          </li>
        ))}
      </ol>

      {/* farmer controls */}
      {isFarmer && !closed && (
        <div className="pt-3 border-t border-parchment dark:border-canopy-border space-y-2.5">
          <div className="grid sm:grid-cols-2 gap-2.5">
            <input className="field" placeholder="Current place (optional)" maxLength={100}
              value={place} onChange={(e) => setPlace(e.target.value)} />
            <input className="field" placeholder="Note (optional)" maxLength={300}
              value={note} onChange={(e) => setNote(e.target.value)} />
          </div>
          <div className="flex flex-wrap gap-2">
            {nextSteps.map((s) => (
              <button key={s} type="button" disabled={busy} onClick={() => milestone(s)}
                className={s === 'DELIVERED' ? 'btn-primary !min-h-[40px] text-xs' : 'btn-secondary !min-h-[40px] text-xs'}>
                Mark: {label(STEP_LABEL, s)}
              </button>
            ))}
            <button type="button" disabled={busy} onClick={() => milestone('FAILED')}
              className="btn-danger !min-h-[40px] text-xs">
              Report problem
            </button>
          </div>
        </div>
      )}

      {ship.status === 'DELIVERED' && order.status !== 'COMPLETED' && user?.id === order.buyer?.id && (
        <p className="text-xs font-semibold text-leaf">
          ✔ Delivered — please press “Confirm Handover & Complete” above after checking the produce.
        </p>
      )}
    </div>
  );
}
