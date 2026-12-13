import { useState } from 'react';
import { del, get, post } from '../../api.js';
import { Button, Empty, ErrorBox, Field, Spinner, useAction, useLoad } from '../../components/ui.jsx';
import { atTime, fmtRange, toLocalInput } from '../../utils.js';

function nextWeekday(target) {
  // 5 = Friday, 6 = Saturday
  const today = new Date().getDay();
  return (target - today + 7) % 7;
}

const PRESETS = [
  ['Tonight 6 PM – 2 AM', () => [atTime(0, 18), atTime(1, 2)]],
  ['Tomorrow night', () => [atTime(1, 18), atTime(2, 2)]],
  ['Friday night', () => [atTime(nextWeekday(5), 18), atTime(nextWeekday(5) + 1, 3)]],
  ['Saturday night', () => [atTime(nextWeekday(6), 18), atTime(nextWeekday(6) + 1, 3)]],
  ['Sunday daytime', () => [atTime(nextWeekday(0), 10), atTime(nextWeekday(0), 18)]],
];

export default function Availability() {
  const windows = useLoad(() => get('/api/student/availability'));
  const [start, setStart] = useState(toLocalInput(atTime(0, 18)));
  const [end, setEnd] = useState(toLocalInput(atTime(1, 2)));
  const [busy, run] = useAction();

  const add = async (s = start, e = end) => {
    const res = await run('add', () => post('/api/student/availability', { startAt: s, endAt: e }), 'Availability added');
    if (res) windows.reload(true);
  };

  return (
    <div className="stack-lg">
      <div>
        <h1>When are you free?</h1>
        <p className="muted">
          We only offer you shifts that fit these times. Night shifts can run past midnight; just pick the right end date.
        </p>
      </div>

      <section className="card stack">
        <strong>Quick add</strong>
        <div className="row wrap">
          {PRESETS.map(([label, fn]) => (
            <button
              key={label}
              className="chip-btn chip-btn-dark"
              disabled={busy === 'add'}
              onClick={() => {
                const [s, e] = fn();
                add(toLocalInput(s), toLocalInput(e));
              }}
            >
              + {label}
            </button>
          ))}
        </div>
        <div className="grid-2">
          <Field label="From">
            <input type="datetime-local" value={start} onChange={(e) => setStart(e.target.value)} />
          </Field>
          <Field label="Until">
            <input type="datetime-local" value={end} onChange={(e) => setEnd(e.target.value)} />
          </Field>
        </div>
        <Button busy={busy === 'add'} onClick={() => add()}>
          Add time
        </Button>
      </section>

      <section className="stack">
        <h2>Your upcoming free time</h2>
        <ErrorBox error={windows.error} onRetry={windows.reload} />
        {windows.loading && !windows.data ? (
          <Spinner />
        ) : windows.data?.length === 0 ? (
          <Empty icon="🕗" title="No availability added">
            Add a few evenings so we can match you with shifts and send you offers.
          </Empty>
        ) : (
          <div className="list card">
            {windows.data?.map((w) => (
              <div className="list-row" key={w.id}>
                <span>🟢 {fmtRange(w.startAt, w.endAt)}</span>
                <button
                  className="link danger"
                  onClick={async () => {
                    const ok = await run(`del-${w.id}`, () => del(`/api/student/availability/${w.id}`));
                    if (ok !== undefined) windows.setData((list) => list.filter((x) => x.id !== w.id));
                  }}
                >
                  Remove
                </button>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
