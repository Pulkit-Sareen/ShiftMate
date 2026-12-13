import { useState } from 'react';
import { Link } from 'react-router-dom';
import { post } from '../api.js';
import { getPosition } from '../utils.js';
import RateModal from './RateModal.jsx';
import { Button, ConfirmModal, Countdown, Field, Modal, useAction, useToast } from './ui.jsx';

/** The buttons a student sees for one of their applications / bookings. */
export function ApplicationActions({ app, onChange, compact }) {
  const [busy, run] = useAction();
  const toast = useToast();
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [rating, setRating] = useState(false);
  const shift = app.shift;
  const hoursToStart = (new Date(shift.startAt) - Date.now()) / 36e5;

  const act = async (key, path, body, message) => {
    const res = await run(key, () => post(path, body), message);
    if (res !== undefined) onChange?.(res);
    return res;
  };

  switch (app.status) {
    case 'APPLIED':
      return (
        <div className="actions">
          <span className="muted small">Waiting for {shift.businessName} to choose</span>
          <Button variant="ghost" size="sm" busy={busy === 'withdraw'} onClick={() => act('withdraw', `/api/student/applications/${app.id}/withdraw`, undefined, 'Application withdrawn')}>
            Withdraw
          </Button>
        </div>
      );
    case 'OFFERED':
      return (
        <div className="actions actions-offer">
          <span className="small">
            ⚡ Offer expires in <Countdown to={app.offerExpiresAt} onDone={() => onChange?.()} />
          </span>
          <div className="row">
            <Button variant="ghost" size="sm" busy={busy === 'decline'} onClick={() => act('decline', `/api/student/applications/${app.id}/offer`, { accept: false }, 'Offer declined')}>
              Decline
            </Button>
            <Button
              size="sm"
              busy={busy === 'accept'}
              onClick={async () => {
                const res = await act('accept', `/api/student/applications/${app.id}/offer`, { accept: true });
                if (res?.status === 'ACCEPTED') toast("You're booked! See you there.", 'success');
                else if (res) toast('Sorry, this offer is no longer available', 'error');
              }}
            >
              Accept shift
            </Button>
          </div>
        </div>
      );
    case 'ACCEPTED':
      return (
        <div className="actions">
          {hoursToStart < 1 ? (
            <Link to="/student/checkin" className="btn btn-primary btn-sm">
              📷 Check in
            </Link>
          ) : (
            <span className="muted small">Check-in opens 1 hour before the start</span>
          )}
          {hoursToStart > 0 && (
            <Button variant="ghost" size="sm" onClick={() => setConfirmCancel(true)}>
              Cancel booking
            </Button>
          )}
          {confirmCancel && (
            <ConfirmModal
              title="Cancel this booking?"
              confirmLabel="Yes, cancel"
              tone="danger"
              busy={busy === 'cancel'}
              onClose={() => setConfirmCancel(false)}
              onConfirm={async () => {
                await act('cancel', `/api/student/applications/${app.id}/cancel`, undefined, 'Booking cancelled');
                setConfirmCancel(false);
              }}
            >
              {hoursToStart < 24 ? (
                <p className="warn-text">
                  ⚠ The shift starts in less than 24 hours. Cancelling now will lower your reliability score.
                </p>
              ) : (
                <p>You can cancel without penalty because the shift is more than 24 hours away.</p>
              )}
              <p className="muted small">We'll offer your slot to another student automatically.</p>
            </ConfirmModal>
          )}
        </div>
      );
    case 'CHECKED_IN':
      return (
        <div className="actions">
          <Link to="/student/checkin" className="btn btn-primary btn-sm">
            📷 Check out
          </Link>
          {!compact && <SosButton applicationId={app.id} />}
        </div>
      );
    case 'COMPLETED':
      return (
        <div className="actions">
          {app.ratedByMe ? (
            <span className="muted small">✓ You rated this shift</span>
          ) : (
            <Button variant="secondary" size="sm" onClick={() => setRating(true)}>
              ★ Rate {shift.businessName}
            </Button>
          )}
          {rating && <RateModal applicationId={app.id} name={shift.businessName} onClose={() => setRating(false)} onDone={() => onChange?.()} />}
        </div>
      );
    default:
      return null;
  }
}

/** Emergency button shown during a shift. */
export function SosButton({ applicationId }) {
  const [open, setOpen] = useState(false);
  const [message, setMessage] = useState('');
  const [result, setResult] = useState(null);
  const [busy, run] = useAction();

  const send = async () => {
    let pos = {};
    try {
      pos = await getPosition();
    } catch {
      // send without location rather than not at all
    }
    const res = await run('sos', () => post('/api/student/sos', { applicationId, lat: pos.lat, lng: pos.lng, message }));
    if (res) setResult(res.message);
  };

  return (
    <>
      <Button variant="danger" size="sm" onClick={() => setOpen(true)}>
        🆘 SOS
      </Button>
      {open && (
        <Modal title="Need help?" onClose={() => { setOpen(false); setResult(null); }}>
          {result ? (
            <div className="stack">
              <p className="success-box">{result}</p>
              <a className="btn btn-danger btn-block" href="tel:112">
                📞 Call 112 (emergency)
              </a>
            </div>
          ) : (
            <div className="stack">
              <p>This alerts the ShiftMate team and the venue manager with your live location.</p>
              <Field label="What's happening? (optional)">
                <textarea rows={2} maxLength={300} value={message} onChange={(e) => setMessage(e.target.value)} />
              </Field>
              <Button variant="danger" busy={busy === 'sos'} onClick={send} className="btn-block">
                Send SOS alert
              </Button>
              <a className="btn btn-ghost btn-block" href="tel:112">
                📞 Call 112 directly
              </a>
            </div>
          )}
        </Modal>
      )}
    </>
  );
}
