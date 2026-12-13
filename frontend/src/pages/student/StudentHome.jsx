import { Link } from 'react-router-dom';
import { get } from '../../api.js';
import { ScoreRing } from '../../components/MatchBadge.jsx';
import ShiftCard from '../../components/ShiftCard.jsx';
import { ApplicationActions } from '../../components/StudentActions.jsx';
import { Empty, ErrorBox, Spinner, Stars, useLoad } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';
import { fmtINR } from '../../utils.js';

export default function StudentHome() {
  const profile = useLoad(() => get('/api/student/profile'));
  const apps = useLoad(() => get('/api/student/applications'));
  const recs = useLoad(() => get('/api/student/recommended'));
  const avail = useLoad(() => get('/api/student/availability'));
  const earnings = useLoad(() => get('/api/student/earnings'));

  const reloadAll = () => {
    apps.reload(true);
    recs.reload(true);
    profile.reload(true);
    earnings.reload(true);
  };
  useLiveRefresh(reloadAll);

  const p = profile.data;
  const offers = (apps.data || []).filter((a) => a.status === 'OFFERED');
  const upcoming = (apps.data || [])
    .filter((a) => a.status === 'ACCEPTED' || a.status === 'CHECKED_IN')
    .sort((a, b) => new Date(a.shift.startAt) - new Date(b.shift.startAt));
  const pending = (apps.data || []).filter((a) => a.status === 'APPLIED').length;

  if (profile.loading && !p) return <Spinner />;

  return (
    <div className="stack-lg">
      <ErrorBox error={profile.error} onRetry={profile.reload} />
      {p && (
        <section className="hello card card-dark">
          <div>
            <p className="eyebrow">Good to see you</p>
            <h1>Hi {p.name.split(' ')[0]} 👋</h1>
            <div className="hello-stats">
              <span>
                <strong>{p.completedShifts}</strong> shifts done
              </span>
              <span>
                <Stars value={p.ratingAvg} count={p.ratingCount} />
              </span>
              {earnings.data && (
                <span>
                  <strong>{fmtINR(earnings.data.released)}</strong> earned
                </span>
              )}
              {pending > 0 && (
                <span>
                  <strong>{pending}</strong> applications pending
                </span>
              )}
            </div>
          </div>
          <Link to="/student/profile" className="hello-score" title="Your reliability score">
            <ScoreRing score={p.reliabilityScore} size={84} />
            <span className="small">Reliability</span>
          </Link>
        </section>
      )}

      {p && (p.homeLat == null || (avail.data && avail.data.length === 0)) && (
        <section className="setup card">
          <strong>Get better matches</strong>
          <ul>
            {p.homeLat == null && (
              <li>
                <Link to="/student/profile">Add your home location</Link> so we can show nearby shifts.
              </li>
            )}
            {avail.data && avail.data.length === 0 && (
              <li>
                <Link to="/student/availability">Add when you're free</Link> to get matched and receive offers.
              </li>
            )}
          </ul>
        </section>
      )}

      {offers.length > 0 && (
        <section className="stack">
          <h2>⚡ Shift offers for you</h2>
          {offers.map((a) => (
            <ShiftCard
              key={a.id}
              shift={{ ...a.shift, myStatus: a.status }}
              to={`/student/shifts/${a.shift.id}`}
              footer={<ApplicationActions app={a} onChange={reloadAll} />}
            />
          ))}
        </section>
      )}

      <section className="stack">
        <h2>Your next shifts</h2>
        {apps.loading && !apps.data ? (
          <Spinner />
        ) : upcoming.length === 0 ? (
          <Empty icon="📅" title="No booked shifts yet">
            Apply to a recommended shift below. You'll see it here once the business accepts you.
          </Empty>
        ) : (
          upcoming.map((a) => (
            <ShiftCard
              key={a.id}
              shift={{ ...a.shift, myStatus: a.status }}
              to={`/student/shifts/${a.shift.id}`}
              footer={<ApplicationActions app={a} onChange={reloadAll} />}
            />
          ))
        )}
      </section>

      <section className="stack">
        <div className="section-head">
          <h2>Recommended for you</h2>
          <Link to="/student/shifts">See all shifts →</Link>
        </div>
        <ErrorBox error={recs.error} onRetry={recs.reload} />
        {recs.loading && !recs.data ? (
          <Spinner />
        ) : recs.data?.length === 0 ? (
          <Empty icon="🔎" title="No new matches right now">
            Browse all shifts, or widen your travel distance in your profile.
          </Empty>
        ) : (
          <div className="grid-cards">
            {recs.data?.slice(0, 6).map((s) => (
              <ShiftCard key={s.id} shift={s} to={`/student/shifts/${s.id}`} />
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
