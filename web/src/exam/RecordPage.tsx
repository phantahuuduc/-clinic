import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { useNavigate, useParams } from 'react-router';
import { ApiError } from '@/api/http';
import { queryClient, useSession } from '@/api/queries';
import { clinical, type DrugLine, type Encounter, type Prescription } from '@/api/schema';
import { openPdf } from '@/lib/files';
import { ORDER } from '@/lib/format';
import { dmy, full } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Rx } from '@/results/ResultPage';
import { AllergyNote, Head, Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, TextArea, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { Files } from './EncounterForm';
import { PrescriptionEditor } from './PrescriptionEditor';

/** Phiếu đã khóa: chỉ đọc, thêm bổ sung hoặc thay đơn, không sửa nội dung cũ (QT-15). */
export function RecordPage() {
  const { id = '' } = useParams();
  const { me } = useSession();
  const admin = me?.role === 'ADMIN';
  const record = useQuery({ queryKey: ['record', id], queryFn: () => (admin ? clinical.adminEncounter(id) : clinical.encounter(id)) });
  return <div className="page"><Loaded query={record}>{(e) => <Record encounter={e} admin={admin} />}</Loaded></div>;
}

function Record({ encounter: e, admin }: { encounter: Encounter; admin: boolean }) {
  const navigate = useNavigate();
  const [open, setOpen] = useState<'addendum' | 'replace' | null>(null);
  const [upload, setUpload] = useState<File | null>(null);
  const pdf = useAction((id: string) => openPdf(() => clinical.doctorPdf(id)));
  const n = e.notes;
  const v = n.vitals;
  const current = e.prescriptions.find((p) => p.status === 'ISSUED');
  const saved = (next: Encounter, message: string) => { queryClient.setQueryData(['record', e.id], next); setOpen(null); setUpload(null); toast(message); };
  const vitals = [v?.systolic && `Huyết áp ${v.systolic}/${v.diastolic}`, v?.pulse && `mạch ${v.pulse}`, v?.temperature && `${v.temperature.toLocaleString('vi-VN')}°C`, v?.spo2 && `SpO₂ ${v.spo2}%`, e.weightKg && `${e.weightKg.toLocaleString('vi-VN')} kg`].filter(Boolean).join(', ');
  return (
    <>
      <Head title={`${e.patient.fullName}, ${e.patient.age}`} note={`${e.appointment.serviceName}, bác sĩ ${e.appointment.doctorName}, ${full(e.appointment.startAt)}${e.status === 'DRAFT' ? '. Phiếu đang khám.' : ''}`}>
        <button type="button" className="b" onClick={() => void navigate(-1)}>Quay lại</button>
        {e.editable && e.status === 'COMPLETED' && <button type="button" className="b" onClick={() => setOpen('addendum')}>Bổ sung</button>}
      </Head>
      <Alert>{pdf.message}</Alert>
      <div className="two">
        <section className="box">
          <h2 className="h3">{n.diagnosis ?? 'Chưa có chẩn đoán'}{n.icd10 && <span className="mute"> ({n.icd10})</span>}</h2>
          <AllergyNote status={e.patient.allergyStatus} allergies={e.patient.allergies} />
          {vitals && <p>{vitals}</p>}
          {([['Triệu chứng', n.symptoms], ['Khám lâm sàng', n.examination], ['Lời dặn', n.advice]] as const).map(([k, t]) => t && <p key={k}><span className="mute sm">{k}</span><br />{t}</p>)}
          {n.followUpDate && <p>Hẹn tái khám {dmy(n.followUpDate)}. {n.followUpNote}</p>}
          {e.addenda.length > 0 && <><h3>Bổ sung</h3><ul className="tl">{e.addenda.map((a) => <li key={a.at}>{a.content}<br /><span className="mute sm">{a.doctorName}, {full(a.at)}. Lý do: {a.reason}</span></li>)}</ul></>}
        </section>
        <div className="stack">
          <section className="box">
            <h2 className="h3">Đơn thuốc</h2>
            {current ? <Rx prescription={current} /> : <p className="mute">Không kê thuốc.</p>}
            {current && !admin && <div className="row"><button type="button" className="b" disabled={pdf.busy} onClick={() => void pdf.run(current.id)}>Mở bản in</button>{e.editable && <button type="button" className="b" onClick={() => setOpen('replace')}>Thay đơn mới</button>}</div>}
            {e.prescriptions.filter((p) => p.status === 'REPLACED').map((p) => <p className="mute sm" key={p.id}>Đơn {p.code} đã bị thay.</p>)}
          </section>
          <section className="box">
            <h2 className="h3">Cận lâm sàng</h2>
            <ul className="tl">{e.orders.map((o) => <li className="row sp" key={o.id}>{o.name}<span className="mute sm">{ORDER[o.status]}</span></li>)}</ul>
            {admin ? e.files.map((f) => <p key={f.id}>{f.name}</p>) : e.editable ? <Files encounter={e} onUpload={async (f) => setUpload(f)} /> : e.files.map((f) => <p key={f.id}>{f.name}</p>)}
          </section>
        </div>
      </div>
      {open === 'addendum' && <AddendumDialog id={e.id} onClose={() => setOpen(null)} onSaved={(x) => saved(x, 'Đã thêm bổ sung')} />}
      {open === 'replace' && current && <ReplaceDialog encounter={e} old={current} onClose={() => setOpen(null)} onSaved={(x) => saved(x, 'Đã phát hành đơn mới và báo cho người bệnh')} />}
      {upload && <UploadDialog encounter={e} file={upload} onClose={() => setUpload(null)} onSaved={(x) => saved(x, 'Đã thêm tệp, người bệnh sẽ nhận email')} />}
    </>
  );
}

function AddendumDialog({ id, onClose, onSaved }: { id: string; onClose: () => void; onSaved: (e: Encounter) => void }) {
  const [content, setContent] = useState('');
  const [reason, setReason] = useState('');
  const send = useAction(async () => onSaved(await clinical.addendum(id, { content, reason })));
  return (
    <Dialog title="Bổ sung vào phiếu đã khóa" onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <p className="mute">Nội dung cũ giữ nguyên. Phần bổ sung ghi kèm tên bạn, thời điểm và lý do; người bệnh xem được.</p>
        <Alert>{send.message}</Alert>
        <TextArea label="Nội dung" value={content} onText={setContent} required error={send.fields.content} />
        <TextField label="Lý do" value={reason} onText={setReason} maxLength={300} required error={send.fields.reason} />
        <button className="b p" disabled={send.busy}>Lưu bổ sung</button>
      </form>
    </Dialog>
  );
}

function ReplaceDialog({ encounter: e, old, onClose, onSaved }: { encounter: Encounter; old: Prescription; onClose: () => void; onSaved: (e: Encounter) => void }) {
  const [form, setForm] = useState<{ items: DrugLine[]; longTerm: boolean; rxNote: string }>({ items: old.items, longTerm: old.longTerm, rxNote: old.note ?? '' });
  const [reason, setReason] = useState('');
  const send = useAction(async () => onSaved(await clinical.replace(old.id, { reason, form: { items: form.items, longTerm: form.longTerm, note: form.rxNote || null, weightKg: e.weightKg, companionName: e.companionName } })));
  return (
    <Dialog title={`Thay đơn ${old.code}`} wide onClose={onClose}>
      <form className="stack" onSubmit={(ev: FormEvent) => { ev.preventDefault(); void send.run(); }}>
        <p className="mute">Đơn cũ vẫn lưu và ghi rõ đã bị thay. Người bệnh nhận email báo ngừng dùng đơn cũ.</p>
        <PrescriptionEditor items={form.items} longTerm={form.longTerm} note={form.rxNote} error={send.error instanceof ApiError ? send.error : null} onChange={(c) => setForm((f) => ({ ...f, ...c }))} />
        <TextField label="Lý do thay đơn" value={reason} onText={setReason} maxLength={300} required error={send.fields.reason} />
        <Alert>{send.message}</Alert>
        <button className="b p" disabled={send.busy || form.items.length === 0}>Phát hành đơn mới</button>
      </form>
    </Dialog>
  );
}

function UploadDialog({ encounter: e, file, onClose, onSaved }: { encounter: Encounter; file: File; onClose: () => void; onSaved: (e: Encounter) => void }) {
  const [reason, setReason] = useState('Kết quả có sau khi khám');
  const late = e.orders.find((o) => o.status === 'RESULT_LATER');
  const send = useAction(async () => onSaved(await clinical.attach(e.id, file, { reason, orderId: late?.id ?? null })));
  return (
    <Dialog title="Thêm tệp vào phiếu đã khóa" onClose={onClose}>
      <form className="stack" onSubmit={(ev: FormEvent) => { ev.preventDefault(); void send.run(); }}>
        <p>{file.name}</p>
        <TextField label="Lý do bổ sung" value={reason} onText={setReason} maxLength={300} required error={send.fields.reason} />
        <Alert>{send.message}</Alert>
        <button className="b p" disabled={send.busy}>Tải lên</button>
      </form>
    </Dialog>
  );
}
