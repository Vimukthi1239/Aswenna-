import React, { useCallback, useEffect, useState } from 'react';
import { ShieldCheck, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useI18n } from '../i18n/I18nContext';
import { StatusBadge } from '../components/MarketCards';

export default function AdminPage() {
  const { showToast } = useAuth();
  const { tDistrict, tError } = useI18n();

  const [tab, setTab] = useState('overview');
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState([]);
  const [listings, setListings] = useState([]);
  const [reports, setReports] = useState([]);
  const [orders, setOrders] = useState([]);
  const [audit, setAudit] = useState([]);

  const load = useCallback(async () => {
    try {
      const d = await api('/api/admin/dashboard');
      setStats(d);
      if (tab === 'users') {
        const u = await api('/api/admin/users?size=50');
        setUsers(u?.items || []);
      } else if (tab === 'listings') {
        const l = await api('/api/admin/listings?size=50');
        setListings(l?.items || []);
      } else if (tab === 'reports') {
        const r = await api('/api/admin/reports');
        setReports(r || []);
      } else if (tab === 'orders') {
        const o = await api('/api/admin/orders');
        setOrders(o || []);
      } else if (tab === 'audit') {
        const a = await api('/api/admin/audit?size=50');
        setAudit(a?.items || []);
      }
    } catch (err) {
      showToast(tError(err), 'error');
    }
  }, [tab, showToast, tError]);

  useEffect(() => {
    load();
  }, [load]);

  const setUserStatus = async (u, status) => {
    await api(`/api/admin/users/${u.id}/status`, { method: 'PATCH', body: { status } });
    showToast(`${u.name} -> ${status}`);
    load();
  };

  const removeListing = async (l) => {
    const reason = window.prompt(`Remove listing "${l.productName}"? Enter moderation reason:`, 'Spam / Fake listing');
    if (reason === null) return;
    await api(`/api/admin/listings/${l.id}`, { method: 'DELETE', body: { reason } });
    showToast('Listing removed');
    load();
  };

  const resolveReport = async (rep, actionTaken) => {
    const resolution = window.prompt('Moderator note:', actionTaken ? 'Content actioned' : 'Reviewed, no violation');
    if (resolution === null) return;
    await api(`/api/admin/reports/${rep.id}/resolve`, {
      method: 'POST',
      body: { actionTaken, resolution },
    });
    showToast('Report updated');
    load();
  };

  const resolveDispute = async (ord, complete) => {
    await api(`/api/admin/orders/${ord.id}/resolve-dispute`, {
      method: 'POST',
      body: { complete },
    });
    showToast('Dispute resolved');
    load();
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="w-10 h-10 rounded-2xl bg-leaf text-white flex items-center justify-center">
            <ShieldCheck className="w-5 h-5" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold">Platform Administration</h1>
            <p className="text-xs text-bark">Moderation, trust & safety, disputes, and audit trail</p>
          </div>
        </div>

        <div className="flex gap-1.5 overflow-x-auto pb-1">
          {['overview', 'users', 'listings', 'reports', 'orders', 'audit'].map((k) => (
            <button
              key={k}
              type="button"
              onClick={() => setTab(k)}
              className={`px-3.5 py-2 rounded-xl text-xs font-bold capitalize ${
                tab === k ? 'bg-leaf text-white' : 'bg-white dark:bg-canopy-card border border-parchment'
              }`}
            >
              {k}
            </button>
          ))}
        </div>
      </div>

      {stats && (
        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
          {[
            ['Active Farmers', stats.totalFarmers],
            ['Active Buyers', stats.totalBuyers],
            ['Active Listings', `${stats.activeListings} / ${stats.totalListings}`],
            ['Requirements', stats.totalRequirements],
            ['Total Offers', stats.totalOffers],
            ['Total Orders', stats.totalOrders],
            ['Active Users (7d)', stats.activeUsers7d],
            ['Open Reports', stats.openReports],
            ['Reported Users', stats.reportedUsers],
            ['Reported Products', stats.reportedListings],
            ['Disputed Orders', stats.disputedOrders],
          ].map(([label, val]) => (
            <div key={label} className="card p-4">
              <span className="text-[11px] font-semibold text-bark dark:text-stone-400 block">{label}</span>
              <strong className="text-2xl font-extrabold mt-1 block">{val}</strong>
            </div>
          ))}
        </div>
      )}

      {tab === 'users' && (
        <div className="card overflow-x-auto">
          <table className="w-full text-xs sm:text-sm text-left">
            <thead className="bg-parchment/60 dark:bg-canopy-bg text-xs uppercase">
              <tr>
                <th className="p-3">Name</th>
                <th className="p-3">Role</th>
                <th className="p-3">District</th>
                <th className="p-3">Status</th>
                <th className="p-3">Action</th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className="border-t border-parchment dark:border-canopy-border">
                  <td className="p-3 font-semibold">{u.name}</td>
                  <td className="p-3">{u.role}</td>
                  <td className="p-3">{tDistrict(u.district)} · {u.city}</td>
                  <td className="p-3">{u.status}</td>
                  <td className="p-3">
                    {u.role !== 'ADMIN' && u.status === 'ACTIVE' && (
                      <button
                        type="button"
                        onClick={() => setUserStatus(u, 'SUSPENDED')}
                        className="text-xs font-bold text-chilli hover:underline"
                      >
                        Suspend
                      </button>
                    )}
                    {u.status === 'SUSPENDED' && (
                      <button
                        type="button"
                        onClick={() => setUserStatus(u, 'ACTIVE')}
                        className="text-xs font-bold text-leaf hover:underline"
                      >
                        Reactivate
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'listings' && (
        <div className="space-y-2.5">
          {listings.map((l) => (
            <div key={l.id} className="card p-4 flex flex-wrap items-center justify-between gap-3 text-sm">
              <div>
                <strong>{l.productName}</strong> · {l.availableQty} kg @ Rs. {l.pricePerKg}/kg · Farmer: {l.farmer?.name}
                <span className="ml-2">
                  <StatusBadge status={l.status} />
                </span>
              </div>
              {l.status !== 'REMOVED' && (
                <button
                  type="button"
                  onClick={() => removeListing(l)}
                  className="btn-danger !min-h-[34px] !px-3 !py-1 text-xs"
                >
                  <Trash2 className="w-3.5 h-3.5" /> Remove
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      {tab === 'reports' && (
        <div className="space-y-2.5">
          {reports.length === 0 ? (
            <div className="card p-8 text-center text-sm text-bark">No open reports!</div>
          ) : (
            reports.map((r) => (
              <div key={r.id} className="card p-4 flex flex-wrap items-center justify-between gap-3 text-sm">
                <div>
                  <span className="chip bg-chilli-soft text-chilli mr-2">{r.reason}</span>
                  <strong>
                    {r.targetListingTitle ? `Listing: ${r.targetListingTitle}` : `User: ${r.targetUserName}`}
                  </strong>
                  <p className="text-xs text-bark mt-1">
                    Reported by {r.reporterName}: {r.details || 'No extra details'}
                  </p>
                </div>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => resolveReport(r, true)}
                    className="btn-primary !min-h-[36px] !px-3 !py-1 text-xs"
                  >
                    Mark Resolved
                  </button>
                  <button
                    type="button"
                    onClick={() => resolveReport(r, false)}
                    className="btn-secondary !min-h-[36px] !px-3 !py-1 text-xs"
                  >
                    Dismiss
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      )}

      {tab === 'orders' && (
        <div className="space-y-2.5">
          {orders.map((o) => (
            <div key={o.id} className="card p-4 flex flex-wrap items-center justify-between gap-3 text-sm">
              <div>
                <span className="font-mono text-xs font-bold mr-2">{o.orderNo}</span>
                <strong>{o.productName}</strong> · {o.quantity} kg · Rs. {Number(o.totalAmount).toLocaleString()} ·{' '}
                {o.farmer?.name} → {o.buyer?.name}
                <span className="ml-2">
                  <StatusBadge status={o.status} />
                </span>
              </div>
              {o.status === 'DISPUTED' && (
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => resolveDispute(o, true)}
                    className="btn-primary !min-h-[36px] !px-3 !py-1 text-xs"
                  >
                    Complete Order
                  </button>
                  <button
                    type="button"
                    onClick={() => resolveDispute(o, false)}
                    className="btn-danger !min-h-[36px] !px-3 !py-1 text-xs"
                  >
                    Cancel & Restore Stock
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      {tab === 'audit' && (
        <div className="card overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead className="bg-parchment/60 dark:bg-canopy-bg uppercase">
              <tr>
                <th className="p-3">Time</th>
                <th className="p-3">Actor</th>
                <th className="p-3">Action</th>
                <th className="p-3">Target</th>
                <th className="p-3">Details</th>
              </tr>
            </thead>
            <tbody>
              {audit.map((a) => (
                <tr key={a.id} className="border-t border-parchment dark:border-canopy-border">
                  <td className="p-3">{new Date(a.createdAt).toLocaleString()}</td>
                  <td className="p-3">#{a.actorId ?? '-'}</td>
                  <td className="p-3 font-mono font-bold">{a.action}</td>
                  <td className="p-3">{a.targetType} #{a.targetId ?? '-'}</td>
                  <td className="p-3">{a.details || '-'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
