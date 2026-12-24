import { useQuery } from '@tanstack/react-query';
import { useDeferredValue, useState } from 'react';
import { queryClient } from '@/api/queries';
import { billing, type InvoiceDetail, type InvoiceStatus, type InvoiceSummary } from '@/api/schema';
import { INVOICE, phone, vnd } from '@/lib/format';
import { addDays, full, today } from '@/lib/time';
import { openPdf } from '@/lib/files';
import { useAction } from '@/lib/useAction';
import { clinical } from '@/api/schema';
import { Head, Loaded } from '@/ui/Bits';
import { Alert, Segment, TextField } from '@/ui/Form';
import { Qr } from '@/ui/TicketCard';
import { CashPanel, useCashShift } from './CashPanel';
import { PayForm } from './PayForm';
import { RequestDialog } from './RequestDialog';

export const refreshBilling = () => queryClient.invalidateQueries({ predicate: (q) => ['invoices', 'invoice', 'cash-shift', 'requests'].includes(String(q.queryKey[0])) });

type View = 'open' | 'paid' | 'all';

export function BillingPage() {
  const [view, setView] = useState<View>('open');
  const [q, setQ] = useState('');
  const [picked, setPicked] = useState('');
  const text = useDeferredValue(q.trim());
  const list = useQuery({
    queryKey: ['invoices', view, text],
    queryFn: async () => {
      // Phiếu chưa thu lấy cả của những ngày trước, vì nợ cũ cũng thu ở đây.
      const from = view === 'open' ? null : today();
      const pages = await Promise.all((view === 'open' ? (['ISSUED', 'PARTIAL'] as InvoiceStatus[]) : view === 'paid' ? (['PAID'] as InvoiceStatus[]) : [null]).map((status) => billing.invoices({ status, from: text ? null : from, to: text ? null : addDays(today(), 1), q: text, size: 100 })));
      return pages.flatMap((p) => p.items);
    },
    refetchInterval: 8000,
    placeholderData: (old) => old,
  });
  const id = list.data?.some((i) => i.id === picked) || picked ? picked || list.data?.[0]?.id : list.data?.[0]?.id;
  return (
    <div className="page">
      <Head title="Thu phí" />
      <div className="bill">
        <div className="bl">
          <Segment label="Lọc phiếu" value={view} options={[['open', 'Cần thu'], ['paid', 'Đã thu'], ['all', 'Hôm nay']]} onPick={(v) => { setView(v); setPicked(''); }} />
          <TextField label="Mã phiếu, số điện thoại, tên" value={q} onText={setQ} autoComplete="off" />
          <Loaded query={list} empty={<p className="mute">Không có phiếu nào.</p>}>{(l) => l.map((i) => <Item key={i.id} i={i} on={i.id === id} onPick={() => setPicked(i.id)} />)}</Loaded>
        </div>
        <div className="bm">{id ? <Detail key={id} id={id} /> : <p className="mute">Chưa có ca nào khám xong cần thu tiền.</p>}</div>
        <CashPanel />
      </div>
    </div>
  );
}

const Item = ({ i, on, onPick }: { i: InvoiceSummary; on: boolean; onPick: () => void }) => (
  <button type="button" className={on ? 'q sel two2' : 'q two2'} aria-pressed={on} onClick={onPick}>
    <b>{i.patientName}</b><span>{vnd(i.status === 'PARTIAL' ? i.total - i.paid : i.total)}</span>
    <span className={i.status === 'PAID' ? 'sm ok' : ['ISSUED', 'PARTIAL'].includes(i.status) ? 'sm hot' : 'sm mute'}>{INVOICE[i.status]}</span><span className="mute sm">{i.code}</span>
  </button>
);

function Detail({ id }: { id: string }) {
  const invoice = useQuery({ queryKey: ['invoice', id], queryFn: () => billing.invoice(id), refetchInterval: 15_000 });
  return <Loaded query={invoice}>{(d) => <Sheet detail={d} />}</Loaded>;
}

function Sheet({ detail: d }: { detail: InvoiceDetail }) {
  const i = d.invoice;
  const shift = useCashShift();
  const [asking, setAsking] = useState(false);
  const open = useAction((work: () => Promise<void>) => work());
  const refundable = i.status === 'PAID' && i.paid > i.refunded;
  const payable = i.status === 'ISSUED' || i.status === 'PARTIAL';
  return (
    <>
      <div className="row sp"><h2 className="fname">{i.patientName}</h2><span className="mute">{i.code}</span></div>
      <p className="mute">Bác sĩ {i.doctorName}, {i.issuedAt ? `khám xong ${full(i.issuedAt)}` : 'đang khám'}{i.patientPhone && `, ${phone(i.patientPhone)}`}</p>
      {d.otherDebt > 0 && <p className="note gap">Khách còn nợ {vnd(d.otherDebt)} ở phiếu khác. Tìm theo số điện thoại để thu cùng lúc.</p>}
      <table className="gap">
        <thead><tr><th>Dịch vụ</th><th className="r">Thành tiền</th></tr></thead>
        <tbody>
          {d.lines.map((l, n) => <tr key={n}><td>{l.name}</td><td className="r">{vnd(l.amount)}</td></tr>)}
          {i.discount > 0 && <tr><td>Giảm giá đã duyệt</td><td className="r">-{vnd(i.discount)}</td></tr>}
          {d.payments.map((p) => (
            <tr key={p.id}><td className="mute">{p.kind === 'PAY' ? 'Đã thu' : 'Đã hoàn'} {p.method === 'CASH' ? 'tiền mặt' : `chuyển khoản ${p.bankRef}`}, {full(p.at)}</td><td className="r mute">{p.kind === 'PAY' ? '-' : '+'}{vnd(p.amount)}</td></tr>
          ))}
        </tbody>
      </table>
      <div className="sum"><span>{i.status === 'DRAFT' ? 'Tạm tính, bác sĩ chưa hoàn tất' : i.status === 'VOID' ? 'Phiếu đã hủy' : d.remaining > 0 ? 'Còn phải thu' : 'Đã thu đủ'}</span><b>{vnd(d.remaining || i.total)}</b></div>
      {d.requests.filter((r) => r.status === 'PENDING' || r.status === 'APPROVED').map((r) => (r.status === 'PENDING' || r.kind === 'REFUND') && (
        <p className="info gap" key={r.id}>{r.kind === 'DISCOUNT' ? 'Xin giảm' : 'Hoàn tiền'} {vnd(r.amount)}: {r.reason}. {r.status === 'PENDING' ? 'Đang chờ chủ phòng khám duyệt.' : 'Đã duyệt, chi tiền ở khung bên phải.'}</p>
      ))}
      {payable && (shift.data?.shift ? (
        <div className="payrow">
          <PayForm key={d.remaining} invoiceId={i.id} remaining={d.remaining} />
          {d.vietQr && <figure className="vq"><Qr text={d.vietQr} label={`Mã VietQR ${vnd(d.remaining)}`} /><figcaption className="mute sm">VietQR {vnd(d.remaining)}<br />{d.bankHolder}<br />{d.bankAccount}<br />Nội dung {i.code}</figcaption></figure>}
        </div>
      ) : shift.data && <p className="note gap">Mở ca thu ngân ở khung bên phải trước khi thu tiền.</p>)}
      <Alert>{open.message}</Alert>
      <div className="row gap">
        {i.paid > 0 && <button type="button" className={i.status === 'PAID' ? 'b p' : 'b'} disabled={open.busy} onClick={() => void open.run(() => openPdf(() => billing.receipt(i.id)))}>In biên lai</button>}
        {i.status !== 'DRAFT' && i.status !== 'VOID' && <button type="button" className="b" disabled={open.busy} onClick={() => void open.run(() => openPdf(async () => clinical.deskPdf((await clinical.deskPrescription(i.appointmentId)).id)))}>In đơn thuốc</button>}
        {(payable || i.status === 'DRAFT') && <button type="button" className="b" onClick={() => setAsking(true)}>Xin giảm giá</button>}
        {refundable && <button type="button" className="b" onClick={() => setAsking(true)}>Lập yêu cầu hoàn tiền</button>}
      </div>
      {asking && <RequestDialog detail={d} kind={refundable ? 'REFUND' : 'DISCOUNT'} onClose={() => setAsking(false)} />}
    </>
  );
}
