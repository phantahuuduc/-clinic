import { type FormEvent, useState } from 'react';
import { queryClient, useSession } from '@/api/queries';
import { type Allergy, type AllergyStatus, type Encounter, type Gender, patient, type PatientForm, type Profile, type Relation } from '@/api/schema';
import { GENDER } from '@/lib/format';
import { today } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Dialog } from '@/ui/Dialog';
import { Alert, Check, Segment, Select, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

type Text = Record<'fullName' | 'dob' | 'phone' | 'identityNo' | 'address' | 'guardianName', string>;

export const emptyPerson: Text = { fullName: '', dob: '', phone: '', identityNo: '', address: '', guardianName: '' };

/** Tuổi tròn, để hỏi thêm khi là trẻ em. */
export function yearsOld(dob: string) {
  if (!dob) return 99;
  const now = today();
  return Number(now.slice(0, 4)) - Number(dob.slice(0, 4)) - (now.slice(5) < dob.slice(5) ? 1 : 0);
}

export const toForm = (t: Text, gender: Gender | null): PatientForm => ({
  fullName: t.fullName, dob: t.dob || null, gender, phone: t.phone || null, identityNo: t.identityNo || null, address: t.address || null, guardianName: t.guardianName || null,
});

/** Các ô chung của hồ sơ, dùng ở cả phía bệnh nhân và phía quầy. */
export function PersonFields({ value, gender, errors, needPhone, identityHint, onChange, onGender }: {
  value: Text; gender: Gender | null; errors: Record<string, string>; needPhone?: boolean; identityHint?: string; onChange: (change: Partial<Text>) => void; onGender: (g: Gender) => void;
}) {
  const field = (key: keyof Text) => ({ value: value[key], onText: (v: string) => onChange({ [key]: v }), error: errors[key] });
  return (
    <>
      <TextField label="Họ và tên" {...field('fullName')} required />
      <div className="pair">
        <TextField label="Ngày sinh" type="date" {...field('dob')} max={today()} required />
        <Segment label="Giới tính" value={gender} options={Object.entries(GENDER) as [Gender, string][]} onPick={onGender} error={errors.gender} />
      </div>
      {yearsOld(value.dob) < 18 && <TextField label="Cha, mẹ hoặc người giám hộ" {...field('guardianName')} required />}
      <TextField label={needPhone ? 'Số điện thoại' : 'Số điện thoại (không bắt buộc)'} inputMode="tel" {...field('phone')} required={needPhone} />
      <TextField label="Số định danh (không bắt buộc)" inputMode="numeric" {...field('identityNo')} hint={identityHint ?? '12 chữ số. Đơn thuốc cần thông tin này, có thể bổ sung tại quầy.'} />
      <TextField label="Địa chỉ (không bắt buộc)" {...field('address')} />
    </>
  );
}

export function AddProfileDialog({ onClose, onSaved }: { onClose: () => void; onSaved: (p: Profile) => void }) {
  const { me } = useSession();
  const [text, setText] = useState({ ...emptyPerson, guardianName: me?.fullName ?? '' });
  const [gender, setGender] = useState<Gender | null>(null);
  const [relation, setRelation] = useState<Relation>('CHILD');
  const [consent, setConsent] = useState(false);
  const [asked, setAsked] = useState(false);
  const age = yearsOld(text.dob);
  const send = useAction(async (acceptDuplicate: boolean) => {
    const form = toForm({ ...text, guardianName: age < 18 ? text.guardianName : '' }, gender);
    const saved = await patient.add({ form, relation, consent, childAsked: asked, acceptDuplicate });
    await queryClient.invalidateQueries({ queryKey: ['profiles'] });
    toast(`Đã thêm hồ sơ ${saved.fullName}`);
    onSaved(saved);
  });
  const duplicate = send.error?.code === 'DUPLICATE_PROFILE';
  return (
    <Dialog title="Thêm người thân" onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(false); }}>
        <Alert>{send.message}</Alert>
        {duplicate && <button type="button" className="b" disabled={send.busy} onClick={() => void send.run(true)}>Vẫn thêm hồ sơ này</button>}
        <Select label="Người này là gì của bạn" value={relation} onText={(v) => setRelation(v as Relation)} error={send.fields.relation}>
          <option value="CHILD">Con</option><option value="PARENT">Cha hoặc mẹ</option><option value="SPOUSE">Vợ hoặc chồng</option><option value="OTHER">Người thân khác</option>
        </Select>
        <PersonFields value={text} gender={gender} errors={send.fields} onChange={(c) => setText((t) => ({ ...t, ...c }))} onGender={setGender} />
        <Check checked={consent} onCheck={setConsent} error={send.fields.consent}>
          {age < 18 ? 'Tôi là người đại diện của bé và đồng ý' : 'Người này đã đồng ý'} để phòng khám lưu và dùng dữ liệu sức khỏe cho việc khám chữa bệnh.
        </Check>
        {age >= 7 && age < 18 && <Check checked={asked} onCheck={setAsked} error={send.fields.childAsked}>Tôi đã hỏi và bé đồng ý.</Check>}
        <button className="b p" disabled={send.busy}>Lưu hồ sơ</button>
      </form>
    </Dialog>
  );
}

export function EditProfileDialog({ profile, onClose }: { profile: Profile; onClose: () => void }) {
  const [text, setText] = useState({ fullName: profile.fullName, dob: profile.dob, phone: profile.phone ?? '', identityNo: '', address: profile.address ?? '', guardianName: profile.guardianName ?? '' });
  const [gender, setGender] = useState<Gender | null>(profile.gender);
  const send = useAction(async () => {
    await patient.update(profile.id, toForm(text, gender));
    await queryClient.invalidateQueries({ queryKey: ['profiles'] });
    toast('Đã lưu hồ sơ');
    onClose();
  });
  return (
    <Dialog title={`Sửa hồ sơ ${profile.fullName}`} onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <Alert>{send.message}</Alert>
        <PersonFields value={text} gender={gender} errors={send.fields} needPhone={profile.relation === 'SELF'} onChange={(c) => setText((t) => ({ ...t, ...c }))} onGender={setGender}
          identityHint={profile.identityLast4 ? `Đang lưu số kết thúc bằng ${profile.identityLast4}. Để trống nếu không đổi.` : undefined} />
        <button className="b p" disabled={send.busy}>Lưu hồ sơ</button>
      </form>
    </Dialog>
  );
}

const COMMON = ['Amoxicillin', 'Paracetamol', 'Aspirin', 'Ibuprofen', 'Azithromycin'];

/** Dị ứng và bệnh nền. Bệnh nhân sửa hồ sơ của mình; bác sĩ sửa trong lúc khám qua {@code save} khác. */
export function MedicalDialog({ name, status, allergies, chronicNotes, save, onClose }: {
  name: string; status: AllergyStatus; allergies: Allergy[]; chronicNotes: string | null;
  save: (body: { allergyStatus: AllergyStatus; allergies: Allergy[]; chronicNotes: string | null }) => Promise<Profile | Encounter>; onClose: () => void;
}) {
  const [has, setHas] = useState<AllergyStatus>(status);
  const [list, setList] = useState<Allergy[]>(allergies.length > 0 ? allergies : [{ label: '', reaction: '' }]);
  const [notes, setNotes] = useState(chronicNotes ?? '');
  const send = useAction(async () => {
    const kept = has === 'HAS' ? list.filter((a) => a.label.trim()) : [];
    await save({ allergyStatus: has, allergies: kept.map((a) => ({ label: a.label, reaction: a.reaction || null })), chronicNotes: notes || null });
    toast('Đã lưu dị ứng và bệnh nền');
    onClose();
  });
  const edit = (index: number, change: Partial<Allergy>) => setList((l) => l.map((a, i) => (i === index ? { ...a, ...change } : a)));
  return (
    <Dialog title={`Dị ứng và bệnh nền, ${name}`} onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
        <Alert>{send.message ?? send.fields.allergies ?? send.fields.allergyStatus}</Alert>
        <Segment label="Dị ứng thuốc" value={has} options={[['NONE', 'Không có dị ứng đã biết'], ['HAS', 'Có dị ứng'], ['UNKNOWN', 'Chưa rõ']]} onPick={setHas} />
        {has === 'HAS' && (
          <>
            <datalist id="chat-di-ung">{COMMON.map((c) => <option key={c} value={c} />)}</datalist>
            {list.map((a, i) => (
              <div className="pair" key={i}>
                <TextField label="Thuốc hoặc hoạt chất" list="chat-di-ung" value={a.label} onText={(label) => edit(i, { label })} />
                <TextField label="Biểu hiện" value={a.reaction ?? ''} placeholder="Nổi mẩn, khó thở…" onText={(reaction) => edit(i, { reaction })} />
              </div>
            ))}
            <button type="button" className="t" onClick={() => setList((l) => [...l, { label: '', reaction: '' }])}>Thêm một chất</button>
          </>
        )}
        <TextField label="Bệnh nền" value={notes} onText={setNotes} placeholder="Tăng huyết áp, hen, đang mang thai…" error={send.fields.chronicNotes} />
        <button className="b p" disabled={send.busy}>Lưu</button>
      </form>
    </Dialog>
  );
}
