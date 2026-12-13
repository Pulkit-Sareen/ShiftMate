import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { get, post } from '../../api.js';
import { LocationPicker } from '../../components/MapView.jsx';
import { Button, ErrorBox, Field, Spinner, useLoad } from '../../components/ui.jsx';
import { JOB_ROLES, atTime, getPosition, hoursBetween, toLocalInput } from '../../utils.js';

export default function NewShift() {
  const navigate = useNavigate();
  const profile = useLoad(() => get('/api/business/profile'));
  const [form, setForm] = useState({
    title: '',
    jobRole: 'SERVER',
    description: '',
    startAt: toLocalInput(atTime(1, 19)),
    endAt: toLocalInput(atTime(2, 1)),
    pay: 1000,
    slots: 2,
    minReliability: 0,
    instantBook: false,
    autoReplace: true,
    confirmNoAlcoholService: false,
  });
  const [customVenue, setCustomVenue] = useState(false);
  const [venue, setVenue] = useState(null);
  const [address, setAddress] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (profile.loading && !profile.data) return <Spinner />;
  if (profile.error) return <ErrorBox error={profile.error} onRetry={profile.reload} />;
  const b = profile.data;

  const set = (key) => (e) => {
    const value = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setForm((f) => ({ ...f, [key]: value }));
  };

  const hours = form.startAt && form.endAt ? hoursBetween(form.startAt, form.endAt) : 0;

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    if (customVenue && !venue) {
      setError('Tap the map to mark the venue.');
      return;
    }
    setBusy(true);
    try {
      const body = {
        ...form,
        pay: Number(form.pay),
        slots: Number(form.slots),
        minReliability: Number(form.minReliability),
        address: customVenue ? address : null,
        lat: customVenue ? venue.lat : null,
        lng: customVenue ? venue.lng : null,
      };
      const shift = await post('/api/business/shifts', body);
      navigate(`/business/shifts/${shift.id}`, { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  if (!b.verified) {
    return (
      <div className="banner banner-amber">
        <strong>⏳ Your business is waiting for verification.</strong> You can post shifts once an admin approves it.
      </div>
    );
  }

  return (
    <form className="stack-lg" onSubmit={submit}>
      <h1>Post a shift</h1>
      <section className="card stack">
        <div className="grid-2">
          <Field label="Shift title">
            <input required maxLength={120} value={form.title} onChange={set('title')} placeholder="e.g. Wedding reception servers" />
          </Field>
          <Field label="Role">
            <select value={form.jobRole} onChange={set('jobRole')}>
              {Object.entries(JOB_ROLES).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Starts">
            <input type="datetime-local" required value={form.startAt} onChange={set('startAt')} />
          </Field>
          <Field label="Ends" hint={hours > 0 ? `${hours} hours` : 'End must be after start'}>
            <input type="datetime-local" required value={form.endAt} onChange={set('endAt')} />
          </Field>
          <Field label="Pay per student (₹)" hint={hours > 0 ? `≈ ₹${Math.round(form.pay / hours)} per hour` : undefined}>
            <input type="number" min={100} step={50} required value={form.pay} onChange={set('pay')} />
          </Field>
          <Field label="Students needed">
            <input type="number" min={1} max={50} required value={form.slots} onChange={set('slots')} />
          </Field>
        </div>
        <Field label="Description" hint="Dress code, meals, pick-up, what the work involves">
          <textarea rows={4} maxLength={2000} value={form.description} onChange={set('description')} />
        </Field>
      </section>

      <section className="card stack">
        <strong>Matching & safety</strong>
        <Field label={`Minimum reliability score: ${form.minReliability === 0 || form.minReliability === '0' ? 'anyone' : form.minReliability}`}>
          <input type="range" min={0} max={90} step={5} value={form.minReliability} onChange={set('minReliability')} />
        </Field>
        <label className="check">
          <input type="checkbox" checked={form.instantBook} onChange={set('instantBook')} />
          <span>
            <strong>Instant book</strong> - strong matches (60%+) are confirmed automatically, no need to approve each one
          </span>
        </label>
        <label className="check">
          <input type="checkbox" checked={form.autoReplace} onChange={set('autoReplace')} />
          <span>
            <strong>Auto-replacement</strong> - if a student cancels, offer the slot to the next best student automatically
          </span>
        </label>
        {b.businessType === 'BAR' && (
          <label className="check check-warn">
            <input type="checkbox" checked={form.confirmNoAlcoholService} onChange={set('confirmNoAlcoholService')} required />
            <span>I confirm students will <strong>not serve or handle alcohol</strong> during this shift.</span>
          </label>
        )}
      </section>

      <section className="card stack">
        <strong>Venue</strong>
        <label className="check">
          <input type="radio" checked={!customVenue} onChange={() => setCustomVenue(false)} />
          <span>At my business: {b.address}</span>
        </label>
        <label className="check">
          <input type="radio" checked={customVenue} onChange={() => setCustomVenue(true)} />
          <span>Somewhere else (e.g. a wedding venue)</span>
        </label>
        {customVenue && (
          <>
            <Field label="Venue address">
              <input required maxLength={300} value={address} onChange={(e) => setAddress(e.target.value)} />
            </Field>
            <button
              type="button"
              className="link"
              onClick={async () => {
                try {
                  const p = await getPosition();
                  setVenue({ lat: p.lat, lng: p.lng });
                } catch (err) {
                  setError(err.message);
                }
              }}
            >
              📍 Use my current location
            </button>
            <LocationPicker value={venue} onChange={setVenue} />
            <span className="field-hint">Students must be within 300 m of this point to check in. Tap the map to adjust.</span>
          </>
        )}
      </section>

      {error && <p className="error-box">{error}</p>}
      <Button type="submit" size="lg" busy={busy}>
        Post shift
      </Button>
    </form>
  );
}
