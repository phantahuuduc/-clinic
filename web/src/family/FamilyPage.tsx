import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { queryClient } from '@/api/queries';
import { clinical, type LinkCode, patient, type Profile } from '@/api/schema';
import { GENDER, RELATION } from '@/lib/format';
import { dayOf, dmy, hm } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { AllergyNote, Head, Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert } from '@/ui/Form';
import { toast } from '@/ui/Toast';
import { AddProfileDialog, EditProfileDialog, MedicalDialog } from './ProfileDialogs';

export function FamilyPage() {
  const profiles = useQuery({ queryKey: ['profiles'], queryFn: patient.mine });
  const [adding, setAdding] = useState(false);
  const [code, setCode] = useState<LinkCode | null>(null);
  const link = useAction(async () => setCode(await patient.linkCode()));
  return (
    <div className="page">
      <Head title="Hồ sơ gia đình" note="Khai dị ứng một lần, bác sĩ thấy ở mọi lần khám.">
        <button type="button" className="b" disabled={link.busy} onClick={() => void link.run()}>Nhận hồ sơ tạo tại quầy</button>
        <button type="button" className="b p" onClick={() => setAdding(true)}>Thêm người thân</button>
      </Head>
      <Alert>{link.message}</Alert>
      <Loaded query={profiles}>{(list) => list.map((p) => <Card key={p.id} profile={p} />)}</Loaded>
      {adding && <AddProfileDialog onClose={() => setAdding(false)} onSaved={() => setAdding(false)} />}
      {code && (
        <Dialog title="Nhận hồ sơ tạo tại quầy" onClose={() => setCode(null)}>
          <div className="stack"><p>Đọc mã này cho lễ tân. Hồ sơ đã tạo tại quầy sẽ chuyển vào tài khoản của bạn, kèm lịch sử khám.</p><p className="code">{code.code}</p><p className="mute">Mã dùng được đến {hm(code.expiresAt)}. Không gửi mã cho người lạ.</p></div>
        </Dialog>
      )}
    </div>
  );
}

function Card({ profile: p }: { profile: Profile }) {
  const timeline = useQuery({ queryKey: ['timeline', p.id], queryFn: () => clinical.timeline(p.id) });
  const [open, setOpen] = useState<'medical' | 'edit' | 'hide' | 'withdraw' | null>(null);
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['profiles'] });
  const consent = useAction(async (granted: boolean) => { await patient.consent(p.id, { granted }); await refresh(); setOpen(null); toast(granted ? 'Đã đồng ý lại' : 'Đã rút đồng ý'); });
  const hide = useAction(async () => { await patient.hide(p.id); await refresh(); toast('Đã ẩn hồ sơ'); });
  const withdrawn = p.consentStatus === 'WITHDRAWN';
  return (
    <section className="pf">
      <div>
        <h2 className="h3">{p.fullName}</h2>
        <p className="mute">{RELATION[p.relation]}, {p.age}, {GENDER[p.gender].toLowerCase()}</p>
        <p className="sm">Sinh {dmy(p.dob)}<br />Mã hồ sơ {p.code}<br />Số định danh: {p.identityLast4 ? `•••• ${p.identityLast4}` : 'chưa có, bổ sung tại quầy'}</p>
        <div className="row acts">
          <button type="button" className="b s" onClick={() => setOpen('medical')}>Sửa dị ứng, bệnh nền</button>
          <button type="button" className="b s" onClick={() => setOpen('edit')}>Sửa hồ sơ</button>
          {!withdrawn && <button type="button" className="b s" onClick={() => setOpen('withdraw')}>Rút đồng ý dữ liệu</button>}
          {p.relation !== 'SELF' && <button type="button" className="b s x" onClick={() => setOpen('hide')}>Ẩn</button>}
        </div>
      </div>
      <div className="stack">
        {withdrawn && <div className="note">Đã rút đồng ý xử lý dữ liệu, nên chưa đặt lịch được. <button type="button" className="t" disabled={consent.busy} onClick={() => void consent.run(true)}>Đồng ý lại</button></div>}
        <AllergyNote status={p.allergyStatus} allergies={p.allergies} />
        {p.chronicNotes && <p>Bệnh nền: {p.chronicNotes}</p>}
        <Loaded query={timeline} empty={<p className="mute">Chưa khám lần nào tại phòng khám.</p>}>{(list) => (
          <ul className="tl">{list.map((h) => (
            <li className="row sp" key={h.encounterId}>
              <span><b>{dmy(dayOf(h.at))}</b>, {h.diagnosis ?? h.serviceName}<br /><span className="mute sm">Bác sĩ {h.doctorName}{h.fileCount > 0 && `, ${h.fileCount} tệp kết quả`}</span></span>
              <Link className="b s" to={`/ket-qua/${h.encounterId}`}>Xem</Link>
            </li>
          ))}</ul>
        )}</Loaded>
      </div>
      {open === 'medical' && <MedicalDialog name={p.fullName} status={p.allergyStatus} allergies={p.allergies} chronicNotes={p.chronicNotes} onClose={() => setOpen(null)}
        save={async (body) => { const saved = await patient.medical(p.id, body); await refresh(); return saved; }} />}
      {open === 'edit' && <EditProfileDialog profile={p} onClose={() => setOpen(null)} />}
      {open === 'withdraw' && (
        <Dialog title="Rút đồng ý xử lý dữ liệu" onClose={() => setOpen(null)}>
          <div className="stack">
            <p>Sau khi rút, hồ sơ {p.fullName} không đặt lịch được nữa. Bệnh án đã có vẫn được lưu theo quy định về hồ sơ khám chữa bệnh.</p>
            <Alert>{consent.message}</Alert>
            <div className="row"><button type="button" className="b x" disabled={consent.busy} onClick={() => void consent.run(false)}>Rút đồng ý</button><button type="button" className="b" onClick={() => setOpen(null)}>Giữ nguyên</button></div>
          </div>
        </Dialog>
      )}
      {open === 'hide' && (
        <Dialog title="Ẩn hồ sơ" onClose={() => setOpen(null)}>
          <div className="stack">
            <p>Hồ sơ {p.fullName} sẽ không còn trong danh sách của bạn. Muốn mở lại, liên hệ quầy tiếp đón.</p>
            <Alert>{hide.message}</Alert>
            <div className="row"><button type="button" className="b x" disabled={hide.busy} onClick={() => void hide.run()}>Ẩn hồ sơ</button><button type="button" className="b" onClick={() => setOpen(null)}>Giữ lại</button></div>
          </div>
        </Dialog>
      )}
    </section>
  );
}
