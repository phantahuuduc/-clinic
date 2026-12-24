import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { queryClient } from '@/api/queries';
import { type AdminReview, billing, report, type Request } from '@/api/schema';
import { vnd } from '@/lib/format';
import { dayOf, dmy, full } from '@/lib/time';
import { useAction } from '@/lib/useAction';
import { Head, Loaded } from '@/ui/Bits';
import { Dialog } from '@/ui/Dialog';
import { Alert, Select, TextField } from '@/ui/Form';
import { Pager } from '@/ui/Pager';
import { Stars } from '@/ui/Stars';
import { toast } from '@/ui/Toast';

const STATUS = { PENDING: 'Chờ duyệt', APPROVED: 'Đã duyệt', REJECTED: 'Từ chối', EXECUTED: 'Đã chi tiền' };

export function ApprovalPage() {
  const requests = useQuery({ queryKey: ['requests'], queryFn: () => billing.requests(), refetchInterval: 15_000 });
  return (
    <div className="page">
      <Head title="Duyệt" note="Giảm giá, hoàn tiền và nội dung đánh giá." />
      <Loaded query={requests}>{(list) => {
        const waiting = list.filter((r) => r.status === 'PENDING');
        const decided = list.filter((r) => r.status !== 'PENDING').slice(0, 20);
        return (
          <section className="box">
            <h2 className="h3">Yêu cầu chờ duyệt</h2>
            {waiting.length === 0 ? <p className="mute">Không có yêu cầu nào.</p> : <ul className="tl">{waiting.map((r) => <Waiting key={r.id} request={r} />)}</ul>}
            {decided.length > 0 && (
              <details><summary>Đã xử lý gần đây</summary>
                <table className="stk"><thead><tr><th>Phiếu</th><th>Loại</th><th className="r">Số tiền</th><th>Lý do</th><th>Kết quả</th></tr></thead>
                  <tbody>{decided.map((r) => (
                    <tr key={r.id}><td data-l="Phiếu">{r.invoiceCode}<br /><span className="mute sm">{r.patientName}</span></td><td data-l="Loại">{r.kind === 'DISCOUNT' ? 'Giảm giá' : 'Hoàn tiền'}</td><td data-l="Số tiền" className="r">{vnd(r.amount)}</td><td data-l="Lý do">{r.reason}</td>
                      <td data-l="Kết quả">{STATUS[r.status]}{r.decisionNote && `. ${r.decisionNote}`}<br /><span className="mute sm">{r.decidedByName}{r.decidedAt && `, ${full(r.decidedAt)}`}</span></td></tr>
                  ))}</tbody></table>
              </details>
            )}
          </section>
        );
      }}</Loaded>
      <Reviews />
    </div>
  );
}

function Waiting({ request: r }: { request: Request }) {
  const [rejecting, setRejecting] = useState(false);
  const [note, setNote] = useState('');
  const send = useAction(async (approve: boolean) => {
    await billing.decide(r.id, { approve, note: note || null });
    await queryClient.invalidateQueries({ queryKey: ['requests'] });
    toast(approve ? 'Đã duyệt' : 'Đã từ chối');
  });
  return (
    <li className="row sp">
      <span><b>{r.kind === 'DISCOUNT' ? 'Giảm' : 'Hoàn'} {vnd(r.amount)}</b> cho {r.patientName}, phiếu {r.invoiceCode}<br />{r.reason}<br /><span className="mute sm">{r.requestedByName} gửi lúc {full(r.requestedAt)}</span><Alert>{send.message}</Alert></span>
      <span className="row"><button type="button" className="b s p" disabled={send.busy} onClick={() => void send.run(true)}>Duyệt</button><button type="button" className="b s x" onClick={() => setRejecting(true)}>Từ chối</button></span>
      {rejecting && (
        <Dialog title="Từ chối yêu cầu" onClose={() => setRejecting(false)}>
          <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(false); }}>
            <TextField label="Lý do từ chối" value={note} onText={setNote} required maxLength={300} error={send.fields.note} /><Alert>{send.message}</Alert><button className="b x" disabled={send.busy}>Từ chối yêu cầu</button>
          </form>
        </Dialog>
      )}
    </li>
  );
}

function Reviews() {
  const [stars, setStars] = useState('');
  const [page, setPage] = useState(0);
  const list = useQuery({ queryKey: ['admin-reviews', stars, page], queryFn: () => report.all({ stars: stars ? Number(stars) : null, page, size: 10 }), placeholderData: (old) => old });
  return (
    <section className="box gap">
      <div className="row sp"><h2 className="h3">Đánh giá của người bệnh</h2><Select label="Số sao" value={stars} onText={(v) => { setStars(v); setPage(0); }}><option value="">Tất cả</option>{[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n} sao</option>)}</Select></div>
      <Loaded query={list}>{(p) => p.total === 0 ? <p className="mute">Chưa có đánh giá nào.</p> : <><ul className="tl">{p.items.map((r) => <ReviewRow key={r.id} review={r} />)}</ul><Pager page={p} onPage={setPage} /></>}</Loaded>
    </section>
  );
}

function ReviewRow({ review: r }: { review: AdminReview }) {
  const [hiding, setHiding] = useState(false);
  const [reason, setReason] = useState('');
  const send = useAction(async (why: string | null) => { await report.hide(r.id, { reason: why }); await queryClient.invalidateQueries({ queryKey: ['admin-reviews'] }); setHiding(false); toast(why === null ? 'Đã hiện lại nội dung' : 'Đã ẩn nội dung, sao vẫn tính vào trung bình'); });
  return (
    <li className="row sp">
      <span><Stars value={r.stars} /> <b>{r.patientName}</b> về bác sĩ {r.doctorName}, {dmy(dayOf(r.createdAt))}{r.comment && <><br />{r.comment}</>}{r.hiddenReason && <><br /><span className="hot sm">Đang ẩn: {r.hiddenReason}</span></>}<Alert>{send.message}</Alert></span>
      {r.hiddenReason ? <button type="button" className="b s" disabled={send.busy} onClick={() => void send.run(null)}>Hiện lại</button> : r.comment && <button type="button" className="b s" onClick={() => setHiding(true)}>Ẩn nội dung</button>}
      {hiding && (
        <Dialog title="Ẩn nội dung đánh giá" onClose={() => setHiding(false)}>
          <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void send.run(reason); }}>
            <p>Chỉ ẩn nội dung xúc phạm, lộ thông tin riêng tư hoặc quảng cáo. Số sao vẫn tính vào điểm trung bình.</p>
            <TextField label="Lý do ẩn" value={reason} onText={setReason} required maxLength={300} error={send.fields.reason} /><button className="b x" disabled={send.busy}>Ẩn nội dung</button>
          </form>
        </Dialog>
      )}
    </li>
  );
}
