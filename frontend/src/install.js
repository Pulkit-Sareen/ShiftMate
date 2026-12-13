// "Add to Home Screen" support. Chrome/Edge fire `beforeinstallprompt`; we keep
// the event so our own "Install app" button can show the native prompt later.

import { useEffect, useState } from 'react';
import { isIos, isStandalone } from './push.js';

let deferredPrompt = null;
const listeners = new Set();

if (typeof window !== 'undefined') {
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    deferredPrompt = e;
    listeners.forEach((fn) => fn());
  });
  window.addEventListener('appinstalled', () => {
    deferredPrompt = null;
    listeners.forEach((fn) => fn());
  });
}

export function useInstall() {
  const [, force] = useState(0);
  useEffect(() => {
    const fn = () => force((n) => n + 1);
    listeners.add(fn);
    return () => listeners.delete(fn);
  }, []);

  const installed = isStandalone();
  return {
    installed,
    canPrompt: Boolean(deferredPrompt) && !installed,
    iosHint: isIos() && !installed,
    async prompt() {
      if (!deferredPrompt) return false;
      deferredPrompt.prompt();
      const choice = await deferredPrompt.userChoice;
      deferredPrompt = null;
      listeners.forEach((fn) => fn());
      return choice.outcome === 'accepted';
    },
  };
}
