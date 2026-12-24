import { useQuery } from '@tanstack/react-query';
import { type FormEvent, type ReactNode, useState } from 'react';
import { queryClient } from '@/api/queries';
import { catalog, type Medicine, type Room, type Service, type ServiceKind, type Specialty } from '@/api/schema';
import { digits } from '@/billing/parts';
import { vnd } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { Head, Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Check, Segment, Select, TextArea, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

type Tab = 'services' | 'specialties' | 'rooms' | 'medicines';

const KIND: Record<ServiceKind, string> = { EXAM: 'Khám', PACKAGE: 'Gói khám', ADDON: 'Cận lâm sàng' };

const saved = async () => { await queryClient.invalidateQueries(); toast('Đã lưu'); };

export function CatalogPage() {
  const [tab, setTab] = useState<Tab>('services');
  return (
    <div className="page">
      <Head title="Danh mục" note="Mục đã dùng thì chỉ ẩn, không xóa, để hồ sơ và phiếu thu cũ vẫn đúng." />
      <div className="rbar"><Segment label="Danh mục" value={tab} options={[['services', 'Dịch vụ và giá'], ['specialties', 'Chuyên khoa'], ['rooms', 'Phòng'], ['medicines', 'Thuốc']]} onPick={setTab} /></div>
      {tab === 'services' ? <Services /> : tab === 'specialties' ? <Specialties /> : tab === 'rooms' ? <Rooms /> : <Medicines />}
    </div>
  );
}

function Panel({ title, note, onAdd, children }: { title: string; note?: string; onAdd: () => void; children: ReactNode }) {
  return <section className="box"><div className="row sp"><h2 className="h3">{title}</h2><button type="button" className="b p" onClick={onAdd}>Thêm mới</button></div>{note && <p className="mute">{note}</p>}{children}</section>;
}

const Edit = ({ hidden, onClick }: { hidden: boolean; onClick: () => void }) => <td className="r" data-l="Thao tác">{hidden && <span className="mute sm">Đang ẩn </span>}<button type="button" className="b s" onClick={onClick}>Sửa</button></td>;

/** Khung biểu mẫu chung của bốn danh mục. */
function EditDialog({ title, onClose, save, children }: { title: string; onClose: () => void; save: () => Promise<unknown>; children: (errors: Record<string, string>) => ReactNode }) {
  const send = useAction(async () => { await save(); await saved(); onClose(); });
  return (
    <Dialog title={title} onClose={onClose}>
      <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>{children(send.fields)}<Alert>{send.message}</Alert><button className="b p" disabled={send.busy}>Lưu</button></form>
    </Dialog>
  );
}

function Services() {
  const list = useQuery({ queryKey: ['all-services'], queryFn: catalog.allServices });
  const specialties = useQuery({ queryKey: ['all-specialties'], queryFn: catalog.allSpecialties });
  const [edit, setEdit] = useState<Service | null>(null);
  const blank: Service = { id: '', specialtyId: null, specialtyName: null, name: '', description: null, kind: 'EXAM', price: 0, durationMin: 20, hidden: false, itemIds: [] };
  return (
    <Panel title="Dịch vụ và giá" note="Đổi giá không ảnh hưởng lịch đã đặt." onAdd={() => setEdit(blank)}>
      <Loaded query={list}>{(l) => (
        <table className="stk"><thead><tr><th>Dịch vụ</th><th>Loại</th><th>Thời lượng</th><th className="r">Giá</th><th className="r">Thao tác</th></tr></thead>
          <tbody>{l.map((s) => <tr key={s.id} className={s.hidden ? 'off' : ''}><td data-l="Dịch vụ"><b>{s.name}</b><br /><span className="mute sm">{s.specialtyName}</span></td><td data-l="Loại">{KIND[s.kind]}</td><td data-l="Thời lượng">{s.durationMin} phút</td><td data-l="Giá" className="r">{vnd(s.price)}</td><Edit hidden={s.hidden} onClick={() => setEdit(s)} /></tr>)}</tbody></table>
      )}</Loaded>
      {edit && <ServiceDialog service={edit} addons={(list.data ?? []).filter((s) => s.kind === 'ADDON')} specialties={specialties.data ?? []} onClose={() => setEdit(null)} />}
    </Panel>
  );
}

function ServiceDialog({ service, addons, specialties, onClose }: { service: Service; addons: Service[]; specialties: Specialty[]; onClose: () => void }) {
  const [s, setS] = useState(service);
  const set = (change: Partial<Service>) => setS((x) => ({ ...x, ...change }));
  const body: Service = { ...s, specialtyId: s.kind === 'ADDON' ? null : s.specialtyId, itemIds: s.kind === 'PACKAGE' ? s.itemIds : [] };
  return (
    <EditDialog title={s.id ? `Sửa ${service.name}` : 'Thêm dịch vụ'} onClose={onClose} save={() => (s.id ? catalog.editService(s.id, body) : catalog.addService(body))}>{(e) => (
      <>
        <TextField label="Tên dịch vụ" value={s.name} onText={(name) => set({ name })} required error={e.name} />
        <Segment label="Loại" value={s.kind} options={Object.entries(KIND) as [ServiceKind, string][]} onPick={(kind) => set({ kind })} />
        {s.kind !== 'ADDON' && <Select label="Chuyên khoa" value={s.specialtyId ?? ''} onText={(v) => set({ specialtyId: v || null })} required error={e.specialtyId}><option value="">Chọn chuyên khoa</option>{specialties.map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}</Select>}
        <div className="pair"><TextField label="Giá (đồng)" inputMode="numeric" value={s.price.toLocaleString('vi-VN')} onText={(v) => set({ price: digits(v) })} required error={e.price} /><TextField label="Thời lượng (phút)" type="number" min={5} value={s.durationMin} onText={(v) => set({ durationMin: Number(v) })} required error={e.durationMin} /></div>
        {s.kind === 'PACKAGE' && <fieldset className="plain"><legend>Gồm các dịch vụ</legend>{addons.map((a) => <Check key={a.id} checked={s.itemIds.includes(a.id)} onCheck={(on) => set({ itemIds: on ? [...s.itemIds, a.id] : s.itemIds.filter((i) => i !== a.id) })}>{a.name}</Check>)}{e.itemIds && <p className="ferr">{e.itemIds}</p>}</fieldset>}
        <TextArea label="Mô tả (không bắt buộc)" value={s.description ?? ''} onText={(v) => set({ description: v || null })} error={e.description} />
        <Check checked={s.hidden} onCheck={(hidden) => set({ hidden })}>Ẩn khỏi trang đặt lịch</Check>
      </>
    )}</EditDialog>
  );
}

function Specialties() {
  const list = useQuery({ queryKey: ['all-specialties'], queryFn: catalog.allSpecialties });
  const [s, setS] = useState<Specialty | null>(null);
  return (
    <Panel title="Chuyên khoa" onAdd={() => setS({ id: '', name: '', description: null, hidden: false })}>
      <Loaded query={list}>{(l) => <table className="stk"><thead><tr><th>Tên</th><th>Mô tả</th><th className="r">Thao tác</th></tr></thead><tbody>{l.map((x) => <tr key={x.id} className={x.hidden ? 'off' : ''}><td data-l="Tên"><b>{x.name}</b></td><td data-l="Mô tả">{x.description}</td><Edit hidden={x.hidden} onClick={() => setS(x)} /></tr>)}</tbody></table>}</Loaded>
      {s && <EditDialog title={s.id ? 'Sửa chuyên khoa' : 'Thêm chuyên khoa'} onClose={() => setS(null)} save={() => (s.id ? catalog.editSpecialty(s.id, s) : catalog.addSpecialty(s))}>{(e) => (
        <><TextField label="Tên" value={s.name} onText={(name) => setS({ ...s, name })} required error={e.name} /><TextField label="Khám những bệnh gì" value={s.description ?? ''} onText={(v) => setS({ ...s, description: v || null })} error={e.description} /><Check checked={s.hidden} onCheck={(hidden) => setS({ ...s, hidden })}>Ẩn</Check></>
      )}</EditDialog>}
    </Panel>
  );
}

function Rooms() {
  const list = useQuery({ queryKey: ['rooms'], queryFn: catalog.rooms });
  const [r, setR] = useState<Room | null>(null);
  return (
    <Panel title="Phòng" onAdd={() => setR({ id: '', code: '', name: '', kind: 'EXAM', hidden: false })}>
      <Loaded query={list}>{(l) => <table className="stk"><thead><tr><th>Mã</th><th>Tên</th><th>Loại</th><th className="r">Thao tác</th></tr></thead><tbody>{l.map((x) => <tr key={x.id} className={x.hidden ? 'off' : ''}><td data-l="Mã"><b>{x.code}</b></td><td data-l="Tên">{x.name}</td><td data-l="Loại">{x.kind === 'EXAM' ? 'Phòng khám' : 'Cận lâm sàng'}</td><Edit hidden={x.hidden} onClick={() => setR(x)} /></tr>)}</tbody></table>}</Loaded>
      {r && <EditDialog title={r.id ? 'Sửa phòng' : 'Thêm phòng'} onClose={() => setR(null)} save={() => (r.id ? catalog.editRoom(r.id, r) : catalog.addRoom(r))}>{(e) => (
        <><TextField label="Mã phòng" value={r.code} onText={(code) => setR({ ...r, code: code.toUpperCase() })} required error={e.code} hint="Mã đứng trước số thứ tự, ví dụ P1-07" /><TextField label="Tên phòng" value={r.name} onText={(name) => setR({ ...r, name })} required error={e.name} />
          <Segment label="Loại" value={r.kind} options={[['EXAM', 'Phòng khám'], ['LAB', 'Cận lâm sàng']]} onPick={(kind) => setR({ ...r, kind })} /><Check checked={r.hidden} onCheck={(hidden) => setR({ ...r, hidden })}>Ngừng sử dụng</Check></>
      )}</EditDialog>}
    </Panel>
  );
}

function Medicines() {
  const [q, setQ] = useState('');
  const list = useQuery({ queryKey: ['medicines', q], queryFn: () => catalog.medicines({ q }), placeholderData: (old) => old });
  const [m, setM] = useState<Medicine | null>(null);
  const field = (key: 'name' | 'ingredient' | 'strength' | 'unit' | 'route', label: string, e: Record<string, string>, hint?: string) => <TextField label={label} value={m?.[key] ?? ''} onText={(v) => setM((x) => x && { ...x, [key]: v })} required error={e[key]} hint={hint} />;
  return (
    <Panel title="Thuốc" note="Hoạt chất dùng để cảnh báo trùng dị ứng, nên ghi đúng và đủ từng chất." onAdd={() => setM({ id: '', name: '', ingredient: '', strength: '', unit: 'viên', route: 'Uống', hidden: false })}>
      <TextField label="Tìm thuốc" value={q} onText={setQ} />
      <Loaded query={list}>{(l) => <table className="stk"><thead><tr><th>Tên thuốc</th><th>Hoạt chất</th><th>Hàm lượng</th><th>Đơn vị</th><th className="r">Thao tác</th></tr></thead><tbody>{l.map((x) => <tr key={x.id} className={x.hidden ? 'off' : ''}><td data-l="Tên thuốc"><b>{x.name}</b></td><td data-l="Hoạt chất">{x.ingredient}</td><td data-l="Hàm lượng">{x.strength}</td><td data-l="Đơn vị">{x.unit}</td><Edit hidden={x.hidden} onClick={() => setM(x)} /></tr>)}</tbody></table>}</Loaded>
      {m && <EditDialog title={m.id ? 'Sửa thuốc' : 'Thêm thuốc'} onClose={() => setM(null)} save={() => (m.id ? catalog.editMedicine(m.id, m) : catalog.addMedicine(m))}>{(e) => (
        <>{field('name', 'Tên thuốc', e)}{field('ingredient', 'Hoạt chất', e, 'Nhiều hoạt chất thì viết cách nhau bằng dấu cộng')}<div className="pair">{field('strength', 'Hàm lượng', e)}{field('unit', 'Đơn vị', e)}</div>{field('route', 'Đường dùng', e)}<Check checked={m.hidden} onCheck={(hidden) => setM({ ...m, hidden })}>Ngừng dùng</Check></>
      )}</EditDialog>}
    </Panel>
  );
}
