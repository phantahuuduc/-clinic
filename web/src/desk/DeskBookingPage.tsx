import { useRef, useState } from 'react';
import { Link } from 'react-router';
import { queryClient, useClinic, useServices } from '@/api/queries';
import { type AppointmentView, booking, type DeskProfile } from '@/api/schema';
import type { Opening } from '@/booking/slots';
import { ANY, openOn, ServiceStep, Step, Summary, TimeStep, useOpenings } from '@/booking/Steps';
import { dayName, dayOf, dmy, hm } from '@/lib/time';
import { newKey, useAction } from '@/lib/useAction';
import { Head } from '@/ui/Bits';
import { Alert, TextArea } from '@/ui/Form';
import { PatientPicker } from './PatientPicker';

/** Đặt hộ khách gọi điện. Bắt đầu từ người khám vì lễ tân hỏi tên trước. */
export function DeskBookingPage() {
  const { data: clinic } = useClinic();
  const { data: services = [] } = useServices();
  const [person, setPerson] = useState<DeskProfile | null>(null);
  const [serviceId, setServiceId] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [picked, setPicked] = useState<Opening | null>(null);
  const [reason, setReason] = useState('');
  const [step, setStep] = useState(1);
  const [done, setDone] = useState<AppointmentView | null>(null);
  const key = useRef(newKey());
  const service = services.find((s) => s.id === serviceId);
  const free = useOpenings(serviceId, true);
  const list = (free.data ?? []).filter((o) => doctor === ANY || o.doctorId === doctor);
  const day = date || list[0]?.date || '';
  const send = useAction(async () => {
    try {
      setDone(await booking.bookByPhone(key.current, { patientId: person!.id, serviceId, doctorId: picked!.doctorId, startAt: picked!.at, reason: reason || null, expectedPrice: picked!.price }));
      void queryClient.invalidateQueries({ queryKey: ['desk-day'] });
    } catch (e) {
      key.current = newKey();
      void queryClient.invalidateQueries({ queryKey: ['availability'] });
      throw e;
    }
  });
  const restart = () => { setPerson(null); setServiceId(''); setDoctor(''); setDate(''); setPicked(null); setReason(''); setStep(1); setDone(null); key.current = newKey(); };

  if (done) {
    const d = dayOf(done.startAt);
    return (
      <div className="page"><div className="box after2 stack">
        <h1>Đã đặt lịch</h1>
        <p>{done.patientName} khám với bác sĩ {done.doctorName} lúc <b>{hm(done.startAt)}, {dayName(d).toLowerCase()} {dmy(d)}</b>.</p>
        <p>Đọc mã này cho khách:</p><p className="code">{done.code}</p>
        <div className="row"><button type="button" className="b p" onClick={restart}>Đặt cho khách khác</button><Link className="b" to="/quay">Về quầy</Link></div>
      </div></div>
    );
  }
  return (
    <div className="page">
      <Head title="Đặt hộ qua điện thoại" />
      <div className="bk">
        <div>
          <Step title="1. Người khám" open={step === 1} onOpen={() => setStep(1)} done={person && `${person.fullName}, sinh ${dmy(person.dob)}`}>
            <PatientPicker value={person} onPick={(p) => { setPerson(p); if (p) setStep(2); }} />
          </Step>
          <Step title="2. Dịch vụ và bác sĩ" open={step === 2} onOpen={() => setStep(2)} done={service && doctor && service.name}>
            <ServiceStep desk service={service} doctor={doctor} onService={(id) => { setServiceId(id); setDoctor(''); setPicked(null); setDate(''); }} onDoctor={(id) => { setDoctor(id); setPicked(null); setDate(''); setStep(3); }} />
          </Step>
          <Step title="3. Ngày và giờ" open={step === 3} onOpen={() => setStep(3)} done={picked && `${hm(picked.at)}, ${dayName(picked.date).toLowerCase()} ${dmy(picked.date)}, bác sĩ ${picked.doctorName}`}>
            {free.isPending ? <p className="loading">Đang tìm giờ trống…</p> : <TimeStep list={list} date={day} at={picked?.at ?? ''} openHere={openOn(clinic?.openingHours)} onDate={setDate} onTime={(o) => { setPicked(o); setDate(o.date); setStep(4); send.reset(); }} />}
          </Step>
          <Step title="4. Xác nhận" open={step === 4}>
            <div className="stack">
              <Alert>{send.message ?? Object.values(send.fields)[0]}</Alert>
              <TextArea label="Lý do khám (không bắt buộc)" value={reason} maxLength={500} onText={setReason} />
              <button type="button" className="b p" disabled={send.busy || !person || !picked} onClick={() => void send.run()}>Đặt lịch</button>
            </div>
          </Step>
        </div>
        <Summary date={day} at={picked?.at ?? ''} service={service?.name} doctor={picked?.doctorName} patient={person?.fullName} price={picked?.price ?? service?.price} note="Đọc lại giờ khám và phí cho khách trước khi bấm đặt." />
      </div>
    </div>
  );
}
