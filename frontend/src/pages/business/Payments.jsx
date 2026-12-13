import { useState } from 'react';
import { get, post } from '../../api.js';
import { Button, ConfirmModal, Empty, ErrorBox, Spinner, Stat, StatusBadge, useAction, useLoad, useToast } from '../../components/ui.jsx';
import { useLiveRefresh } from '../../live.js';
import { APP_STATUS, PAYMENT_STATUS, fmtDay, fmtINR } from '../../utils.js';

function loadRazorpay() {
  if (window.Razorpay) return Promise.resolve();
  return new Promise((resolve, reject) => {
    const s = document.createElement('script');
    s.src = 'https://checkout.razorpay.com/v1/checkout.js';
    s.onload = resolve;
    s.onerror = () => reject(new Error('Could not load Razorpay. Check your internet connection.'));
    document.body.appendChild(s);
  });
}

export default function Payments() {
  const payments = useLoad(() => get('/api/business/payments'));
  const [busy, run] = useAction();
  const toast = useToast();
  const [demo, setDemo] = useState(null);
  useLiveRefresh(() => payments.reload(true));

  const pay = async (p) => {
    const order = await run(`pay-${p.id}`, () => post(`/api/business/payments/${p.id}/order`));
    if (!order) return;
    if (order.mode === 'DEMO') {
      setDemo({ payment: p, order });
      return;
    }
    try {
      await loadRazorpay();
    } catch (e) {
      toast(e.message, 'error');
      return;
    }
    const rzp = new window.Razorpay({
      key: order.keyId,
      amount: order.amountPaise,
      currency: order.currency,
      name: 'ShiftMate',
      description: order.description,
      order_id: order.orderId,
      theme: { color: '#6d5dfc' },
      handler: async (resp) => {
        const res = await run(`pay-${p.id}`, () =>
          post(`/api/business/payments/${p.id}/verify`, {
            razorpayOrderId: resp.razorpay_order_id,
            razorpayPaymentId: resp.razorpay_payment_id,
            razorpaySignature: resp.razorpay_signature,
          }), 'Payment successful - money is held until the student checks out');
        if (res) payments.reload(true);
      },
    });
    rzp.open();
  };

  const list = payments.data || [];
  const due = list.filter((p) => p.status === 'PENDING');
  const held = list.filter((p) => p.status === 'FUNDED');
  const paid = list.filter((p) => p.status === 'RELEASED');
  const sum = (arr) => arr.reduce((n, p) => n + Number(p.amount), 0);

  return (
    <div className="stack-lg">
      <h1>Payments</h1>
      <p className="muted">
        Pay for each booking in advance. ShiftMate holds the money and releases it to the student when they check out. If they
        don't turn up, it's refunded to you.
      </p>
      <div className="stats-row">
        <Stat label="To pay" value={fmtINR(sum(due))} tone={due.length ? 'amber' : undefined} sub={`${due.length} bookings`} />
        <Stat label="Held" value={fmtINR(sum(held))} sub="Released after check-out" />
        <Stat label="Paid to students" value={fmtINR(sum(paid))} tone="green" />
      </div>
      <ErrorBox error={payments.error} onRetry={payments.reload} />
      {payments.loading && !payments.data ? (
        <Spinner />
      ) : list.length === 0 ? (
        <Empty icon="💳" title="No payments yet">
          A payment is created every time you book a student.
        </Empty>
      ) : (
        <div className="card list">
          {list.map((p) => (
            <div className="list-row" key={p.id}>
              <div>
                <strong>{p.studentName}</strong>
                <div className="muted small">
                  {p.shiftTitle} · {fmtDay(p.shiftStartAt)} · <StatusBadge map={APP_STATUS} value={p.applicationStatus} />
                </div>
              </div>
              <div className="right row">
                <div>
                  <strong>{fmtINR(p.amount)}</strong>
                  <div>
                    <StatusBadge map={PAYMENT_STATUS} value={p.status} />
                  </div>
                </div>
                {p.status === 'PENDING' && (
                  <Button size="sm" busy={busy === `pay-${p.id}`} onClick={() => pay(p)}>
                    Pay
                  </Button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {demo && (
        <ConfirmModal
          title="Demo payment"
          confirmLabel={`Pay ${fmtINR(demo.payment.amount)}`}
          busy={busy === 'demo'}
          onClose={() => setDemo(null)}
          onConfirm={async () => {
            const res = await run('demo', () => post(`/api/business/payments/${demo.payment.id}/verify`, {}), 'Payment recorded (demo mode)');
            setDemo(null);
            if (res) payments.reload(true);
          }}
        >
          <p>
            The server is in <strong>demo payment mode</strong>, so no real money moves. Set <code>PAYMENT_MODE=razorpay</code> with
            your Razorpay test keys to use the real checkout.
          </p>
          <p className="muted small">
            {demo.payment.studentName} · {demo.payment.shiftTitle}
          </p>
        </ConfirmModal>
      )}
    </div>
  );
}
