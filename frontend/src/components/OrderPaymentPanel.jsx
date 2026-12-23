import React, { useEffect, useState } from 'react';
import {
  Banknote,
  Building2,
  CheckCircle2,
  Copy,
  CreditCard,
  Eye,
  FileImage,
  Lock,
  ShieldCheck,
  Truck,
  Wallet,
  X,
  XCircle,
} from 'lucide-react';
import { api, compressImage, getAccessToken } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useI18n } from '../i18n/I18nContext';

const LABELS = {
  en: {
    title: 'Payments, 40% Deposit & Courier Fee',
    ruleBanner:
      '40% advance deposit unlocks Packing. Full 100% payment unlocks Courier Dispatch (or settle remaining 60% Cash-in-Hand at an in-person Meetup).',
    goodsTotal: 'Produce Subtotal',
    deposit40: 'Mandatory 40% Packing Deposit',
    courierTitle: 'Courier / Transport Fee',
    payableFarmer: 'Total Payable to Farmer',
    paidVerified: 'Confirmed Paid',
    remaining: 'Remaining Balance',
    gate1Ok: '40% Deposit Confirmed — Ready to Pack',
    gate1Wait: 'Waiting for 40% Deposit before Packing',
    gate2Ok: '100% Paid — Ready for Dispatch / Handover',
    gate2Wait: 'Remaining Balance Needed Before Shipping (or Cash on Meetup)',
    editCourier: 'Configure Courier Fee',
    saveCourier: 'Save Courier Plan',
    payerBuyer: 'Buyer pays 100%',
    payerFarmer: 'Farmer pays 100% (Free delivery)',
    payerSplit: '50% / 50% Split (Buyer & Farmer)',
    modeDirect: 'Paid directly to courier / rider',
    modeToFarmer: 'Added to Farmer order bill',
    pay40Btn: 'Pay 40% Deposit Now',
    pay100Btn: 'Pay 100% Full Amount Now',
    payBalanceBtn: 'Pay Remaining Balance',
    methodCard: 'Card Payment',
    methodBank: 'Online Bank Transfer',
    methodCash: 'Cash in Hand (Meetup)',
    confirmPay: 'Confirm Received',
    rejectPay: 'Not Received',
  },
  si: {
    title: 'මුදල් ගෙවීම්, 40% තැන්පතුව සහ Courier ගාස්තුව',
    ruleBanner:
      'ගොවියා ඇසුරුම් කිරීම (Packing) අරඹන්නේ 40% තැන්පතුව ලැබුණු පසුයි. භාණ්ඩ Courier/වාහන මගින් යැවීමට 100% මුදල ගෙවිය යුතු අතර, දෙදෙනා හමුවී ගනුදෙනු කරන්නේ නම් ඉතිරි මුදල අතට (Cash in Hand) ලබාදිය හැකියි.',
    goodsTotal: 'අස්වැන්නේ මුළු වටිනාකම',
    deposit40: 'අනිවාර්ය 40% තැන්පතුව (Packing සඳහා)',
    courierTitle: 'ප්‍රවාහන / Courier ගාස්තුව',
    payableFarmer: 'ගොවියාට ගෙවිය යුතු මුළු මුදල',
    paidVerified: 'තහවුරු කළ ගෙවීම්',
    remaining: 'ගෙවීමට ඉතිරි මුදල',
    gate1Ok: '40% තැන්පතුව තහවුරුයි — දැන් Pack කළ හැකියි',
    gate1Wait: 'Pack කිරීමට පෙර 40% තැන්පතුව අවශ්‍යයි',
    gate2Ok: '100% ගෙවා අවසන් — දැන් භාණ්ඩ යැවිය හැකියි',
    gate2Wait: 'භාණ්ඩ යැවීමට පෙර ඉතිරි මුදල ගෙවන්න (හෝ හමුවී Cash දෙන්න)',
    editCourier: 'Courier ගාස්තුව සකසන්න',
    saveCourier: 'Courier සැලසුම සුරකින්න',
    payerBuyer: 'Buyer විසින් 100% ගෙවයි',
    payerFarmer: 'Farmer විසින් 100% ගෙවයි (ප්‍රවාහනය නොමිලේ)',
    payerSplit: '50% / 50% දෙදෙනා සමව බෙදාගනී',
    modeDirect: 'කෙළින්ම Courier / Rider අතට ගෙවීම',
    modeToFarmer: 'ගොවියාගේ බිල්පතට එකතු කර ගෙවීම',
    pay40Btn: '40% තැන්පතුව ගෙවන්න',
    pay100Btn: '100% සම්පූර්ණ මුදලම ගෙවන්න',
    payBalanceBtn: 'ඉතිරි මුදල ගෙවන්න',
    methodCard: 'Card Payment (කාඩ්පත්)',
    methodBank: 'Online Bank Transfer',
    methodCash: 'හමුවී අතට මුදල් (Cash)',
    confirmPay: 'මුදල් ලැබුණා (Confirm)',
    rejectPay: 'ලැබුණේ නැහැ',
  },
  ta: {
    title: 'கட்டணங்கள், 40% முன்பணம் & கூரியர் கட்டணம்',
    ruleBanner:
      '40% முன்பணம் உறுதிசெய்யப்பட்ட பின்னரே பொதி செய்தல் (Packing) தொடங்கும். பொருட்களை அனுப்ப 100% கட்டணம் தேவை; நேரில் சந்தித்தால் மீதியை கையில் (Cash) வழங்கலாம்.',
    goodsTotal: 'பொருட்களின் மொத்த விலை',
    deposit40: '40% முன்பணம் (Packing தொடங்க)',
    courierTitle: 'போக்குவரத்து / கூரியர் கட்டணம்',
    payableFarmer: 'விவசாயிக்கு செலுத்த வேண்டிய மொத்தம்',
    paidVerified: 'உறுதிசெய்யப்பட்ட தொகை',
    remaining: 'மீதமுள்ள தொகை',
    gate1Ok: '40% முன்பணம் உறுதி — பொதி செய்யலாம்',
    gate1Wait: 'பொதி செய்ய 40% முன்பணம் தேவை',
    gate2Ok: '100% செலுத்தப்பட்டது — அனுப்பத் தயார்',
    gate2Wait: 'அனுப்புவதற்கு முன் மீதித் தொகை தேவை (அல்லது நேரில் பணம்)',
    editCourier: 'கூரியர் கட்டணம் அமைக்க',
    saveCourier: 'சேமிக்க',
    payerBuyer: 'கொள்வனவாளர் 100%',
    payerFarmer: 'விவசாயி 100% (இலவச விநியோகம்)',
    payerSplit: '50% / 50% இருவரும் பகிர்வு',
    modeDirect: 'நேரடியாக கூரியர் / ஓட்டுநரிடம் வழங்கல்',
    modeToFarmer: 'விவசாயி கட்டணத்துடன் சேர்த்தல்',
    pay40Btn: '40% முன்பணம் செலுத்துக',
    pay100Btn: '100% முழுத் தொகையும் செலுத்துக',
    payBalanceBtn: 'மீதித் தொகையை செலுத்துக',
    methodCard: 'Card Payment (அட்டை)',
    methodBank: 'Online Bank Transfer',
    methodCash: 'நேரில் பணம் (Cash)',
    confirmPay: 'பணம் கிடைத்தது',
    rejectPay: 'கிடைக்கவில்லை',
  },
};

export default function OrderPaymentPanel({ order, summary, onSummaryChange }) {
  const { lang, tError } = useI18n();
  const { user, showToast } = useAuth();
  const L = LABELS[lang] || LABELS.en;

  const isBuyer = user?.id === order.buyer?.id;
  const isFarmer = user?.id === order.farmer?.id;
  const editableState = ['CONFIRMED', 'PROCESSING'].includes(order.status);

  const [courierOpen, setCourierOpen] = useState(false);
  const [courierForm, setCourierForm] = useState({
    courierFee: '0',
    courierPayer: 'BUYER',
    courierPaymentMode: 'DIRECT_TO_COURIER',
    courierNote: '',
  });

  const [stage, setStage] = useState('DEPOSIT_40');
  const [method, setMethod] = useState('ONLINE_TRANSFER');
  const [referenceNo, setReferenceNo] = useState('');
  const [cardHolder, setCardHolder] = useState(user?.name || '');
  const [cardLast4, setCardLast4] = useState('4242');
  const [note, setNote] = useState('');
  const [slipFile, setSlipFile] = useState(null);
  const [busy, setBusy] = useState(false);

  const [slipModalUrl, setSlipModalUrl] = useState(null);

  useEffect(() => {
    if (!summary) return;
    setCourierForm({
      courierFee: String(summary.courierFee ?? 0),
      courierPayer: summary.courierPayer || 'BUYER',
      courierPaymentMode: summary.courierPaymentMode || 'DIRECT_TO_COURIER',
      courierNote: summary.courierNote || '',
    });
    setStage(summary.depositSatisfied ? 'BALANCE_60' : 'DEPOSIT_40');
  }, [summary]);

  if (!summary) return null;

  const pct =
    Number(summary.buyerPayableToFarmer) > 0
      ? Math.min(100, Math.round((Number(summary.verifiedPaidAmount) / Number(summary.buyerPayableToFarmer)) * 100))
      : 0;

  const saveCourier = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const updated = await api(`/api/orders/${order.id}/courier-fee`, {
        method: 'PUT',
        body: {
          courierFee: Number(courierForm.courierFee || 0),
          courierPayer: courierForm.courierPayer,
          courierPaymentMode: courierForm.courierPaymentMode,
          courierNote: courierForm.courierNote.trim() || null,
        },
      });
      onSummaryChange(updated);
      setCourierOpen(false);
      showToast('Courier fee plan saved');
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const submitPayment = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      let updated = await api(`/api/orders/${order.id}/payments`, {
        method: 'POST',
        body: {
          stage,
          method,
          referenceNo: method !== 'CARD_PAYMENT' ? referenceNo.trim() || null : null,
          cardHolder: method === 'CARD_PAYMENT' ? cardHolder.trim() : null,
          cardLast4: method === 'CARD_PAYMENT' ? cardLast4 : null,
          note: note.trim() || null,
        },
      });

      if (slipFile && method === 'ONLINE_TRANSFER') {
        const newest = updated.payments?.[updated.payments.length - 1];
        if (newest) {
          const compressed = await compressImage(slipFile);
          const fd = new FormData();
          fd.append('file', compressed);
          updated = await api(`/api/orders/${order.id}/payments/${newest.id}/slip`, {
            method: 'POST',
            body: fd,
          });
        }
      }

      onSummaryChange(updated);
      setReferenceNo('');
      setNote('');
      setSlipFile(null);
      showToast(
        method === 'CARD_PAYMENT'
          ? 'Card payment confirmed!'
          : 'Payment recorded — awaiting farmer receipt confirmation'
      );
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const verifyTx = async (txId, approved) => {
    let rejectionNote = null;
    if (!approved) {
      rejectionNote = window.prompt('Reason payment could not be confirmed:', 'Transfer not received yet');
      if (rejectionNote === null) return;
    }
    setBusy(true);
    try {
      const updated = await api(`/api/orders/${order.id}/payments/${txId}/verify`, {
        method: 'POST',
        body: { approved, rejectionNote },
      });
      onSummaryChange(updated);
      showToast(approved ? 'Payment confirmed!' : 'Marked as not received');
    } catch (err) {
      showToast(tError(err), 'error');
    } finally {
      setBusy(false);
    }
  };

  const openPrivateSlip = async (txId) => {
    try {
      const res = await fetch(`/api/orders/${order.id}/payments/${txId}/slip`, {
        headers: getAccessToken() ? { Authorization: `Bearer ${getAccessToken()}` } : {},
      });
      if (!res.ok) throw new Error('Could not load receipt');
      const blob = await res.blob();
      setSlipModalUrl(URL.createObjectURL(blob));
    } catch {
      showToast('Could not load slip image', 'error');
    }
  };

  const closeSlipModal = () => {
    if (slipModalUrl) URL.revokeObjectURL(slipModalUrl);
    setSlipModalUrl(null);
  };

  const depositGap = Math.max(0, Number(summary.depositRequired) - Number(summary.verifiedPaidAmount));
  const selectedPayAmount =
    stage === 'DEPOSIT_40' ? depositGap : Number(summary.remainingToFarmer);

  return (
    <div className="card p-5 sm:p-6 space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h3 className="font-extrabold text-lg flex items-center gap-2">
            <Wallet className="w-5 h-5 text-leaf" /> {L.title}
          </h3>
          <p className="text-xs text-bark dark:text-stone-300 mt-1">{L.ruleBanner}</p>
        </div>
        {editableState && (isBuyer || isFarmer) && (
          <button
            type="button"
            onClick={() => setCourierOpen(!courierOpen)}
            className="btn-secondary !min-h-[36px] !px-3 !py-1 text-xs"
          >
            <Truck className="w-3.5 h-3.5 text-leaf" /> {L.editCourier}
          </button>
        )}
      </div>

      {/* Visual 40% Packing Gate & 100% Shipping Gate Progress */}
      <div className="space-y-2">
        <div className="relative h-3.5 rounded-full bg-parchment dark:bg-canopy-bg overflow-hidden">
          <div
            className="h-full bg-gradient-to-r from-harvest via-leaf to-emerald-500 transition-all duration-300"
            style={{ width: `${pct}%` }}
          />
          <div
            title="40% Packing Deposit Threshold"
            className="absolute top-0 bottom-0 left-[40%] w-0.5 bg-soil/60 dark:bg-white/70"
          />
        </div>
        <div className="grid sm:grid-cols-2 gap-2 text-xs font-bold">
          <div
            className={`p-2.5 rounded-xl flex items-center gap-2 ${
              summary.depositSatisfied
                ? 'bg-leaf-soft text-leaf-dark dark:bg-emerald-950/60 dark:text-emerald-300'
                : 'bg-harvest-soft text-amber-950 dark:bg-amber-950/40 dark:text-amber-200'
            }`}
          >
            {summary.depositSatisfied ? <CheckCircle2 className="w-4 h-4 shrink-0" /> : <Lock className="w-4 h-4 shrink-0" />}
            <span>{summary.depositSatisfied ? L.gate1Ok : L.gate1Wait}</span>
          </div>
          <div
            className={`p-2.5 rounded-xl flex items-center gap-2 ${
              summary.fullyPaid
                ? 'bg-leaf-soft text-leaf-dark dark:bg-emerald-950/60 dark:text-emerald-300'
                : 'bg-parchment/70 text-bark dark:bg-canopy-bg dark:text-stone-300'
            }`}
          >
            {summary.fullyPaid ? <CheckCircle2 className="w-4 h-4 shrink-0" /> : <Lock className="w-4 h-4 shrink-0" />}
            <span>{summary.fullyPaid ? L.gate2Ok : L.gate2Wait}</span>
          </div>
        </div>
      </div>

      {/* Financial Breakdown Grid */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 text-xs sm:text-sm">
        <div className="p-3 rounded-xl bg-parchment/50 dark:bg-canopy-bg">
          <span className="text-[11px] text-bark block">{L.goodsTotal}</span>
          <strong className="text-base">Rs. {Number(summary.goodsTotal).toLocaleString()}</strong>
        </div>
        <div className="p-3 rounded-xl bg-harvest-soft/80 dark:bg-amber-950/40">
          <span className="text-[11px] text-amber-900 dark:text-amber-300 block">{L.deposit40}</span>
          <strong className="text-base text-amber-950 dark:text-amber-200">
            Rs. {Number(summary.depositRequired).toLocaleString()}
          </strong>
        </div>
        <div className="p-3 rounded-xl bg-leaf-soft/70 dark:bg-emerald-950/50">
          <span className="text-[11px] text-bark dark:text-stone-300 block">{L.paidVerified}</span>
          <strong className="text-base text-leaf-dark dark:text-emerald-300">
            Rs. {Number(summary.verifiedPaidAmount).toLocaleString()}
          </strong>
        </div>
        <div className="p-3 rounded-xl bg-parchment/70 dark:bg-canopy-bg">
          <span className="text-[11px] text-bark block">{L.remaining}</span>
          <strong className="text-base">Rs. {Number(summary.remainingToFarmer).toLocaleString()}</strong>
        </div>
      </div>

      {/* Courier Fee Summary Strip */}
      <div className="p-3.5 rounded-2xl bg-parchment/40 dark:bg-canopy-bg border border-parchment dark:border-canopy-border text-xs space-y-1">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="font-bold text-soil dark:text-white flex items-center gap-1.5">
            <Truck className="w-4 h-4 text-leaf" /> {L.courierTitle}:{' '}
            <span>Rs. {Number(summary.courierFee).toLocaleString()}</span>
          </span>
          <span className="chip bg-white dark:bg-canopy-card border border-parchment dark:border-canopy-border">
            {summary.courierPayer === 'BUYER'
              ? L.payerBuyer
              : summary.courierPayer === 'FARMER'
              ? L.payerFarmer
              : L.payerSplit}
          </span>
        </div>
        {Number(summary.courierFee) > 0 && (
          <p className="text-bark dark:text-stone-300">
            Buyer share: <strong>Rs. {Number(summary.buyerCourierShare).toLocaleString()}</strong> · Farmer share:{' '}
            <strong>Rs. {Number(summary.farmerCourierShare).toLocaleString()}</strong> ·{' '}
            <em>
              {summary.courierPaymentMode === 'PAY_TO_FARMER' ? L.modeToFarmer : L.modeDirect}
            </em>
          </p>
        )}
        {summary.courierNote && <p className="text-bark italic">Note: {summary.courierNote}</p>}
      </div>

      {/* Courier Fee Configuration Form */}
      {courierOpen && (
        <form onSubmit={saveCourier} className="p-4 rounded-2xl bg-parchment/50 dark:bg-canopy-bg space-y-3 border border-leaf/30">
          <h4 className="font-bold text-sm">{L.editCourier}</h4>
          <div className="grid sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-xs font-bold mb-1">Courier Fee (Rs.)</label>
              <input
                type="number"
                min="0"
                step="0.01"
                required
                value={courierForm.courierFee}
                onChange={(e) => setCourierForm({ ...courierForm, courierFee: e.target.value })}
                className="field text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-bold mb-1">Who Pays Courier</label>
              <select
                value={courierForm.courierPayer}
                onChange={(e) => setCourierForm({ ...courierForm, courierPayer: e.target.value })}
                className="field text-xs"
              >
                <option value="BUYER">{L.payerBuyer}</option>
                <option value="FARMER">{L.payerFarmer}</option>
                <option value="SPLIT_50_50">{L.payerSplit}</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-bold mb-1">How Courier is Paid</label>
              <select
                value={courierForm.courierPaymentMode}
                onChange={(e) => setCourierForm({ ...courierForm, courierPaymentMode: e.target.value })}
                className="field text-xs"
              >
                <option value="DIRECT_TO_COURIER">{L.modeDirect}</option>
                <option value="PAY_TO_FARMER">{L.modeToFarmer}</option>
              </select>
            </div>
          </div>
          <input
            type="text"
            maxLength={250}
            placeholder="Optional courier note (e.g. PickMe Flash lorry fare estimate, pay driver on arrival...)"
            value={courierForm.courierNote}
            onChange={(e) => setCourierForm({ ...courierForm, courierNote: e.target.value })}
            className="field text-xs"
          />
          <button type="submit" disabled={busy} className="btn-primary text-xs !min-h-[40px]">
            {L.saveCourier}
          </button>
        </form>
      )}

      {/* Buyer Payment Submission Form */}
      {isBuyer && editableState && !summary.fullyPaid && Number(summary.pendingAmount) === 0 && (
        <form onSubmit={submitPayment} className="p-4 sm:p-5 rounded-2xl border-2 border-leaf/30 bg-leaf-soft/30 dark:bg-emerald-950/20 space-y-4">
          {/* Stage Toggle */}
          {!summary.depositSatisfied ? (
            <div className="grid sm:grid-cols-2 gap-2.5">
              <button
                type="button"
                onClick={() => setStage('DEPOSIT_40')}
                className={`p-3 rounded-xl border-2 text-left transition ${
                  stage === 'DEPOSIT_40' ? 'border-leaf bg-white dark:bg-canopy-card shadow-sm' : 'border-parchment'
                }`}
              >
                <span className="text-xs font-bold text-leaf block">{L.pay40Btn}</span>
                <strong className="text-lg">Rs. {depositGap.toLocaleString()}</strong>
              </button>
              <button
                type="button"
                onClick={() => setStage('FULL_100')}
                className={`p-3 rounded-xl border-2 text-left transition ${
                  stage === 'FULL_100' ? 'border-leaf bg-white dark:bg-canopy-card shadow-sm' : 'border-parchment'
                }`}
              >
                <span className="text-xs font-bold text-leaf block">{L.pay100Btn}</span>
                <strong className="text-lg">Rs. {Number(summary.remainingToFarmer).toLocaleString()}</strong>
              </button>
            </div>
          ) : (
            <div className="p-3 rounded-xl bg-white dark:bg-canopy-card border border-leaf/30 flex items-center justify-between">
              <span className="text-sm font-bold">{L.payBalanceBtn}</span>
              <strong className="text-xl text-leaf">Rs. {Number(summary.remainingToFarmer).toLocaleString()}</strong>
            </div>
          )}

          {/* 3 Payment Method Cards: Online Bank Transfer, Card Payment, Cash in Hand */}
          <div className="grid sm:grid-cols-3 gap-2.5">
            {[
              { id: 'ONLINE_TRANSFER', icon: Building2, label: L.methodBank },
              { id: 'CARD_PAYMENT', icon: CreditCard, label: L.methodCard },
              { id: 'CASH_ON_MEETUP', icon: Banknote, label: L.methodCash },
            ].map((m) => (
              <button
                key={m.id}
                type="button"
                onClick={() => setMethod(m.id)}
                className={`p-3 rounded-xl border-2 flex items-center gap-2 text-left text-xs font-bold transition ${
                  method === m.id
                    ? 'border-leaf bg-leaf text-white'
                    : 'border-parchment bg-white dark:bg-canopy-card text-soil dark:text-stone-200'
                }`}
              >
                <m.icon className="w-4 h-4 shrink-0" />
                <span>{m.label}</span>
              </button>
            ))}
          </div>

          {/* Method-Specific Inputs */}
          {method === 'ONLINE_TRANSFER' && (
            <div className="space-y-3">
              {summary.farmerBank ? (
                <div className="p-3.5 rounded-xl bg-white dark:bg-canopy-card border border-parchment text-xs space-y-1">
                  <div className="flex items-center justify-between">
                    <span className="font-bold text-leaf flex items-center gap-1">
                      <ShieldCheck className="w-4 h-4" /> Unlocked Farmer Bank Account
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        navigator.clipboard?.writeText(summary.farmerBank.accountNumber);
                        showToast('Account number copied');
                      }}
                      className="inline-flex items-center gap-1 font-bold text-leaf hover:underline"
                    >
                      <Copy className="w-3.5 h-3.5" /> Copy Account No.
                    </button>
                  </div>
                  <p>
                    <strong>{summary.farmerBank.bankName}</strong>
                    {summary.farmerBank.bankBranch ? ` · ${summary.farmerBank.bankBranch} Branch` : ''}
                  </p>
                  <p>
                    Holder: <strong>{summary.farmerBank.accountHolder || order.farmer?.name}</strong> · Account:{' '}
                    <strong className="font-mono text-sm">{summary.farmerBank.accountNumber}</strong>
                  </p>
                </div>
              ) : (
                <p className="text-xs text-bark">
                  Ask the farmer via chat or call ({order.counterpartPhone}) if their bank account is not listed yet.
                </p>
              )}

              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">Bank Transfer Reference / Slip No. *</label>
                  <input
                    type="text"
                    required
                    maxLength={100}
                    placeholder="e.g. CEFT-8849201"
                    value={referenceNo}
                    onChange={(e) => setReferenceNo(e.target.value)}
                    className="field text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Attach Bank Slip Photo (Private · Optional)</label>
                  <input
                    type="file"
                    accept="image/jpeg,image/png"
                    onChange={(e) => setSlipFile(e.target.files?.[0] || null)}
                    className="field text-xs py-2"
                  />
                </div>
              </div>
            </div>
          )}

          {method === 'CARD_PAYMENT' && (
            <div className="space-y-3">
              {summary.cardSandboxMode && (
                <div className="p-2.5 rounded-xl bg-harvest-soft text-amber-950 text-xs font-medium">
                  🔒 PCI-Safe Sandbox Checkout: Full card numbers & CVV are never stored on our server. Enter cardholder name & test last-4 digits.
                </div>
              )}
              <div className="grid sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold mb-1">Name on Card *</label>
                  <input
                    type="text"
                    required
                    maxLength={120}
                    value={cardHolder}
                    onChange={(e) => setCardHolder(e.target.value)}
                    className="field text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold mb-1">Card Last 4 Digits (Sandbox Token) *</label>
                  <input
                    type="text"
                    inputMode="numeric"
                    pattern="\d{4}"
                    maxLength={4}
                    required
                    value={cardLast4}
                    onChange={(e) => setCardLast4(e.target.value.replace(/\D/g, ''))}
                    className="field text-sm font-mono"
                  />
                </div>
              </div>
            </div>
          )}

          {method === 'CASH_ON_MEETUP' && (
            <div className="p-3 rounded-xl bg-white dark:bg-canopy-card border border-parchment text-xs text-bark dark:text-stone-300">
              🤝 <strong>In-Person Meetup Cash Handover:</strong> Submit this when handing cash directly to{' '}
              <strong>{order.farmer?.name}</strong>. The farmer will tap <em>“{L.confirmPay}”</em> on their phone to unlock the next stage.
            </div>
          )}

          <input
            type="text"
            maxLength={400}
            placeholder="Optional payment note..."
            value={note}
            onChange={(e) => setNote(e.target.value)}
            className="field text-xs"
          />

          <button type="submit" disabled={busy} className="btn-primary w-full">
            {method === 'CARD_PAYMENT'
              ? `Pay Rs. ${selectedPayAmount.toLocaleString()} by Card`
              : method === 'ONLINE_TRANSFER'
              ? `Submit Bank Transfer (Rs. ${selectedPayAmount.toLocaleString()})`
              : `Record Cash Handover (Rs. ${selectedPayAmount.toLocaleString()})`}
          </button>
        </form>
      )}

      {/* Recorded Payments & Farmer Verification Actions */}
      {summary.payments?.length > 0 && (
        <div className="space-y-2.5 pt-2 border-t border-parchment dark:border-canopy-border">
          <h4 className="font-bold text-xs uppercase tracking-wider text-bark">Payment Ledger</h4>
          {summary.payments.map((tx) => (
            <div
              key={tx.id}
              className="p-3.5 rounded-xl bg-parchment/40 dark:bg-canopy-bg flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs"
            >
              <div className="space-y-0.5">
                <div className="flex flex-wrap items-center gap-2">
                  <strong className="text-sm text-soil dark:text-white">
                    Rs. {Number(tx.amount).toLocaleString()}
                  </strong>
                  <span className="chip bg-white dark:bg-canopy-card border border-parchment">
                    {tx.method === 'CARD_PAYMENT'
                      ? `💳 Card •••• ${tx.cardLast4 || ''}`
                      : tx.method === 'ONLINE_TRANSFER'
                      ? '🏦 Bank Transfer'
                      : '🤝 Cash in Hand'}
                  </span>
                  <span
                    className={`chip ${
                      tx.status === 'VERIFIED'
                        ? 'bg-leaf-soft text-leaf-dark'
                        : tx.status === 'REJECTED'
                        ? 'bg-chilli-soft text-chilli'
                        : 'bg-harvest-soft text-amber-950'
                    }`}
                  >
                    {tx.status === 'VERIFIED'
                      ? '✔ Confirmed'
                      : tx.status === 'REJECTED'
                      ? '✖ Not Confirmed'
                      : '⏳ Awaiting Farmer Confirmation'}
                  </span>
                </div>
                {tx.referenceNo && <p className="font-mono text-[11px] text-bark">Ref: {tx.referenceNo}</p>}
                {tx.note && <p className="text-bark">“{tx.note}”</p>}
                {tx.rejectionNote && <p className="text-chilli font-semibold">Farmer note: {tx.rejectionNote}</p>}
                <span className="text-[11px] text-bark/80 block">{new Date(tx.createdAt).toLocaleString()}</span>
              </div>

              <div className="flex flex-wrap items-center gap-2 shrink-0">
                {tx.hasSlip && (
                  <button
                    type="button"
                    onClick={() => openPrivateSlip(tx.id)}
                    className="btn-secondary !min-h-[34px] !px-2.5 !py-1 text-xs"
                  >
                    <FileImage className="w-3.5 h-3.5 text-leaf" /> View Slip
                  </button>
                )}

                {isFarmer && tx.status === 'PENDING_VERIFICATION' && (
                  <>
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => verifyTx(tx.id, true)}
                      className="btn-primary !min-h-[36px] !px-3 !py-1 text-xs"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" /> {L.confirmPay}
                    </button>
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => verifyTx(tx.id, false)}
                      className="btn-danger !min-h-[36px] !px-2.5 !py-1 text-xs"
                    >
                      <XCircle className="w-3.5 h-3.5" /> {L.rejectPay}
                    </button>
                  </>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Private Slip Lightbox Modal */}
      {slipModalUrl && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4" onClick={closeSlipModal}>
          <div className="card max-w-lg w-full p-4 space-y-3" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-center justify-between">
              <strong className="text-sm flex items-center gap-1.5">
                <Eye className="w-4 h-4 text-leaf" /> Private Bank Transfer Slip
              </strong>
              <button type="button" onClick={closeSlipModal}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <img src={slipModalUrl} alt="Payment slip" className="w-full max-h-[75vh] object-contain rounded-xl" />
          </div>
        </div>
      )}
    </div>
  );
}
