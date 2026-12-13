import { useState } from 'react';
import { Link } from 'react-router-dom';
import { get, post } from '../../api.js';
import QrScanner from '../../components/QrScanner.jsx';
import { SosButton } from '../../components/StudentActions.jsx';
import { Button, Empty, Field, Spinner, useLoad } from '../../components/ui.jsx';
import { fmtINR, fmtRange, fmtTime, getPosition } from '../../utils.js';

export default function CheckIn() {
  const apps = useLoad(() => get('/api/student/applications'));
  const [mode, setMode] = useState('scan');
  const [scanKey, setScanKey] = useState(0);
  const [status, setStatus] = useState(null); // { kind: 'working' | 'error' | 'done', text, app }
  const [code, setCode] = useState('');
  const [selected, setSelected] = useState('');

  const bookings = (apps.data || [])
    .filter((a) => a.status === 'ACCEPTED' || a.status === 'CHECKED_IN')
    .sort((a, b) => new Date(a.shift.startAt) - new Date(b.shift.startAt));
  const active = bookings.find((a) => a.status === 'CHECKED_IN');

  const submit = async (payload) => {
    setStatus({ kind: 'working', text: 'Getting your location…' });
    try {
      const pos = await getPosition();
      setStatus({ kind: 'working', text: 'Verifying…' });
      const app = await post('/api/student/checkin', { ...payload, lat: pos.lat, lng: pos.lng, accuracy: pos.accuracy });
      setStatus({ kind: 'done', app });
      apps.reload(true);
    } catch (e) {
      setStatus({ kind: 'error', text: e.message });
    }
  };

  const retry = () => {
    setStatus(null);
    setScanKey((k) => k + 1);
  };

  if (apps.loading && !apps.data) return <Spinner />;

  if (status?.kind === 'done') {
    const a = status.app;
    const out = a.status === 'COMPLETED';
    return (
      <div className="stack-lg center-col">
        <div className="big-check">{out ? '🎉' : '✅'}</div>
        <h1>{out ? 'Checked out!' : "You're checked in"}</h1>
        <p className="muted">
          {a.shift.title} · {a.shift.businessName}
          <br />
          {out ? `Finished at ${fmtTime(a.checkOutAt)}` : `Checked in at ${fmtTime(a.checkInAt)}`}
          {a.lateCheckIn && !out && ' (late)'}
        </p>
        {out ? (
          <p className="success-box">
            {a.paymentStatus === 'RELEASED'
              ? `${fmtINR(a.shift.pay)} has been released to you.`
              : 'Your pay will be released as soon as the business completes the payment.'}
          </p>
        ) : (
          <p className="note">Scan the same QR code again when you finish to check out.</p>
        )}
        <div className="row">
          <Link to="/student/my-shifts" className="btn btn-secondary">
            My shifts
          </Link>
          {!out && <SosButton applicationId={a.id} />}
        </div>
      </div>
    );
  }

  if (bookings.length === 0) {
    return (
      <Empty icon="📷" title="No shifts to check in to">
        Once you're booked for a shift, open this page at the venue and scan the QR code shown by the manager.
      </Empty>
    );
  }

  return (
    <div className="stack-lg">
      <div>
        <h1>{active ? 'Check out' : 'Check in'}</h1>
        <p className="muted">
          {active
            ? `You're checked in to ${active.shift.title}. Scan the code again when you finish.`
            : 'Scan the live QR code at the venue. We also check that you are at the venue.'}
        </p>
      </div>

      <div className="segmented segmented-sm">
        <button className={mode === 'scan' ? 'active' : ''} onClick={() => setMode('scan')}>
          📷 Scan QR
        </button>
        <button className={mode === 'code' ? 'active' : ''} onClick={() => setMode('code')}>
          🔢 Enter code
        </button>
      </div>

      {status?.kind === 'working' && <Spinner label={status.text} />}
      {status?.kind === 'error' && (
        <div className="error-box">
          <span>{status.text}</span>
          <button className="link" onClick={retry}>
            Try again
          </button>
        </div>
      )}

      {mode === 'scan' && !status && (
        <div className="card">
          <QrScanner key={scanKey} onScan={(token) => submit({ token })} />
        </div>
      )}

      {mode === 'code' && status?.kind !== 'working' && (
        <section className="card stack">
          <Field label="Which shift?">
            <select value={selected || bookings[0].id} onChange={(e) => setSelected(e.target.value)}>
              {bookings.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.shift.title} · {fmtRange(a.shift.startAt, a.shift.endAt)}
                </option>
              ))}
            </select>
          </Field>
          <Field label="6-digit code shown under the QR">
            <input
              inputMode="numeric"
              pattern="\d{6}"
              maxLength={6}
              className="code-input"
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))}
              placeholder="000000"
            />
          </Field>
          <Button
            disabled={code.length !== 6}
            onClick={() => submit({ code, applicationId: Number(selected || bookings[0].id) })}
          >
            Submit code
          </Button>
        </section>
      )}

      {active && (
        <div className="row-between card">
          <span className="small">Feeling unsafe during your shift?</span>
          <SosButton applicationId={active.id} />
        </div>
      )}
    </div>
  );
}
