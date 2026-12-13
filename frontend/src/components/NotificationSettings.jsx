import { useEffect, useState } from 'react';
import { post } from '../api.js';
import { useInstall } from '../install.js';
import { disablePush, enablePush, pushStatus } from '../push.js';
import { Button, useAction } from './ui.jsx';

/** "Install app" + "Turn on notifications" card used on the profile pages. */
export default function NotificationSettings() {
  const [status, setStatus] = useState('checking');
  const [busy, run] = useAction();
  const install = useInstall();

  useEffect(() => {
    pushStatus().then(setStatus).catch(() => setStatus('unsupported'));
  }, []);

  return (
    <section className="card stack">
      <strong>App & notifications</strong>
      <div className="list-row">
        <div>
          <div>Install ShiftMate</div>
          <span className="muted small">
            {install.installed ? 'Installed - you are using the app.' : 'Adds an icon to your home screen and opens full screen.'}
          </span>
        </div>
        {install.canPrompt && (
          <Button size="sm" variant="secondary" onClick={() => install.prompt()}>
            Install
          </Button>
        )}
      </div>
      {install.iosHint && <p className="muted small">On iPhone: tap the Share button in Safari, then "Add to Home Screen".</p>}
      <div className="list-row">
        <div>
          <div>Push notifications</div>
          <span className="muted small">
            {status === 'on' && 'On for this device - offers and reminders arrive even when the app is closed.'}
            {status === 'off' && 'Get shift offers, bookings and reminders instantly.'}
            {status === 'blocked' && 'Blocked in browser settings. Allow notifications for this site to turn them on.'}
            {status === 'unsupported' && 'Not supported in this browser. On iPhone, install the app first.'}
            {status === 'checking' && 'Checking…'}
          </span>
        </div>
        {status === 'off' && (
          <Button size="sm" busy={busy === 'on'} onClick={async () => {
            const ok = await run('on', () => enablePush(), 'Notifications turned on');
            if (ok !== undefined) setStatus('on');
          }}>
            Turn on
          </Button>
        )}
        {status === 'on' && (
          <div className="row">
            <Button size="sm" variant="ghost" busy={busy === 'test'} onClick={() => run('test', () => post('/api/push/test'), 'Test sent - check your notifications')}>
              Send test
            </Button>
            <Button size="sm" variant="ghost" busy={busy === 'off'} onClick={async () => {
              await run('off', () => disablePush());
              setStatus('off');
            }}>
              Turn off
            </Button>
          </div>
        )}
      </div>
    </section>
  );
}
