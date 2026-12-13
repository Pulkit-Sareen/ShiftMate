import { useState } from 'react';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { homePathFor, useAuth } from '../auth.jsx';
import { Logo } from '../components/Layout.jsx';
import { LocationPicker } from '../components/MapView.jsx';
import { Button, Field } from '../components/ui.jsx';
import { BUSINESS_TYPES, getPosition } from '../utils.js';

export default function Register() {
  const { me, register } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [kind, setKind] = useState(params.get('as') === 'business' ? 'business' : 'student');
  const [form, setForm] = useState({ businessType: 'RESTAURANT' });
  const [location, setLocation] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (me) return <Navigate to={homePathFor(me)} replace />;

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const useMyLocation = async () => {
    try {
      const p = await getPosition();
      setLocation({ lat: p.lat, lng: p.lng });
    } catch (e) {
      setError(e.message);
    }
  };

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    if (kind === 'business' && !location) {
      setError('Tap the map to mark where your business is.');
      return;
    }
    setBusy(true);
    try {
      const body = kind === 'business' ? { ...form, lat: location.lat, lng: location.lng } : form;
      const user = await register(kind, body);
      navigate(homePathFor(user), { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card card auth-card-wide">
        <Link to="/" className="auth-logo">
          <Logo />
        </Link>
        <h1>Create your account</h1>
        <div className="segmented" role="tablist">
          <button type="button" className={kind === 'student' ? 'active' : ''} onClick={() => setKind('student')}>
            🎓 I'm a student
          </button>
          <button type="button" className={kind === 'business' ? 'active' : ''} onClick={() => setKind('business')}>
            🏨 I'm hiring
          </button>
        </div>

        <form className="stack" onSubmit={submit}>
          <div className="grid-2">
            <Field label={kind === 'business' ? 'Your name (owner / manager)' : 'Full name'}>
              <input required maxLength={100} value={form.name || ''} onChange={set('name')} />
            </Field>
            <Field label="Phone">
              <input type="tel" maxLength={20} value={form.phone || ''} onChange={set('phone')} />
            </Field>
            <Field label="Email">
              <input type="email" required autoComplete="email" value={form.email || ''} onChange={set('email')} />
            </Field>
            <Field label="Password" hint="At least 6 characters">
              <input type="password" required minLength={6} autoComplete="new-password" value={form.password || ''} onChange={set('password')} />
            </Field>
          </div>

          {kind === 'student' ? (
            <>
              <Field label="College">
                <input maxLength={150} value={form.college || ''} onChange={set('college')} placeholder="e.g. Thapar Institute" />
              </Field>
              <div className="grid-2">
                <Field label="Emergency contact name" hint="Shown to ShiftMate staff only if you press SOS">
                  <input maxLength={100} value={form.emergencyContactName || ''} onChange={set('emergencyContactName')} />
                </Field>
                <Field label="Emergency contact phone">
                  <input type="tel" maxLength={20} value={form.emergencyContactPhone || ''} onChange={set('emergencyContactPhone')} />
                </Field>
              </div>
            </>
          ) : (
            <>
              <div className="grid-2">
                <Field label="Business name">
                  <input required maxLength={150} value={form.businessName || ''} onChange={set('businessName')} />
                </Field>
                <Field label="Type of business">
                  <select value={form.businessType} onChange={set('businessType')}>
                    {Object.entries(BUSINESS_TYPES).map(([k, v]) => (
                      <option key={k} value={k}>
                        {v}
                      </option>
                    ))}
                  </select>
                </Field>
              </div>
              <Field label="Address">
                <input required maxLength={300} value={form.address || ''} onChange={set('address')} />
              </Field>
              <div className="field">
                <span className="field-label">
                  Location on the map{' '}
                  <button type="button" className="link" onClick={useMyLocation}>
                    Use my current location
                  </button>
                </span>
                <LocationPicker value={location} onChange={setLocation} height={220} />
                <span className="field-hint">Students check in with GPS near this point.</span>
              </div>
              <p className="note">Business accounts are verified by our team before you can post shifts.</p>
            </>
          )}

          {error && <p className="error-box">{error}</p>}
          <Button type="submit" busy={busy} className="btn-block">
            Create account
          </Button>
        </form>
        <p className="center muted">
          Already have an account? <Link to="/login">Log in</Link>
        </p>
      </div>
    </div>
  );
}
