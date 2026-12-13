import { useState } from 'react';
import { get } from '../../api.js';
import ShiftCard from '../../components/ShiftCard.jsx';
import { ApplicationActions } from '../../components/StudentActions.jsx';
import { Empty, ErrorBox, Spinner, useLoad } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';

const TABS = [
  ['upcoming', 'Upcoming', (a) => a.status === 'ACCEPTED' || a.status === 'CHECKED_IN'],
  ['offers', 'Offers', (a) => a.status === 'OFFERED'],
  ['applied', 'Applied', (a) => a.status === 'APPLIED'],
  ['past', 'Past', (a) => !['ACCEPTED', 'CHECKED_IN', 'OFFERED', 'APPLIED'].includes(a.status)],
];

export default function MyShifts() {
  const apps = useLoad(() => get('/api/student/applications'));
  const [tab, setTab] = useState('upcoming');
  useLiveRefresh(() => apps.reload(true));

  const all = apps.data || [];
  const [, , filter] = TABS.find(([k]) => k === tab);
  let list = all.filter(filter);
  if (tab !== 'past') list = [...list].sort((a, b) => new Date(a.shift.startAt) - new Date(b.shift.startAt));

  return (
    <div className="stack-lg">
      <h1>My shifts</h1>
      <div className="tabs">
        {TABS.map(([key, label, f]) => {
          const count = all.filter(f).length;
          return (
            <button key={key} className={tab === key ? 'active' : ''} onClick={() => setTab(key)}>
              {label}
              {count > 0 && <span className="tab-count">{count}</span>}
            </button>
          );
        })}
      </div>
      <ErrorBox error={apps.error} onRetry={apps.reload} />
      {apps.loading && !apps.data ? (
        <Spinner />
      ) : list.length === 0 ? (
        <Empty icon={tab === 'offers' ? '⚡' : '📅'} title={`Nothing in ${TABS.find(([k]) => k === tab)[1].toLowerCase()}`}>
          {tab === 'offers'
            ? "When a booked student cancels, you may get an offer here. Keep your availability up to date."
            : 'Find shifts and apply to see them here.'}
        </Empty>
      ) : (
        <div className="stack">
          {list.map((a) => (
            <ShiftCard
              key={a.id}
              shift={{ ...a.shift, myStatus: a.status }}
              to={`/student/shifts/${a.shift.id}`}
              showMatch={false}
              footer={<ApplicationActions app={a} onChange={() => apps.reload(true)} />}
            />
          ))}
        </div>
      )}
    </div>
  );
}
