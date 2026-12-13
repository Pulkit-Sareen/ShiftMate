import { useEffect, useState } from 'react';
import { get, put } from '../../api.js';
import { useAuth } from '../../auth.jsx';
import { LocationPicker } from '../../components/MapView.jsx';
import NotificationSettings from '../../components/NotificationSettings.jsx';
import { Badge, Button, ErrorBox, Field, Spinner, Stars, useAction, useLoad } from '../../components/ui.jsx';
import { BUSINESS_TYPES, fmtDay } from '../../utils.js';

export default function BusinessProfile() {
  const { refreshMe } = useAuth();
  const profile = useLoad(() => get('/api/business/profile'));
  const ratings = useLoad(() => get('/api/ratings/received'));
  const [form, setForm] = useState(null);
  const [busy, run] = useAction();

  useEffect(() => {
    if (profile.data && !form) {
      const b = profile.data;
      setForm({
        name: b.name || '',
        phone: b.phone || '',
        businessName: b.businessName || '',
        businessType: b.businessType,
        address: b.address || '',
        location: b.lat != null ? { lat: b.lat, lng: b.lng } : null,
      });
    }
  }, [profile.data, form]);

  if (profile.loading && !profile.data) return <Spinner />;
  if (profile.error) return <ErrorBox error={profile.error} onRetry={profile.reload} />;
  if (!form) return <Spinner />;
  const b = profile.data;
  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const save = async () => {
    if (!form.location) return;
    const res = await run(
      'save',
      () =>
        put('/api/business/profile', {
          name: form.name,
          phone: form.phone,
          businessName: form.businessName,
          businessType: form.businessType,
          address: form.address,
          lat: form.location.lat,
          lng: form.location.lng,
        }),
      'Profile saved',
    );
    if (res) {
      profile.setData(res);
      refreshMe().catch(() => {});
    }
  };

  return (
    <div className="stack-lg">
      <div className="row-between wrap">
        <h1>{b.businessName}</h1>
        {b.verified ? <Badge tone="blue">✓ Verified business</Badge> : <Badge tone="amber">Awaiting verification</Badge>}
      </div>

      <section className="card stack">
        <div className="grid-2">
          <Field label="Business name">
            <input value={form.businessName} onChange={set('businessName')} maxLength={150} />
          </Field>
          <Field label="Type">
            <select value={form.businessType} onChange={set('businessType')}>
              {Object.entries(BUSINESS_TYPES).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Contact person">
            <input value={form.name} onChange={set('name')} maxLength={100} />
          </Field>
          <Field label="Phone" hint="Booked students can call this number">
            <input value={form.phone} onChange={set('phone')} maxLength={20} />
          </Field>
        </div>
        <Field label="Address">
          <input value={form.address} onChange={set('address')} maxLength={300} />
        </Field>
        <LocationPicker value={form.location} onChange={(location) => setForm((f) => ({ ...f, location }))} />
        <Button busy={busy === 'save'} onClick={save}>
          Save
        </Button>
      </section>

      <NotificationSettings />

      <section className="stack">
        <div className="row-between">
          <h2>Student reviews</h2>
          <Stars value={b.ratingAvg} count={b.ratingCount} />
        </div>
        {ratings.data?.length === 0 && <p className="muted">No reviews yet.</p>}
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
