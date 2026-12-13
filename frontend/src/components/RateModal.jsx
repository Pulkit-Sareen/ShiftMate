import { useState } from 'react';
import { post } from '../api.js';
import { Button, Field, Modal, StarInput, useAction } from './ui.jsx';

/** Rate the other side of a completed shift. */
export default function RateModal({ applicationId, name, onClose, onDone }) {
  const [stars, setStars] = useState(5);
  const [comment, setComment] = useState('');
  const [busy, run] = useAction();

  const submit = async () => {
    const ok = await run('rate', () => post('/api/ratings', { applicationId, stars, comment }), 'Thanks for rating!');
    if (ok !== undefined) {
      onDone?.();
      onClose();
    }
  };

  return (
    <Modal title={`Rate ${name}`} onClose={onClose}>
      <div className="stack">
        <StarInput value={stars} onChange={setStars} />
        <Field label="Comment (optional)">
          <textarea rows={3} maxLength={500} value={comment} onChange={(e) => setComment(e.target.value)} placeholder="What went well? What could be better?" />
        </Field>
        <div className="row-end">
          <Button variant="ghost" onClick={onClose}>
            Later
          </Button>
          <Button busy={busy === 'rate'} onClick={submit}>
            Submit rating
          </Button>
        </div>
      </div>
    </Modal>
  );
}
