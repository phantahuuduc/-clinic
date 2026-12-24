import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useRef, useState } from 'react';
import { useServices } from '@/api/queries';
import { catalog, type DeskProfile, reception } from '@/api/schema';
import { yearsOld } from '@/family/ProfileDialogs';
import { vnd } from '@/lib/format';
import { hm, today } from '@/lib/time';
import { newKey, useAction } from '@/lib/useAction';
import { Dialog } from '@/ui/Dialog';
import { Alert, Select, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { refreshDesk } from './DeskPage';
import { DetailFields, noDetails, toCheckIn } from './FoundBox';
import { PatientPicker } from './PatientPicker';

/** Khách đến không hẹn: lấy khung trống sớm nhất, hết khung thì hỏi trước khi chèn (QT-10). */
export function WalkInDialog({ onClose }: { onClose: () => void }) {
  const { data: services = [] } = useServices();
  const [person, setPerson] = useState<DeskProfile | null>(null);
  const [service, setService] = useState('');
  const [doctor, setDoctor] = useState('');
  const [reason, setReason] = useState('');
  const [details, setDetails] = useState(noDetails);
  const key = useRef(newKey());
  const doctors = useQuery({ queryKey: ['doctors', { service }], queryFn: () => catalog.doctors({ service }), enabled: service !== '' });
  const free = useQuery({ queryKey: ['availability', service, today(), 'walkin'], queryFn: () => catalog.deskAvailability({ service, from: today(), to: today() }), enabled: service !== '' });
  const send = useAction(async (allowOverbook: boolean) => {
    try {
      const q = await reception.walkIn(key.current, { patientId: person!.id, serviceId: service, doctorId: doctor || null, reason: reason || null, details: toCheckIn(details), allowOverbook });
      toast(`Đã cấp số ${q.label} cho ${q.patientName}, bác sĩ ${q.doctorName}`);
      void refreshDesk();
      onClose();
    } catch (e) {
      key.current = newKey();
      throw e;
    }
  });
  const missing = person ? [...(person.identityLast4 ? [] : ['identityNo']), ...(person.address ? [] : ['address']), ...(yearsOld(person.dob) < 6 ? ['childDetails'] : [])] : [];
  const first = (id: string) => free.data?.find((a) => a.doctorId === id)?.starts[0];
  return (
    <Dialog title="Nhận khách vãng lai" wide onClose={onClose}>
      <div className="stack">
        <PatientPicker value={person} onPick={setPerson} />
        {person && (
          <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(false); }}>
            <div className="pair">
              <Select label="Dịch vụ" value={service} onText={(v) => { setService(v); setDoctor(''); send.reset(); }} required error={send.fields.serviceId}>
                <option value="">Chọn dịch vụ</option>{services.filter((s) => s.kind !== 'ADDON').map((s) => <option key={s.id} value={s.id}>{s.name}, {vnd(s.price)}</option>)}
              </Select>
              <Select label="Bác sĩ" value={doctor} onText={(v) => { setDoctor(v); send.reset(); }} disabled={!service}>
                <option value="">Ai trống sớm nhất</option>
                {doctors.data?.map((d) => { const at = first(d.id); return <option key={d.id} value={d.id}>{d.fullName}, {at ? `trống lúc ${hm(at)}` : 'hết khung hôm nay'}</option>; })}
              </Select>
            </div>
            <TextField label="Lý do khám (không bắt buộc)" value={reason} maxLength={500} onText={setReason} />
            <DetailFields value={details} missing={missing} errors={send.fields} onChange={setDetails} />
            <Alert>{send.message}</Alert>
            <div className="row">
              <button className="b p" disabled={send.busy || !service}>Cấp số</button>
              {send.error?.code === 'NO_SLOT' && <button type="button" className="b" disabled={send.busy} onClick={() => void send.run(true)}>Chèn vào cuối hàng</button>}
            </div>
          </form>
        )}
      </div>
    </Dialog>
  );
}
