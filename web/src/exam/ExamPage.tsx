import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { queryClient, useSession } from '@/api/queries';
import { clinical, type QueueEntry, reception } from '@/api/schema';
import { entryNote } from '@/desk/DeskPage';
import { dayOf, dmy, today, weekdayName } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Avatar, Loaded } from '@/ui/Bits';
import { Alert } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { EncounterForm } from './EncounterForm';

export function ExamPage() {
  const { me } = useSession();
  const queue = useQuery({ queryKey: ['my-queue'], queryFn: reception.myQueue, refetchInterval: 6000 });
  const old = useQuery({ queryKey: ['unfinished'], queryFn: clinical.unfinished, refetchInterval: 60_000 });
  const [picked, setPicked] = useState<string | null>(null);
  const refresh = () => queryClient.invalidateQueries({ predicate: (q) => ['my-queue', 'unfinished'].includes(String(q.queryKey[0])) });
  const act = useAction(async (work: () => Promise<QueueEntry>, done?: (q: QueueEntry) => string) => { const q = await work(); await refresh(); if (done) toast(done(q)); return q; });
  const list = (queue.data ?? []).filter((q) => q.status !== 'CANCELLED');
  const active = list.filter((q) => q.status !== 'DONE');
  const done = list.filter((q) => q.status === 'DONE');
  const inRoom = list.find((q) => q.status === 'IN_ROOM');
  const called = list.find((q) => q.status === 'CALLED');
  // Khách đang chờ kết quả cũng mở được phiếu, để bác sĩ nhập kết quả khi khách chưa quay lại.
  const current = active.find((q) => q.id === picked && (q.status === 'IN_ROOM' || q.status === 'WAITING_RESULT')) ?? inRoom;
  const overdue = old.data?.find((a) => a.id === picked);
  const waiting = active.some((q) => q.status === 'WAITING');
  return (
    <div className="page">
      <div className="ph wd"><Avatar name={me!.fullName} /><div><h1>Bác sĩ {me!.fullName}</h1><p>{weekdayName(today())} {dmy(today())}. {active.filter((q) => q.status === 'WAITING').length} khách đang chờ, đã khám {done.length}.</p></div></div>
      <div className="exam">
        <div className="ql">
          <h2>Hàng đợi</h2>
          <Alert>{act.message}</Alert>
          <Loaded query={queue}>{() => (
            <>
              {active.map((q) => (
                <button key={q.id} type="button" className={q.id === current?.id ? 'q on' : 'q'} disabled={q.status !== 'IN_ROOM' && q.status !== 'WAITING_RESULT'} onClick={() => setPicked(q.id)}>
                  <span className="n">{q.label.split('-').at(-1)}</span><b>{q.patientName}</b><span className="mute sm">{entryNote(q)}{q.allergyStatus === 'HAS' && ', có dị ứng'}</span>
                </button>
              ))}
              {active.length === 0 && <p className="mute gap">Chưa có người chờ.</p>}
            </>
          )}</Loaded>
          {called ? (
            <div className="found calling">
              <b>Đang gọi {called.label}, lần {called.callCount}</b><p className="sm">{called.patientName}</p>
              <div className="row">
                <button type="button" className="b s p" disabled={act.busy} onClick={() => void act.run(() => reception.start(called.id)).then((q) => { if (q) setPicked(q.id); })}>Khách đã vào</button>
                <button type="button" className="b s" disabled={act.busy} onClick={() => void act.run(() => reception.callAgain(called.id), (q) => `Gọi ${q.label} lần ${q.callCount}`)}>Gọi lại</button>
                <button type="button" className="b s" disabled={act.busy} onClick={() => void act.run(() => reception.skip(called.id), () => 'Đã bỏ qua lượt, lễ tân đưa lại hàng khi khách quay lại')}>Bỏ qua</button>
              </div>
            </div>
          ) : <button type="button" className="b p next" disabled={act.busy || !waiting || inRoom !== undefined} onClick={() => void act.run(() => reception.callNext(), (q) => `Đang gọi ${q.label}, ${q.patientName}`)}>Gọi khách tiếp theo</button>}
          {active.filter((q) => q.status === 'WAITING_RESULT').map((q) => (
            <button key={q.id} type="button" className="t" disabled={act.busy} onClick={() => void act.run(() => reception.resultReady(q.id), () => 'Đã đưa khách lại hàng đợi')}>{q.label} đã có kết quả</button>
          ))}
          {old.data && old.data.length > 0 && (
            <section className="overdue">
              <h2>Chưa hoàn tất từ hôm trước</h2>
              <p className="mute sm">Quầy chưa thu được tiền cho đến khi bạn hoàn tất.</p>
              {old.data.map((a) => <button key={a.id} type="button" className={a.id === overdue?.id ? 'q on' : 'q'} onClick={() => setPicked(a.id)}><b>{a.patientName}</b><span className="mute sm">Khám {dmy(dayOf(a.startAt))}</span></button>)}
            </section>
          )}
          {done.length > 0 && <details><summary>Đã khám hôm nay ({done.length})</summary><ul className="tl">{done.map((q) => <DoneRow key={q.id} entry={q} />)}</ul></details>}
        </div>
        {overdue || current ? <Current key={overdue?.id ?? current!.id} appointmentId={overdue?.id ?? current!.appointmentId} ticketId={!overdue && current?.status === 'IN_ROOM' ? current.id : null} onLeave={() => { setPicked(null); void refresh(); }} /> : (
          <div className="none"><h2>Chưa có ca đang khám</h2><p className="mute">Gọi khách tiếp theo để mở phiếu khám.</p></div>
        )}
      </div>
    </div>
  );
}

function Current({ appointmentId, ticketId, onLeave }: { appointmentId: string; ticketId: string | null; onLeave: () => void }) {
  const encounter = useQuery({ queryKey: ['encounter', appointmentId], queryFn: () => clinical.byAppointment(appointmentId), staleTime: Infinity, gcTime: 0 });
  return <Loaded query={encounter}>{(e) => <EncounterForm key={e.id} initial={e} ticketId={ticketId} onLeave={onLeave} />}</Loaded>;
}

function DoneRow({ entry }: { entry: QueueEntry }) {
  const encounter = useQuery({ queryKey: ['encounter-id', entry.appointmentId], queryFn: async () => (await clinical.byAppointment(entry.appointmentId)).id, staleTime: Infinity });
  return <li>{entry.label} {encounter.data ? <Link to={`/kham/phieu/${encounter.data}`}>{entry.patientName}</Link> : entry.patientName}</li>;
}
