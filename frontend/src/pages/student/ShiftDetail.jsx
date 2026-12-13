import { Link, useParams } from 'react-router-dom';
import { get, post } from '../../api.js';
import { MatchBreakdown, ScoreRing } from '../../components/MatchBadge.jsx';
import { VenueMap } from '../../components/MapView.jsx';
import { ApplicationActions } from '../../components/StudentActions.jsx';
import { Badge, Button, ErrorBox, Spinner, StatusBadge, Stars, useAction, useLoad, useToast } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';
import { APP_STATUS, BUSINESS_TYPES, JOB_ROLES, SHIFT_STATUS, fmtINR, fmtRange, hoursBetween, relative } from '../../utils.js';

const CAN_APPLY = [undefined, null, 'WITHDRAWN', 'OFFER_DECLINED', 'OFFER_EXPIRED'];

export default function ShiftDetail() {
  const { id } = useParams();
  const shift = useLoad(() => get(`/api/student/shifts/${id}`), [id]);
  const apps = useLoad(() => get('/api/student/applications'), [id]);
  const [busy, run] = useAction();
  const toast = useToast();

  const reload = () => {
    shift.reload(true);
    apps.reload(true);
  };
  useLiveRefresh(reload);

  if (shift.loading && !shift.data) return <Spinner />;
  if (shift.error) return <ErrorBox error={shift.error} onRetry={shift.reload} />;
  const s = shift.data;
  const mine = (apps.data || []).find((a) => a.shift.id === s.id);
  const open = s.status === 'OPEN' && new Date(s.startAt) > new Date();
  const full = s.filledCount >= s.slots;

  const apply = async () => {
    const res = await run('apply', () => post(`/api/student/shifts/${s.id}/apply`));
    if (res) {
      reload();
      if (res.status === 'ACCEPTED') toast("You're confirmed for this shift (instant booking).", 'success', '⚡ Booked!');
      else toast('We will notify you when the business decides.', 'success', 'Application sent');
    }
  };

  return (
    <div className="stack-lg detail">
      <Link to="/student/shifts" className="back">
        ← All shifts
      </Link>
      <section className="card detail-head">
        <div className="detail-title">
          <span className="role-chip">{JOB_ROLES[s.jobRole]}</span>
          <h1>{s.title}</h1>
          <p className="muted">
            {s.businessName} · {BUSINESS_TYPES[s.businessType]} {s.businessVerified && <Badge tone="blue">✓ Verified</Badge>}
          </p>
          <Stars value={s.businessRating} count={s.businessRatingCount} />
        </div>
        <div className="detail-pay">
          <strong>{fmtINR(s.pay)}</strong>
          <span className="muted small">for {hoursBetween(s.startAt, s.endAt)} hours</span>
        </div>
      </section>

      <div className="detail-grid">
        <div className="stack">
          <section className="card stack">
            <div className="info-row">
              <span>🕗</span>
              <div>
                <strong>{fmtRange(s.startAt, s.endAt)}</strong>
                <span className="muted small"> · starts {relative(s.startAt)}</span>
              </div>
            </div>
            <div className="info-row">
              <span>📍</span>
              <div>
                <strong>{s.address}</strong>
                {s.match?.distanceKm != null && <span className="muted small"> · {s.match.distanceKm} km from home</span>}
              </div>
            </div>
            <div className="info-row">
              <span>👥</span>
              <div>
                {s.filledCount} of {s.slots} students booked
                {s.minReliability > 0 && <span className="muted small"> · needs reliability {s.minReliability}+</span>}
              </div>
            </div>
            <div className="row wrap">
              {s.status !== 'OPEN' && <StatusBadge map={SHIFT_STATUS} value={s.status} />}
              {mine && <StatusBadge map={APP_STATUS} value={mine.status} />}
              {s.instantBook && <Badge tone="violet">⚡ Instant book for strong matches</Badge>}
              {s.autoReplace && <Badge tone="gray">🔁 Auto-replacement on</Badge>}
            </div>
            {s.description && <p className="pre-line">{s.description}</p>}
          </section>
          <VenueMap lat={s.lat} lng={s.lng} radius={300} />
        </div>

        <aside className="stack">
          {s.match && (
            <section className="card stack">
              <div className="row">
                <ScoreRing score={s.match.score} size={60} />
                <div>
                  <strong>{s.match.eligible ? 'Your match' : "You can't take this shift"}</strong>
                  <p className="muted small">Based on your availability, distance, reliability and roles.</p>
                </div>
              </div>
              <MatchBreakdown match={s.match} />
            </section>
          )}

          <section className="card stack">
            {mine && !CAN_APPLY.includes(mine.status) ? (
              <>
                <strong>Your booking</strong>
                <ApplicationActions app={mine} onChange={reload} />
                {mine.status === 'REJECTED' && <p className="muted small">The business picked other students this time.</p>}
                {mine.status === 'NO_SHOW' && <p className="warn-text">You didn't check in for this shift.</p>}
              </>
            ) : open ? (
              <>
                <Button className="btn-block" busy={busy === 'apply'} disabled={s.match && !s.match.eligible} onClick={apply}>
                  {full ? 'Join the waitlist' : s.instantBook ? '⚡ Book this shift' : 'Apply for this shift'}
                </Button>
                <p className="muted small">
                  {full
                    ? "It's full, but if someone cancels you'll get the first offer."
                    : s.instantBook
                      ? 'Strong matches are confirmed instantly.'
                      : 'The business reviews applicants and confirms the team.'}
                </p>
                {s.match && !s.match.eligible && (
                  <p className="muted small">
                    Fix it by updating your <Link to="/student/availability">availability</Link> or{' '}
                    <Link to="/student/profile">travel distance</Link>.
                  </p>
                )}
              </>
            ) : (
              <p className="muted">This shift is no longer taking applications.</p>
            )}
          </section>
        </aside>
      </div>
    </div>
  );
}
