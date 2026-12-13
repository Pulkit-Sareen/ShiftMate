import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { get, post } from '../../api.js';
import { MatchBreakdown, ScoreRing } from '../../components/MatchBadge.jsx';
import QrDisplay from '../../components/QrDisplay.jsx';
import RateModal from '../../components/RateModal.jsx';
import { Avatar, Badge, Button, ConfirmModal, Empty, ErrorBox, Spinner, StatusBadge, Stars, useAction, useLoad, useToast } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';
import { APP_STATUS, JOB_ROLES, PAYMENT_STATUS, SHIFT_STATUS, fmtINR, fmtRange, fmtTime, relative } from '../../utils.js';

function StudentRow({ app, children, showMatch }) {
  const [open, setOpen] = useState(false);
  const st = app.student;
  return (
    <div className="person">
      <div className="person-main">
        <Avatar name={st.name} />
        <div className="person-info">
          <div className="row wrap">
            <strong>{st.name}</strong>
            <StatusBadge map={APP_STATUS} value={app.status} />
            {app.lateCheckIn && <Badge tone="amber">Late</Badge>}
          </div>
          <span className="muted small">
            {st.college || 'Student'} · {st.completedShifts} shifts · <Stars value={st.ratingAvg} count={st.ratingCount} />
            {st.noShows > 0 && <span className="warn-text"> · {st.noShows} no-show{st.noShows > 1 ? 's' : ''}</span>}
          </span>
          {st.phone && (
            <a className="small" href={`tel:${st.phone}`}>
              📞 {st.phone}
            </a>
          )}
          {app.checkInAt && (
            <span className="small muted">
              In {fmtTime(app.checkInAt)}
              {app.checkOutAt && ` · Out ${fmtTime(app.checkOutAt)}`}
              {app.checkInDistanceM != null && ` · ${Math.round(app.checkInDistanceM)} m from venue`}
            </span>
          )}
          {app.paymentStatus && (
            <span className="small">
              Payment: <StatusBadge map={PAYMENT_STATUS} value={app.paymentStatus} />
            </span>
          )}
        </div>
        <div className="person-scores">
          <div className="center-col" title="Reliability score">
            <ScoreRing score={st.reliabilityScore} size={44} />
            <span className="tiny">reliability</span>
          </div>
          {showMatch && (
            <button className="center-col plain" onClick={() => setOpen((o) => !o)} title="Show match details">
              <ScoreRing score={app.match?.score ?? app.matchScore} size={44} />
              <span className="tiny">match ▾</span>
            </button>
          )}
        </div>
      </div>
      {open && app.match && <MatchBreakdown match={app.match} />}
      {children && <div className="person-actions">{children}</div>}
    </div>
  );
}

export default function ShiftManage() {
  const { id } = useParams();
  const detail = useLoad(() => get(`/api/business/shifts/${id}`), [id]);
  const [busy, run] = useAction();
  const toast = useToast();
  const [showQr, setShowQr] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [rating, setRating] = useState(null);
  useLiveRefresh(() => detail.reload(true));

  if (detail.loading && !detail.data) return <Spinner />;
  if (detail.error) return <ErrorBox error={detail.error} onRetry={detail.reload} />;
  const { shift: s, applications } = detail.data;

  const booked = applications.filter((a) => ['ACCEPTED', 'CHECKED_IN', 'COMPLETED', 'NO_SHOW'].includes(a.status));
  const offers = applications.filter((a) => a.status === 'OFFERED');
  const pending = applications.filter((a) => a.status === 'APPLIED');
  const others = applications.filter((a) => ['REJECTED', 'WITHDRAWN', 'CANCELLED', 'OFFER_DECLINED', 'OFFER_EXPIRED'].includes(a.status));
  const open = s.status === 'OPEN';
  const qrAvailable = (s.status === 'OPEN' || s.status === 'IN_PROGRESS') && new Date(s.startAt) - Date.now() < 60 * 60 * 1000;
  const checkedIn = booked.filter((a) => a.status === 'CHECKED_IN' || a.status === 'COMPLETED').length;

  const decide = async (appId, action) => {
    const res = await run(`${action}-${appId}`, () => post(`/api/business/applications/${appId}/${action}`), action === 'accept' ? 'Student booked' : 'Applicant declined');
    if (res) detail.reload(true);
  };

  const autoFill = async () => {
    const res = await run('autofill', () => post(`/api/business/shifts/${s.id}/autofill`));
    if (res) {
      detail.setData(res.detail);
      toast(res.booked > 0 ? `Booked ${res.booked} best-matching student${res.booked > 1 ? 's' : ''}` : 'No eligible applicants to book right now', res.booked > 0 ? 'success' : 'info');
    }
  };

  return (
    <div className="stack-lg detail">
      <Link to="/business" className="back">
        ← All shifts
      </Link>

      <section className="card detail-head">
        <div className="detail-title">
          <span className="role-chip">{JOB_ROLES[s.jobRole]}</span>
          <h1>{s.title}</h1>
          <p className="muted">
            {fmtRange(s.startAt, s.endAt)} · starts {relative(s.startAt)}
          </p>
          <div className="row wrap">
            <StatusBadge map={SHIFT_STATUS} value={s.status} />
            {s.instantBook && <Badge tone="violet">⚡ Instant book</Badge>}
            {s.autoReplace && <Badge tone="gray">🔁 Auto-replace</Badge>}
            {s.minReliability > 0 && <Badge tone="blue">Reliability {s.minReliability}+</Badge>}
          </div>
        </div>
        <div className="detail-pay">
          <strong>{fmtINR(s.pay)}</strong>
          <span className="muted small">per student</span>
        </div>
      </section>

      <section className="card stack">
        <div className="row-between wrap">
          <div>
            <strong>
              {s.filledCount} of {s.slots} booked
            </strong>
            {booked.length > 0 && (s.status === 'IN_PROGRESS' || qrAvailable) && (
              <span className="muted small"> · {checkedIn} checked in</span>
            )}
          </div>
          <div className="row wrap">
            {(s.status === 'OPEN' || s.status === 'IN_PROGRESS') && (
              <Button variant="secondary" onClick={() => setShowQr(true)} disabled={!qrAvailable} title={qrAvailable ? '' : 'Available 1 hour before the start'}>
                📱 Show check-in QR
              </Button>
            )}
            {open && pending.length > 0 && s.filledCount < s.slots && (
              <Button busy={busy === 'autofill'} onClick={autoFill}>
                ✨ Auto-fill best matches
              </Button>
            )}
            {open && (
              <Button variant="ghost" onClick={() => setConfirmCancel(true)}>
                Cancel shift
              </Button>
            )}
          </div>
        </div>
        <div className="progress">
          <span style={{ width: `${(s.filledCount / s.slots) * 100}%` }} />
        </div>
        {!qrAvailable && open && <p className="muted small">The check-in QR becomes available 1 hour before the shift starts.</p>}
      </section>

      <section className="stack">
        <h2>Booked team</h2>
        {booked.length === 0 ? (
          <Empty icon="👥" title="No one booked yet">
            {pending.length > 0 ? 'Accept applicants below, or tap Auto-fill.' : 'Matched students have been notified. Applicants will appear here.'}
          </Empty>
        ) : (
          <div className="card list">
            {booked.map((a) => (
              <StudentRow key={a.id} app={a}>
                {a.status === 'COMPLETED' &&
                  (a.ratedByMe ? (
                    <span className="muted small">✓ Rated</span>
                  ) : (
                    <Button size="sm" variant="secondary" onClick={() => setRating(a)}>
                      ★ Rate {a.student.name.split(' ')[0]}
                    </Button>
                  ))}
                {a.paymentStatus === 'PENDING' && (
                  <Link to="/business/payments" className="btn btn-sm btn-ghost">
                    Pay {fmtINR(s.pay)}
                  </Link>
                )}
              </StudentRow>
            ))}
          </div>
        )}
      </section>

      {offers.length > 0 && (
        <section className="stack">
          <h2>🔁 Replacement offers sent</h2>
          <div className="card list">
            {offers.map((a) => (
              <StudentRow key={a.id} app={a}>
                <span className="muted small">Offer expires {relative(a.offerExpiresAt)}</span>
              </StudentRow>
            ))}
          </div>
        </section>
      )}

      <section className="stack">
        <h2>Applicants {pending.length > 0 && <span className="tab-count">{pending.length}</span>}</h2>
        {pending.length === 0 ? (
          <p className="muted">No pending applicants.</p>
        ) : (
          <div className="card list">
            {pending.map((a) => (
              <StudentRow key={a.id} app={a} showMatch>
                {open && (
                  <>
                    <Button size="sm" variant="ghost" busy={busy === `reject-${a.id}`} onClick={() => decide(a.id, 'reject')}>
                      Decline
                    </Button>
                    <Button size="sm" busy={busy === `accept-${a.id}`} disabled={s.filledCount >= s.slots} onClick={() => decide(a.id, 'accept')}>
                      Accept
                    </Button>
                  </>
                )}
              </StudentRow>
            ))}
          </div>
        )}
      </section>

      {others.length > 0 && (
        <details className="card">
          <summary>History ({others.length})</summary>
          <div className="list">
            {others.map((a) => (
              <StudentRow key={a.id} app={a} />
            ))}
          </div>
        </details>
      )}

      {showQr && <QrDisplay shiftId={s.id} title={`${s.title} · ${s.businessName}`} onClose={() => setShowQr(false)} />}
      {rating && (
        <RateModal applicationId={rating.id} name={rating.student.name} onClose={() => setRating(null)} onDone={() => detail.reload(true)} />
      )}
      {confirmCancel && (
        <ConfirmModal
          title="Cancel this shift?"
          tone="danger"
          confirmLabel="Cancel shift"
          busy={busy === 'cancel'}
          onClose={() => setConfirmCancel(false)}
          onConfirm={async () => {
            const res = await run('cancel', () => post(`/api/business/shifts/${s.id}/cancel`), 'Shift cancelled');
            setConfirmCancel(false);
            if (res) detail.reload(true);
          }}
        >
          <p>All booked students and applicants will be notified. Any payments you made will be refunded.</p>
        </ConfirmModal>
      )}
    </div>
  );
}
