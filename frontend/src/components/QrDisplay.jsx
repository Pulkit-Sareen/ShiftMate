import { useCallback, useEffect, useRef, useState } from 'react';
import { get } from '../api.js';
import { Modal, Spinner } from './ui.jsx';

/**
 * Full-screen live check-in QR for the venue's phone or tablet.
 * Fetches a fresh signed code from the server each time the current one expires.
 */
export default function QrDisplay({ shiftId, title, onClose }) {
  const [qr, setQr] = useState(null);
  const [error, setError] = useState(null);
  const [now, setNow] = useState(Date.now());
  const expiresAt = useRef(0);
  const loading = useRef(false);

  const load = useCallback(async () => {
    if (loading.current) return;
    loading.current = true;
    try {
      const data = await get(`/api/business/shifts/${shiftId}/qr`);
      expiresAt.current = Date.now() + data.secondsLeft * 1000;
      setQr(data);
      setError(null);
    } catch (e) {
      setError(e.message);
      expiresAt.current = Date.now() + 5000; // retry in a few seconds
    } finally {
      loading.current = false;
    }
  }, [shiftId]);

  useEffect(() => {
    load();
    const t = setInterval(() => setNow(Date.now()), 500);
    return () => clearInterval(t);
  }, [load]);

  useEffect(() => {
    if (now >= expiresAt.current) load();
  }, [now, load]);

  // Keep the screen awake while the QR is shown (where supported)
  useEffect(() => {
    let lock;
    navigator.wakeLock?.request?.('screen').then((l) => (lock = l)).catch(() => {});
    return () => lock?.release?.();
  }, []);

  const left = Math.max(0, Math.ceil((expiresAt.current - now) / 1000));
  const pct = qr ? Math.min(100, (left / qr.periodSeconds) * 100) : 0;

  return (
    <Modal title="Check-in QR" onClose={onClose} wide>
      <div className="qr-display">
        <p className="muted center">{title}</p>
        {error && !qr ? (
          <p className="error-box">{error}</p>
        ) : !qr ? (
          <Spinner />
        ) : (
          <>
            <img src={`data:image/png;base64,${qr.imageBase64}`} alt="Check-in QR code" className="qr-img" />
            <div className="qr-code">{qr.code.replace(/(\d{3})(\d{3})/, '$1 $2')}</div>
            <div className="qr-timer">
              <span className="bar">
                <span className="bar-fill bar-violet" style={{ width: `${pct}%` }} />
              </span>
              <span className="small muted">New code in {left}s</span>
            </div>
          </>
        )}
        <p className="small muted center">
          Students scan this with the ShiftMate app to check in, and again to check out. It changes every few seconds, so
          photos of it stop working.
        </p>
      </div>
    </Modal>
  );
}
