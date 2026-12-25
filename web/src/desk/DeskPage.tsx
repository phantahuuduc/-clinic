import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useRef, useState } from 'react';
import { queryClient } from '@/api/queries';
import { type AppointmentView, booking, type CallTask, type DeskLookup, type QueueEntry, reception, type RoomQueue } from '@/api/schema';
import { roomPhoto } from '@/home/content';
import { phone, PRIORITY } from '@/lib/format';
import { addDays, dayOf, dm, dmy, hm, now, today, weekdayName } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Head, Loaded } from '@/ui/Bits';
import { Alert, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { FoundBox } from './FoundBox';
import { readSearch } from './find';
import { canScan, Scanner } from './Scanner';
import { TicketDialog } from './TicketDialog';
import { WalkInDialog } from './WalkInDialog';

export const refreshDesk = () => queryClient.invalidateQueries({ predicate: (q) => ['queues', 'desk-day', 'pending', 'calls', 'invoices'].includes(String(q.queryKey[0])) });

export function DeskPage() {
  const queues = useQuery({ queryKey: ['queues'], queryFn: reception.queues, refetchInterval: 8000 });
  const [found, setFound] = useState<DeskLookup[] | null>(null);
  const [names, setNames] = useState<AppointmentView[] | null>(null);
  const [text, setText] = useState('');
  const [dialog, setDialog] = useState<'walkin' | 'scan' | null>(null);
  const [opened, setOpened] = useState<string | null>(null);
  const input = useRef<HTMLDivElement>(null);
  const clear = () => { setFound(null); setNames(null); setText(''); input.current?.querySelector('input')?.focus(); };

  const search = useAction(async (raw: string) => {
    setFound(null);
    setNames(null);
    const s = readSearch(raw);
    if (s.kind !== 'name') return setFound(await reception.lookup(s.kind === 'qr' ? { qr: s.text } : { q: s.text }));
    const page = await booking.search({ from: today(), to: addDays(today(), 30), q: s.text, size: 20 });
    setNames(page.items.filter((a) => ['PENDING', 'CONFIRMED', 'CHECKED_IN'].includes(a.status)));
  });

  const entries = queues.data?.flatMap((r) => r.entries) ?? [];
  const ticket = entries.find((e) => e.id === opened);
  const count = (...s: string[]) => entries.filter((e) => s.includes(e.status)).length;
  return (
    <div className="page">
      <Head title="Tiếp đón" note={`${weekdayName(today())} ${dmy(today())}. ${count('WAITING', 'CALLED', 'WAITING_RESULT', 'SKIPPED')} khách đang chờ, ${count('IN_ROOM')} đang khám, ${count('DONE')} đã khám xong.`}>
        <button type="button" className="b p" onClick={() => setDialog('walkin')}>Nhận khách vãng lai</button>
      </Head>
      <div className="desk">
        <div>
          <form className="find" onSubmit={(e: FormEvent) => { e.preventDefault(); if (text.trim()) void search.run(text); }}>
            <div ref={input}><TextField label="Quét mã QR hoặc nhập mã hẹn, số điện thoại, tên" value={text} onText={setText} autoComplete="off" autoFocus placeholder="PK-… hoặc 0905…" /></div>
            <div className="row">
              {canScan() && <button type="button" className="b" onClick={() => setDialog('scan')}>Mở camera</button>}
              <button className="b p" disabled={search.busy}>Tìm lịch hẹn</button>
            </div>
          </form>
          <Alert>{search.message && (search.error?.code === 'NOT_FOUND' ? 'Không tìm thấy lịch hẹn. Kiểm tra lại, hoặc nhận như khách vãng lai.' : search.message)}</Alert>
          {names && (
            <div className="found">
              <h3>{names.length > 0 ? 'Chọn đúng người, đối chiếu ngày sinh' : 'Không có lịch nào sắp tới mang tên này'}</h3>
              <div className="opt pick">{names.map((a) => (
                <button key={a.id} type="button" onClick={() => void search.run(a.code)}>
                  <b>{a.patientName}, sinh {dmy(a.patientDob)}</b><span>{dayOf(a.startAt) === today() ? hm(a.startAt) : dm(dayOf(a.startAt))}</span><span className="mute sm">{a.serviceName}, bác sĩ {a.doctorName}</span>
                </button>
              ))}</div>
              <button type="button" className="t" onClick={clear}>Bỏ qua</button>
            </div>
          )}
          {found?.map((f) => <FoundBox key={f.appointment.id} found={f} onDone={() => { clear(); void refreshDesk(); }} onReload={() => void search.run(f.appointment.code)} />)}
          <Loaded query={queues}>{(rooms) => (
            <div className="lanes">{rooms.map((r, i) => <Lane key={r.roomId} room={r} photo={roomPhoto(i).replace('phong', 'tren')} onOpen={setOpened} />)}</div>
          )}</Loaded>
        </div>
        <Side onPick={(code) => void search.run(code)} />
      </div>
      {dialog === 'walkin' && <WalkInDialog onClose={() => setDialog(null)} />}
      {dialog === 'scan' && <Scanner onClose={() => setDialog(null)} onRead={(raw) => { setDialog(null); setText(raw); void search.run(raw); }} />}
      {ticket && <TicketDialog entry={ticket} rooms={queues.data ?? []} onClose={() => setOpened(null)} />}
    </div>
  );
}

export function entryNote(e: QueueEntry) {
  const base = {
    IN_ROOM: 'Đang khám', CALLED: `Đang gọi lần ${e.callCount}`, WAITING: e.source === 'WALK_IN' ? `Vãng lai, đến ${e.checkedInAt ? hm(e.checkedInAt) : ''}` : `Hẹn ${hm(e.startAt)}`,
    WAITING_RESULT: 'Chờ kết quả', SKIPPED: 'Gọi mà không có mặt', DONE: 'Đã khám xong', CANCELLED: 'Đã bỏ về',
  }[e.status];
  return e.priorityReason ? `${base}, ưu tiên ${PRIORITY[e.priorityReason].toLowerCase()}` : base;
}

function Lane({ room, photo, onOpen }: { room: RoomQueue; photo: string; onOpen: (id: string) => void }) {
  const active = room.entries.filter((e) => e.status !== 'DONE' && e.status !== 'CANCELLED');
  const done = room.entries.length - active.length;
  const shift = room.shifts.find((s) => Date.parse(s.endAt) > now().getTime()) ?? room.shifts.at(-1);
  return (
    <section className="lane" aria-label={room.roomName}>
      <header>
        <img src={photo} alt="" width={420} height={300} />
        <span className="rn">{room.roomCode.replace(/\D/g, '') || room.roomCode}</span>
        <div><h2 className="h3">{room.roomName}</h2><span className="mute sm">{shift ? shift.doctorName : 'Không có ca hôm nay'}</span></div>
        {shift && shift.delayMin > 0 && <span className="sm late">Trễ {shift.delayMin} phút</span>}
      </header>
      {active.map((e) => (
        <button key={e.id} type="button" className={e.status === 'IN_ROOM' ? 'q on' : 'q'} onClick={() => onOpen(e.id)}>
          <span className="n">{e.label.split('-').at(-1)}</span><b>{e.patientName}</b><span className="mute sm">{entryNote(e)}</span>
        </button>
      ))}
      <p className="mute sm lend">{active.length === 0 && 'Không có người chờ. '}{done > 0 && `Đã xong ${done} khách.`}</p>
    </section>
  );
}

const CALL_REASON: Record<string, string> = { REMINDER: 'Nhắc lịch, khách không có email', NOT_SEEN: 'Hôm trước phòng khám không kịp khám' };

function Side({ onPick }: { onPick: (code: string) => void }) {
  const day = useQuery({ queryKey: ['desk-day'], queryFn: () => booking.search({ from: today(), to: today(), status: 'CONFIRMED', size: 100 }), refetchInterval: 20_000 });
  const pending = useQuery({ queryKey: ['pending'], queryFn: () => booking.search({ from: today(), status: 'PENDING', size: 50 }), refetchInterval: 20_000 });
  const calls = useQuery({ queryKey: ['calls'], queryFn: booking.calls, refetchInterval: 30_000 });
  const act = useAction(async (work: () => Promise<unknown>, done: string) => { try { await work(); toast(done); } finally { await refreshDesk(); } });
  const waiting = [...(day.data?.items ?? [])].sort((a, b) => a.startAt.localeCompare(b.startAt));
  return (
    <aside className="side">
      <Alert>{act.message}</Alert>
      <section>
        <h2>Chưa đến hôm nay</h2>
        <ul>
          {waiting.map((a) => (
            <li className="row sp" key={a.id}><span className="tp">{hm(a.startAt)}</span><span className="who2">{a.patientName}<br /><span className="mute sm">{a.doctorName}</span></span>
              <button type="button" className="b s" onClick={() => onPick(a.code)}>Đối chiếu</button></li>
          ))}
          {waiting.length === 0 && <li className="mute">Không còn ai</li>}
        </ul>
      </section>
      <section>
        <h2>Chờ xác nhận</h2>
        <ul>
          {pending.data?.items.map((a) => (
            <li key={a.id}>
              <b>{a.patientName}</b>, {hm(a.startAt)} {dm(dayOf(a.startAt))}<br /><span className="mute sm">{a.serviceName}, {phone(a.patientPhone)}{a.confirmDeadline && `. Tự hủy lúc ${hm(a.confirmDeadline)} ${dm(dayOf(a.confirmDeadline))}`}</span>
              <div className="row acts2">
                <button type="button" className="b s p" disabled={act.busy} onClick={() => void act.run(() => booking.confirm(a.id), 'Đã xác nhận, khách sẽ nhận email')}>Xác nhận</button>
                <button type="button" className="b s x" disabled={act.busy} onClick={() => void act.run(() => booking.reject(a.id, { reason: 'Phòng khám không xếp được lịch này' }), 'Đã từ chối, giờ khám mở lại')}>Từ chối</button>
              </div>
            </li>
          ))}
          {pending.data?.items.length === 0 && <li className="mute">Không có lịch nào</li>}
        </ul>
      </section>
      {calls.data && calls.data.length > 0 && (
        <section><h2>Cần gọi điện</h2><ul>{calls.data.map((c) => <Call key={c.id} task={c} busy={act.busy} onDone={(result) => void act.run(() => booking.finishCall(c.id, { result }), 'Đã ghi kết quả gọi')} />)}</ul></section>
      )}
    </aside>
  );
}

const upcoming = (a: AppointmentView) => a.status === 'PENDING' || a.status === 'CONFIRMED';

const Call = ({ task: { appointment: a, reason }, busy, onDone }: { task: CallTask; busy: boolean; onDone: (r: 'COMING' | 'CANCELLED' | 'NO_ANSWER') => void }) => (
  <li>
    <b>{a.patientName}</b> {a.patientPhone && <a href={`tel:${a.patientPhone}`}>{phone(a.patientPhone)}</a>}<br />
    <span className="mute sm">{CALL_REASON[reason] ?? 'Cần báo trực tiếp'}. Lịch {hm(a.startAt)} {dm(dayOf(a.startAt))}</span>
    <div className="row acts2">
      <button type="button" className="b s" disabled={busy} onClick={() => onDone('COMING')}>{upcoming(a) ? 'Sẽ đến' : 'Đã báo khách'}</button>
      <button type="button" className="b s" disabled={busy} onClick={() => onDone('NO_ANSWER')}>Không nghe máy</button>
      {upcoming(a) && <button type="button" className="b s x" disabled={busy} onClick={() => onDone('CANCELLED')}>Khách hủy</button>}
    </div>
  </li>
);
