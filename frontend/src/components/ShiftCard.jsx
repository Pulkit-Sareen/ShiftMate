import { Link } from 'react-router-dom';
import { APP_STATUS, BUSINESS_TYPES, JOB_ROLES, SHIFT_STATUS, fmtINR, fmtRange, hoursBetween } from '../utils.js';
import { MatchBadge } from './MatchBadge.jsx';
import { Badge, StatusBadge } from './ui.jsx';

/**
 * A shift summary. If there is no footer, the whole card is a link;
 * with a footer (action buttons), only the title links to the details.
 */
export default function ShiftCard({ shift, to, showBusiness = true, showMatch = true, footer }) {
  const full = shift.filledCount >= shift.slots;
  const title = to && footer ? <Link to={to}>{shift.title}</Link> : shift.title;
  const content = (
    <>
      <div className="shift-card-top">
        <div className="shift-card-title">
          <span className="role-chip">{JOB_ROLES[shift.jobRole] || shift.jobRole}</span>
          <h3>{title}</h3>
          {showBusiness && (
            <p className="muted small">
              {shift.businessName} · {BUSINESS_TYPES[shift.businessType]}
              {shift.businessRatingCount > 0 && <> · ★ {shift.businessRating}</>}
            </p>
          )}
        </div>
        <div className="shift-card-pay">
          <strong>{fmtINR(shift.pay)}</strong>
          <span className="muted small">{hoursBetween(shift.startAt, shift.endAt)} h</span>
        </div>
      </div>
      <div className="shift-card-meta">
        <span>🕗 {fmtRange(shift.startAt, shift.endAt)}</span>
        {shift.match?.distanceKm != null && <span>📍 {shift.match.distanceKm} km away</span>}
        <span>
          👥 {shift.filledCount}/{shift.slots} booked
        </span>
      </div>
      <div className="shift-card-tags">
        {showMatch && <MatchBadge match={shift.match} />}
        {shift.myStatus && <StatusBadge map={APP_STATUS} value={shift.myStatus} />}
        {!shift.myStatus && shift.status !== 'OPEN' && <StatusBadge map={SHIFT_STATUS} value={shift.status} />}
        {shift.status === 'OPEN' && full && <Badge tone="gray">Full · waitlist</Badge>}
        {shift.instantBook && shift.status === 'OPEN' && !full && <Badge tone="violet">⚡ Instant book</Badge>}
      </div>
      {footer && <div className="shift-card-footer">{footer}</div>}
    </>
  );
  if (to && !footer) {
    return (
      <Link to={to} className="card shift-card shift-card-link">
        {content}
      </Link>
    );
  }
  return <div className="card shift-card">{content}</div>;
}
