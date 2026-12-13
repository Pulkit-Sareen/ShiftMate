import { Html5Qrcode } from 'html5-qrcode';
import { useEffect, useRef, useState } from 'react';

/**
 * Opens the back camera and calls onScan(text) once when a QR code is read.
 * Remount it (change its `key`) to scan again.
 */
export default function QrScanner({ onScan }) {
  const onScanRef = useRef(onScan);
  onScanRef.current = onScan;
  const [error, setError] = useState(null);

  useEffect(() => {
    const scanner = new Html5Qrcode('qr-reader', { verbose: false });
    let cancelled = false;
    let handled = false;
    let running = false;

    const started = scanner
      .start(
        { facingMode: 'environment' },
        { fps: 10, qrbox: { width: 240, height: 240 }, aspectRatio: 1 },
        (text) => {
          if (handled) return;
          handled = true;
          onScanRef.current?.(text);
        },
        () => {},
      )
      .then(() => {
        running = true;
        if (cancelled) return scanner.stop().catch(() => {});
        return undefined;
      })
      .catch(() => {
        if (!cancelled) {
          setError('Could not open the camera. Allow camera access for this site, or enter the 6-digit code instead.');
        }
      });

    return () => {
      cancelled = true;
      started.finally(() => {
        if (running && scanner.isScanning) {
          scanner.stop().catch(() => {}).finally(() => {
            try {
              scanner.clear();
            } catch {
              // ignore
            }
          });
        }
      });
    };
  }, []);

  return (
    <div className="scanner">
      <div id="qr-reader" className="scanner-view" />
      {error ? <p className="error-box">{error}</p> : <p className="muted small center">Point your camera at the QR code on the venue's screen</p>}
    </div>
  );
}
