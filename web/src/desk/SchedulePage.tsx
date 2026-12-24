import { useQuery } from '@tanstack/react-query';
import { useDeferredValue, useState } from 'react';
import { queryClient, useClinic } from '@/api/queries';
import { type AppointmentStatus, type AppointmentView, booking } from '@/api/schema';
import type { Opening } from '@/booking/slots';
import { openOn, TimeStep, useMoveOpenings } from '@/booking/Steps';
import { APPOINTMENT, phone, vnd } from '@/lib/format';
import { addDays, dayOf, dm, dmy, hm, today } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Head, Loaded, StatusTag } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Check, Select, TextField } from '@/ui/Form';
import { Pager } from '@/ui/Pager';
import { toast } from '@/ui/Toast';

export function SchedulePage() {
  const [from, setFrom] = useState(today());
  const [to, setTo] = useState(addDays(today(), 7));
  const [status, setStatus] = useState<AppointmentStatus | ''>('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const filter = useDeferredValue({ from, to, status: status || null, q, page, size: 30 });
  const list = useQuery({ queryKey: ['schedule', filter], queryFn: () => booking.search(filter), placeholderData: (old) => old });
  const first = <T,>(set: (v: T) => void) => (v: T) => { set(v); setPage(0); };
  return (
    <div className="page">
      <Head title="Lịch khám" />
      <div className="filters">
        <TextField label="Mã hẹn, số điện thoại hoặc tên" value={q} onText={first(setQ)} />
        <TextField label="Từ ngày" type="date" value={from} onText={first(setFrom)} />
        <TextField label="Đến ngày" type="date" value={to} min={from} onText={first(setTo)} />
        <Select label="Trạng thái" value={status} onText={(v) => first(setStatus)(v as AppointmentStatus | '')}><option value="">Tất cả</option>{Object.entries(APPOINTMENT).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</Select>
      </div>
      <Loaded query={list}>{(p) => (
        <div className="box">
          <table className="stk">
            <thead><tr><th>Giờ</th><th>Người khám</th><th>Dịch vụ</th><th>Trạng thái</th><th className="r">Thao tác</th></tr></thead>
            <tbody>{p.items.map((a) => <Row key={a.id} a={a} />)}</tbody>
          </table>
          {p.total === 0 && <p className="mute">Không có lịch nào khớp.</p>}
          <Pager page={p} onPage={setPage} />
        </div>
      )}</Loaded>
    </div>
  );
}

export const refreshSchedule = () => queryClient.invalidateQueries({ predicate: (q) => ['schedule', 'desk-day', 'pending', 'affected', 'shifts'].includes(String(q.queryKey[0])) });

function Row({ a }: { a: AppointmentView }) {
  const [open, setOpen] = useState<'move' | 'cancel' | null>(null);
  const live = a.status === 'PENDING' || a.status === 'CONFIRMED';
  return (
    <tr>
      <td data-l="Giờ"><b>{hm(a.startAt)}</b> {dm(dayOf(a.startAt))}<br /><span className="mute sm">{a.code}</span></td>
      <td data-l="Người khám">{a.patientName}<br /><span className="mute sm">{phone(a.patientPhone)}</span></td>
      <td data-l="Dịch vụ">{a.serviceName}<br /><span className="mute sm">{a.doctorName}, {a.roomName.toLowerCase()}</span></td>
      <td data-l="Trạng thái"><StatusTag status={a.status} />{a.cancelReason && <><br /><span className="mute sm">{a.cancelReason}</span></>}</td>
      <td data-l="Thao tác" className="r">
        {live && <span className="row endr"><button type="button" className="b s" onClick={() => setOpen('move')}>Đổi giờ</button><button type="button" className="b s x" onClick={() => setOpen('cancel')}>Hủy</button></span>}
        {open === 'move' && <MoveDialog a={a} onClose={() => setOpen(null)} />}
        {open === 'cancel' && <CancelDialog a={a} onClose={() => setOpen(null)} />}
      </td>
    </tr>
  );
}

/** Đổi giờ hoặc chuyển sang bác sĩ khác cùng làm dịch vụ này. */
export function MoveDialog({ a, onClose }: { a: AppointmentView; onClose: () => void }) {
  const { data: clinic } = useClinic();
  const free = useMoveOpenings(a.id, true);
  const names = new Map((free.data ?? []).map((o) => [o.doctorId, o.doctorName]));
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [picked, setPicked] = useState<Opening | null>(null);
  const current = doctor || (names.has(a.doctorId) ? a.doctorId : [...names.keys()][0] ?? '');
  const list = (free.data ?? []).filter((o) => o.doctorId === current);
  const send = useAction(async () => {
    await booking.reschedule(a.id, { doctorId: picked!.doctorId, startAt: picked!.at, expectedPrice: picked!.price });
    void queryClient.invalidateQueries({ queryKey: ['availability'] });
    await refreshSchedule();
    toast('Đã đổi lịch, khách sẽ nhận email');
    onClose();
  });
  return (
    <Dialog title={`Đổi lịch của ${a.patientName}`} wide onClose={onClose}>
      <div className="stack left">
        <p>Đang là {hm(a.startAt)} {dmy(dayOf(a.startAt))} với bác sĩ {a.doctorName}.</p>
        <Select label="Bác sĩ" value={current} onText={(v) => { setDoctor(v); setDate(''); setPicked(null); }}>{[...names].map(([id, name]) => <option key={id} value={id}>{name}</option>)}</Select>
        {free.isPending ? <p className="loading">Đang tìm giờ trống…</p> : <TimeStep list={list} date={date || list[0]?.date || ''} at={picked?.at ?? ''} openHere={openOn(clinic?.openingHours)} onDate={setDate} onTime={setPicked} />}
        {picked && picked.price !== a.price && <p className="note">Phí khám đổi từ {vnd(a.price)} thành {vnd(picked.price)}. Báo cho khách trước khi đổi.</p>}
        <Alert>{send.message}</Alert>
        <button type="button" className="b p" disabled={!picked || send.busy} onClick={() => void send.run()}>{picked ? `Đổi sang ${hm(picked.at)} ${dm(picked.date)}` : 'Chọn giờ mới'}</button>
      </div>
    </Dialog>
  );
}

export function CancelDialog({ a, clinicFault = false, onClose }: { a: AppointmentView; clinicFault?: boolean; onClose: () => void }) {
  const [reason, setReason] = useState(clinicFault ? 'Bác sĩ nghỉ đột xuất' : '');
  const [byPatient, setByPatient] = useState(!clinicFault);
  const send = useAction(async () => {
    await booking.cancel(a.id, { reason, byPatient });
    await refreshSchedule();
    toast('Đã hủy lịch và báo cho khách');
    onClose();
  });
  return (
    <Dialog title={`Hủy lịch của ${a.patientName}`} onClose={onClose}>
      <form className="stack left" onSubmit={(e) => { e.preventDefault(); void send.run(); }}>
        <p>{hm(a.startAt)} {dmy(dayOf(a.startAt))}, bác sĩ {a.doctorName}. Khách sẽ nhận email kèm lý do.</p>
        <Alert>{send.message}</Alert>
        <TextField label="Lý do" value={reason} onText={setReason} maxLength={300} required error={send.fields.reason} />
        <Check checked={byPatient} onCheck={setByPatient}>Khách yêu cầu hủy. Bỏ chọn nếu phòng khám chủ động hủy.</Check>
        <div className="row"><button className="b x" disabled={send.busy}>Hủy lịch</button><button type="button" className="b" onClick={onClose}>Giữ lịch</button></div>
      </form>
    </Dialog>
  );
}
