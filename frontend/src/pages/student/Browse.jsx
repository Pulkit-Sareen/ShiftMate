import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { get } from '../../api.js';
import { ShiftsMap } from '../../components/MapView.jsx';
import ShiftCard from '../../components/ShiftCard.jsx';
import { Empty, ErrorBox, Spinner, useLoad } from '../../components/ui.jsx';
import { JOB_ROLES } from '../../utils.js';

export default function Browse() {
  const navigate = useNavigate();
  const [filters, setFilters] = useState({ role: '', minPay: '', date: '', maxKm: '' });
  const [view, setView] = useState('list');
  const [eligibleOnly, setEligibleOnly] = useState(false);

  const query = new URLSearchParams(Object.entries(filters).filter(([, v]) => v !== '')).toString();
  const shifts = useLoad(() => get(`/api/student/shifts${query ? `?${query}` : ''}`), [query]);
  const profile = useLoad(() => get('/api/student/profile'));

  const set = (key) => (e) => setFilters((f) => ({ ...f, [key]: e.target.value }));
  const list = (shifts.data || []).filter((s) => !eligibleOnly || s.match?.eligible);

  return (
    <div className="stack-lg">
      <div className="section-head">
        <h1>Find shifts</h1>
        <div className="segmented segmented-sm">
          <button className={view === 'list' ? 'active' : ''} onClick={() => setView('list')}>
            ☰ List
          </button>
          <button className={view === 'map' ? 'active' : ''} onClick={() => setView('map')}>
            🗺 Map
          </button>
        </div>
      </div>

      <div className="filters card">
        <select value={filters.role} onChange={set('role')} aria-label="Role">
          <option value="">All roles</option>
          {Object.entries(JOB_ROLES).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
        <input type="date" value={filters.date} onChange={set('date')} aria-label="Date" />
        <select value={filters.minPay} onChange={set('minPay')} aria-label="Minimum pay">
          <option value="">Any pay</option>
          {[500, 800, 1000, 1500].map((v) => (
            <option key={v} value={v}>
              ₹{v}+
            </option>
          ))}
        </select>
        <select value={filters.maxKm} onChange={set('maxKm')} aria-label="Distance">
          <option value="">Any distance</option>
          {[2, 5, 10, 20].map((v) => (
            <option key={v} value={v}>
              Within {v} km
            </option>
          ))}
        </select>
        <label className="check">
          <input type="checkbox" checked={eligibleOnly} onChange={(e) => setEligibleOnly(e.target.checked)} />
          Only shifts I can take
        </label>
      </div>

      <ErrorBox error={shifts.error} onRetry={shifts.reload} />
      {shifts.loading && !shifts.data ? (
        <Spinner label="Finding shifts…" />
      ) : list.length === 0 ? (
        <Empty icon="🌙" title="No shifts match these filters">
          Try another date or role.
        </Empty>
      ) : view === 'map' ? (
        <ShiftsMap
          shifts={list}
          home={profile.data && { lat: profile.data.homeLat, lng: profile.data.homeLng }}
          onSelect={(s) => navigate(`/student/shifts/${s.id}`)}
          height={520}
        />
      ) : (
        <div className="grid-cards">
          {list.map((s) => (
            <ShiftCard key={s.id} shift={s} to={`/student/shifts/${s.id}`} />
          ))}
        </div>
      )}
    </div>
  );
}
