import { type PointerEvent, useEffect, useRef } from 'react';

/*
 * Bộ gạch bông của phòng khám. Mỗi hoa văn ghép từ bốn hình: viên thuốc, dấu cộng, chiếc lá và hạt nắng.
 * Tệp public/pattern/vien.svg là một viên xoay được, bong.svg là khối 2x2 dùng làm nền.
 */

const LEAF = 'M2 2Q14 6 19 19Q6 14 2 2z';

/** Biểu trưng: chỗ bốn viên gạch gặp nhau. Khi đang tra cứu, vành lá xoay từng nhịp như một viên gạch được xoay cho khớp. */
export const Mark = ({ busy = false }: { busy?: boolean }) => (
  <svg className={busy ? 'mark busy' : 'mark'} viewBox="0 0 100 100" aria-hidden="true">
    <path className="cross" d="M39 8h22v31h31v22H61v31H39V61H8V39h31z" />
    <g className="leaves">
      <path d="M34 34Q9 32 7 7Q32 9 34 34z" />
      <path d="M66 34Q91 32 93 7Q68 9 66 34z" />
      <path d="M34 66Q9 68 7 93Q32 91 34 66z" />
      <path d="M66 66Q91 68 93 93Q68 91 66 66z" />
    </g>
    <circle cx="50" cy="50" r="9" />
  </svg>
);

const hash = (s: string) => [...s].reduce((h, c) => (h * 31 + c.codePointAt(0)!) >>> 0, 7);

const CORNERS = [
  // vành và lá
  <g key="0"><path className="t1" d="M0 0H17A17 17 0 0 1 0 17z" /><path className="t2" d={LEAF} /></g>,
  // hai vòng cung
  <g key="1"><path className="t2" d="M0 0H18A18 18 0 0 1 0 18z" /><path className="t0" d="M0 0H12A12 12 0 0 1 0 12z" /><path className="t3" d="M0 0H7A7 7 0 0 1 0 7z" /></g>,
  // góc dấu cộng
  <g key="2"><path className="t2" d="M0 0H15V6H6V15H0z" /><path className="t3" d="M9 9l8 2l-6 6z" /></g>,
  // cánh hoa
  <g key="3"><path className="t1" d="M0 0H21L0 21z" /><path className="t2" d="M0 0Q15 1 14 14Q1 15 0 0z" /></g>,
];

/** Mỗi người một viên gạch riêng, suy ra từ họ tên nên lúc nào cũng giống nhau. */
export function PersonTile({ name, letters }: { name: string; letters: string }) {
  const h = hash(name);
  return (
    <svg className={`av c${h % 4}`} viewBox="0 0 60 60" aria-hidden="true">
      <rect width="60" height="60" rx="9" className="t0" />
      <g className="ring">{[0, 90, 180, 270].map((r) => <g key={r} transform={`rotate(${r} 30 30)`}>{CORNERS[(h >>> 3) % CORNERS.length]}</g>)}</g>
      <circle cx="30" cy="30" r="17.5" className="t0" />
      <text x="30" y="31.500" textAnchor="middle" dominantBaseline="middle">{letters}</text>
    </svg>
  );
}

const plain = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

const HEX = [[50, 50], [50, 24], [50, 76], [27.5, 37], [72.5, 37], [27.5, 63], [72.5, 63]] as const;
const RAYS = Array.from({ length: 12 }, (_, i) => i * 30);

const ART: [RegExp, string, React.ReactNode][] = [
  [/nhi/, 'sun', <><g key="r" className="rays">{RAYS.map((r) => <path key={r} transform={`rotate(${r} 50 50)`} d="M46 22L50 12L54 22z" />)}</g><circle key="c" cx="50" cy="50" r="24" className="face" /><path key="f" className="line" d="M41 46v.1M59 46v.1M41 55q9 8 18 0" /></>],
  [/tai|mui|hong/, 'ear', <><path key="o" className="outer" d="M42 78c-7 0-10-5-10-11M34 43a17 17 0 1 1 32 8c-3 8-10 9-11 17c-1 6-6 10-13 10" /><path key="i" className="inner" d="M43 44a8 8 0 1 1 14 5c-3 3-6 4-6 9" /><path key="w" className="wave w1" d="M76 32q7 11 0 24" /><path key="v" className="wave w2" d="M84 26q11 17 0 36" /></>],
  [/da|lieu/, 'skin', <>{HEX.map(([x, y], i) => <path key={i} className={`cell k${i ? (i % 2) + 1 : 0}`} style={{ transitionDelay: `${i * 35}ms` }} transform={`translate(${x} ${y})`} d="M0-13L11.300-6.500V6.500L0 13L-11.300 6.500V-6.500z" />)}<circle key="c" cx="50" cy="50" r="4" className="t0" /></>],
];
const HEART = <><path key="h" className="heart" d="M50 74C18 54 24 28 40 28q7 0 10 8q3-8 10-8c16 0 22 26-10 46z" /><path key="b" className="beat" pathLength={1} d="M24 50h16l5-10l8 20l5-10h18" /></>;

/** Viên gạch của từng chuyên khoa; khoa lạ dùng viên trái tim. */
export function SpecialtyTile({ name }: { name: string }) {
  const [, kind, art] = ART.find(([test]) => test.test(plain(name))) ?? [null, 'heartbeat', HEART];
  return (
    <svg className={`stile ${kind}`} viewBox="0 0 100 100" aria-hidden="true">
      <rect width="100" height="100" className="t0" />
      <g className="ring">
        {[0, 90, 180, 270].map((r) => (
          <g key={r} transform={`rotate(${r} 50 50)`}>
            <path className="t1" d="M0 0H30A30 30 0 0 1 0 30z" /><path className="t0" d="M0 0H18A18 18 0 0 1 0 18z" />
            <path className="t2" d="M2 2Q17 5 20 20Q5 17 2 2z" /><path className="t2" d="M42 0h16l-8 9z" />
          </g>
        ))}
      </g>
      {art}
    </svg>
  );
}

const START = [180, 270, 90, 0];
const COLUMNS = 34;

/**
 * Dải gạch thật sự xoay được. Rê chuột qua viên nào viên đó xoay một nhịp và hoa văn ghép thành hình khác,
 * giống cách thợ hồ đổi mẫu nền bằng cách xoay cùng một viên gạch. Chỉ để ngắm nên trình đọc màn hình bỏ qua.
 */
export function TileBand({ rows }: { rows: number }) {
  const box = useRef<HTMLDivElement>(null);
  const turn = (el: HTMLElement, by = 90) => el.style.setProperty('--r', `${Number(el.dataset.r = String(Number(el.dataset.r) + by))}deg`);

  useEffect(() => {
    const el = box.current;
    if (!el || matchMedia('(prefers-reduced-motion: reduce)').matches || !('IntersectionObserver' in window)) return;
    const timers: number[] = [];
    // Một đợt sóng duy nhất khi dải gạch vào tầm nhìn: gạch từ thế xoay lẫn lộn về đúng hoa văn.
    const seen = new IntersectionObserver(([entry]) => {
      if (!entry!.isIntersecting) return;
      seen.disconnect();
      [...el.children].forEach((c, i) => timers.push(window.setTimeout(() => turn(c as HTMLElement, i % 3 ? 90 : 180), 40 * (i % COLUMNS) + 90 * Math.floor(i / COLUMNS))));
    }, { threshold: 0.3 });
    [...el.children].forEach((c, i) => { turn(c as HTMLElement, i % 3 ? -90 : -180); });
    seen.observe(el);
    return () => { seen.disconnect(); timers.forEach(clearTimeout); };
  }, []);

  const last = useRef<EventTarget | null>(null);
  const over = (e: PointerEvent) => {
    if (e.target === last.current || e.target === e.currentTarget) return;
    last.current = e.target;
    turn(e.target as HTMLElement);
  };
  return (
    <div className="tband" aria-hidden="true">
      <div ref={box} style={{ gridTemplateColumns: `repeat(${COLUMNS}, var(--tile))` }} onPointerOver={over}>
        {Array.from({ length: COLUMNS * rows }, (_, i) => {
          const r = START[(Math.floor(i / COLUMNS) % 2) * 2 + (i % COLUMNS) % 2]!;
          return <i key={i} data-r={r} style={{ '--r': `${r}deg` } as React.CSSProperties} />;
        })}
      </div>
    </div>
  );
}
