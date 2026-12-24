import { useQuery } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { useClinic } from '@/api/queries';
import { reception } from '@/api/schema';
import { hm, now } from '@/lib/time';
import { Logo } from '@/ui/Bits';
import { spoken } from './spoken';

/** Màn hình treo ở khu chờ. Chỉ hiện số, không hiện tên người bệnh. */
export function BoardPage() {
  const { data: clinic } = useClinic();
  const { data: rooms = [], isError } = useQuery({ queryKey: ['board'], queryFn: reception.board, refetchInterval: 4000, refetchIntervalInBackground: true });
  const [sound, setSound] = useState(false);
  const [clock, setClock] = useState(() => hm(now()));
  const last = useRef<Map<string, string | null> | null>(null);
  useEffect(() => { const t = setInterval(() => setClock(hm(now())), 5000); return () => clearInterval(t); }, []);
  useEffect(() => {
    const before = last.current;
    last.current = new Map(rooms.map((r) => [r.roomCode, r.current]));
    if (!before || !sound) return;
    for (const r of rooms) {
      if (!r.current || before.get(r.roomCode) === r.current) continue;
      const say = new SpeechSynthesisUtterance(spoken(r.current, r.roomName));
      say.lang = 'vi-VN';
      say.rate = 0.9;
      speechSynthesis.speak(say);
    }
  }, [rooms, sound]);
  return (
    <main className="tv">
      <header><span className="logo"><Logo /><span>{clinic?.name}</span></span><button type="button" className="b s" aria-pressed={sound} onClick={() => setSound((s) => !s)}>{sound ? 'Tắt loa gọi số' : 'Bật loa gọi số'}</button><time>{clock}</time></header>
      {isError && <p className="note" role="alert">Mất kết nối, đang thử lại. Nghe nhân viên gọi số.</p>}
      <div className="tvr">
        {rooms.map((r) => (
          <section key={r.roomCode} aria-label={r.roomName}>
            <h2>{r.roomName}</h2>
            <p className={r.current ? 'now' : 'now idle'} key={r.current}>{r.current ?? '–'}</p>
            <p className="next">Kế tiếp <b>{r.next.length > 0 ? r.next.slice(0, 3).join('  ') : 'chưa có'}</b></p>
          </section>
        ))}
      </div>
    </main>
  );
}
