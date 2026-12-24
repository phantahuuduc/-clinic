import { useRef, useState } from 'react';
import { useServices } from '@/api/queries';
import { clinical, type Encounter, type FileInfo, type OrderStatus, reception } from '@/api/schema';
import { MedicalDialog } from '@/family/ProfileDialogs';
import { openFile } from '@/lib/files';
import { ORDER, vnd } from '@/lib/format';
import { addDays, today } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { AllergyNote } from '@/ui/Bits';
import { Alert, Segment, TextArea, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { HistoryList } from './HistoryList';
import { allergyHits, PrescriptionEditor } from './PrescriptionEditor';
import { useEncounter } from './useEncounter';

/** @param ticketId số đang ở trong phòng; null khi khách đã sang phòng cận lâm sàng */
export function EncounterForm({ initial, ticketId, onLeave }: { initial: Encounter; ticketId: string | null; onLeave: () => void }) {
  const { encounter: e, draft: d, edit, saved, error, reload, change, complete } = useEncounter(initial);
  const { data: services = [] } = useServices();
  const [addon, setAddon] = useState('');
  const [medical, setMedical] = useState(false);
  const act = useAction(async (work: () => Promise<unknown>) => { await work(); });
  const finish = useAction(async () => { await complete(); toast('Đã hoàn tất, phiếu thu đã sang quầy'); onLeave(); });
  const p = e.patient;
  const waiting = e.orders.filter((o) => o.status === 'ORDERED');
  const field = (key: 'temperature' | 'pulse' | 'pressure' | 'spo2' | 'weightKg' | 'respiration' | 'heightCm') => ({ value: d[key], onText: (v: string) => edit({ [key]: v }), inputMode: key === 'pressure' ? ('text' as const) : ('decimal' as const) });
  const err = { ...error?.fields, ...finish.fields };
  const stale = error?.code === 'STALE' || finish.error?.code === 'STALE';
  const total = e.appointment.price + e.orders.filter((o) => o.status !== 'NOT_DONE').reduce((sum, o) => sum + o.price, 0);
  return (
    <>
      <form onSubmit={(ev) => ev.preventDefault()} autoComplete="off">
        <fieldset>
          <legend>{p.fullName}, {p.age}</legend>
          <p className="mute gapb">{e.appointment.serviceName}. {e.appointment.reason ? `Lý do: ${e.appointment.reason}` : 'Khách không ghi lý do.'}</p>
          <div className="vit">
            <TextField label="Huyết áp" placeholder="120/80" {...field('pressure')} error={err.systolic ?? err.diastolic} />
            <TextField label="Mạch (lần/phút)" {...field('pulse')} error={err.pulse} />
            <TextField label="Nhiệt độ (°C)" {...field('temperature')} error={err.temperature} />
            <TextField label="SpO₂ (%)" {...field('spo2')} error={err.spo2} />
            <TextField label="Cân nặng (kg)" {...field('weightKg')} error={err.weightKg} />
          </div>
        </fieldset>
        <fieldset className="stack">
          <legend>Khám và chẩn đoán</legend>
          <TextArea label="Triệu chứng" value={d.symptoms} onText={(symptoms) => edit({ symptoms })} error={err.symptoms} />
          <TextArea label="Khám lâm sàng" value={d.examination} onText={(examination) => edit({ examination })} error={err.examination} />
          <div className="dx"><TextField label="Chẩn đoán" value={d.diagnosis} onText={(diagnosis) => edit({ diagnosis })} error={err.diagnosis} /><TextField label="Mã ICD-10" value={d.icd10} onText={(icd10) => edit({ icd10: icd10.toUpperCase() })} error={err.icd10} /></div>
          <TextArea label="Lời dặn" value={d.advice} onText={(advice) => edit({ advice })} error={err.advice} />
        </fieldset>
        <fieldset>
          <legend>Cận lâm sàng</legend>
          {e.orders.map((o) => (
            <div className="row sp ord" key={o.id}>
              <span>{o.name}, {o.inPackage ? 'trong gói' : vnd(o.price)}</span>
              <select aria-label={`Trạng thái ${o.name}`} value={o.status} disabled={act.busy} onChange={(ev) => { const status = ev.target.value as OrderStatus; void act.run(() => change(() => clinical.orderStatus(e.id, o.id, { status }))); }}>
                {Object.entries(ORDER).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select>
            </div>
          ))}
          <Files encounter={e} onUpload={(file) => act.run(() => change(() => clinical.attach(e.id, file)))} />
          <div className="row">
            <select aria-label="Chọn dịch vụ thêm" className="grow" value={addon} onChange={(ev) => setAddon(ev.target.value)}>
              <option value="">Chọn dịch vụ thêm</option>{services.filter((s) => s.kind === 'ADDON').map((s) => <option key={s.id} value={s.id}>{s.name}, {vnd(s.price)}</option>)}
            </select>
            <button type="button" className="b" disabled={!addon || act.busy} onClick={() => void act.run(async () => { await change(() => clinical.addOrder(e.id, { serviceId: addon })); setAddon(''); })}>Chỉ định</button>
            {waiting.length > 0 && ticketId && <button type="button" className="b" disabled={act.busy} onClick={() => void act.run(async () => { await reception.awaitResult(ticketId); toast('Khách sang phòng cận lâm sàng, bạn gọi được người khác'); onLeave(); })}>Cho khách đi làm, khám người khác</button>}
          </div>
          <Alert>{act.message}</Alert>
        </fieldset>
        <fieldset>
          <legend>Đơn thuốc</legend>
          <PrescriptionEditor items={d.items} longTerm={d.longTerm} note={d.rxNote} error={error} onChange={edit} />
          {p.needsWeight && d.items.length > 0 && <TextField label="Người đưa trẻ đến khám" value={d.companionName} onText={(companionName) => edit({ companionName })} error={err.companionName} />}
        </fieldset>
        <fieldset className="stack">
          <legend>Tái khám</legend>
          <Segment label="Hẹn tái khám" value={d.followUpDate} options={[['', 'Không hẹn'], [addDays(today(), 7), 'Sau 1 tuần'], [addDays(today(), 14), 'Sau 2 tuần'], [addDays(today(), 30), 'Sau 1 tháng']]} onPick={(followUpDate) => edit({ followUpDate })} />
          <div className="pair">
            <TextField label="Hoặc chọn ngày" type="date" min={addDays(today(), 1)} value={d.followUpDate} onText={(followUpDate) => edit({ followUpDate })} error={err.followUpDate} />
            {d.followUpDate && <TextField label="Dặn khi tái khám" value={d.followUpNote} onText={(followUpNote) => edit({ followUpNote })} />}
          </div>
        </fieldset>
        {stale ? (
          <div className="note" role="alert">Phiếu này vừa được sửa ở nơi khác. <button type="button" className="t" onClick={() => void reload()}>Lấy bản mới nhất</button> Chữ bạn vừa gõ ở đây sẽ mất, chép lại trước nếu cần.</div>
        ) : <Alert>{finish.message ?? (error && allergyHits(error).length === 0 && Object.keys(error.fields).length === 0 ? error.message : null)}</Alert>}
        {Object.keys(err).length > 0 && <p className="note" role="alert">Còn ô cần sửa: {[...new Set(Object.values(err))].join(' ')}</p>}
        <div className="bar">
          <button type="button" className="b p" disabled={finish.busy || stale} onClick={() => void finish.run()}>Hoàn tất khám</button>
          <span className="mute sm" role="status">{saved || 'Phiếu tự lưu khi bạn ngừng gõ.'} Hoàn tất xong sẽ khóa phiếu và đơn.</span>
        </div>
      </form>
      <aside className="ctx stack">
        <AllergyNote status={p.allergyStatus} allergies={p.allergies} />
        <button type="button" className="t" onClick={() => setMedical(true)}>Cập nhật dị ứng, bệnh nền</button>
        <p><span className="mute sm">Bệnh nền</span><br />{p.chronicNotes ?? 'Chưa ghi nhận'}</p>
        <p><span className="mute sm">Tạm tính</span><br /><b className="price">{vnd(total)}</b></p>
        <div><span className="mute sm">Lần khám trước</span><HistoryList patientId={p.id} except={e.id} /></div>
      </aside>
      {medical && <MedicalDialog name={p.fullName} status={p.allergyStatus} allergies={p.allergies} chronicNotes={p.chronicNotes} onClose={() => setMedical(false)} save={(body) => change(() => clinical.medical(e.id, body))} />}
    </>
  );
}

export function Files({ encounter: e, onUpload }: { encounter: { files: FileInfo[] }; onUpload: (file: File) => Promise<unknown> }) {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const open = useAction((id: string) => openFile(() => clinical.doctorFile(id)));
  return (
    <div className="files">
      {e.files.map((f) => <div className="row sp ord" key={f.id}><span>{f.name}<span className="mute sm"> {Math.max(1, Math.round(f.size / 1024))} KB</span></span><button type="button" className="b s" onClick={() => void open.run(f.id)}>Mở tệp</button></div>)}
      <Alert>{open.message}</Alert>
      <input ref={input} type="file" hidden accept="application/pdf,image/jpeg,image/png" aria-label="Tệp kết quả" onChange={(ev) => {
        const file = ev.target.files?.[0];
        ev.target.value = '';
        if (!file) return;
        setBusy(true);
        void onUpload(file).finally(() => setBusy(false));
      }} />
      <button type="button" className="t" disabled={busy} onClick={() => input.current?.click()}>{busy ? 'Đang tải tệp lên…' : 'Thêm tệp kết quả (PDF, JPG, PNG, tối đa 10MB)'}</button>
    </div>
  );
}
