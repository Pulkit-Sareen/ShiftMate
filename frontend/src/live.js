// Live notifications over WebSocket (STOMP). The server pushes each new
// notification to /user/queue/notifications for the logged-in user.

import { Client } from '@stomp/stompjs';
import { useEffect, useRef } from 'react';

export const liveBus = new EventTarget();

function wsUrl() {
  const base = import.meta.env.VITE_API_URL;
  if (base) return base.replace(/^http/, 'ws') + '/ws';
  const proto = window.location.protocol === 'https:' ? 'wss' : 'ws';
  return `${proto}://${window.location.host}/ws`;
}

export function connectLive(token) {
  const client = new Client({
    brokerURL: wsUrl(),
    connectHeaders: { Authorization: `Bearer ${token}` },
    reconnectDelay: 5000,
    heartbeatIncoming: 20000,
    heartbeatOutgoing: 20000,
    debug: () => {},
  });
  client.onConnect = () => {
    client.subscribe('/user/queue/notifications', (msg) => {
      try {
        const notification = JSON.parse(msg.body);
        liveBus.dispatchEvent(new CustomEvent('notification', { detail: notification }));
      } catch {
        // ignore malformed messages
      }
    });
  };
  client.activate();
  return () => client.deactivate();
}

/** Calls `callback` whenever a live notification arrives (pages use it to refresh their data). */
export function useLiveRefresh(callback) {
  const ref = useRef(callback);
  ref.current = callback;
  useEffect(() => {
    const handler = (e) => ref.current?.(e.detail);
    liveBus.addEventListener('notification', handler);
    return () => liveBus.removeEventListener('notification', handler);
  }, []);
}
