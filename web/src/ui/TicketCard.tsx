import QRCode from 'qrcode';
import { type PointerEvent, useEffect, useState } from 'react';
import type { Position, Ticket } from '@/api/schema';
import { dayName, dayOf, dmy, hm, today } from '@/lib/time';

const place = (q: Position, room: string) => {
  if (q.status === 'CALLED') return `Mời vào phòng ${room}`;
  if (q.status === 'IN_ROOM') return 'Đang khám';
  if (q.status === 'WAITING_RESULT') return 'Chờ kết quả cận lâm sàng';
  if (q.status === 'SKIPPED') return 'Đã gọi mà không gặp bạn, báo quầy tiếp đón';
  return q.ahead > 0 ? `Còn ${q.ahead} người trước bạn` : 'Bạn là người kế tiếp';
};

function tilt(e: PointerEvent<HTMLElement>) {
  if (e.pointerType !== 'mouse' || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  const box = e.currentTarget.getBoundingClientRect();
  e.currentTarget.style.setProperty('--rx', `${((0.5 - (e.clientY - box.top) / box.height) * 7).toFixed(1)}deg`);
  e.currentTarget.style.setProperty('--ry', `${(((e.clientX - box.left) / box.width - 0.5) * 9).toFixed(1)}deg`);
}

function flat(e: PointerEvent<HTMLElement>) {
  e.currentTarget.style.removeProperty('--rx');
  e.currentTarget.style.removeProperty('--ry');
}

/** Thẻ hẹn có mã QR; khi đã tiếp đón thì đổi sang số thứ tự và số người còn trước. */
export function TicketCard({ ticket: { appointment: a, qr, queue }, fresh }: { ticket: Ticket; fresh?: boolean }) {
  const day = dayOf(a.startAt);
  const active = queue && queue.status !== 'DONE' && queue.status !== 'CANCELLED';
  return (
    <aside className={fresh ? 'tk new' : 'tk'} aria-label="Thẻ hẹn" onPointerMove={tilt} onPointerLeave={flat}>
      <div className="a">
        <div className="row sp lt"><span>{dayName(day)}, {dmy(day)}</span><span>{a.code}</span></div>
        <div className="big">{active ? queue.label : hm(a.startAt)}</div>
        {active && <p className="place" role="status">{place(queue, a.roomName)}</p>}
        {a.delayMin > 0 && day === today() && <p className="sm">Bác sĩ đang trễ khoảng {a.delayMin} phút</p>}
        <dl>
          <div><dt>Người khám</dt><dd>{a.patientName}</dd></div>
          <div><dt>Bác sĩ {a.doctorName}</dt><dd>{a.serviceName}, {a.roomName.toLowerCase()}</dd></div>
        </dl>
      </div>
      <div className="z">
        {!qr ? <p className="sm center">Phiếu thu có tại quầy sau khi khám xong.</p> : a.status === 'PENDING' ? <p className="sm center">Phòng khám sẽ xác nhận trước {a.confirmDeadline ? `${hm(a.confirmDeadline)} ngày ${dmy(dayOf(a.confirmDeadline))}` : 'giờ khám'}. Mã QR hiện ở đây sau khi được xác nhận.</p> : (
          <><Qr text={qr} /><p className="sm center">Đưa mã này cho lễ tân khi đến</p></>
        )}
      </div>
    </aside>
  );
}

export function Qr({ text, label = 'Mã QR' }: { text: string; label?: string }) {
  const [svg, setSvg] = useState('');
  useEffect(() => {
    let gone = false;
    void QRCode.toString(text, { type: 'svg', margin: 0, errorCorrectionLevel: 'M' }).then((s) => { if (!gone) setSvg(s); });
    return () => { gone = true; };
  }, [text]);
  return <div className="qr" role="img" aria-label={label} dangerouslySetInnerHTML={{ __html: svg }} />;
}
