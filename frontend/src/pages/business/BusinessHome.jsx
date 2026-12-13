import { useState } from 'react';
import { Link } from 'react-router-dom';
import { get } from '../../api.js';
import { useAuth } from '../../auth.jsx';
import ShiftCard from '../../components/ShiftCard.jsx';
import { Empty, ErrorBox, Spinner, Stars, Stat, useLoad } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';

export default function BusinessHome() {
  const { me } = useAuth();
  const shifts = useLoad(() => get('/api/business/shifts'));
  const profile = useLoad(() => get('/api/business/profile'));
  const [tab, setTab] = useState('upcoming');
  useLiveRefresh(() => {
    shifts.reload(true);
    profile.reload(true);
  });

  const b = profile.data || me?.business;
  const all = shifts.data || [];
  const upcoming = all
    .filter((s) => s.status === 'OPEN' || s.status === 'IN_PROGRESS')
    .sort((a, c) => new Date(a.startAt) - new Date(c.startAt));
  const past = all.filter((s) => s.status === 'COMPLETED' || s.status === 'CANCELLED');
  const openSlots = upcoming.reduce((n, s) => n + Math.max(0, s.slots - s.filledCount), 0);
  const list = tab === 'upcoming' ? upcoming : past;

  return (
    <div className="stack-lg">
      {b && !b.verified && (
        <div className="banner banner-amber">
          <strong>⏳ Waiting for verification.</strong> Our team checks every business before it can post shifts. This usually
          takes a few hours.
        </div>
      )}

      <section className="hello card card-dark">
        <div>
          <p className="eyebrow">{b?.businessName}</p>
          <h1>Your shifts</h1>
          <div className="hello-stats">
            <Stars value={b?.ratingAvg || 0} count={b?.ratingCount || 0} />
          </div>
        </div>
        <Link to="/business/shifts/new" className="btn btn-primary btn-lg">
          + Post a shift
        </Link>
      </section>

      <div className="stats-row">
        <Stat label="Upcoming shifts" value={upcoming.length} />
        <Stat label="Open slots" value={openSlots} tone={openSlots ? 'amber' : 'green'} />
        <Stat label="Completed" value={all.filter((s) => s.status === 'COMPLETED').length} />
      </div>

      <div className="tabs">
        <button className={tab === 'upcoming' ? 'active' : ''} onClick={() => setTab('upcoming')}>
          Upcoming <span className="tab-count">{upcoming.length}</span>
        </button>
        <button className={tab === 'past' ? 'active' : ''} onClick={() => setTab('past')}>
          Past <span className="tab-count">{past.length}</span>
        </button>
      </div>

      <ErrorBox error={shifts.error} onRetry={shifts.reload} />
      {shifts.loading && !shifts.data ? (
        <Spinner />
      ) : list.length === 0 ? (
        <Empty icon="📋" title={tab === 'upcoming' ? 'No upcoming shifts' : 'No past shifts yet'}>
          {tab === 'upcoming' && 'Post a shift and matched students will be notified straight away.'}
        </Empty>
      ) : (
        <div className="grid-cards">
          {list.map((s) => (
            <ShiftCard key={s.id} shift={s} to={`/business/shifts/${s.id}`} showBusiness={false} showMatch={false} />
          ))}
        </div>
      )}
    </div>
  );
}
