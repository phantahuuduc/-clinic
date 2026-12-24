import { useQuery } from '@tanstack/react-query';
import { useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { queryClient, useClinic, useServices, useSession } from '@/api/queries';
import { booking, clinical, patient, type Profile, type Ticket } from '@/api/schema';
import { AddProfileDialog } from '@/family/ProfileDialogs';
import { RELATION } from '@/lib/format';
import { dayName, dayOf, dmy, hm, minutesUntil } from '@/lib/time';
import { newKey, useAction } from '@/lib/useAction';
import { Head } from '@/ui/Bits';
import { Alert, TextArea } from '@/ui/Form';
import { TicketCard } from '@/ui/TicketCard';
import { ANY, openOn, ServiceStep, Step, Summary, TimeStep, useOpenings } from './Steps';

/** Lựa chọn nằm trên đường dẫn: khách chưa đăng nhập đi đăng nhập rồi quay lại vẫn còn nguyên. */
export function BookingPage() {
  const [params, setParams] = useSearchParams();
  const [done, setDone] = useState<Ticket | null>(null);
  const [step, setStep] = useState<number | null>(null);
  const [chosenDate, setChosenDate] = useState('');
  const [who, setWho] = useState('');
  const [reason, setReason] = useState('');
  const [adding, setAdding] = useState(false);
  const key = useRef(newKey());
  const { me } = useSession();
  const signedIn = me?.role === 'PATIENT';
  const { data: clinic } = useClinic();
  const { data: services = [] } = useServices();
  const profiles = useQuery({ queryKey: ['profiles'], queryFn: patient.mine, enabled: signedIn });
  const followId = params.get('tai-kham') ?? '';
  const followUps = useQuery({ queryKey: ['follow-ups'], queryFn: clinical.followUps, enabled: signedIn && followId !== '' });
  const follow = followUps.data?.find((f) => f.id === followId);

  const serviceId = params.get('dich-vu') ?? follow?.serviceId ?? '';
  const doctorId = params.get('bac-si') ?? follow?.doctorId ?? '';
  const at = params.get('gio') ?? '';
  const service = services.find((s) => s.id === serviceId);
  const free = useOpenings(serviceId, false);
  const list = (free.data ?? []).filter((o) => doctorId === ANY || o.doctorId === doctorId);
  const picked = free.data?.find((o) => o.at === at && o.doctorId === doctorId);
  const suggested = follow && list.some((o) => o.date === follow.suggestedDate) ? follow.suggestedDate : '';
  const date = chosenDate || (at ? dayOf(at) : suggested || list[0]?.date || '');
  const current = step ?? (!service || !doctorId ? 1 : !at ? 2 : 3);
  const patientId = who || follow?.patientId || (profiles.data?.length === 1 ? profiles.data[0]!.id : '');
  const person = profiles.data?.find((p) => p.id === patientId);

  const update = (change: Record<string, string>, next: number | null) => {
    setParams((p) => { for (const [k, v] of Object.entries(change)) { if (v) p.set(k, v); else p.delete(k); } return p; }, { replace: true });
    key.current = newKey();
    setStep(next);
    send.reset();
  };

  const send = useAction(async () => {
    try {
      const ticket = await booking.book(key.current, { patientId, serviceId, doctorId, startAt: at, reason: reason.trim() || null, expectedPrice: picked?.price ?? null, followUpId: follow?.id ?? null });
      void queryClient.invalidateQueries({ queryKey: ['tickets'] });
      void queryClient.invalidateQueries({ queryKey: ['follow-ups'] });
      setDone(ticket);
      scrollTo({ top: 0 });
    } catch (e) {
      // Có thể giờ vừa mất hoặc giá vừa đổi: lấy lại lịch trống để màn hình khớp với câu báo lỗi.
      key.current = newKey();
      void queryClient.invalidateQueries({ queryKey: ['availability'] });
      throw e;
    }
  });
  const lost = send.error?.code === 'SLOT_TAKEN';

  if (done) return <Booked ticket={done} onAgain={() => { setDone(null); setWho(''); setReason(''); setChosenDate(''); setParams({}); setStep(null); key.current = newKey(); }} />;
  return (
    <div className="page">
      <Head title="Đặt lịch khám" note={follow ? `Tái khám cho ${follow.patientName}, bác sĩ hẹn khoảng ${dmy(follow.suggestedDate)}.` : undefined} />
      <div className="bk">
        <div>
          <Step title="1. Dịch vụ và bác sĩ" open={current === 1} onOpen={() => setStep(1)}
            done={service && doctorId ? `${service.name}, ${picked ? `bác sĩ ${picked.doctorName}` : doctorId === ANY ? 'bác sĩ nào cũng được' : `bác sĩ ${list[0]?.doctorName ?? ''}`}` : null}>
            <ServiceStep service={service} doctor={doctorId}
              onService={(id) => { setChosenDate(''); update({ 'dich-vu': id, 'bac-si': '', gio: '' }, 1); }}
              onDoctor={(id) => { setChosenDate(''); update({ 'bac-si': id, gio: '' }, 2); }} />
          </Step>
          <Step title="2. Ngày và giờ" open={current === 2} onOpen={() => setStep(2)} done={at ? `${hm(at)}, ${dayName(dayOf(at))} ${dmy(dayOf(at))}` : null}>
            {free.isPending ? <p className="loading">Đang tìm giờ trống…</p> : (
              <TimeStep list={list} date={date} at={at} openHere={openOn(clinic?.openingHours)} onDate={setChosenDate}
                onTime={(o) => { setChosenDate(o.date); update({ 'bac-si': o.doctorId, gio: o.at }, 3); }} />
            )}
          </Step>
          <Step title="3. Người khám" open={current === 3}>
            {!signedIn ? <SignInFirst params={params} staff={me !== null} /> : (
              <div className="stack">
                <Alert>{send.message ?? Object.values(send.fields)[0]}</Alert>
                {lost && <button type="button" className="b" onClick={() => update({ gio: '' }, 2)}>Chọn giờ khác</button>}
                <div className="seg" role="group" aria-label="Người khám">
                  {profiles.data?.map((p) => <button key={p.id} type="button" aria-pressed={p.id === patientId} onClick={() => { setWho(p.id); key.current = newKey(); }}>{p.fullName} ({RELATION[p.relation]})</button>)}
                  <button type="button" onClick={() => setAdding(true)}>Thêm người thân</button>
                </div>
                {person && <PersonNotes person={person} specialty={service?.specialtyName ?? ''} />}
                <TextArea label="Lý do khám (không bắt buộc)" value={reason} maxLength={500} placeholder="Triệu chứng, bắt đầu từ khi nào" onText={(v) => { setReason(v); key.current = newKey(); }} />
                <button type="button" className="b p" disabled={send.busy || !patientId || lost} onClick={() => void send.run()}>{send.busy ? 'Đang đặt…' : 'Đặt lịch'}</button>
              </div>
            )}
          </Step>
        </div>
        <Summary date={date} at={at} service={service?.name} doctor={picked?.doctorName ?? list.find((o) => o.doctorId === doctorId)?.doctorName} patient={person?.fullName}
          price={picked?.price ?? service?.price} note={`Trả tại quầy sau khi khám. Tự đổi hoặc hủy trước giờ khám ${clinic?.cancelHours ?? 2} giờ.`} />
      </div>
      {adding && <AddProfileDialog onClose={() => setAdding(false)} onSaved={(p) => { setWho(p.id); setAdding(false); }} />}
    </div>
  );
}

function SignInFirst({ params, staff }: { params: URLSearchParams; staff: boolean }) {
  const next = encodeURIComponent(`/dat-lich?${params}`);
  if (staff) return <p className="note">Bạn đang dùng tài khoản nhân viên. Đặt hộ khách ở mục Đặt hộ của quầy.</p>;
  return (
    <div className="stack">
      <p>Đăng nhập để giữ giờ này và nhận mã QR. Lựa chọn của bạn vẫn còn nguyên khi quay lại.</p>
      <div className="row"><Link className="b p" to={`/dang-nhap?tiep=${next}`}>Đăng nhập</Link><Link className="b" to={`/dang-ky?tiep=${next}`}>Tạo tài khoản</Link></div>
    </div>
  );
}

function PersonNotes({ person, specialty }: { person: Profile; specialty: string }) {
  const years = Number(person.age.match(/^(\d+) tuổi/)?.[1] ?? 0);
  return (
    <>
      {/nhi/i.test(specialty) && years >= 16 && <p className="note">{person.fullName} đã {person.age}. Khoa Nhi khám trẻ dưới 16 tuổi.</p>}
      {person.consentStatus === 'WITHDRAWN' && <p className="note">Hồ sơ này đã rút đồng ý xử lý dữ liệu. <Link to="/ho-so">Đồng ý lại</Link> trước khi đặt lịch.</p>}
    </>
  );
}

function Booked({ ticket, onAgain }: { ticket: Ticket; onAgain: () => void }) {
  const a = ticket.appointment;
  const day = dayOf(a.startAt);
  const waiting = a.status === 'PENDING';
  return (
    <div className="page">
      <div className="bk fin">
        <div className="stack done">
          <h1>{waiting ? 'Đã gửi yêu cầu đặt lịch' : 'Đã đặt lịch'}</h1>
          <p>{a.patientName} khám với bác sĩ {a.doctorName} lúc <b>{hm(a.startAt)}, {dayName(day).toLowerCase()} {dmy(day)}</b>.</p>
          <p>{waiting ? 'Lịch này cần phòng khám xác nhận. Kết quả sẽ gửi qua email.' : minutesUntil(a.startAt) > 1440 ? 'Mã QR đã gửi qua email, kèm lời nhắc trước 24 giờ.' : 'Mã QR đã gửi qua email và luôn có trong mục Lịch hẹn.'}</p>
          <div className="row"><Link className="b p" to="/lich-hen">Xem lịch hẹn</Link><button type="button" className="b" onClick={onAgain}>Đặt thêm lịch</button></div>
        </div>
        <TicketCard ticket={ticket} fresh />
      </div>
    </div>
  );
}
