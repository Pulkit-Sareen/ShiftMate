import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { homePathFor, useAuth } from '../auth.jsx';
import { Logo } from '../components/Layout.jsx';
import { Button, Field } from '../components/ui.jsx';

const DEMO = [
  ['Student', 'student@shiftmate.app'],
  ['Business', 'events@shiftmate.app'],
  ['Admin', 'admin@shiftmate.app'],
];

export default function Login() {
  const { me, login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (me) return <Navigate to={homePathFor(me)} replace />;

  const submit = async (e, creds) => {
    e?.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const user = await login(creds?.email ?? email, creds?.password ?? password);
      navigate(homePathFor(user), { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card card">
        <Link to="/" className="auth-logo">
          <Logo />
        </Link>
        <h1>Welcome back</h1>
        <form className="stack" onSubmit={submit}>
          <Field label="Email">
            <input type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <Field label="Password">
            <input type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
          </Field>
          {error && <p className="error-box">{error}</p>}
          <Button type="submit" busy={busy} className="btn-block">
            Log in
          </Button>
        </form>
        <p className="center muted">
          New here? <Link to="/register">Create an account</Link>
        </p>
        <div className="demo-box">
          <span className="small muted">Try a demo account (password: password123)</span>
          <div className="row wrap">
            {DEMO.map(([label, demoEmail]) => (
              <button key={label} className="chip-btn chip-btn-dark" disabled={busy} onClick={() => submit(null, { email: demoEmail, password: 'password123' })}>
                {label}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
