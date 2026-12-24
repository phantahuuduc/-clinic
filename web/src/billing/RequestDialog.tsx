import { type FormEvent, useState } from 'react';
import { billing, type InvoiceDetail, type RequestKind } from '@/api/schema';
import { vnd } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { Dialog } from '@/ui/Dialog';
import { Alert, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { refreshBilling } from './BillingPage';
import { digits } from './parts';

export function RequestDialog({ detail: d, kind, onClose }: { detail: InvoiceDetail; kind: RequestKind; onClose: () => void }) {
  const refund = kind === 'REFUND';
  const most = refund ? d.invoice.paid - d.invoice.refunded : d.invoice.total - d.invoice.paid;
  const [amount, setAmount] = useState(0);
  const [reason, setReason] = useState('');
  const send = useAction(async () => {
    await billing.request(d.invoice.id, { kind, amount, reason });
    await refreshBilling();
    toast('Đã gửi chủ phòng khám duyệt');
    onClose();
  });
  return (
    <Dialog title={refund ? 'Yêu cầu hoàn tiền' : 'Xin giảm giá'} onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <p>Phiếu {d.invoice.code} của {d.invoice.patientName}. Chủ phòng khám phải duyệt thì mới có hiệu lực.</p>
        <TextField label={refund ? 'Số tiền hoàn' : 'Số tiền giảm'} inputMode="numeric" value={amount ? amount.toLocaleString('vi-VN') : ''} onText={(v) => setAmount(digits(v))} required error={send.fields.amount} hint={`Tối đa ${vnd(most)}`} />
        <TextField label="Lý do" value={reason} onText={setReason} maxLength={300} required error={send.fields.reason} />
        <Alert>{send.message}</Alert>
        <button className="b p" disabled={send.busy}>Gửi duyệt</button>
      </form>
    </Dialog>
  );
}
