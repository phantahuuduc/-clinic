import { useState } from 'react';
import { booking, type DeskLookup, type PriorityReason, reception } from '@/api/schema';
import { PRIORITY, vnd } from '@/lib/format';
import { dayName, dayOf, dmy, hm } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { StatusTag } from '@/ui/Bits';
import { Alert, Select, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

export interface Details { identityNo: string; address: string; weightKg: string; companionName: string; priority: PriorityReason | '' }

export const noDetails: Details = { identityNo: '', address: '', weightKg: '', companionName: '', priority: '' };

export const toCheckIn = (d: Details) => ({
  identityNo: d.identityNo || null, address: d.address || null, weightKg: d.weightKg ? Number(d.weightKg.replace(',', '.')) : null, companionName: d.companionName || null, priority: d.priority || null,
});

/** Thông tin hỏi thêm tại quầy; chỉ hiện những ô còn thiếu. */
export function DetailFields({ value, missing, errors, onChange }: { value: Details; missing: string[]; errors: Record<string, string>; onChange: (d: Details) => void }) {
  const set = (key: keyof Details) => (v: string) => onChange({ ...value, [key]: v });
  return (
    <div className="ask">
      {missing.includes('identityNo') && <TextField label="Số định danh" inputMode="numeric" value={value.identityNo} onText={set('identityNo')} error={errors.identityNo} hint="Đơn thuốc cần thông tin này" />}
      {missing.includes('address') && <TextField label="Địa chỉ" value={value.address} onText={set('address')} error={errors.address} />}
      {missing.includes('childDetails') && (
        <>
          <TextField label="Cân nặng (kg)" inputMode="decimal" value={value.weightKg} onText={set('weightKg')} error={errors.weightKg} />
          <TextField label="Người đưa trẻ đến" value={value.companionName} onText={set('companionName')} error={errors.companionName} />
        </>
      )}
      <Select label="Ưu tiên" value={value.priority} onText={set('priority')} error={errors.priority}>
        <option value="">Không</option>{Object.entries(PRIORITY).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
      </Select>
    </div>
  );
}

export function FoundBox({ found: f, onDone, onReload }: { found: DeskLookup; onDone: () => void; onReload: () => void }) {
  const a = f.appointment;
  const [details, setDetails] = useState(noDetails);
  const checkIn = useAction(async () => {
    const q = await reception.checkIn(a.id, toCheckIn(details));
    toast(`Đã cấp số ${q.label} cho ${a.patientName}`);
    onDone();
  });
  const confirm = useAction(async () => { await booking.confirm(a.id); onReload(); });
  return (
    <section className="found" aria-label={`Lịch hẹn của ${a.patientName}`}>
      <div className="row sp"><h3 className="fname">{a.patientName}</h3><StatusTag status={a.status} /></div>
      <p>Sinh <b>{dmy(a.patientDob)}</b>, mã hồ sơ {a.patientCode}</p>
      <p className="mute">{hm(a.startAt)} {dayName(dayOf(a.startAt)).toLowerCase()} {dmy(dayOf(a.startAt))}, {a.serviceName}, bác sĩ {a.doctorName}, {a.roomName.toLowerCase()}</p>
      {a.reason && <p>Lý do khám: {a.reason}</p>}
      {f.debt > 0 && <p className="note">Còn nợ {vnd(f.debt)} từ lần khám trước.</p>}
      {f.position && <p className="info">Đang giữ số <b>{f.position.label}</b>.</p>}
      {f.problem ? (
        <>
          <p className="note">{f.problem}</p>
          <Alert>{confirm.message}</Alert>
          <div className="row">
            {f.problemCode === 'NOT_CONFIRMED' && <button type="button" className="b p" disabled={confirm.busy} onClick={() => void confirm.run()}>Xác nhận lịch này</button>}
            <button type="button" className="b" onClick={onDone}>Bỏ qua</button>
          </div>
        </>
      ) : (
        <form className="stack" onSubmit={(e) => { e.preventDefault(); void checkIn.run(); }}>
          <DetailFields value={details} missing={f.missing} errors={checkIn.fields} onChange={setDetails} />
          <Alert>{checkIn.message}</Alert>
          <div className="row"><button className="b p" disabled={checkIn.busy}>Đúng người, cấp số</button><button type="button" className="b" onClick={onDone}>Bỏ qua</button></div>
        </form>
      )}
    </section>
  );
}
