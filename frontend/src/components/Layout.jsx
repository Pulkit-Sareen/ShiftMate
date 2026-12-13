import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { get, getToken } from '../api.js';
import { useAuth } from '../auth.jsx';
import { useInstall } from '../install.js';
import { connectLive, useLiveRefresh } from '../live.js';
import { Avatar, useToast } from './ui.jsx';

const NAV = {
  STUDENT: [
    { to: '/student', label: 'Home', icon: '🏠', end: true },
    { to: '/student/shifts', label: 'Find shifts', icon: '🔎' },
    { to: '/student/my-shifts', label: 'My shifts', icon: '📅' },
    { to: '/student/checkin', label: 'Check in', icon: '📷' },
    { to: '/student/profile', label: 'Profile', icon: '👤' },
  ],
  BUSINESS: [
    { to: '/business', label: 'Shifts', icon: '📋', end: true },
    { to: '/business/shifts/new', label: 'Post shift', icon: '➕' },
    { to: '/business/payments', label: 'Payments', icon: '💳' },
    { to: '/business/profile', label: 'Profile', icon: '🏨' },
  ],
  ADMIN: [{ to: '/admin', label: 'Dashboard', icon: '📊', end: true }],
};

export function Logo({ light }) {
  return (
    <span className={`logo ${light ? 'logo-light' : ''}`}>
      <img src="/favicon.svg" alt="" width="28" height="28" />
      <span>
        Shift<span className="logo-accent">Mate</span>
      </span>
    </span>
  );
}

export default function Layout({ children }) {
  const { me, logout } = useAuth();
  const toast = useToast();
  const location = useLocation();
  const navigate = useNavigate();
  const install = useInstall();
  const [unread, setUnread] = useState(0);
  const [menu, setMenu] = useState(false);

  useEffect(() => {
    if (!me) return undefined;
    return connectLive(getToken());
  }, [me?.id]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (!me) return;
    get('/api/notifications/unread-count')
      .then((d) => setUnread(d.count))
      .catch(() => {});
    setMenu(false);
  }, [me, location.pathname]);

  useLiveRefresh((n) => {
    setUnread((u) => u + 1);
    toast(n.message, n.type === 'SOS' || n.type === 'NO_SHOW' ? 'error' : 'info', n.title);
  });

  const items = me ? NAV[me.role] || [] : [];

  return (
    <div className="app">
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/" className="brand">
            <Logo light />
          </Link>
          <nav className="topnav">
            {items.map((i) => (
              <NavLink key={i.to} to={i.to} end={i.end}>
                {i.label}
              </NavLink>
            ))}
          </nav>
          <div className="topbar-actions">
            {install.canPrompt && (
              <button className="chip-btn" onClick={() => install.prompt()}>
                ⬇ Install app
              </button>
            )}
            <Link to="/notifications" className="bell" aria-label={`Notifications (${unread} unread)`}>
              🔔{unread > 0 && <span className="bell-count">{unread > 9 ? '9+' : unread}</span>}
            </Link>
            <button className="avatar-btn" onClick={() => setMenu((m) => !m)} aria-label="Account menu">
              <Avatar name={me?.name} size={34} />
            </button>
            {menu && (
              <div className="menu" onMouseLeave={() => setMenu(false)}>
                <div className="menu-head">
                  <strong>{me?.business?.businessName || me?.name}</strong>
                  <span className="muted small">{me?.email}</span>
                </div>
                {me?.role === 'STUDENT' && <Link to="/student/availability">My availability</Link>}
                {me?.role === 'STUDENT' && <Link to="/student/earnings">Earnings</Link>}
                <Link to="/notifications">Notifications</Link>
                <button
                  onClick={async () => {
                    await logout();
                    navigate('/');
                  }}
                >
                  Log out
                </button>
              </div>
            )}
          </div>
        </div>
      </header>

      <main className="container">{children}</main>

      {items.length > 1 && (
        <nav className="bottom-nav">
          {items.map((i) => (
            <NavLink key={i.to} to={i.to} end={i.end}>
              <span className="bottom-nav-icon" aria-hidden>
                {i.icon}
              </span>
              <span>{i.label}</span>
            </NavLink>
          ))}
        </nav>
      )}
    </div>
  );
}
