import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { catalog, type DayOfWeek, type PlannedDay, type Room, shift, type ShiftPlan } from '@/api/schema';
import { addDays, dmy, weekdayName } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Dialog } from '@/ui/Dialog';
import { Alert, Check, Segment, Select, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { refreshShifts } from './ShiftsPage';

const DAYS: [DayOfWeek, string][] = [['MONDAY', 'T2'], ['TUESDAY', 'T3'], ['WEDNESDAY', 'T4'], ['THURSDAY', 'T5'], ['FRIDAY', 'T6'], ['SATURDAY', 'T7'], ['SUNDAY', 'CN']];

/** Xem trước từng ngày rồi mới tạo, để thấy ngay ngày nào vướng phòng, vướng ca khác hay ngày nghỉ. */
export function CreateDialog({ admin, rooms, from, onClose }: { admin: boolean; rooms: Room[]; from: string; onClose: () => void }) {
  const staff = useQuery({ queryKey: ['doctors', {}], queryFn: () => catalog.doctors() });
  const [doctor, setDoctor] = useState('');
  const [room, setRoom] = useState('');
  const [start, setStart] = useState('07:30');
  const [end, setEnd] = useState('11:30');
  const [first, setFirst] = useState(from);
  const [repeat, setRepeat] = useState(false);
  const [until, setUntil] = useState(addDays(from, 27));
  const [days, setDays] = useState<DayOfWeek[]>([]);
  const [slot, setSlot] = useState<'15' | '20' | '30'>('20');
  const [walkIns, setWalkIns] = useState('');
  const [plan, setPlan] = useState<PlannedDay[] | null>(null);
  const body: ShiftPlan = { doctorId: doctor || null, roomId: room, from: first, until: repeat ? until : null, weekdays: repeat ? days : null, start, end, slotMinutes: Number(slot), walkInLimit: walkIns ? Number(walkIns) : null };
  const check = useAction(async () => setPlan(await shift.preview(body)));
  const create = useAction(async () => {
    const made = await shift.create({ plan: body, publish: admin, acceptSkipped: true });
    await refreshShifts();
    toast(admin ? `Đã công bố ${made.length} ca` : `Đã gửi ${made.length} ca chờ duyệt`);
    onClose();
  });
  const change = <T,>(set: (v: T) => void) => (v: T) => { set(v); setPlan(null); };
  const good = plan?.filter((p) => p.problem === null) ?? [];
  const bad = plan?.filter((p) => p.problem !== null) ?? [];
  const e = check.fields;
  return (
    <Dialog title={admin ? 'Xếp ca trực' : 'Đăng ký ca trực'} wide onClose={onClose}>
      <form className="stack" onSubmit={(ev: FormEvent) => { ev.preventDefault(); void check.run(); }}>
        <div className="pair">
          {admin && <Select label="Bác sĩ" value={doctor} onText={change(setDoctor)} required error={e.doctorId}><option value="">Chọn bác sĩ</option>{staff.data?.map((d) => <option key={d.id} value={d.id}>{d.fullName}</option>)}</Select>}
          <Select label="Phòng" value={room} onText={change(setRoom)} required error={e.roomId}><option value="">Chọn phòng</option>{rooms.filter((r) => r.kind === 'EXAM' && !r.hidden).map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}</Select>
        </div>
        <div className="pair">
          <TextField label="Bắt đầu" type="time" value={start} onText={change(setStart)} required />
          <TextField label="Kết thúc" type="time" value={end} onText={change(setEnd)} required error={e.end} />
        </div>
        <TextField label={repeat ? 'Từ ngày' : 'Ngày'} type="date" value={first} onText={change(setFirst)} required error={e.from} />
        <Check checked={repeat} onCheck={change(setRepeat)}>Lặp lại hằng tuần</Check>
        {repeat && (
          <>
            <div className="seg" role="group" aria-label="Các ngày trong tuần">{DAYS.map(([d, t]) => <button key={d} type="button" aria-pressed={days.includes(d)} onClick={() => change(setDays)(days.includes(d) ? days.filter((x) => x !== d) : [...days, d])}>{t}</button>)}</div>
            <TextField label="Đến ngày" type="date" value={until} min={first} onText={change(setUntil)} error={e.until} hint="Tối đa 8 tuần mỗi lần xếp" />
          </>
        )}
        <div className="pair">
          <div className="field"><b className="flabel">Độ dài một khung</b><Segment label="Độ dài một khung" value={slot} options={[['15', '15 phút'], ['20', '20 phút'], ['30', '30 phút']]} onPick={change(setSlot)} /></div>
          <TextField label="Khách chèn tối đa" type="number" min={0} max={30} value={walkIns} onText={change(setWalkIns)} hint="Để trống thì theo quy định chung" error={e.walkInLimit} />
        </div>
        <Alert>{check.message ?? create.message}</Alert>
        {!plan ? <button className="b p" disabled={check.busy}>Xem trước</button> : (
          <>
            {bad.length > 0 && <div className="note"><b>Bỏ qua {bad.length} ngày không xếp được</b><ul>{bad.map((p) => <li key={p.date}>{weekdayName(p.date)} {dmy(p.date)}: {p.problem}</li>)}</ul></div>}
            <p>{good.length > 0 ? `Sẽ tạo ${good.length} ca, mỗi ca ${good[0]!.slots} khung.` : 'Không còn ngày nào xếp được.'}</p>
            <button type="button" className="b p" disabled={create.busy || good.length === 0} onClick={() => void create.run()}>{admin ? 'Tạo và công bố' : 'Gửi đăng ký'}</button>
          </>
        )}
      </form>
    </Dialog>
  );
}
