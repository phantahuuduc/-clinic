import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { queryClient } from '@/api/queries';
import { catalog, type SaveStaff, type Staff, type StaffDoctor } from '@/api/schema';
import { digits } from '@/billing/parts';
import { ROLE_NAME } from '@/layout/nav';
import { phone, vnd } from '@/lib/format';
import { today } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Avatar, Head, Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Check, Segment, Select, TextArea, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

const STATUS = { INVITED: 'Chưa đặt mật khẩu', ACTIVE: 'Đang làm việc', DISABLED: 'Đã khóa' };

const refresh = () => queryClient.invalidateQueries({ predicate: (q) => ['staff', 'doctors', 'doctor'].includes(String(q.queryKey[0])) });

export function StaffPage() {
  const list = useQuery({ queryKey: ['staff'], queryFn: catalog.staff });
  const [edit, setEdit] = useState<Staff | 'new' | null>(null);
  return (
    <div className="page">
      <Head title="Nhân sự" note="Nhân viên mới nhận email để tự đặt mật khẩu."><button type="button" className="b p" onClick={() => setEdit('new')}>Thêm nhân viên</button></Head>
      <Loaded query={list}>{(l) => (
        <div className="box"><table className="stk">
          <thead><tr><th>Họ tên</th><th>Vai trò</th><th>Liên hệ</th><th>Trạng thái</th><th className="r">Thao tác</th></tr></thead>
          <tbody>{l.map((s) => <Row key={s.id} staff={s} onEdit={() => setEdit(s)} />)}</tbody>
        </table></div>
      )}</Loaded>
      {edit && <StaffDialog staff={edit === 'new' ? null : edit} onClose={() => setEdit(null)} />}
    </div>
  );
}

function Row({ staff: s, onEdit }: { staff: Staff; onEdit: () => void }) {
  const [locking, setLocking] = useState(false);
  const act = useAction(async (work: () => Promise<void>, done: string) => { await work(); await refresh(); setLocking(false); toast(done); });
  return (
    <tr className={s.status === 'DISABLED' ? 'off' : ''}>
      <td data-l="Họ tên"><span className="row nowrap"><Avatar name={s.fullName} /><span><b>{s.doctor?.title} {s.fullName}</b><br /><span className="mute sm">{s.doctor?.licenseNo && `CCHN ${s.doctor.licenseNo}`}</span></span></span></td>
      <td data-l="Vai trò">{ROLE_NAME[s.role]}</td>
      <td data-l="Liên hệ">{s.email}<br /><span className="mute sm">{phone(s.phone)}</span></td>
      <td data-l="Trạng thái">{STATUS[s.status]}</td>
      <td data-l="Thao tác" className="r">
        <span className="row endr">
          <button type="button" className="b s" onClick={onEdit}>Sửa</button>
          {s.status === 'INVITED' && <button type="button" className="b s" disabled={act.busy} onClick={() => void act.run(() => catalog.reinvite(s.id), 'Đã gửi lại thư mời')}>Gửi lại thư</button>}
          {s.status === 'DISABLED' ? <button type="button" className="b s" disabled={act.busy} onClick={() => void act.run(() => catalog.setActive(s.id, { active: true }), 'Đã mở lại tài khoản')}>Mở lại</button> : <button type="button" className="b s x" onClick={() => setLocking(true)}>Khóa</button>}
        </span>
        <Alert>{!locking && act.message}</Alert>
        {locking && (
          <Dialog title={`Khóa tài khoản ${s.fullName}`} onClose={() => setLocking(false)}>
            <div className="stack left"><p>Người này bị đăng xuất ngay và không vào lại được. Hồ sơ, đơn thuốc và phiếu thu đã làm vẫn giữ nguyên.</p><Alert>{act.message}</Alert>
              <div className="row"><button type="button" className="b x" disabled={act.busy} onClick={() => void act.run(() => catalog.setActive(s.id, { active: false }), 'Đã khóa tài khoản')}>Khóa tài khoản</button><button type="button" className="b" onClick={() => setLocking(false)}>Để nguyên</button></div></div>
          </Dialog>
        )}
      </td>
    </tr>
  );
}

const newDoctor = (): StaffDoctor => ({ doctorId: null, specialtyId: '', title: '', licenseNo: '', bio: null, practisingSince: Number(today().slice(0, 4)) - 5, services: [] });

function StaffDialog({ staff, onClose }: { staff: Staff | null; onClose: () => void }) {
  const [form, setForm] = useState<SaveStaff>({ fullName: staff?.fullName ?? '', email: staff?.email ?? '', phone: staff?.phone ?? '', role: staff?.role ?? 'DOCTOR' });
  const [doctor, setDoctor] = useState<StaffDoctor>(staff?.doctor ?? newDoctor());
  const specialties = useQuery({ queryKey: ['all-specialties'], queryFn: catalog.allSpecialties });
  const services = useQuery({ queryKey: ['all-services'], queryFn: catalog.allServices });
  const isDoctor = form.role === 'DOCTOR';
  const send = useAction(async () => {
    const body: SaveStaff = { ...form, phone: form.phone || null, doctor: isDoctor ? doctor : null };
    await (staff ? catalog.editStaff(staff.id, body) : catalog.addStaff(body));
    await refresh();
    toast(staff ? 'Đã lưu' : 'Đã tạo tài khoản và gửi thư mời');
    onClose();
  });
  const e = send.fields;
  const err = (key: string) => e[key] ?? e[`doctor.${key}`];
  const set = (change: Partial<StaffDoctor>) => setDoctor((d) => ({ ...d, ...change }));
  const offered = (services.data ?? []).filter((s) => s.kind !== 'ADDON' && s.specialtyId === doctor.specialtyId);
  return (
    <Dialog title={staff ? `Sửa ${staff.fullName}` : 'Thêm nhân viên'} wide onClose={onClose}>
      <form className="stack" onSubmit={(ev: FormEvent) => { ev.preventDefault(); void send.run(); }}>
        {!staff && <Segment label="Vai trò" value={form.role ?? null} options={[['DOCTOR', 'Bác sĩ'], ['RECEPTIONIST', 'Lễ tân']]} onPick={(role) => setForm((f) => ({ ...f, role }))} />}
        <TextField label="Họ và tên" value={form.fullName ?? ''} onText={(fullName) => setForm((f) => ({ ...f, fullName }))} required error={err('fullName')} />
        <div className="pair">
          <TextField label="Email đăng nhập" type="email" value={form.email ?? ''} onText={(email) => setForm((f) => ({ ...f, email }))} required error={err('email')} />
          <TextField label="Số điện thoại (không bắt buộc)" inputMode="tel" value={form.phone ?? ''} onText={(p) => setForm((f) => ({ ...f, phone: p }))} error={err('phone')} />
        </div>
        {isDoctor && (
          <>
            <div className="pair">
              <Select label="Chuyên khoa" value={doctor.specialtyId} onText={(specialtyId) => set({ specialtyId, services: [] })} required error={err('specialtyId')}><option value="">Chọn chuyên khoa</option>{specialties.data?.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}</Select>
              <TextField label="Học hàm, học vị" value={doctor.title ?? ''} placeholder="BS.CKI" onText={(title) => set({ title })} error={err('title')} />
            </div>
            <div className="pair">
              <TextField label="Số chứng chỉ hành nghề" value={doctor.licenseNo} onText={(licenseNo) => set({ licenseNo })} required error={err('licenseNo')} />
              <TextField label="Hành nghề từ năm" type="number" value={doctor.practisingSince} onText={(v) => set({ practisingSince: Number(v) })} required error={err('practisingSince')} />
            </div>
            <TextArea label="Thế mạnh, hiện trên trang bác sĩ" value={doctor.bio ?? ''} onText={(v) => set({ bio: v || null })} error={err('bio')} />
            <fieldset className="plain">
              <legend>Dịch vụ nhận khám</legend>
              {offered.map((s) => {
                const on = doctor.services.find((x) => x.serviceId === s.id);
                return (
                  <div className="offer" key={s.id}>
                    <Check checked={on !== undefined} onCheck={(v) => set({ services: v ? [...doctor.services, { serviceId: s.id, priceOverride: null }] : doctor.services.filter((x) => x.serviceId !== s.id) })}>{s.name}, giá chung {vnd(s.price)}</Check>
                    {on && <TextField label="Giá riêng của bác sĩ" inputMode="numeric" value={on.priceOverride?.toLocaleString('vi-VN') ?? ''} placeholder="Theo giá chung" onText={(v) => set({ services: doctor.services.map((x) => (x.serviceId === s.id ? { ...x, priceOverride: v ? digits(v) : null } : x)) })} />}
                  </div>
                );
              })}
              {offered.length === 0 && <p className="mute sm">Chọn chuyên khoa để thấy dịch vụ.</p>}
              {err('services') && <p className="ferr">{err('services')}</p>}
            </fieldset>
          </>
        )}
        <Alert>{send.message}</Alert>
        <button className="b p" disabled={send.busy}>{staff ? 'Lưu' : 'Tạo tài khoản và gửi thư mời'}</button>
      </form>
    </Dialog>
  );
}
