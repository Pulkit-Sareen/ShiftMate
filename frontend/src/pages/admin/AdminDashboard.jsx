import { useState } from 'react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { get, post } from '../../api.js';
import { Badge, Button, ErrorBox, Spinner, Stat, useAction, useLoad } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';
import { BUSINESS_TYPES, JOB_ROLES, fmtDateTime, fmtINR } from '../../utils.js';

const ROLE_SHORT = {
  SERVER: 'Server',
  HOST: 'Host',
  KITCHEN_HELPER: 'Kitchen',
  CLEANING: 'Cleaning',
  EVENT_STAFF: 'Event',
  RECEPTION: 'Reception',
  CASHIER: 'Cashier',
  SETUP_CREW: 'Setup',
};

function ChartCard({ title, data, dense }) {
  return (
    <section className="card stack">
      <strong>{title}</strong>
      <div style={{ width: '100%', height: 240 }}>
        <ResponsiveContainer>
          <BarChart data={data} margin={{ top: 8, right: 8, left: -24, bottom: 0 }}>
            <CartesianGrid vertical={false} stroke="#ecebf5" />
            <XAxis dataKey="label" tick={{ fontSize: 11, fill: '#6b6a85' }} interval={dense ? 'preserveStartEnd' : 0} minTickGap={6} tickLine={false} axisLine={false} />
            <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#6b6a85' }} tickLine={false} axisLine={false} />
            <Tooltip cursor={{ fill: 'rgba(109,93,252,0.08)' }} />
            <Bar dataKey="count" name="Shifts" fill="#6d5dfc" radius={[6, 6, 0, 0]} maxBarSize={36} />
          </BarChart>
        </ResponsiveContainer>
      </div>
    </section>
  );
}

export default function AdminDashboard() {
  const stats = useLoad(() => get('/api/admin/stats'));
  const businesses = useLoad(() => get('/api/admin/businesses'));
  const users = useLoad(() => get('/api/admin/users'));
  const sos = useLoad(() => get('/api/admin/sos'));
  const [busy, run] = useAction();
  const [search, setSearch] = useState('');

  useLiveRefresh(() => {
    stats.reload(true);
    businesses.reload(true);
    sos.reload(true);
    users.reload(true);
  });

  const s = stats.data;
  const pending = (businesses.data || []).filter((b) => !b.verified);
  const openSos = (sos.data || []).filter((a) => !a.resolved);
  const q = search.toLowerCase();
  const userList = (users.data || []).filter(
    (u) => !q || u.name.toLowerCase().includes(q) || u.email.toLowerCase().includes(q) || (u.businessName || '').toLowerCase().includes(q),
  );

  const verify = async (id, verified) => {
    const res = await run(`v-${id}`, () => post(`/api/admin/businesses/${id}/verify`, { verified }), verified ? 'Business verified' : 'Verification removed');
    if (res) {
      businesses.reload(true);
      stats.reload(true);
      users.reload(true);
    }
  };

  return (
    <div className="stack-lg">
      <h1>Admin dashboard</h1>
      <ErrorBox error={stats.error} onRetry={stats.reload} />

      {openSos.length > 0 && (
        <section className="card sos-card stack">
          <strong>🆘 Open SOS alerts</strong>
          {openSos.map((a) => (
            <div className="list-row" key={a.id}>
              <div>
                <strong>{a.studentName}</strong> {a.shiftTitle && <span>at {a.businessName} · {a.shiftTitle}</span>}
                <div className="small muted">
                  {fmtDateTime(a.createdAt)}
                  {a.message && ` · "${a.message}"`}
                </div>
                <div className="row wrap small">
                  {a.studentPhone && <a href={`tel:${a.studentPhone}`}>📞 Student {a.studentPhone}</a>}
                  {a.emergencyContactPhone && (
                    <a href={`tel:${a.emergencyContactPhone}`}>
                      📞 {a.emergencyContactName || 'Emergency contact'} {a.emergencyContactPhone}
                    </a>
                  )}
                  {a.businessPhone && <a href={`tel:${a.businessPhone}`}>📞 Venue {a.businessPhone}</a>}
                  {a.lat != null && (
                    <a href={`https://maps.google.com/?q=${a.lat},${a.lng}`} target="_blank" rel="noreferrer">
                      🗺 Location
                    </a>
                  )}
                </div>
              </div>
              <Button size="sm" variant="secondary" busy={busy === `sos-${a.id}`} onClick={async () => {
                const res = await run(`sos-${a.id}`, () => post(`/api/admin/sos/${a.id}/resolve`), 'Marked as resolved');
                if (res) sos.reload(true);
              }}>
                Resolve
              </Button>
            </div>
          ))}
        </section>
      )}

      {!s ? (
        <Spinner />
      ) : (
        <>
          <div className="stats-row stats-row-wide">
            <Stat label="Students" value={s.students} />
            <Stat label="Businesses" value={s.businesses} sub={s.pendingBusinesses ? `${s.pendingBusinesses} to verify` : 'all verified'} tone={s.pendingBusinesses ? 'amber' : undefined} />
            <Stat label="Open shifts" value={s.openShifts} />
            <Stat label="Completed shifts" value={s.completedShifts} />
            <Stat label="Fill rate" value={`${Math.round(s.fillRate * 100)}%`} tone="green" />
            <Stat label="No-show rate" value={`${Math.round(s.noShowRate * 100)}%`} tone={s.noShowRate > 0.1 ? 'red' : undefined} />
            <Stat label="Paid to students" value={fmtINR(s.totalPaidOut)} />
          </div>
          <div className="grid-2">
            <ChartCard title="Shifts by day (last week → next week)" data={s.shiftsByDay} dense />
            <ChartCard title="Shifts by role" data={s.shiftsByRole.map((r) => ({ label: ROLE_SHORT[r.label] || r.label, count: r.count, full: JOB_ROLES[r.label] }))} />
          </div>
        </>
      )}

      <section className="stack">
        <h2>Businesses waiting for verification</h2>
        {pending.length === 0 ? (
          <p className="muted">All caught up ✓</p>
        ) : (
          <div className="card list">
            {pending.map((b) => (
              <div className="list-row" key={b.id}>
                <div>
                  <strong>{b.businessName}</strong> <Badge tone="gray">{BUSINESS_TYPES[b.businessType]}</Badge>
                  <div className="muted small">
                    {b.name} · {b.email} · {b.phone || 'no phone'} · {b.address}
                  </div>
                </div>
                <Button size="sm" busy={busy === `v-${b.id}`} onClick={() => verify(b.id, true)}>
                  Verify
                </Button>
              </div>
            ))}
          </div>
        )}
      </section>

      <section className="stack">
        <div className="row-between wrap">
          <h2>Users</h2>
          <input className="search" placeholder="Search name or email" value={search} onChange={(e) => setSearch(e.target.value)} />
        </div>
        <div className="card table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Role</th>
                <th>Email</th>
                <th>Details</th>
                <th>Status</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {userList.map((u) => (
                <tr key={u.id}>
                  <td>{u.businessName || u.name}</td>
                  <td>
                    <Badge tone={u.role === 'STUDENT' ? 'violet' : u.role === 'BUSINESS' ? 'blue' : 'gray'}>{u.role.toLowerCase()}</Badge>
                  </td>
                  <td className="small">{u.email}</td>
                  <td className="small">
                    {u.reliabilityScore != null && `Reliability ${u.reliabilityScore}`}
                    {u.verified === true && '✓ Verified'}
                    {u.verified === false && 'Not verified'}
                  </td>
                  <td>{u.active ? <Badge tone="green">Active</Badge> : <Badge tone="red">Deactivated</Badge>}</td>
                  <td className="right">
                    {u.role !== 'ADMIN' && (
                      <button
                        className="link"
                        disabled={busy === `u-${u.id}`}
                        onClick={async () => {
                          const res = await run(`u-${u.id}`, () => post(`/api/admin/users/${u.id}/active`, { active: !u.active }));
                          if (res) users.setData((list) => list.map((x) => (x.id === u.id ? res : x)));
                        }}
                      >
                        {u.active ? 'Deactivate' : 'Activate'}
                      </button>
                    )}
                    {u.verified === true && (
                      <button className="link danger" onClick={() => verify(u.id, false)}>
                        Unverify
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
