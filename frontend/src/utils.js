// Small helpers shared by the pages: labels, formatting, location.

export const JOB_ROLES = {
  SERVER: 'Server / Waiter',
  HOST: 'Host / Greeter',
  KITCHEN_HELPER: 'Kitchen helper',
  CLEANING: 'Cleaning crew',
  EVENT_STAFF: 'Event staff',
  RECEPTION: 'Reception / Front desk',
  CASHIER: 'Cashier',
  SETUP_CREW: 'Setup / Decor crew',
};

export const BUSINESS_TYPES = {
  HOTEL: 'Hotel',
  RESTAURANT: 'Restaurant',
  BAR: 'Bar / Lounge',
  CAFE: 'Cafe',
  BANQUET_HALL: 'Banquet hall',
  EVENT_ORGANISER: 'Event organiser',
};

export const APP_STATUS = {
  APPLIED: { label: 'Applied', tone: 'blue' },
  OFFERED: { label: 'Offer waiting', tone: 'amber' },
  ACCEPTED: { label: 'Booked', tone: 'green' },
  CHECKED_IN: { label: 'Checked in', tone: 'violet' },
  COMPLETED: { label: 'Completed', tone: 'gray' },
  REJECTED: { label: 'Not selected', tone: 'gray' },
  WITHDRAWN: { label: 'Withdrawn', tone: 'gray' },
  CANCELLED: { label: 'Cancelled', tone: 'red' },
  NO_SHOW: { label: 'No-show', tone: 'red' },
  OFFER_DECLINED: { label: 'Offer declined', tone: 'gray' },
  OFFER_EXPIRED: { label: 'Offer expired', tone: 'gray' },
};

export const SHIFT_STATUS = {
  OPEN: { label: 'Open', tone: 'green' },
  IN_PROGRESS: { label: 'In progress', tone: 'violet' },
  COMPLETED: { label: 'Completed', tone: 'gray' },
  CANCELLED: { label: 'Cancelled', tone: 'red' },
};

export const PAYMENT_STATUS = {
  PENDING: { label: 'Awaiting payment', tone: 'amber' },
  FUNDED: { label: 'Secured', tone: 'blue' },
  RELEASED: { label: 'Paid out', tone: 'green' },
  REFUNDED: { label: 'Refunded', tone: 'gray' },
  CANCELLED: { label: 'Cancelled', tone: 'gray' },
};

const dayFmt = new Intl.DateTimeFormat('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
const timeFmt = new Intl.DateTimeFormat('en-IN', { hour: 'numeric', minute: '2-digit', hour12: true });

export function parseDate(value) {
  return value instanceof Date ? value : new Date(value);
}

export function fmtDay(value) {
  return value ? dayFmt.format(parseDate(value)) : '';
}

export function fmtTime(value) {
  return value ? timeFmt.format(parseDate(value)).replace(' ', ' ').toUpperCase() : '';
}

export function fmtDateTime(value) {
  return value ? `${fmtDay(value)}, ${fmtTime(value)}` : '';
}

export function fmtRange(start, end) {
  const s = parseDate(start);
  const e = parseDate(end);
  const sameDay = s.toDateString() === e.toDateString();
  return `${fmtDay(s)} · ${fmtTime(s)} – ${fmtTime(e)}${sameDay ? '' : ' (next day)'}`;
}

export function hoursBetween(start, end) {
  const h = (parseDate(end) - parseDate(start)) / 36e5;
  return Math.round(h * 10) / 10;
}

export function fmtINR(amount) {
  const n = Number(amount || 0);
  return '₹' + n.toLocaleString('en-IN', { maximumFractionDigits: 0 });
}

export function relative(value) {
  const diff = parseDate(value) - Date.now();
  const abs = Math.abs(diff);
  const mins = Math.round(abs / 60000);
  let text;
  if (mins < 1) text = 'now';
  else if (mins < 60) text = `${mins} min`;
  else if (mins < 60 * 24) text = `${Math.round(mins / 60)} h`;
  else text = `${Math.round(mins / 1440)} d`;
  if (text === 'now') return 'just now';
  return diff > 0 ? `in ${text}` : `${text} ago`;
}

/** Date -> "2026-11-20T20:00" for <input type="datetime-local"> and the API. */
export function toLocalInput(date) {
  const d = parseDate(date);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function atTime(daysFromToday, hour, minute = 0) {
  const d = new Date();
  d.setDate(d.getDate() + daysFromToday);
  d.setHours(hour, minute, 0, 0);
  return d;
}

export function getPosition() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error('Location is not available on this device'));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve({ lat: pos.coords.latitude, lng: pos.coords.longitude, accuracy: pos.coords.accuracy }),
      (err) => reject(new Error(err.code === 1
        ? 'Location permission denied. Allow location for this site and try again.'
        : 'Could not get your location. Move to an open area and try again.')),
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 10000 },
    );
  });
}

export function initials(name = '') {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0].toUpperCase()).join('');
}

export function scoreTone(score) {
  if (score >= 80) return 'green';
  if (score >= 60) return 'amber';
  return 'red';
}

export const DEFAULT_CENTER = { lat: 30.3398, lng: 76.3869 }; // Patiala
