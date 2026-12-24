import { type KeyboardEvent, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router';
import { useClinic, useSession } from '@/api/queries';
import type { Card, Item, Role } from '@/api/schema';
import { Avatar } from '@/ui/Bits';
import { Twins } from './Twins';
import { ask, type Line, restart, say, useTalk } from './talk';

const START: Record<Role | 'GUEST', string[]> = {
  GUEST: ['Con tôi ho và sốt, hôm nay còn giờ khám không?', 'Khám tổng quát giá bao nhiêu?', 'Phòng khám mở cửa tới mấy giờ?'],
  PATIENT: ['Lịch hẹn của tôi', 'Tôi hay đau bụng, nên khám bác sĩ nào?', 'Tối nay còn giờ nào trống?'],
  RECEPTIONIST: ['Tình hình hôm nay', 'Khách muốn khám da liễu sáng mai'],
  DOCTOR: ['Tình hình hôm nay', 'Giờ trống khoa Nhi ngày mai'],
  ADMIN: ['Doanh thu 30 ngày qua', 'Tình hình hôm nay'],
};

/** @param onAway gọi khi người dùng bấm sang trang khác, để màn hình nhỏ tự đóng khung chat */
export function ChatPanel({ onClose, onAway }: { onClose: () => void; onAway: () => void }) {
  const { me } = useSession();
  const { data: clinic } = useClinic();
  const talk = useTalk();
  const [text, setText] = useState('');
  const input = useRef<HTMLTextAreaElement>(null);
  const end = useRef<HTMLDivElement>(null);
  const staff = me !== null && me.role !== 'PATIENT';

  useEffect(() => input.current?.focus(), []);
  // Câu trả lời dài thì cho đọc từ đầu câu, không nhảy xuống cuối.
  useEffect(() => { end.current?.previousElementSibling?.scrollIntoView?.({ block: talk.busy || talk.error ? 'end' : 'start', behavior: 'smooth' }); }, [talk.lines.length, talk.busy, talk.error]);

  const send = (message: string) => { setText(''); void say(message); input.current?.focus(); };
  const keys = (e: KeyboardEvent) => {
    // Bộ gõ tiếng Việt dùng Enter để chốt chữ, lúc đó chưa được gửi.
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) { e.preventDefault(); send(text); }
  };
  const first = talk.lines.length === 0;
  const chips = (list: string[]) => <div className="sug" role="group" aria-label="Câu hỏi gợi ý">{list.map((c) => <button key={c} type="button" onClick={() => send(c)}>{c}</button>)}</div>;

  return (
    <section className="chat" role="dialog" aria-label="Trợ lý phòng khám" onKeyDown={(e) => { if (e.key === 'Escape') onClose(); }}>
      <div className="hd">
        <Twins />
        <div><h2>Trợ lý {clinic?.name.replace(/^Phòng khám /, '') ?? 'phòng khám'}</h2>{talk.lines.length === 0 && <p>{staff ? 'Tra nhanh số liệu, giờ trống' : 'Tìm giờ khám, giá, lịch hẹn'}</p>}</div>
        {talk.lines.length > 0 && <button type="button" onClick={() => { restart(); input.current?.focus(); }}>Bắt đầu lại</button>}
        <button type="button" className="x" aria-label="Đóng trợ lý" onClick={onClose}><svg viewBox="0 0 20 20" aria-hidden="true"><path d="M5 5l10 10M15 5L5 15" /></svg></button>
      </div>
      <div className="log" role="log" aria-live="polite" aria-busy={talk.busy}>
        {first && (
          <div className="hello">
            <h3>{staff ? `Chào ${me.fullName}` : 'Bạn cần khám gì?'}</h3>
            <p>{staff ? 'Hỏi bằng câu bình thường. Câu trả lời lấy từ số liệu lúc này, không có tên người bệnh.' : 'Kể triệu chứng bằng lời của bạn, mình tìm khoa phù hợp và giờ còn trống. Mình không chẩn đoán thay bác sĩ.'}</p>
            {chips(START[me?.role ?? 'GUEST'])}
          </div>
        )}
        {talk.lines.map((l) => <Said key={l.id} line={l} onAway={onAway} />)}
        {talk.busy && <div className="wait" role="status"><Twins busy /><span>Đang tra cứu</span></div>}
        {talk.error && <div className="note" role="alert">{talk.error} <button type="button" className="t" onClick={() => void ask()}>Gửi lại</button></div>}
        <div ref={end} />
      </div>
      <div className="ft">
        {!first && !talk.busy && talk.suggestions.length > 0 && chips(talk.suggestions)}
        <form onSubmit={(e) => { e.preventDefault(); send(text); }}>
          <textarea ref={input} rows={1} value={text} maxLength={1000} aria-label="Câu hỏi của bạn" placeholder={staff ? 'Hỏi về hôm nay, giờ trống…' : 'Ví dụ: bé 5 tuổi đau tai'} onChange={(e) => setText(e.target.value)} onKeyDown={keys} />
          <button className="b p" disabled={talk.busy || !text.trim()}>Gửi</button>
        </form>
        <p className="mute">Câu hỏi có thể được gửi tới Google Gemini, đã che tên và số điện thoại. Đừng nhập số giấy tờ. Cấp cứu gọi 115.</p>
      </div>
    </section>
  );
}

function Said({ line, onAway }: { line: Line; onAway: () => void }) {
  if (line.mine) return <p className="me-said">{line.text}</p>;
  return (
    <div className={line.source === 'SAFETY' ? 'said alarm' : 'said'}>
      <p>{line.text}</p>
      {line.cards.map((c) => <Stub key={c.kind} card={c} onAway={onAway} />)}
    </div>
  );
}

const Go = ({ to, className, children, onAway }: { to: string; className?: string; children: React.ReactNode; onAway: () => void }) =>
  to.startsWith('tel:') ? <a className={className} href={to}>{children}</a> : <Link className={className} to={to} onClick={onAway}>{children}</Link>;

/** Cuống vé: cùng dáng với thẻ hẹn, để người dùng nhận ra đây là thông tin thật của phòng khám chứ không phải lời kể. */
function Stub({ card, onAway }: { card: Card; onAway: () => void }) {
  const people = card.kind === 'OPENINGS' || card.kind === 'DOCTORS';
  return (
    <section className={`stub ${card.kind}`} aria-label={card.title}>
      <h3>{card.title}</h3>
      <ul>
        {card.items.map((i) => <Row key={i.title + i.note} item={i} face={people} call={card.kind === 'EMERGENCY'} onAway={onAway} />)}
      </ul>
    </section>
  );
}

function Row({ item: i, face, call, onAway }: { item: Item; face: boolean; call: boolean; onAway: () => void }) {
  return (
    <li>
      {face && <Avatar name={i.title} />}
      <div>
        {i.link && !call ? <Go to={i.link} onAway={onAway}>{i.title}</Go> : call ? <Go className="b call" to={i.link!} onAway={onAway}>{i.title}</Go> : <b>{i.title}</b>}
        {i.note && <p className="mute">{i.note}</p>}
        {i.chips.length > 0 && <div className="times">{i.chips.map((c) => <Go key={c.link} className="tm" to={c.link} onAway={onAway}>{c.label}</Go>)}</div>}
      </div>
    </li>
  );
}
