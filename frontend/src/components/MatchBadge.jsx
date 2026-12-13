import { scoreTone } from '../utils.js';

/** Circular score (0-100) used for match % and reliability. */
export function ScoreRing({ score, size = 52, label }) {
  const tone = scoreTone(score);
  return (
    <div
      className={`ring ring-${tone}`}
      style={{ width: size, height: size, '--pct': `${Math.max(0, Math.min(100, score))}%` }}
      title={label ? `${label}: ${score}` : undefined}
    >
      <span style={{ fontSize: size * 0.3 }}>{score}</span>
    </div>
  );
}

export function MatchBadge({ match }) {
  if (!match) return null;
  return (
    <span className={`match-badge match-${match.eligible ? scoreTone(match.score) : 'off'}`}>
      {match.eligible ? `${match.score}% match` : 'Not eligible'}
    </span>
  );
}

const PARTS = [
  ['availability', 'Availability', 'How much of the shift is inside your free time'],
  ['distanceScore', 'Distance', 'Closer venues score higher'],
  ['reliability', 'Reliability', 'Your reliability score'],
  ['roleFit', 'Role fit', 'Is this one of your preferred roles?'],
];

/** Explains a match score with four small bars. */
export function MatchBreakdown({ match }) {
  if (!match) return null;
  return (
    <div className="breakdown">
      {PARTS.map(([key, label, hint]) => {
        const v = Math.round((match[key] ?? 0) * 100);
        return (
          <div className="breakdown-row" key={key} title={hint}>
            <span className="breakdown-label">{label}</span>
            <span className="bar">
              <span className={`bar-fill bar-${scoreTone(v)}`} style={{ width: `${v}%` }} />
            </span>
            <span className="breakdown-value">
              {key === 'distanceScore' && match.distanceKm != null ? `${match.distanceKm} km` : `${v}%`}
            </span>
          </div>
        );
      })}
      {!match.eligible && match.reason && <p className="warn-text">⚠ {match.reason}</p>}
    </div>
  );
}
