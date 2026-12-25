import type { BoardRoom, Service } from '@/api/schema';
import { vnd } from '@/lib/format';

/** Vật thật mà khách cầm hoặc nhìn thấy ở mỗi bước. Chuyển động chạy một lần khi khách cuộn tới bước đó, rồi giữ nguyên. */
export function StepScene({ step, on, board, services }: { step: number; on: boolean; board: BoardRoom[]; services: Service[] }) {
  const state = on ? 'prop on' : 'prop';
  if (step === 0) {
    return (
      <div className={`${state} pq`} aria-hidden="true">
        <b>Thẻ hẹn</b>
        <div className="code"><svg viewBox="0 0 21 21" shapeRendering="crispEdges">{CELLS.map(([x, y]) => <path key={`${x}-${y}`} d={`M${x} ${y}h1v1h-1z`} />)}</svg><i /></div>
        <span>Quét tại quầy</span>
      </div>
    );
  }
  if (step === 1) {
    return (
      <div className={`${state} pb`}>
        <b>Đang khám lúc này</b>
        <ul>{board.slice(0, 4).map((r) => <li key={r.roomCode}><span>{r.roomName}</span><strong key={r.current}>{r.current ?? 'trống'}</strong></li>)}</ul>
      </div>
    );
  }
  if (step === 2) {
    return (
      <div className={`${state} pr`} aria-hidden="true">
        <b>Bác sĩ thấy sẵn</b>
        <svg viewBox="0 0 220 44"><path pathLength={1} d="M0 24h50l8-8l8 8h14l7 8l10-30l12 40l8-18h30l8-10l9 10h56" /></svg>
        <ul>{['Tiền sử dị ứng', 'Lần khám trước', 'Kết quả xét nghiệm'].map((t) => <li key={t}>{t}</li>)}</ul>
      </div>
    );
  }
  const lines = [services.find((s) => s.kind === 'EXAM'), services.find((s) => s.kind === 'ADDON')].filter((s) => s !== undefined);
  return (
    <div className={`${state} pp`} aria-hidden="true">
      <div>
        <b>Phiếu thu</b>
        {lines.map((s) => <p key={s.id}><span>{s.name}</span><span>{vnd(s.price)}</span></p>)}
        <p className="sum"><span>Tổng cộng</span><span>{vnd(lines.reduce((n, s) => n + s.price, 0))}</span></p>
        <em>Đã thu</em>
      </div>
    </div>
  );
}

/** Hình dáng một mã QR, chỉ để minh họa nên không quét ra gì. */
const CELLS = Array.from({ length: 441 }, (_, i) => [i % 21, Math.floor(i / 21)] as const).filter(([x, y]) => {
  for (const [cx, cy] of [[3, 3], [17, 3], [3, 17]] as const) {
    const d = Math.max(Math.abs(x - cx), Math.abs(y - cy));
    if (d <= 4) return d < 2 || d === 3;
  }
  return (x * 7 + y * 13 + x * y * 3) % 5 < 2;
});
