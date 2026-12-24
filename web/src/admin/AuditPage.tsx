import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useDeferredValue, useState } from 'react';
import { Link } from 'react-router';
import { clinical, type DeskProfile, type HistoryItem, report } from '@/api/schema';
import { PatientPicker } from '@/desk/PatientPicker';
import { ROLE_NAME } from '@/layout/nav';
import { addDays, dayOf, dmy, full, hm, today } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Head, Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Select, TextArea, TextField } from '@/ui/Form';
import { Pager } from '@/ui/Pager';
import { ACTIONS, detailText } from './actions';

export function AuditPage() {
  const [filter, setFilter] = useState({ from: addDays(today(), -6), to: today(), action: '', actor: '' });
  const [page, setPage] = useState(0);
  const [breaking, setBreaking] = useState(false);
  const query = useDeferredValue({ ...filter, page, size: 50 });
  const list = useQuery({ queryKey: ['audit', query], queryFn: () => report.auditLog(query), placeholderData: (old) => old });
  const set = (key: keyof typeof filter) => (v: string) => { setFilter((f) => ({ ...f, [key]: v })); setPage(0); };
  return (
    <div className="page">
      <Head title="Nhật ký thao tác" note="Chỉ thêm, không ai sửa hay xóa được."><button type="button" className="b x" onClick={() => setBreaking(true)}>Mở bệnh án khẩn cấp</button></Head>
      <div className="filters">
        <TextField label="Người làm" value={filter.actor} onText={set('actor')} />
        <Select label="Việc" value={filter.action} onText={set('action')}><option value="">Tất cả</option>{Object.entries(ACTIONS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</Select>
        <TextField label="Từ ngày" type="date" value={filter.from} onText={set('from')} /><TextField label="Đến ngày" type="date" value={filter.to} onText={set('to')} />
      </div>
      <Loaded query={list}>{(p) => (
        <div className="box">
          <table className="stk"><thead><tr><th>Lúc</th><th>Người làm</th><th>Việc</th><th>Chi tiết</th><th>Địa chỉ mạng</th></tr></thead>
            <tbody>{p.items.map((l) => <tr key={l.id}><td data-l="Lúc" className="nowrap">{full(l.at)}</td><td data-l="Người làm">{l.actorName ?? 'Hệ thống'}<br /><span className="mute sm">{l.actorRole && ROLE_NAME[l.actorRole]}</span></td><td data-l="Việc">{ACTIONS[l.action] ?? l.action}</td><td data-l="Chi tiết" className="sm">{detailText(l.detail)}</td><td data-l="Địa chỉ mạng" className="mute sm">{l.ip}</td></tr>)}</tbody></table>
          {p.total === 0 && <p className="mute">Không có thao tác nào khớp.</p>}
          <Pager page={p} onPage={setPage} />
        </div>
      )}</Loaded>
      {breaking && <BreakGlass onClose={() => setBreaking(false)} />}
    </div>
  );
}

/** Chủ phòng khám không mặc nhiên xem được bệnh án: phải ghi lý do, xem được 30 phút, và để lại dấu trong nhật ký (QT-A4). */
function BreakGlass({ onClose }: { onClose: () => void }) {
  const [person, setPerson] = useState<DeskProfile | null>(null);
  const [reason, setReason] = useState('');
  const [record, setRecord] = useState<{ items: HistoryItem[]; until: string } | null>(null);
  const send = useAction(async () => {
    const grant = await clinical.breakGlass(person!.id, { reason });
    setRecord({ items: await clinical.record(person!.id), until: grant.expiresAt });
  });
  return (
    <Dialog title="Mở bệnh án khẩn cấp" wide onClose={onClose}>
      <div className="stack">
        <PatientPicker canCreate={false} value={person} onPick={(p) => { setPerson(p); setRecord(null); }} />
        {person && !record && (
          <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(); }}>
            <TextArea label="Vì sao cần xem" value={reason} onText={setReason} required maxLength={300} error={send.fields.reason} hint="Lý do ghi vào nhật ký cùng tên bạn." /><Alert>{send.message}</Alert><button className="b x" disabled={send.busy}>Mở bệnh án trong 30 phút</button>
          </form>
        )}
        {record && <><p className="info">Xem được đến {hm(record.until)}.</p>{record.items.length === 0 ? <p className="mute">Chưa có lần khám nào.</p> : <ul className="tl">{record.items.map((h) => <li className="row sp" key={h.encounterId}><span><b>{dmy(dayOf(h.at))}</b> {h.diagnosis ?? h.serviceName}<br /><span className="mute sm">Bác sĩ {h.doctorName}</span></span><Link className="b s" to={`/benh-an/${h.encounterId}`}>Xem phiếu</Link></li>)}</ul>}</>}
      </div>
    </Dialog>
  );
}
