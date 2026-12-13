import { useEffect, useState } from 'react';
import { get, put } from '../../api.js';
import { useAuth } from '../../auth.jsx';
import { ScoreRing } from '../../components/MatchBadge.jsx';
import { LocationPicker } from '../../components/MapView.jsx';
import NotificationSettings from '../../components/NotificationSettings.jsx';
import { Button, ErrorBox, Field, Spinner, Stars, Stat, useAction, useLoad } from '../../components/ui.jsx';
import { JOB_ROLES, fmtDay, getPosition } from '../../utils.js';

export default function StudentProfile() {
  const { refreshMe } = useAuth();
  const profile = useLoad(() => get('/api/student/profile'));
  const ratings = useLoad(() => get('/api/ratings/received'));
  const [form, setForm] = useState(null);
  const [busy, run] = useAction();

  useEffect(() => {
    if (profile.data && !form) {
      const p = profile.data;
      setForm({
        name: p.name || '',
        phone: p.phone || '',
        college: p.college || '',
        emergencyContactName: p.emergencyContactName || '',
        emergencyContactPhone: p.emergencyContactPhone || '',
        maxTravelKm: p.maxTravelKm || 10,
        preferredRoles: p.preferredRoles || [],
        home: p.homeLat != null ? { lat: p.homeLat, lng: p.homeLng } : null,
      });
    }
  }, [profile.data, form]);

  if (profile.loading && !profile.data) return <Spinner />;
  if (profile.error) return <ErrorBox error={profile.error} onRetry={profile.reload} />;
  if (!form) return <Spinner />;
  const p = profile.data;

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));
  const toggleRole = (role) =>
    setForm((f) => ({
      ...f,
      preferredRoles: f.preferredRoles.includes(role) ? f.preferredRoles.filter((r) => r !== role) : [...f.preferredRoles, role],
    }));

  const save = async () => {
    const body = {
      name: form.name,
      phone: form.phone,
      college: form.college,
      emergencyContactName: form.emergencyContactName,
      emergencyContactPhone: form.emergencyContactPhone,
      maxTravelKm: Number(form.maxTravelKm),
      preferredRoles: form.preferredRoles,
      homeLat: form.home?.lat ?? null,
      homeLng: form.home?.lng ?? null,
    };
    const res = await run('save', () => put('/api/student/profile', body), 'Profile saved');
    if (res) {
      profile.setData(res);
      refreshMe().catch(() => {});
    }
  };

  return (
    <div className="stack-lg">
      <h1>Your profile</h1>

      <section className="card reliability">
        <ScoreRing score={p.reliabilityScore} size={96} />
        <div className="stack-sm">
          <strong>Reliability score</strong>
          <p className="muted small">
            50% turning up, 20% being on time, 30% ratings. New students start at 79. Late cancellations (under 24 h) and
            no-shows lower it; completed shifts and good ratings raise it. Businesses can require a minimum score.
          </p>
          <div className="stats-row">
            <Stat label="Completed" value={p.completedShifts} />
            <Stat label="No-shows" value={p.noShows} tone={p.noShows ? 'red' : undefined} />
            <Stat label="Late cancels" value={p.lateCancellations} />
            <Stat label="Late check-ins" value={p.lateCheckIns} />
            <Stat label="Rating" value={p.ratingCount ? p.ratingAvg : '–'} sub={`${p.ratingCount} ratings`} />
          </div>
        </div>
      </section>

      <section className="card stack">
        <strong>Details</strong>
        <div className="grid-2">
          <Field label="Name">
            <input value={form.name} onChange={set('name')} maxLength={100} />
          </Field>
          <Field label="Phone" hint="Shared with a business only after they book you">
            <input value={form.phone} onChange={set('phone')} maxLength={20} />
          </Field>
          <Field label="College">
            <input value={form.college} onChange={set('college')} maxLength={150} />
          </Field>
          <Field label={`How far can you travel? ${form.maxTravelKm} km`}>
            <input type="range" min={1} max={50} value={form.maxTravelKm} onChange={set('maxTravelKm')} />
          </Field>
          <Field label="Emergency contact name">
            <input value={form.emergencyContactName} onChange={set('emergencyContactName')} maxLength={100} />
          </Field>
          <Field label="Emergency contact phone">
            <input value={form.emergencyContactPhone} onChange={set('emergencyContactPhone')} maxLength={20} />
          </Field>
        </div>
        <div className="field">
          <span className="field-label">Roles you like</span>
          <div className="row wrap">
            {Object.entries(JOB_ROLES).map(([k, v]) => (
              <button key={k} type="button" className={`chip-toggle ${form.preferredRoles.includes(k) ? 'on' : ''}`} onClick={() => toggleRole(k)}>
                {v}
              </button>
            ))}
          </div>
        </div>
        <div className="field">
          <span className="field-label">
            Home / hostel location{' '}
            <button
              type="button"
              className="link"
              onClick={async () => {
                const pos = await run('loc', () => getPosition());
                if (pos) setForm((f) => ({ ...f, home: { lat: pos.lat, lng: pos.lng } }));
              }}
            >
              Use my current location
            </button>
          </span>
          <LocationPicker value={form.home} onChange={(home) => setForm((f) => ({ ...f, home }))} height={240} />
          <span className="field-hint">Used only to calculate distance to shifts. Tap the map to change it.</span>
        </div>
        <Button busy={busy === 'save'} onClick={save}>
          Save profile
        </Button>
      </section>

      <NotificationSettings />

      <section className="stack">
        <h2>What businesses said</h2>
        {ratings.data?.length === 0 && <p className="muted">No ratings yet. Complete a shift to get your first one.</p>}
        {ratings.data?.map((r) => (
          <div className="card review" key={r.id}>
            <div className="row-between">
              <strong>{r.fromName}</strong>
              <Stars value={r.stars} />
            </div>
            {r.comment && <p>"{r.comment}"</p>}
            <span className="muted small">
              {r.shiftTitle} · {fmtDay(r.createdAt)}
            </span>
          </div>
        ))}
      </section>
    </div>
  );
}
