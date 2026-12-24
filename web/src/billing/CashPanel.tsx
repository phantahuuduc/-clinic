import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { billing, type CashShift, type Method, type Request } from '@/api/schema';
import { vnd } from '@/lib/format';
import { full, hm } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Segment, TextArea, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { refreshBilling } from './BillingPage';
import { digits } from './parts';

export const useCashShift = () => useQuery({ queryKey: ['cash-shift'], queryFn: billing.current, refetchInterval: 15_000 });

export function CashPanel() {
  const current = useCashShift();
  const approved = useQuery({ queryKey: ['requests', 'APPROVED'], queryFn: () => billing.requests({ status: 'APPROVED' }), refetchInterval: 15_000 });
  const refunds = approved.data?.filter((r) => r.kind === 'REFUND') ?? [];
  return (
    <aside className="cash side">
      <section>
        <h2>Ca thu ngân</h2>
        <Loaded query={current}>{({ shift }) => (shift ? <Open shift={shift} /> : <Start />)}</Loaded>
      </section>
      {refunds.length > 0 && <section><h2>Hoàn tiền đã duyệt</h2><ul>{refunds.map((r) => <Refund key={r.id} request={r} />)}</ul></section>}
    </aside>
  );
}

function Start() {
  const [cash, setCash] = useState(0);
  const send = useAction(async () => { await billing.open({ openingCash: cash }); await refreshBilling(); toast('Đã mở ca thu ngân'); });
  return (
    <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
      <p className="mute sm">Đếm tiền có sẵn trong két rồi mở ca để bắt đầu thu.</p>
      <TextField label="Tiền đầu ca" inputMode="numeric" value={cash.toLocaleString('vi-VN')} onText={(v) => setCash(digits(v))} error={send.fields.openingCash} />
      <Alert>{send.message}</Alert>
      <button className="b p" disabled={send.busy}>Mở ca</button>
    </form>
  );
}

function Open({ shift: s }: { shift: CashShift }) {
  const [closing, setClosing] = useState(false);
  const rows: [string, number][] = [['Tiền đầu ca', s.openingCash], ['Thu tiền mặt', s.cashIn], ['Hoàn tiền mặt', -s.cashOut], ['Thu chuyển khoản', s.transferIn], ['Hoàn chuyển khoản', -s.transferOut]];
  return (
    <>
      <p className="mute sm">Mở lúc {full(s.openedAt)}</p>
      <dl className="money">
        {rows.filter(([, v], i) => i === 0 || v !== 0).map(([k, v]) => <div className="row sp" key={k}><dt>{k}</dt><dd>{vnd(v)}</dd></div>)}
        <div className="row sp"><dt>Tiền mặt phải có</dt><dd><b>{vnd(s.expectedCash)}</b></dd></div>
      </dl>
      <button type="button" className="b" onClick={() => setClosing(true)}>Đếm tiền và đóng ca</button>
      {closing && <CloseDialog shift={s} onClose={() => setClosing(false)} />}
    </>
  );
}

function CloseDialog({ shift: s, onClose }: { shift: CashShift; onClose: () => void }) {
  const [counted, setCounted] = useState<number | null>(null);
  const [reason, setReason] = useState('');
  const [note, setNote] = useState('');
  const diff = counted === null ? 0 : counted - s.expectedCash;
  const send = useAction(async () => {
    await billing.close({ countedCash: counted ?? 0, diffReason: reason || null, handoverNote: note || null });
    await refreshBilling();
    toast('Đã đóng ca thu ngân');
    onClose();
  });
  return (
    <Dialog title="Đóng ca thu ngân" onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <p>Đếm tiền trong két rồi nhập số thực tế. Số phải có là <b>{vnd(s.expectedCash)}</b>.</p>
        <TextField label="Tiền mặt đếm được" inputMode="numeric" value={counted === null ? '' : counted.toLocaleString('vi-VN')} onText={(v) => setCounted(digits(v))} required error={send.fields.countedCash} hint={diff !== 0 ? `${diff > 0 ? 'Thừa' : 'Thiếu'} ${vnd(Math.abs(diff))}` : undefined} />
        {diff !== 0 && <TextField label="Giải trình chênh lệch" value={reason} onText={setReason} maxLength={300} required error={send.fields.diffReason} />}
        {s.unpaidInvoices > 0 && <TextArea label={`Bàn giao ${s.unpaidInvoices} phiếu chưa thu đủ`} value={note} onText={setNote} maxLength={300} required error={send.fields.handoverNote} />}
        <Alert>{send.message}</Alert>
        <button className="b p" disabled={send.busy || counted === null}>Đóng ca</button>
      </form>
    </Dialog>
  );
}

function Refund({ request: r }: { request: Request }) {
  const [open, setOpen] = useState(false);
  const [method, setMethod] = useState<Method>('CASH');
  const [ref, setRef] = useState('');
  const send = useAction(async () => { await billing.execute(r.id, { method, bankRef: ref || null }); await refreshBilling(); toast('Đã ghi nhận hoàn tiền'); setOpen(false); });
  return (
    <li>
      <b>{vnd(r.amount)}</b> cho {r.patientName}<br /><span className="mute sm">{r.reason}. Duyệt lúc {r.decidedAt && hm(r.decidedAt)}</span>
      <div><button type="button" className="b s" onClick={() => setOpen(true)}>Chi tiền hoàn</button></div>
      {open && (
        <Dialog title={`Hoàn ${vnd(r.amount)} cho ${r.patientName}`} onClose={() => setOpen(false)}>
          <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
            <Segment label="Hình thức hoàn" value={method} options={[['CASH', 'Tiền mặt'], ['TRANSFER', 'Chuyển khoản']]} onPick={setMethod} />
            {method === 'TRANSFER' && <TextField label="Mã giao dịch ngân hàng" value={ref} onText={setRef} required error={send.fields.bankRef} />}
            <Alert>{send.message}</Alert>
            <button className="b p" disabled={send.busy}>Đã trả tiền cho khách</button>
          </form>
        </Dialog>
      )}
    </li>
  );
}
