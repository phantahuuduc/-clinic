import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { type AppointmentView, booking, type ShiftView, shift } from '@/api/schema';
import { CancelDialog, MoveDialog } from '@/desk/SchedulePage';
import { phone } from '@/lib/format';
import { dmy, hm, weekdayName } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Loaded, StatusTag } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { isPast, refreshShifts } from './ShiftsPage';

/** Vòng đời một ca: nháp → công bố → (cho nghỉ → xử lý từng lịch → đóng). */
export function ShiftDialog({ shift: s, admin, onClose }: { shift: ShiftView; admin: boolean; onClose: () => void }) {
  const [cancelling, setCancelling] = useState(false);
  const act = useAction(async (work: () => Promise<unknown>, done: string, close = true) => { await work(); await refreshShifts(); toast(done); if (close) onClose(); });
  const past = isPast(s);
  return (
    <Dialog title={`${s.doctorName}, ${weekdayName(s.workDate).toLowerCase()} ${dmy(s.workDate)}`} wide onClose={onClose}>
      <div className="stack">
        <p>{hm(s.startAt)} đến {hm(s.cutFrom ?? s.endAt)}, khung {s.slotMin} phút, {s.openSlots} khung trống, {s.heldSlots} khung đã đặt. Nhận chèn tối đa {s.walkInLimit} khách.</p>
        {s.cancelReason && <p className="note">Lý do nghỉ: {s.cancelReason}</p>}
        <Alert>{act.message ?? Object.values(act.fields)[0]}</Alert>
        {s.status === 'DRAFT' && (
          <div className="row">
            {admin && <button type="button" className="b p" disabled={act.busy} onClick={() => void act.run(() => shift.publish(s.id), 'Đã công bố, khách đặt được ngay')}>Công bố ca</button>}
            <button type="button" className="b x" disabled={act.busy} onClick={() => void act.run(() => shift.discard(s.id), 'Đã xóa bản nháp')}>Xóa bản nháp</button>
            {!admin && <span className="mute sm">Đang chờ chủ phòng khám công bố.</span>}
          </div>
        )}
        {admin && s.status === 'PUBLISHED' && !past && !cancelling && <button type="button" className="b x" onClick={() => setCancelling(true)}>Cho nghỉ hoặc rút ngắn ca</button>}
        {cancelling && s.status === 'PUBLISHED' && <Cancel s={s} busy={act.busy} onSend={(from, reason) => void act.run(() => shift.cancel(s.id, { from, reason }), 'Đã khóa giờ trống. Xử lý từng lịch bên dưới.', false)} />}
        {admin && s.status === 'RESOLVING' && <Affected s={s} busy={act.busy} onClosed={() => void act.run(() => shift.close(s.id), 'Đã đóng ca')} />}
      </div>
    </Dialog>
  );
}

function Cancel({ s, busy, onSend }: { s: ShiftView; busy: boolean; onSend: (from: string | null, reason: string) => void }) {
  const [reason, setReason] = useState('');
  const [time, setTime] = useState('');
  return (
    <form className="stack" onSubmit={(e) => { e.preventDefault(); onSend(time ? new Date(`${s.workDate}T${time}:00+07:00`).toISOString() : null, reason); }}>
      <TextField label="Lý do (khách sẽ đọc được)" value={reason} onText={setReason} required maxLength={300} />
      <TextField label="Chỉ nghỉ từ lúc" type="time" value={time} onText={setTime} hint="Để trống nếu nghỉ cả ca" />
      <button className="b x" disabled={busy}>Khóa giờ trống</button>
    </form>
  );
}

function Affected({ s, busy, onClosed }: { s: ShiftView; busy: boolean; onClosed: () => void }) {
  const list = useQuery({ queryKey: ['affected', s.id], queryFn: () => booking.affected(s.id), refetchInterval: 10_000 });
  const [open, setOpen] = useState<{ a: AppointmentView; what: 'move' | 'cancel' } | null>(null);
  return (
    <>
      <Loaded query={list}>{(l) => l.length === 0 ? (
        <><p>Đã xử lý xong mọi lịch.</p><button type="button" className="b p" disabled={busy} onClick={onClosed}>Đóng ca</button></>
      ) : (
        <>
          <p>Còn {l.length} lịch phải chuyển hoặc hủy thì ca mới đóng được.</p>
          <ul className="tl">{l.map((a) => (
            <li className="row sp" key={a.id}>
              <span><b>{hm(a.startAt)}</b> {a.patientName} {a.patientPhone && <a href={`tel:${a.patientPhone}`}>{phone(a.patientPhone)}</a>}<br /><StatusTag status={a.status} /></span>
              {a.status === 'CHECKED_IN' ? <span className="mute sm">Đang chờ tại quầy, lễ tân chuyển sang bác sĩ khác</span> : (
                <span className="row"><button type="button" className="b s" onClick={() => setOpen({ a, what: 'move' })}>Chuyển lịch</button><button type="button" className="b s x" onClick={() => setOpen({ a, what: 'cancel' })}>Hủy và báo khách</button></span>
              )}
            </li>
          ))}</ul>
        </>
      )}</Loaded>
      {open?.what === 'move' && <MoveDialog a={open.a} onClose={() => setOpen(null)} />}
      {open?.what === 'cancel' && <CancelDialog a={open.a} clinicFault onClose={() => setOpen(null)} />}
    </>
  );
}
