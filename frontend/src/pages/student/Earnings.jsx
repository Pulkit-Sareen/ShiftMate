import { get } from '../../api.js';
import { Empty, ErrorBox, Spinner, Stat, StatusBadge, useLoad } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';
import { PAYMENT_STATUS, fmtDay, fmtINR } from '../../utils.js';

export default function Earnings() {
  const earnings = useLoad(() => get('/api/student/earnings'));
  useLiveRefresh(() => earnings.reload(true));
  const e = earnings.data;

  return (
    <div className="stack-lg">
      <h1>Earnings</h1>
      <ErrorBox error={earnings.error} onRetry={earnings.reload} />
      {!e ? (
        <Spinner />
      ) : (
        <>
          <div className="stats-row">
            <Stat label="Paid out" value={fmtINR(e.released)} tone="green" />
            <Stat label="Upcoming" value={fmtINR(e.upcoming)} sub="Released after you check out" />
          </div>
          {e.payments.length === 0 ? (
            <Empty icon="💸" title="No payments yet">
              Your pay appears here as soon as you're booked for a shift.
            </Empty>
          ) : (
            <div className="list card">
              {e.payments.map((p) => (
                <div className="list-row" key={p.id}>
                  <div>
                    <strong>{p.shiftTitle}</strong>
                    <div className="muted small">
                      {p.businessName} · {fmtDay(p.shiftStartAt)}
                    </div>
                  </div>
                  <div className="right">
                    <strong>{fmtINR(p.amount)}</strong>
                    <div>
                      <StatusBadge map={PAYMENT_STATUS} value={p.status} />
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
          <p className="muted small">
            "Secured" means the business has paid and ShiftMate is holding the money until you finish the shift.
          </p>
        </>
      )}
    </div>
  );
}
