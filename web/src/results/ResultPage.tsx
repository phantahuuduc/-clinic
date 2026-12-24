import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router';
import { billing, clinical, type Encounter, type Prescription } from '@/api/schema';
import { openFile, openPdf } from '@/lib/files';
import { vnd } from '@/lib/format';
import { dayOf, dmy, full } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Loaded } from '@/ui/Bits';
import { Alert } from '@/ui/Form';
import { Qr } from '@/ui/TicketCard';
import { doseText } from './dose';

export function ResultPage() {
  const { id = '' } = useParams();
  const encounter = useQuery({ queryKey: ['result', id], queryFn: () => clinical.result(id) });
  return <div className="page"><Loaded query={encounter}>{(e) => <Result encounter={e} />}</Loaded></div>;
}

function Result({ encounter: e }: { encounter: Encounter }) {
  const open = useAction((work: () => Promise<void>) => work());
  const a = e.appointment;
  const current = e.prescriptions.find((p) => p.status === 'ISSUED');
  const n = e.notes;
  return (
    <>
      <div className="ph">
        <div><h1>{n.diagnosis ?? 'Kết quả khám'}</h1><p>{a.patientName}, {a.serviceName.toLowerCase()} với bác sĩ {a.doctorName}, {full(a.startAt)}.</p></div>
        <Link className="b" to="/ho-so">Về hồ sơ gia đình</Link>
      </div>
      <Alert>{open.message}</Alert>
      <div className="two">
        <div className="stack">
          <section className="box">
            <h2 className="h3">Đơn thuốc</h2>
            {current ? <Rx prescription={current} /> : <p className="mute">Lần khám này không kê thuốc.</p>}
            {current && <button type="button" className="b p" disabled={open.busy} onClick={() => void open.run(() => openPdf(() => clinical.myPdf(current.id)))}>Tải đơn thuốc PDF</button>}
            {e.prescriptions.some((p) => p.status === 'REPLACED') && <p className="note">Đơn này thay cho đơn trước. Không dùng đơn cũ nữa{current?.replaceReason ? `. Lý do: ${current.replaceReason}` : ''}.</p>}
          </section>
          {n.advice && <section className="box"><h2 className="h3">Lời dặn của bác sĩ</h2><p>{n.advice}</p>{n.followUpDate && <p><b>Tái khám khoảng {dmy(n.followUpDate)}.</b> {n.followUpNote}</p>}</section>}
          {e.addenda.length > 0 && <section className="box"><h2 className="h3">Bổ sung sau khám</h2><ul className="tl">{e.addenda.map((x) => <li key={x.at}>{x.content}<br /><span className="mute sm">{x.doctorName}, {full(x.at)}</span></li>)}</ul></section>}
        </div>
        <div className="stack">
          <section className="box">
            <h2 className="h3">Kết quả cận lâm sàng</h2>
            {e.orders.length === 0 && e.files.length === 0 && <p className="mute">Lần khám này không làm thêm xét nghiệm.</p>}
            <ul className="tl">
              {e.orders.map((o) => <li className="row sp" key={o.id}><span>{o.name}</span><span className="mute sm">{o.status === 'RESULT_LATER' ? 'Kết quả sẽ gửi sau' : o.status === 'NOT_DONE' ? 'Không làm' : 'Đã làm'}</span></li>)}
              {e.files.map((f) => (
                <li className="row sp" key={f.id}><span>{f.name}<br /><span className="mute sm">{dmy(dayOf(f.createdAt))}</span></span>
                  <button type="button" className="b s" disabled={open.busy} onClick={() => void open.run(() => openFile(() => clinical.myFile(f.id)))}>Mở tệp</button></li>
              ))}
            </ul>
          </section>
          <Bill appointmentId={a.id} />
        </div>
      </div>
    </>
  );
}

export const Rx = ({ prescription: p }: { prescription: Prescription }) => (
  <>
    <ol className="rxl">{p.items.map((d) => (
      <li key={d.medicineId}>
        <div className="row sp"><b>{d.name}</b><span>{d.quantity} {d.unit}</span></div>
        <p>{doseText(d)}</p>
      </li>
    ))}</ol>
    {p.note && <p>{p.note}</p>}
  </>
);

function Bill({ appointmentId }: { appointmentId: string }) {
  const invoice = useQuery({ queryKey: ['my-invoice', appointmentId], queryFn: () => billing.mine(appointmentId) });
  return (
    <section className="box">
      <h2 className="h3">Chi phí</h2>
      <Loaded query={invoice}>{(i) => (
        <>
          <table><tbody>
            {i.lines.map((l, n) => <tr key={n}><td>{l.name}</td><td className="r">{vnd(l.amount)}</td></tr>)}
            {i.invoice.discount > 0 && <tr><td>Giảm giá</td><td className="r">-{vnd(i.invoice.discount)}</td></tr>}
            {i.payments.map((p) => <tr key={p.id}><td className="mute">{p.kind === 'PAY' ? 'Đã trả' : 'Đã hoàn'} {p.method === 'CASH' ? 'tiền mặt' : 'chuyển khoản'}, {full(p.at)}</td><td className="r mute">{vnd(p.amount)}</td></tr>)}
          </tbody></table>
          <div className="sum"><span>{i.remaining > 0 ? 'Còn phải trả' : 'Đã trả đủ'}</span><b>{vnd(i.remaining || i.invoice.total)}</b></div>
          {i.vietQr && (
            <div className="payqr">
              <Qr text={i.vietQr} label={`Mã VietQR chuyển ${vnd(i.remaining)}`} />
              <p className="mute sm">Quét bằng ứng dụng ngân hàng, giữ nguyên nội dung {i.invoice.code}. Phòng khám đối chiếu rồi mới ghi nhận, nên trạng thái có thể đổi chậm vài phút.</p>
            </div>
          )}
        </>
      )}</Loaded>
    </section>
  );
}
