import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { queryClient, useClinic } from '@/api/queries';
import { booking, type Ticket } from '@/api/schema';
import { dayName, dayOf, dmy, hm } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Head, Loaded } from '@/ui/Bits';
import { Alert } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import type { Opening } from './slots';
import { openOn, Step, Summary, TimeStep, useMoveOpenings } from './Steps';

export function ReschedulePage() {
  const { id = '' } = useParams();
  const ticket = useQuery({ queryKey: ['ticket', id], queryFn: () => booking.ticket(id) });
  return <div className="page"><Loaded query={ticket}>{(t) => <Reschedule ticket={t} />}</Loaded></div>;
}

function Reschedule({ ticket }: { ticket: Ticket }) {
  const a = ticket.appointment;
  const navigate = useNavigate();
  const { data: clinic } = useClinic();
  const free = useMoveOpenings(a.id, false);
  const [picked, setPicked] = useState<Opening | null>(null);
  const [date, setDate] = useState('');
  const list = (free.data ?? []).filter((o) => o.doctorId === a.doctorId);
  const day = date || list[0]?.date || '';
  const send = useAction(async (o: Opening) => {
    try {
      await booking.rescheduleMine(a.id, { doctorId: o.doctorId, startAt: o.at, expectedPrice: o.price });
    } catch (e) {
      setPicked(null);
      void queryClient.invalidateQueries({ queryKey: ['availability'] });
      throw e;
    }
    void queryClient.invalidateQueries({ queryKey: ['tickets'] });
    toast('Đã đổi giờ khám');
    void navigate('/lich-hen', { replace: true });
  });
  if (!ticket.canReschedule) {
    return <><Head title="Đổi giờ khám" /><p className="note">Lịch này không đổi được nữa: đã quá hạn hoặc hết số lần đổi. Gọi phòng khám để được hỗ trợ.</p><p><Link className="b" to="/lich-hen">Về lịch hẹn</Link></p></>;
  }
  return (
    <>
      <Head title="Đổi giờ khám" note={`Lịch ${a.code} đang là ${hm(a.startAt)}, ${dayName(dayOf(a.startAt)).toLowerCase()} ${dmy(dayOf(a.startAt))}. Lịch này vẫn giữ đến khi bạn xác nhận giờ mới.`} />
      <div className="bk">
        <div>
          <Step title="Giờ mới" open>
            <Alert>{send.message}</Alert>
            {free.isPending ? <p className="loading">Đang tìm giờ trống…</p>
              : <TimeStep list={list} date={day} at={picked?.at ?? ''} openHere={openOn(clinic?.openingHours)} onDate={setDate} onTime={(o) => { setPicked(o); send.reset(); }} />}
          </Step>
          <Step title="Xác nhận" open={picked !== null}>
            <div className="stack">
              <p>Bạn còn {ticket.reschedulesLeft} lần đổi, tính cả lần này.</p>
              <div className="row">
                <button type="button" className="b p" disabled={send.busy || !picked} onClick={() => { if (picked) void send.run(picked); }}>Đổi sang giờ này</button>
                <Link className="b" to="/lich-hen">Giữ lịch cũ</Link>
              </div>
            </div>
          </Step>
        </div>
        <Summary date={day} at={picked?.at ?? ''} service={a.serviceName} doctor={a.doctorName} patient={a.patientName} price={picked?.price ?? a.price} note="Trả tại quầy sau khi khám." />
      </div>
    </>
  );
}
