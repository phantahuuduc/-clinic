import { useState } from 'react';
import { type PriorityReason, type QueueEntry, reception, type RoomQueue, shift } from '@/api/schema';
import { PRIORITY } from '@/lib/format';
import { dmy, now } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Dialog } from '@/ui/Dialog';
import { Alert, Select, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { entryNote, refreshDesk } from './DeskPage';

/** Mọi việc lễ tân làm được với một số trong hàng đợi. */
export function TicketDialog({ entry: e, rooms, onClose }: { entry: QueueEntry; rooms: RoomQueue[]; onClose: () => void }) {
  const [priority, setPriority] = useState<PriorityReason | ''>(e.priorityReason ?? '');
  const [leaving, setLeaving] = useState(false);
  const [reason, setReason] = useState('');
  const [target, setTarget] = useState('');
  const act = useAction(async (work: () => Promise<unknown>, done: string) => { await work(); await refreshDesk(); toast(done); onClose(); });
  const own = rooms.flatMap((r) => r.shifts).find((s) => s.shiftId === e.shiftId);
  const [delay, setDelay] = useState(String(own?.delayMin ?? 0));
  const others = rooms.flatMap((r) => r.shifts.map((s) => ({ ...s, room: r.roomName }))).filter((s) => s.shiftId !== e.shiftId && Date.parse(s.endAt) > now().getTime());
  const inLine = e.status === 'WAITING' || e.status === 'SKIPPED';
  return (
    <Dialog title={`${e.label}, ${e.patientName}`} wide onClose={onClose}>
      <div className="stack">
        <p>{e.serviceName}, bác sĩ {e.doctorName}. {entryNote(e)}. Sinh {dmy(e.patientDob)}.</p>
        <Alert>{act.message ?? act.fields.reason}</Alert>
        <div className="row">
          {e.status === 'SKIPPED' && <button type="button" className="b p" disabled={act.busy} onClick={() => void act.run(() => reception.comeBack(e.id), 'Khách đứng ngay sau người kế tiếp')}>Khách đã quay lại</button>}
          {e.status === 'WAITING_RESULT' && <button type="button" className="b p" disabled={act.busy} onClick={() => void act.run(() => reception.deskResultReady(e.id), 'Đã đưa khách lại hàng đợi')}>Đã có kết quả</button>}
          {!['IN_ROOM', 'DONE', 'CANCELLED'].includes(e.status) && !leaving && <button type="button" className="b x" onClick={() => setLeaving(true)}>Khách bỏ về</button>}
        </div>
        {leaving && (
          <form className="row end" onSubmit={(ev) => { ev.preventDefault(); void act.run(() => reception.leave(e.id, { reason }), 'Đã đóng lượt khám và hủy phiếu thu nháp'); }}>
            <TextField label="Vì sao khách về" value={reason} onText={setReason} maxLength={300} required /><button className="b x" disabled={act.busy}>Đóng lượt khám</button>
          </form>
        )}
        {inLine && (
          <form className="row end" onSubmit={(ev) => { ev.preventDefault(); void act.run(() => reception.prioritise(e.id, { reason: priority || null }), 'Đã cập nhật thứ tự ưu tiên'); }}>
            <Select label="Ưu tiên" value={priority} onText={(v) => setPriority(v as PriorityReason | '')}><option value="">Không ưu tiên</option>{Object.entries(PRIORITY).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</Select>
            <button className="b" disabled={act.busy || priority === (e.priorityReason ?? '')}>Lưu ưu tiên</button>
          </form>
        )}
        {inLine && others.length > 0 && (
          <form className="row end" onSubmit={(ev) => { ev.preventDefault(); void act.run(() => reception.transfer(e.id, { shiftId: target }), 'Đã chuyển khách, thứ tự chờ giữ nguyên'); }}>
            <Select label="Chuyển sang bác sĩ khác" value={target} onText={setTarget}><option value="">Chọn bác sĩ đang trực</option>{others.map((s) => <option key={s.shiftId} value={s.shiftId}>{s.doctorName}, {s.room.toLowerCase()}</option>)}</Select>
            <button className="b" disabled={act.busy || !target}>Chuyển</button>
          </form>
        )}
        {own && (
          <form className="row end" onSubmit={(ev) => { ev.preventDefault(); void act.run(() => shift.delay(own.shiftId, { minutes: Number(delay) }), 'Khách của ca này thấy thông báo trễ trên thẻ hẹn'); }}>
            <TextField label={`Bác sĩ ${own.doctorName} đang trễ (phút)`} type="number" min={0} max={240} value={delay} onText={setDelay} error={act.fields.minutes} /><button className="b" disabled={act.busy}>Báo trễ</button>
          </form>
        )}
        <p className="mute sm">Ưu tiên dành cho cấp cứu, trẻ dưới 6 tuổi, phụ nữ có thai, người khuyết tật nặng và người từ 75 tuổi. Có dấu hiệu cấp cứu thì gọi 115 ngay.</p>
      </div>
    </Dialog>
  );
}
