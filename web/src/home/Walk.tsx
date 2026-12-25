import { useQuery } from '@tanstack/react-query';
import { type ReactNode, useEffect, useRef, useState } from 'react';
import { reception, type Service } from '@/api/schema';
import { STOPS } from './content';
import { StepScene } from './StepScene';
import type { Walk as Scene } from './walk3d';

const calm = () => matchMedia('(prefers-reduced-motion: reduce)').matches;
const ease = (f: number) => {
  const x = Math.max(0, Math.min(1, (f - 0.3) / 0.6));
  return x * x * (3 - 2 * x);
};

/** Đoạn mở đầu trang chủ: chữ cuộn bên trái, không gian phòng khám đi theo bên phải. */
export function Walk({ intro, services }: { intro: ReactNode; services: Service[] }) {
  const stage = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const panels = useRef<HTMLDivElement>(null);
  const scene = useRef<Scene | null>(null);
  const [stop, setStop] = useState(0);
  const [reached, setReached] = useState(0);
  if (stop > reached) setReached(stop);
  const [progress, setProgress] = useState<number | null>(0);
  const [live, setLive] = useState(false);
  const { data: board } = useQuery({ queryKey: ['board'], queryFn: reception.board, refetchInterval: 20_000 });

  useEffect(() => {
    const follow = () => {
      const s = stage.current;
      const first = panels.current?.firstElementChild as HTMLElement | null;
      if (!s || !first || !panels.current) return;
      const count = panels.current.children.length;
      // Màn hình hẹp: khung 3D nằm phía trên chữ, nên mốc tính từ cạnh dưới của khung.
      const line = s.getBoundingClientRect().top + (innerWidth <= 900 ? s.offsetHeight : 0);
      // Các đoạn chữ cao thấp khác nhau, nên tính theo từng đoạn chứ không chia đều.
      const tops = [...panels.current.children].map((p) => p.getBoundingClientRect().top);
      let i = 0;
      while (i < count - 2 && line >= tops[i + 1]!) i++;
      const y = i + Math.max(0, Math.min(1, (line - tops[i]!) / (tops[i + 1]! - tops[i]!)));
      const t = i + ease(y - i);
      scene.current?.go(t);
      setStop(Math.round(t));
    };
    addEventListener('scroll', follow, { passive: true });
    addEventListener('resize', follow);
    let gone = false;
    void (async () => {
      try {
        const { createWalk } = await import('./walk3d');
        await document.fonts?.load('600 40px Mona', 'Đặt');
        if (gone || !canvas.current) return;
        const made = await createWalk(canvas.current, (p) => { if (!gone) setProgress(p); });
        if (gone) return made.destroy();
        scene.current = made;
        follow();
        setLive(true);
      } catch (e) {
        // Máy không có WebGL hoặc mạng yếu: ảnh tĩnh của từng điểm dừng thay cho không gian 3D.
        console.warn('Dùng ảnh tĩnh thay cho 3D:', e);
      }
      if (!gone) setProgress(null);
    })();
    follow();
    return () => {
      gone = true;
      removeEventListener('scroll', follow);
      removeEventListener('resize', follow);
      scene.current?.destroy();
      scene.current = null;
    };
  }, []);

  useEffect(() => {
    if (!live) return;
    const rooms = new Map((board ?? []).map((b) => [Number(b.roomCode.replace(/\D/g, '')), b]));
    scene.current?.setCalls([1, 2, 3, 4].map((room) => ({ room, now: rooms.get(room)?.current ?? null, next: rooms.get(room)?.next[0] ?? null })));
  }, [board, live]);

  const jump = (index: number) => {
    const panel = panels.current?.children[index];
    if (!panel || !stage.current) return;
    const box = stage.current.getBoundingClientRect();
    const line = innerWidth <= 900 ? box.bottom : box.top;
    scrollTo({ top: scrollY + panel.getBoundingClientRect().top - line + 2, behavior: calm() ? 'auto' : 'smooth' });
  };

  const still = !live && progress === null && stop > 0 ? STOPS[stop - 1]!.still : 'sanh';
  return (
    <section className="walk" aria-label="Một lượt khám tại phòng khám">
      <div className="floor" aria-hidden="true" />
      <div ref={stage} className={live ? 'stage live' : 'stage'}>
        <img className="still" src={`/img/${still}.webp`} alt="Sảnh phòng khám: quầy tiếp đón, ghế chờ và cửa các phòng khám" width={1500} height={1000} fetchPriority="high" />
        <canvas ref={canvas} aria-hidden="true" />
        <p className="ld" role="status">{progress === null ? '' : `Đang mở không gian 3D ${Math.round(progress * 100)}%`}</p>
        <nav className="stops" aria-label="Vị trí trong phòng khám">
          {['Sảnh', ...STOPS.map((s) => s.name)].map((name, i) => (
            <button key={name} type="button" aria-current={i === stop ? 'step' : undefined} onClick={() => jump(i)}>{name}</button>
          ))}
        </nav>
      </div>
      <div className="txt" ref={panels}>
        <div className="pn">{intro}</div>
        {STOPS.map((s, i) => (
          <div className="pn" key={s.name}>
            <div>
              <span className="plate" aria-hidden="true">{i + 1}</span>
              <h2>{s.title}</h2>
              <p>{s.text}</p>
              <StepScene step={i} on={reached > i} board={board ?? []} services={services} />
            </div>
          </div>
        ))}
      </div>
    </section>
  );
}
