import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Ban, MessageSquare, Send } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useI18n } from '../i18n/I18nContext';
import { api } from '../api/client';

export default function ChatPage() {
  const { id } = useParams();
  const { user, showToast } = useAuth();
  const { tDistrict, tError } = useI18n();
  const navigate = useNavigate();

  const [conversations, setConversations] = useState([]);
  const [active, setActive] = useState(null);
  const [messages, setMessages] = useState([]);
  const [body, setBody] = useState('');

  const loadList = useCallback(() => {
    api('/api/conversations').then((list) => setConversations(list || [])).catch(() => {});
  }, []);

  const loadThread = useCallback(
    (convId) => {
      if (!convId) return;
      Promise.all([api(`/api/conversations/${convId}`), api(`/api/conversations/${convId}/messages`)])
        .then(([conv, msgs]) => {
          setActive(conv);
          setMessages(msgs || []);
          loadList();
        })
        .catch(() => navigate('/chat'));
    },
    [navigate, loadList]
  );

  useEffect(() => {
    loadList();
  }, [loadList]);

  useEffect(() => {
    if (id) loadThread(id);
    else setActive(null);
  }, [id, loadThread]);

  useEffect(() => {
    if (!id) return;
    const timer = setInterval(() => loadThread(id), 8000);
    return () => clearInterval(timer);
  }, [id, loadThread]);

  const send = async (e) => {
    e.preventDefault();
    if (!body.trim() || !active) return;
    try {
      const m = await api(`/api/conversations/${active.id}/messages`, {
        method: 'POST',
        body: { body: body.trim() },
      });
      setMessages((prev) => [...prev, m]);
      setBody('');
      loadList();
    } catch (err) {
      showToast(tError(err), 'error');
    }
  };

  const blockOther = async () => {
    if (!active?.other || !window.confirm(`Block ${active.other.name}?`)) return;
    await api(`/api/users/${active.other.id}/block`, { method: 'POST' });
    showToast(`${active.other.name} blocked`);
    navigate('/chat');
  };

  const presets = [
    'Could you share additional close-up photos of the current batch?',
    'Can we inspect a sample before loading?',
    'What date & time works for collection?',
  ];

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-6">
      <div className="grid md:grid-cols-12 gap-4 min-h-[70vh]">
        {/* Conversation List */}
        <div className={`md:col-span-4 card p-3 space-y-2 ${id ? 'hidden md:block' : ''}`}>
          <h2 className="font-extrabold text-lg px-2 py-1 flex items-center gap-2">
            <MessageSquare className="w-5 h-5 text-leaf" /> Direct Inquiries
          </h2>
          {conversations.length === 0 ? (
            <p className="text-xs text-bark dark:text-stone-400 p-4 text-center">
              No messages yet. Ask a farmer about a harvest listing or message a nearby buyer!
            </p>
          ) : (
            conversations.map((c) => (
              <Link
                key={c.id}
                to={`/chat/${c.id}`}
                className={`block p-3 rounded-xl transition ${
                  Number(id) === c.id
                    ? 'bg-leaf text-white'
                    : 'hover:bg-parchment/70 dark:hover:bg-canopy-border/50'
                }`}
              >
                <div className="flex items-center justify-between gap-2">
                  <strong className="text-sm truncate">{c.other?.name}</strong>
                  {c.unread > 0 && (
                    <span className="px-2 py-0.5 rounded-full bg-chilli text-white text-[10px] font-bold">
                      {c.unread}
                    </span>
                  )}
                </div>
                {c.subject && (
                  <span className="text-[11px] opacity-80 block truncate">Re: {c.subject}</span>
                )}
                <p className="text-xs opacity-75 truncate mt-0.5">{c.lastMessage}</p>
              </Link>
            ))
          )}
        </div>

        {/* Thread View */}
        <div className={`md:col-span-8 card flex flex-col ${!id ? 'hidden md:flex' : ''}`}>
          {!active ? (
            <div className="flex-1 flex items-center justify-center text-sm text-bark dark:text-stone-400 p-8">
              Select a conversation to discuss price, quantity, quality samples, or pickup dates.
            </div>
          ) : (
            <>
              <div className="p-4 border-b border-parchment dark:border-canopy-border flex items-center justify-between gap-2">
                <div>
                  <Link to="/chat" className="md:hidden text-xs text-leaf font-bold mr-2">
                    ← Back
                  </Link>
                  <Link to={`/users/${active.other?.id}`} className="font-bold hover:text-leaf">
                    {active.other?.name}
                  </Link>
                  <span className="block text-xs text-bark dark:text-stone-400">
                    {tDistrict(active.other?.district)} · {active.other?.city}
                    {active.subject ? ` · ${active.subject}` : ''}
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  {active.listingId && (
                    <Link to={`/market/${active.listingId}`} className="btn-secondary !min-h-[34px] !px-3 !py-1 text-xs">
                      View Listing
                    </Link>
                  )}
                  <button
                    type="button"
                    onClick={blockOther}
                    title="Block user"
                    className="p-2 rounded-xl text-chilli hover:bg-chilli-soft"
                  >
                    <Ban className="w-4 h-4" />
                  </button>
                </div>
              </div>

              <div className="flex-1 p-4 space-y-2.5 overflow-y-auto max-h-[52vh]">
                {messages.map((m) => {
                  const mine = m.senderId === user?.id;
                  return (
                    <div key={m.id} className={`flex ${mine ? 'justify-end' : 'justify-start'}`}>
                      <div
                        className={`max-w-[80%] px-4 py-2.5 rounded-2xl text-sm ${
                          mine
                            ? 'bg-leaf text-white rounded-br-sm'
                            : 'bg-parchment/80 dark:bg-canopy-bg text-soil dark:text-stone-100 rounded-bl-sm'
                        }`}
                      >
                        <p className="whitespace-pre-line">{m.body}</p>
                        <span className="block text-[10px] opacity-70 mt-1">
                          {new Date(m.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                        </span>
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="px-4 pt-2 flex gap-1.5 overflow-x-auto">
                {presets.map((p) => (
                  <button
                    key={p}
                    type="button"
                    onClick={() => setBody(p)}
                    className="shrink-0 px-2.5 py-1 rounded-full bg-parchment/70 dark:bg-canopy-bg text-[11px] font-medium hover:bg-parchment"
                  >
                    {p}
                  </button>
                ))}
              </div>

              <form onSubmit={send} className="p-3 flex gap-2">
                <input
                  type="text"
                  value={body}
                  onChange={(e) => setBody(e.target.value)}
                  placeholder="Write a message..."
                  className="field flex-1"
                />
                <button type="submit" className="btn-primary !px-4">
                  <Send className="w-4 h-4" />
                </button>
              </form>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
