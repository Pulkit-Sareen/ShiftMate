import { useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { get, post } from '../api.js';
import { Empty, ErrorBox, Spinner, useLoad } from '../components/ui.jsx';
import { useLiveRefresh } from '../live.js';
import { relative } from '../utils.js';

const ICONS = {
  WELCOME: '👋',
  NEW_MATCH: '🎯',
  APPLICATION_RECEIVED: '📝',
  ACCEPTED: '✅',
  REJECTED: '🙁',
  OFFER: '⚡',
  OFFER_TAKEN: '🔁',
  CANCELLED_BY_STUDENT: '⚠️',
  SHIFT_CANCELLED: '❌',
  REMINDER: '⏰',
  CHECKED_IN: '📍',
  CHECKED_OUT: '🏁',
  NO_SHOW: '🚫',
  PAYMENT: '💸',
  RATING: '⭐',
  SOS: '🆘',
  ACCOUNT: '🔔',
};

export default function Notifications() {
  const navigate = useNavigate();
  const list = useLoad(() => get('/api/notifications'));
  useLiveRefresh(() => list.reload(true));

  // Opening this page marks everything as read
  useEffect(() => {
    post('/api/notifications/read-all').catch(() => {});
  }, []);

  return (
    <div className="stack-lg">
      <h1>Notifications</h1>
      <ErrorBox error={list.error} onRetry={list.reload} />
      {list.loading && !list.data ? (
        <Spinner />
      ) : list.data?.length === 0 ? (
        <Empty icon="🔔" title="You're all caught up" />
      ) : (
        <div className="card list">
          {list.data?.map((n) => (
            <button key={n.id} className={`notif ${n.seen ? '' : 'notif-new'}`} onClick={() => n.link && navigate(n.link)}>
              <span className="notif-icon">{ICONS[n.type] || '🔔'}</span>
              <span className="notif-body">
                <strong>{n.title}</strong>
                <span className="small">{n.message}</span>
                <span className="tiny muted">{relative(n.createdAt)}</span>
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
