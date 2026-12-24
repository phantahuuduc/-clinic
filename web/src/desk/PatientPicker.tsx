import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useDeferredValue, useState } from 'react';
import { type DeskProfile, type Gender, patient } from '@/api/schema';
import { emptyPerson, PersonFields, toForm, yearsOld } from '@/family/ProfileDialogs';
import { phone } from '@/lib/format';
import { dmy } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Alert, Check, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

/** Tìm hồ sơ theo tên, số điện thoại, mã hồ sơ; không có thì tạo ngay tại chỗ. */
export function PatientPicker({ value, onPick, canCreate = true }: { value: DeskProfile | null; onPick: (p: DeskProfile | null) => void; canCreate?: boolean }) {
  const [q, setQ] = useState('');
  const [creating, setCreating] = useState(false);
  const text = useDeferredValue(q.trim());
  const found = useQuery({ queryKey: ['patients', text], queryFn: () => patient.search({ q: text }), enabled: text.length >= 3 && !value });
  if (value) {
    return (
      <div className="info row sp">
        <span><b>{value.fullName}</b>, {value.age}, sinh {dmy(value.dob)}<br /><span className="mute sm">{value.code}{value.phone && `, ${phone(value.phone)}`}</span></span>
        <button type="button" className="t" onClick={() => onPick(null)}>Chọn người khác</button>
      </div>
    );
  }
  if (creating) return <NewPatient name={/\d/.test(q) ? '' : q} phoneNo={/^[\d ]{9,}$/.test(q) ? q : ''} onBack={() => setCreating(false)} onSaved={(p) => { setCreating(false); onPick(p); }} />;
  return (
    <div className="stack">
      <TextField label="Tên, số điện thoại hoặc mã hồ sơ" value={q} onText={setQ} autoComplete="off" placeholder="Nhập ít nhất 3 ký tự" />
      {found.data && (
        <div className="opt pick">
          {found.data.map((p) => (
            <button key={p.id} type="button" disabled={p.consentStatus === 'WITHDRAWN'} onClick={() => onPick(p)}>
              <b>{p.fullName}</b><span className="sm">{p.phone && phone(p.phone)}</span>
              <span className="mute sm">{p.code}, sinh {dmy(p.dob)}{p.consentStatus === 'WITHDRAWN' && ', đã rút đồng ý dữ liệu'}</span>
            </button>
          ))}
          {found.data.length === 0 && <p className="mute">Không có hồ sơ nào khớp.</p>}
        </div>
      )}
      {canCreate && <button type="button" className="b" onClick={() => setCreating(true)}>Tạo hồ sơ mới</button>}
    </div>
  );
}

function NewPatient({ name, phoneNo, onBack, onSaved }: { name: string; phoneNo: string; onBack: () => void; onSaved: (p: DeskProfile) => void }) {
  const [text, setText] = useState({ ...emptyPerson, fullName: name, phone: phoneNo });
  const [gender, setGender] = useState<Gender | null>(null);
  const [consent, setConsent] = useState(false);
  const [asked, setAsked] = useState(false);
  const age = yearsOld(text.dob);
  const send = useAction(async (acceptDuplicate: boolean) => {
    const saved = await patient.register({ form: toForm({ ...text, guardianName: age < 18 ? text.guardianName : '' }, gender), consent, childAsked: asked, acceptDuplicate });
    toast(`Đã tạo hồ sơ ${saved.code}`);
    onSaved(saved);
  });
  return (
    <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); e.stopPropagation(); void send.run(false); }}>
      <Alert>{send.message}</Alert>
      {send.error?.code === 'DUPLICATE_PROFILE' && <button type="button" className="b" onClick={() => void send.run(true)}>Vẫn tạo hồ sơ mới</button>}
      <PersonFields value={text} gender={gender} errors={send.fields} needPhone identityHint="12 chữ số trên căn cước. Đơn thuốc cần thông tin này." onChange={(c) => setText((t) => ({ ...t, ...c }))} onGender={setGender} />
      <Check checked={consent} onCheck={setConsent} error={send.fields.consent}>{age < 18 ? 'Người đại diện' : 'Khách'} đồng ý để phòng khám lưu và dùng dữ liệu sức khỏe cho việc khám chữa bệnh.</Check>
      {age >= 7 && age < 18 && <Check checked={asked} onCheck={setAsked} error={send.fields.childAsked}>Đã hỏi và bé đồng ý.</Check>}
      <div className="row"><button className="b p" disabled={send.busy}>Lưu hồ sơ</button><button type="button" className="b" onClick={onBack}>Tìm lại</button></div>
    </form>
  );
}
