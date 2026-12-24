import { type FormEvent, useRef, useState } from 'react';
import { billing } from '@/api/schema';
import { vnd } from '@/lib/format';
import { newKey, useAction } from '@/lib/useAction';
import { Alert, Segment, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { refreshBilling } from './BillingPage';
import { digits, partsOf, type Way } from './parts';

/** Thu tiền mặt, chuyển khoản hoặc cả hai trong một lần. Khách trả một phần thì phần còn lại thành nợ. */
export function PayForm({ invoiceId, remaining }: { invoiceId: string; remaining: number }) {
  const [way, setWay] = useState<Way>('CASH');
  const [amount, setAmount] = useState(remaining);
  const [cash, setCash] = useState(0);
  const [ref, setRef] = useState('');
  const [given, setGiven] = useState(0);
  const key = useRef(newKey());
  const parts = partsOf(way, amount, cash, ref);
  const send = useAction(async () => {
    try {
      const d = await billing.pay(invoiceId, key.current, { parts });
      toast(d.remaining === 0 ? 'Đã thu đủ' : `Đã ghi nhận, còn nợ ${vnd(d.remaining)}`);
      await refreshBilling();
    } finally {
      key.current = newKey();
    }
  });
  const cashDue = parts.find((p) => p.method === 'CASH')?.amount ?? 0;
  const change = given - cashDue;
  return (
    <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
      <Segment label="Hình thức" value={way} options={[['CASH', 'Tiền mặt'], ['TRANSFER', 'Chuyển khoản'], ['BOTH', 'Cả hai']]} onPick={(w) => { setWay(w); send.reset(); }} />
      <TextField label="Tổng thu lần này" inputMode="numeric" value={amount.toLocaleString('vi-VN')} onText={(v) => setAmount(digits(v))} error={send.fields.amount} hint={amount < remaining ? `Khách còn nợ ${vnd(remaining - amount)}` : undefined} />
      {way === 'BOTH' && <TextField label="Trong đó tiền mặt" inputMode="numeric" value={cash.toLocaleString('vi-VN')} onText={(v) => setCash(digits(v))} hint={`Chuyển khoản ${vnd(Math.max(0, amount - cash))}`} />}
      {way !== 'TRANSFER' && <TextField label="Khách đưa (để tính tiền thối)" inputMode="numeric" value={given ? given.toLocaleString('vi-VN') : ''} onText={(v) => setGiven(digits(v))} hint={given > 0 ? (change >= 0 ? `Thối lại ${vnd(change)}` : `Còn thiếu ${vnd(-change)}`) : undefined} />}
      {way !== 'CASH' && <TextField label="Mã giao dịch ngân hàng" value={ref} onText={setRef} autoComplete="off" required error={send.fields.bankRef} hint="Nhập sau khi thấy tiền đã về tài khoản" />}
      <Alert>{send.message}</Alert>
      <button className="b p" disabled={send.busy || amount <= 0}>Ghi nhận đã thu {vnd(amount)}</button>
    </form>
  );
}
