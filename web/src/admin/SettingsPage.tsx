import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { queryClient } from '@/api/queries';
import { assistant, catalog, type ClinicSettings, type Rules } from '@/api/schema';
import { dmy, today, weekdayName } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Head, Loaded } from '@/ui/Bits';
import { Alert, Check, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

const RULES: [Exclude<keyof Rules, 'autoConfirm'>, string][] = [
  ['minLeadHours', 'Đặt trước ít nhất (giờ)'], ['maxAheadDays', 'Đặt trước tối đa (ngày)'], ['maxUpcoming', 'Số lịch sắp tới tối đa mỗi người'], ['cancelHours', 'Tự đổi, hủy trước giờ khám (giờ)'],
  ['maxReschedules', 'Số lần đổi giờ mỗi lịch'], ['confirmHours', 'Phòng khám phải xác nhận trong (giờ)'], ['noShowLimit', 'Vắng mấy lần trong 90 ngày thì phải duyệt'], ['earlyCheckInMinutes', 'Tiếp đón sớm nhất trước giờ hẹn (phút)'],
  ['lateGraceMinutes', 'Trễ bao nhiêu phút thì mất thứ tự hẹn'], ['walkInLimit', 'Khách chèn tối đa mỗi ca'], ['maxCalls', 'Gọi mấy lần rồi bỏ qua'], ['maxProfiles', 'Hồ sơ tối đa mỗi tài khoản'],
];
const INFO: [keyof ClinicSettings['info'], string][] = [
  ['name', 'Tên phòng khám'], ['address', 'Địa chỉ'], ['hotline', 'Hotline'], ['email', 'Email'], ['bankBin', 'Mã ngân hàng (BIN)'], ['bankAccount', 'Số tài khoản'], ['bankHolder', 'Chủ tài khoản'], ['policyVersion', 'Phiên bản văn bản đồng ý dữ liệu'],
];
const DAYS = [['MONDAY', 'Thứ hai'], ['TUESDAY', 'Thứ ba'], ['WEDNESDAY', 'Thứ tư'], ['THURSDAY', 'Thứ năm'], ['FRIDAY', 'Thứ sáu'], ['SATURDAY', 'Thứ bảy'], ['SUNDAY', 'Chủ nhật']] as const;

export function SettingsPage() {
  const settings = useQuery({ queryKey: ['settings'], queryFn: catalog.settings });
  return <div className="page"><Head title="Quy định" note="Chỉ áp dụng cho thao tác sau khi lưu." /><Loaded query={settings}>{(s) => <Form initial={s} />}</Loaded><Holidays /><AssistantCheck /></div>;
}

function Form({ initial }: { initial: ClinicSettings }) {
  const [s, setS] = useState(initial);
  const send = useAction(async () => { await catalog.saveSettings(s); await queryClient.invalidateQueries({ predicate: (q) => ['settings', 'clinic'].includes(String(q.queryKey[0])) }); toast('Đã lưu quy định'); });
  const hours = (day: string, change: { open?: string; close?: string } | null) => setS((x) => {
    const openingHours = { ...x.openingHours };
    if (change) openingHours[day] = { open: '07:30', close: '20:00', ...openingHours[day], ...change };
    else delete openingHours[day];
    return { ...x, openingHours };
  });
  return (
    <form className="two even" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
      <section className="box">
        <h2 className="h3">Đặt lịch và tiếp đón</h2>
        <Check checked={s.rules.autoConfirm} onCheck={(autoConfirm) => setS((x) => ({ ...x, rules: { ...x.rules, autoConfirm } }))}>Tự xác nhận lịch đặt trên web. Bỏ chọn thì lễ tân phải duyệt từng lịch.</Check>
        {RULES.map(([key, label]) => <TextField key={key} label={label} type="number" value={s.rules[key]} onText={(v) => setS((x) => ({ ...x, rules: { ...x.rules, [key]: Number(v) } }))} required error={send.fields[`rules.${key}`]} />)}
      </section>
      <div className="stack">
        <section className="box">
          <h2 className="h3">Giờ mở cửa</h2>
          {DAYS.map(([day, name]) => {
            const h = s.openingHours[day];
            return (
              <div className="hours" key={day}>
                <Check checked={h !== undefined} onCheck={(on) => hours(day, on ? {} : null)}>{name}</Check>
                {h ? <><input type="time" aria-label={`${name} mở cửa`} value={h.open.slice(0, 5)} onChange={(e) => hours(day, { open: e.target.value })} /><input type="time" aria-label={`${name} đóng cửa`} value={h.close.slice(0, 5)} onChange={(e) => hours(day, { close: e.target.value })} /></> : <span className="mute">Nghỉ</span>}
                {send.fields[`openingHours.${day}`] && <p className="ferr">{send.fields[`openingHours.${day}`]}</p>}
              </div>
            );
          })}
        </section>
        <section className="box">
          <h2 className="h3">Thông tin phòng khám</h2>
          {INFO.map(([key, label]) => <TextField key={key} label={label} value={s.info[key]} onText={(v) => setS((x) => ({ ...x, info: { ...x.info, [key]: v } }))} required error={send.fields[`info.${key}`]} />)}
        </section>
      </div>
      <div className="bar whole2"><button className="b p" disabled={send.busy}>Lưu quy định</button><Alert>{send.message ?? (Object.keys(send.fields).length > 0 ? 'Còn ô cần sửa.' : null)}</Alert></div>
    </form>
  );
}

function Holidays() {
  const list = useQuery({ queryKey: ['holidays'], queryFn: catalog.holidays });
  const [day, setDay] = useState('');
  const [name, setName] = useState('');
  const refresh = () => queryClient.invalidateQueries({ predicate: (q) => ['holidays', 'shifts', 'availability'].includes(String(q.queryKey[0])) });
  const add = useAction(async () => {
    const affected = await catalog.addHoliday({ day, name });
    await refresh();
    const pending = affected.reduce((n, a) => n + a.pending, 0);
    toast(pending > 0 ? `Đã thêm ngày nghỉ. Còn ${pending} lịch cần xử lý ở mục Ca trực.` : 'Đã thêm ngày nghỉ');
    setDay('');
    setName('');
  });
  const remove = useAction(async (d: string) => { await catalog.removeHoliday(d); await refresh(); toast('Đã bỏ ngày nghỉ'); });
  return (
    <section className="box gap">
      <h2 className="h3">Ngày nghỉ</h2>
      <Alert>{add.message ?? remove.message}</Alert>
      <form className="row end" onSubmit={(e: FormEvent) => { e.preventDefault(); void add.run(); }}>
        <TextField label="Ngày" type="date" min={today()} value={day} onText={setDay} required error={add.fields.day} /><TextField label="Tên ngày nghỉ" value={name} onText={setName} required error={add.fields.name} /><button className="b" disabled={add.busy}>Thêm ngày nghỉ</button>
      </form>
      <Loaded query={list} empty={<p className="mute">Chưa có ngày nghỉ nào.</p>}>{(l) => <ul className="tl">{l.map((h) => <li className="row sp" key={h.day}><span><b>{weekdayName(h.day)} {dmy(h.day)}</b>, {h.name}</span><button type="button" className="b s" disabled={remove.busy} onClick={() => void remove.run(h.day)}>Bỏ</button></li>)}</ul>}</Loaded>
    </section>
  );
}

/** Khóa AI nằm trong biến môi trường của máy chủ, không xem hay sửa được ở đây; chỉ thử xem còn dùng được không. */
function AssistantCheck() {
  const check = useAction(assistant.check);
  const [result, setResult] = useState<Awaited<ReturnType<typeof assistant.check>> | null>(null);
  return (
    <section className="box">
      <h2 className="h3">Trợ lý trò chuyện</h2>
      <p className="mute gapb">Trợ lý luôn trả lời được. Có khóa Gemini còn hạn mức thì trả lời tự nhiên hơn; nếu không, trợ lý dùng bộ câu trả lời dựng sẵn.</p>
      <button type="button" className="b" disabled={check.busy} onClick={() => void check.run().then((r) => { if (r) setResult(r); })}>{check.busy ? 'Đang thử…' : 'Thử kết nối AI'}</button>
      <Alert>{check.message}</Alert>
      {result?.length === 0 && <p className="gap">Chưa cấu hình khóa. Đặt GEMINI_API_KEY trong deploy/.env rồi chạy lại hệ thống.</p>}
      {result && result.length > 0 && <ul className="tl">{result.map((m) => <li key={m.model}><b>{m.model}</b><br />{m.working ? 'Dùng được' : m.problem}</li>)}</ul>}
    </section>
  );
}
