import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { queryClient, useSession } from '@/api/queries';
import { type Room, type ShiftStatus, type ShiftView, catalog, shift } from '@/api/schema';
import { addDays, dayOf, dm, dmy, hm, mondayOf, today, weekdayName } from '@/lib/time';
import { Avatar, Head, Loaded } from '@/ui/Bits';
import { CreateDialog } from './CreateDialog';
import { ShiftDialog } from './ShiftDialog';

export const refreshShifts = () => queryClient.invalidateQueries({ predicate: (q) => ['shifts', 'affected', 'availability'].includes(String(q.queryKey[0])) });

const STATUS: Record<ShiftStatus, string> = { DRAFT: 'Bản nháp', PUBLISHED: '', RESOLVING: 'Đang xử lý lịch', CANCELLED: 'Đã nghỉ' };

export function ShiftsPage() {
  const { me } = useSession();
  const admin = me?.role === 'ADMIN';
  const [monday, setMonday] = useState(() => mondayOf(today()));
  const [creating, setCreating] = useState(false);
  const [opened, setOpened] = useState<string | null>(null);
  const days = Array.from({ length: 7 }, (_, i) => addDays(monday, i));
  const list = useQuery({ queryKey: ['shifts', monday], queryFn: () => shift.list({ from: monday, to: days[6]! }), refetchInterval: 20_000 });
  const rooms = useQuery({ queryKey: ['rooms'], queryFn: catalog.rooms, staleTime: 60_000 });
  const picked = list.data?.find((s) => s.id === opened);
  return (
    <div className="page">
      <Head title="Ca trực" note={`Tuần ${dm(days[0]!)} đến ${dmy(days[6]!)}. ${admin ? 'Bấm vào ca để xem lịch, công bố hoặc cho nghỉ.' : 'Muốn nghỉ hoặc đổi ca đã công bố, báo chủ phòng khám.'}`}>
        <button type="button" className="b" onClick={() => setMonday(addDays(monday, -7))}>Tuần trước</button>
        <button type="button" className="b" onClick={() => setMonday(mondayOf(today()))} disabled={monday === mondayOf(today())}>Tuần này</button>
        <button type="button" className="b" onClick={() => setMonday(addDays(monday, 7))}>Tuần sau</button>
        <button type="button" className="b p" onClick={() => setCreating(true)}>{admin ? 'Xếp ca' : 'Đăng ký ca'}</button>
      </Head>
      <Loaded query={list} empty={<p className="box">Tuần này chưa có ca nào.</p>}>{(shifts) => <Week days={days} shifts={shifts} rooms={rooms.data ?? []} onOpen={setOpened} />}</Loaded>
      {creating && <CreateDialog admin={admin} rooms={rooms.data ?? []} from={monday > today() ? monday : today()} onClose={() => setCreating(false)} />}
      {picked && <ShiftDialog shift={picked} admin={admin} onClose={() => setOpened(null)} />}
    </div>
  );
}

function Week({ days, shifts, rooms, onOpen }: { days: string[]; shifts: ShiftView[]; rooms: Room[]; onOpen: (id: string) => void }) {
  const doctors = [...new Map(shifts.map((s) => [s.doctorId, s.doctorName]))];
  const shown = days.filter((d) => weekdayName(d) !== 'Chủ nhật' || shifts.some((s) => s.workDate === d));
  return (
    <div className="scroll box" tabIndex={0} role="region" aria-label="Ca trực trong tuần, cuộn ngang để xem đủ ngày">
      <table className="wk">
        <thead><tr><th>Bác sĩ</th>{shown.map((d) => <th key={d} className={d === today() ? 'here' : ''}>{weekdayName(d)} {dm(d)}</th>)}</tr></thead>
        <tbody>{doctors.map(([id, name]) => (
          <tr key={id}>
            <td><div className="row nowrap"><Avatar name={name} /><b>{name}</b></div></td>
            {shown.map((d) => (
              <td key={d}>{shifts.filter((s) => s.doctorId === id && s.workDate === d).sort((a, b) => a.startAt.localeCompare(b.startAt)).map((s) => (
                <button key={s.id} type="button" className={`sh ${s.status}`} onClick={() => onOpen(s.id)}>
                  <b>{hm(s.startAt)}–{hm(s.cutFrom ?? s.endAt)}</b><br />{STATUS[s.status] || (s.heldSlots > 0 ? `${s.heldSlots} khung đã đặt` : 'Chưa có lịch')}<br /><span className="mute">{rooms.find((r) => r.id === s.roomId)?.name ?? s.roomCode}</span>
                </button>
              ))}</td>
            ))}
          </tr>
        ))}</tbody>
      </table>
    </div>
  );
}

export const isPast = (s: ShiftView) => dayOf(s.startAt) < today();
