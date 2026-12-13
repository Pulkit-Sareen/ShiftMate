import { Link, Navigate } from 'react-router-dom';
import { homePathFor, useAuth } from '../auth.jsx';
import { Logo } from '../components/Layout.jsx';
import { useInstall } from '../install.js';

function QrArt() {
  // Decorative QR-style drawing (not a real code)
  const cells = [];
  const on = (x, y) => ((x * 7 + y * 13 + x * y) % 5 < 2);
  for (let y = 0; y < 21; y++) {
    for (let x = 0; x < 21; x++) {
      const finder = (x < 7 && y < 7) || (x > 13 && y < 7) || (x < 7 && y > 13);
      if (!finder && on(x, y)) cells.push(<rect key={`${x}-${y}`} x={x} y={y} width="1" height="1" />);
    }
  }
  const finder = (x, y) => (
    <g key={`f${x}${y}`}>
      <rect x={x} y={y} width="7" height="7" />
      <rect x={x + 1} y={y + 1} width="5" height="5" fill="#fff" />
      <rect x={x + 2} y={y + 2} width="3" height="3" />
    </g>
  );
  return (
    <svg viewBox="0 0 21 21" width="110" height="110" fill="#15123b" shapeRendering="crispEdges" aria-hidden>
      {cells}
      {finder(0, 0)}
      {finder(14, 0)}
      {finder(0, 14)}
    </svg>
  );
}

const FEATURES = [
  ['🎯', 'Smart matching', 'Shifts ranked by your free time, distance, reliability and preferred roles.'],
  ['📷', 'QR check-in', 'A code that changes every 15 seconds plus a GPS check. No fake attendance.'],
  ['🔁', 'Auto-replacement', 'If someone cancels, the next best student gets the offer within seconds.'],
  ['⭐', 'Two-way ratings', 'Students rate venues and venues rate students, so everyone stays honest.'],
  ['🔒', 'Secure pay', 'Pay is held when you are booked and released when you check out.'],
  ['🆘', 'Safety first', 'Verified businesses only, no alcohol serving, and an SOS button during shifts.'],
];

export default function Landing() {
  const { me } = useAuth();
  const install = useInstall();
  if (me) return <Navigate to={homePathFor(me)} replace />;

  return (
    <div className="landing">
      <header className="landing-nav">
        <Logo light />
        <div className="row">
          <Link to="/login" className="btn btn-ghost-light">
            Log in
          </Link>
        </div>
      </header>

      <section className="hero">
        <div className="hero-text">
          <p className="eyebrow">For hotels · restaurants · bars · events</p>
          <h1>
            Extra hands for tonight.
            <br />
            <span className="hero-accent">Extra cash for students.</span>
          </h1>
          <p className="hero-sub">
            ShiftMate connects venues with college students for one or two night shifts. Post a shift in a minute,
            get matched with reliable students, and track everything from check-in to payment.
          </p>
          <div className="hero-ctas">
            <Link to="/register?as=student" className="btn btn-primary btn-lg">
              I'm a student
            </Link>
            <Link to="/register?as=business" className="btn btn-ghost-light btn-lg">
              I'm hiring
            </Link>
          </div>
          {install.canPrompt && (
            <button className="link-light" onClick={() => install.prompt()}>
              ⬇ Install ShiftMate on this device
            </button>
          )}
          {install.iosHint && <p className="hint-light">On iPhone: tap Share → Add to Home Screen to install.</p>}
        </div>
        <div className="hero-card" aria-hidden>
          <div className="phone">
            <div className="phone-notch" />
            <div className="phone-card">
              <span className="role-chip">Server / Waiter</span>
              <strong>Wedding reception</strong>
              <span className="muted small">Grand Celebrations · Sat 6 PM – 12 AM</span>
              <div className="phone-row">
                <span className="phone-pay">₹1,200</span>
                <span className="match-badge match-green">92% match</span>
              </div>
            </div>
            <div className="phone-card phone-offer">
              <strong>⚡ Shift offer</strong>
              <span className="small">Someone cancelled. Accept within 15:00</span>
            </div>
            <div className="phone-qr">
              <QrArt />
              <span className="small">Code changes in 12s</span>
            </div>
          </div>
        </div>
      </section>

      <section className="features">
        {FEATURES.map(([icon, title, text]) => (
          <div className="feature" key={title}>
            <span className="feature-icon">{icon}</span>
            <h3>{title}</h3>
            <p>{text}</p>
          </div>
        ))}
      </section>

      <section className="how">
        <div>
          <h2>For students</h2>
          <ol>
            <li>Add when you're free and how far you can travel.</li>
            <li>Apply to matched shifts, or get booked instantly.</li>
            <li>Scan the QR at the venue to check in and out.</li>
            <li>Get paid and build your reliability score.</li>
          </ol>
        </div>
        <div>
          <h2>For businesses</h2>
          <ol>
            <li>Get verified and post a shift with role, timing and pay.</li>
            <li>See applicants ranked by match, or auto-fill in one tap.</li>
            <li>Show the live QR at the door for check-in.</li>
            <li>Cancellations are re-filled automatically.</li>
          </ol>
        </div>
      </section>
      <footer className="landing-foot">ShiftMate · Final-year project · Built with Spring Boot, MySQL and React</footer>
    </div>
  );
}
