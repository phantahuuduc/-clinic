import { useQueries, useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { queryClient, useClinic } from '@/api/queries';
import { booking, clinical, report, type Ticket } from '@/api/schema';
import { bookingLink } from '@/booking/slots';
import { phone } from '@/lib/format';
import { dayName, dayOf, dmy, hm, today } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Avatar, Head, Loaded, StatusTag } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Select, TextArea } from '@/ui/Form';
import { StarPicker } from '@/ui/Stars';
import { TicketCard } from '@/ui/TicketCard';
import { toast } from '@/ui/Toast';

const isAhead = (t: Ticket) => ['PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS'].includes(t.appointment.status);
const isHere = (t: Ticket) => ['CHECKED_IN', 'IN_PROGRESS'].includes(t.appointment.status);

export function AppointmentsPage() {
  // Đang chờ tại phòng khám thì hỏi lại mỗi 10 giây để số người trước mình luôn đúng.
  const tickets = useQuery({ queryKey: ['tickets'], queryFn: booking.mine, refetchInterval: (q) => (q.state.data?.some(isHere) ? 10_000 : 60_000) });
  const followUps = useQuery({ queryKey: ['follow-ups'], queryFn: clinical.followUps });
  return (
    <div className="page">
      <Head title="Lịch hẹn"><Link className="b p" to="/dat-lich">Đặt lịch mới</Link></Head>
      {followUps.data?.map((f) => (
        <p className="info suggest" key={f.id}>
          <span>Bác sĩ {f.doctorName} hẹn <b>{f.patientName}</b> tái khám khoảng {dmy(f.suggestedDate)}{f.note && `. ${f.note}`}</span>
          <Link className="b s" to={`/dat-lich?tai-kham=${f.id}`}>Chọn giờ tái khám</Link>
        </p>
      ))}
      <Loaded query={tickets}>{(list) => <Lists tickets={list} />}</Loaded>
    </div>
  );
}

function Lists({ tickets }: { tickets: Ticket[] }) {
  const [params, setParams] = useSearchParams();
  const byTime = (a: Ticket, b: Ticket) => a.appointment.startAt.localeCompare(b.appointment.startAt);
  const ahead = tickets.filter(isAhead).sort(byTime);
  const past = tickets.filter((t) => !isAhead(t)).sort(byTime).reverse();
  const shown = ahead.find((t) => t.appointment.id === params.get('the')) ?? ahead.find(isHere) ?? ahead[0];
  const patients = [...new Set(past.filter((t) => t.appointment.status === 'COMPLETED').map((t) => t.appointment.patientId))];
  const encounters = useQueries({
    queries: patients.map((id) => ({ queryKey: ['timeline', id], queryFn: () => clinical.timeline(id) })),
    combine: (r) => new Map(r.flatMap((x) => x.data ?? []).map((h) => [h.appointmentId, h.encounterId])),
  });
  return (
    <div className="apw">
      <div>
        <h2 className="st2">Sắp tới</h2>
        {ahead.length === 0 && <p className="mute">Chưa có lịch nào sắp tới.</p>}
        {ahead.map((t) => <Ahead key={t.appointment.id} ticket={t} shown={t === shown} onShow={() => setParams({ the: t.appointment.id }, { replace: true, preventScrollReset: true })} />)}
        <h2 className="st2 dk">Đã qua</h2>
        {past.length === 0 && <p className="mute">Chưa có lần khám nào.</p>}
        {past.map((t) => <Past key={t.appointment.id} ticket={t} encounterId={encounters.get(t.appointment.id)} />)}
      </div>
      {shown && <TicketCard ticket={shown} />}
    </div>
  );
}

function Row({ ticket: { appointment: a }, children }: { ticket: Ticket; children: React.ReactNode }) {
  const day = dayOf(a.startAt);
  return (
    <article className="al">
      <Avatar name={a.doctorName} />
      <time dateTime={a.startAt}>{hm(a.startAt)}<small>{day === today() ? 'Hôm nay' : dmy(day)}</small></time>
      <div><b>{a.patientName}</b>, {a.serviceName.toLowerCase()}<br /><span className="mute">Bác sĩ {a.doctorName}</span><br /><StatusTag status={a.status} />{a.cancelReason && <span className="mute sm"> {a.cancelReason}</span>}</div>
      {children}
    </article>
  );
}

function Ahead({ ticket, shown, onShow }: { ticket: Ticket; shown: boolean; onShow: () => void }) {
  const { data: clinic } = useClinic();
  const [cancelling, setCancelling] = useState(false);
  const a = ticket.appointment;
  const here = isHere(ticket);
  return (
    <Row ticket={ticket}>
      <div className="row">
        <button type="button" className="b s" aria-pressed={shown} onClick={onShow}>Mở thẻ hẹn</button>
        {ticket.canReschedule && <Link className="b s" to={`/lich-hen/${a.id}/doi-gio`}>Đổi giờ</Link>}
        {ticket.canCancel && <button type="button" className="b s x" onClick={() => setCancelling(true)}>Hủy lịch</button>}
      </div>
      {!here && !ticket.canCancel && clinic && <p className="mute sm">Đã sát giờ khám, gọi {phone(clinic.hotline)} để đổi hoặc hủy.</p>}
      {!here && ticket.canCancel && !ticket.canReschedule && ticket.reschedulesLeft === 0 && <p className="mute sm">Đã hết số lần đổi giờ. Nếu không đến được, hãy hủy để nhường giờ cho người khác.</p>}
      {cancelling && <CancelDialog ticket={ticket} onClose={() => setCancelling(false)} />}
    </Row>
  );
}

const REASONS = ['Bận việc đột xuất', 'Đã khỏi bệnh', 'Khám nơi khác', 'Đặt nhầm', 'Lý do khác'];

function CancelDialog({ ticket: { appointment: a }, onClose }: { ticket: Ticket; onClose: () => void }) {
  const [reason, setReason] = useState(REASONS[0]!);
  const send = useAction(async () => {
    await booking.cancelMine(a.id, { reason });
    await queryClient.invalidateQueries({ queryKey: ['tickets'] });
    toast('Đã hủy lịch, giờ khám mở lại cho người khác');
    onClose();
  });
  const day = dayOf(a.startAt);
  return (
    <Dialog title="Hủy lịch khám" onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <p>{a.patientName}, {hm(a.startAt)} {dayName(day).toLowerCase()} {dmy(day)}. Giờ này sẽ mở lại cho người khác.</p>
        <Alert>{send.message ?? send.fields.reason}</Alert>
        <Select label="Lý do" value={reason} onText={setReason}>{REASONS.map((r) => <option key={r}>{r}</option>)}</Select>
        <div className="row"><button className="b x" disabled={send.busy}>Hủy lịch này</button><button type="button" className="b" onClick={onClose}>Giữ lịch</button></div>
      </form>
    </Dialog>
  );
}

function Past({ ticket, encounterId }: { ticket: Ticket; encounterId: string | undefined }) {
  const a = ticket.appointment;
  const [rating, setRating] = useState(false);
  const review = useQuery({ queryKey: ['review', a.id], queryFn: () => report.mine(a.id), enabled: a.status === 'COMPLETED' });
  return (
    <Row ticket={ticket}>
      <div className="row">
        {encounterId && <Link className="b s" to={`/ket-qua/${encounterId}`}>Kết quả và đơn thuốc</Link>}
        {review.data?.open && <button type="button" className="b s" onClick={() => setRating(true)}>{review.data.stars === null ? 'Đánh giá' : 'Sửa đánh giá'}</button>}
        {review.data?.stars && !review.data.open && <span className="mute sm">Đã đánh giá {review.data.stars}/5</span>}
        {['CANCELLED', 'NO_SHOW'].includes(a.status) && <Link className="b s" to={bookingLink({ service: a.serviceId, doctor: a.doctorId })}>Đặt lại</Link>}
      </div>
      {rating && review.data && <ReviewDialog ticket={ticket} stars={review.data.stars ?? 0} comment={review.data.comment ?? ''} onClose={() => setRating(false)} />}
    </Row>
  );
}

function ReviewDialog({ ticket: { appointment: a }, stars: old, comment: oldComment, onClose }: { ticket: Ticket; stars: number; comment: string; onClose: () => void }) {
  const [stars, setStars] = useState(old);
  const [comment, setComment] = useState(oldComment);
  const send = useAction(async () => {
    await report.write(a.id, { stars, comment: comment || null });
    await queryClient.invalidateQueries({ queryKey: ['review', a.id] });
    toast('Cảm ơn bạn đã đánh giá');
    onClose();
  });
  return (
    <Dialog title={`Đánh giá bác sĩ ${a.doctorName}`} onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <Alert>{send.message ?? send.fields.stars}</Alert>
        <StarPicker value={stars} onPick={setStars} />
        <TextArea label="Nhận xét (không bắt buộc)" value={comment} maxLength={500} onText={setComment} hint="Hiện công khai với tên rút gọn. Đừng ghi thông tin bệnh của bạn." />
        <button className="b p" disabled={send.busy || stars === 0}>Gửi đánh giá</button>
      </form>
    </Dialog>
  );
}
