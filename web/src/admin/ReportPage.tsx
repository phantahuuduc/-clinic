import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useSession } from '@/api/queries';
import { type Grouping, report, type Revenue, type Visits } from '@/api/schema';
import { vnd } from '@/lib/format';
import { addDays, dm, dmy, today, weekdayName } from '@/lib/time';
import { Head, Loaded } from '@/ui/Bits';
import { Segment, TextField } from '@/ui/Form';
import { Bars } from './Bars';

type Preset = '7' | '30' | 'month' | 'custom';

const range = (p: Preset): [string, string] => (p === 'month' ? [`${today().slice(0, 8)}01`, today()] : [addDays(today(), p === '7' ? -6 : -29), today()]);

const percent = (n: number) => `${n.toLocaleString('vi-VN')}%`;

const periodName = (day: string, by: Grouping) => (by === 'DAY' ? `${weekdayName(day)} ${dmy(day)}` : by === 'WEEK' ? `Tuần từ ${dmy(day)}` : `Tháng ${day.slice(5, 7)}/${day.slice(0, 4)}`);
const periodTick = (day: string, by: Grouping) => (by === 'MONTH' ? `T${Number(day.slice(5, 7))}` : dm(day));

export function ReportPage() {
  const { me } = useSession();
  const admin = me?.role === 'ADMIN';
  const [preset, setPreset] = useState<Preset>('30');
  const [[from, to], setRange] = useState(() => range('30'));
  const [by, setBy] = useState<Grouping>('DAY');
  const query = { from, to, by };
  const revenue = useQuery({ queryKey: ['report-revenue', query], queryFn: () => report.revenue(query), enabled: admin, placeholderData: (old) => old });
  const visits = useQuery({ queryKey: ['report-visits', query], queryFn: () => (admin ? report.visits(query) : report.doctorVisits(query)), placeholderData: (old) => old });
  // Số của khoảng cũ vẫn nằm đó trong lúc tải: làm mờ để không ai đọc nhầm sang khoảng mới.
  const busy = revenue.isPlaceholderData || visits.isPlaceholderData || revenue.isLoading || visits.isLoading;
  return (
    <div className="page">
      <Head title={admin ? 'Báo cáo' : 'Lượt khám của tôi'} note={`${dmy(from)} đến ${dmy(to)}`} />
      <div className="rbar">
        <Segment label="Khoảng thời gian" value={preset} options={[['7', '7 ngày'], ['30', '30 ngày'], ['month', 'Tháng này'], ['custom', 'Tự chọn']]} onPick={(p) => { setPreset(p); if (p !== 'custom') setRange(range(p)); }} />
        {preset === 'custom' && <><TextField label="Từ ngày" type="date" value={from} max={to} onText={(v) => { if (v) setRange([v, to]); }} /><TextField label="Đến ngày" type="date" value={to} min={from} onText={(v) => { if (v) setRange([from, v]); }} /></>}
        <Segment label="Gộp theo" value={by} options={[['DAY', 'Ngày'], ['WEEK', 'Tuần'], ['MONTH', 'Tháng']]} onPick={setBy} />
      </div>
      <div className={busy ? 'stale' : undefined} aria-busy={busy}>
      {admin && <Loaded query={revenue}>{(r) => (
        <>
          <div className="figs">
            <div><b>{vnd(r.sum.net)}</b>thực thu trong kỳ</div>
            <div><b>{vnd(r.sum.cash)}</b>tiền mặt, {vnd(r.sum.transfer)} chuyển khoản</div>
            <div><b>{vnd(r.sum.refunded)}</b>đã hoàn, {vnd(r.discounted)} đã giảm</div>
            <div><b>{vnd(r.unpaid)}</b>khách còn nợ đến lúc này</div>
          </div>
          <section className="box">
            <h2 className="h3">Thực thu theo kỳ</h2>
            <Bars label="Thực thu theo kỳ" unit={vnd} data={r.periods.map((p) => ({ key: p.from!, tick: periodTick(p.from!, by), name: periodName(p.from!, by), value: p.net }))} />
            <details><summary>Xem dạng bảng</summary><RevenueTable head="Kỳ" rows={r.periods.map((p) => ({ ...p, name: periodName(p.from!, by) }))} /></details>
          </section>
          <div className="two even">
            <section className="box"><h2 className="h3">Theo bác sĩ</h2><RevenueTable head="Bác sĩ" rows={r.doctors} short /></section>
            <section className="box"><h2 className="h3">Theo dịch vụ đã đặt</h2><RevenueTable head="Dịch vụ" rows={r.services} short /></section>
          </div>
        </>
      )}</Loaded>}
      <Loaded query={visits}>{(v) => (
        <>
          <div className="figs">
            <div><b>{v.sum.total.toLocaleString('vi-VN')}</b>lịch hẹn và lượt vãng lai</div>
            <div><b>{v.sum.completed.toLocaleString('vi-VN')}</b>đã khám xong, {v.sum.walkIn.toLocaleString('vi-VN')} khách vãng lai</div>
            <div><b>{percent(v.cancelRate)}</b>đã hủy: khách {v.sum.cancelledByPatient}, phòng khám {v.sum.cancelledByClinic}</div>
            <div><b>{percent(v.noShowRate)}</b>vắng mặt trên các lịch không hủy</div>
          </div>
          <section className="box">
            <h2 className="h3">Lượt khám hoàn tất theo kỳ</h2>
            <Bars label="Lượt khám hoàn tất theo kỳ" unit={(n) => `${n} lượt`} data={v.periods.map((p) => ({ key: p.from!, tick: periodTick(p.from!, by), name: periodName(p.from!, by), value: p.completed }))} />
            <details><summary>Xem dạng bảng</summary><VisitTable head="Kỳ" rows={v.periods.map((p) => ({ ...p, name: periodName(p.from!, by) }))} /></details>
          </section>
          {admin && <section className="box"><h2 className="h3">Lượt khám theo bác sĩ</h2><VisitTable head="Bác sĩ" rows={v.doctors} /></section>}
        </>
      )}</Loaded>
      </div>
    </div>
  );
}

const RevenueTable = ({ head, rows, short }: { head: string; rows: Revenue[]; short?: boolean }) => (
  <div className="scroll" tabIndex={0} role="region" aria-label={`Thực thu theo ${head.toLowerCase()}`}><table>
    <thead><tr><th>{head}</th>{!short && <><th className="r">Tiền mặt</th><th className="r">Chuyển khoản</th><th className="r">Đã hoàn</th></>}<th className="r">Thực thu</th></tr></thead>
    <tbody>{rows.map((r) => <tr key={r.name}><td>{r.name}</td>{!short && <><td className="r">{vnd(r.cash)}</td><td className="r">{vnd(r.transfer)}</td><td className="r">{vnd(r.refunded)}</td></>}<td className="r"><b>{vnd(r.net)}</b></td></tr>)}</tbody>
  </table></div>
);

const VisitTable = ({ head, rows }: { head: string; rows: Visits[] }) => (
  <div className="scroll" tabIndex={0} role="region" aria-label={`Lượt khám theo ${head.toLowerCase()}`}><table>
    <thead><tr><th>{head}</th><th className="r">Tổng</th><th className="r">Khám xong</th><th className="r">Khách hủy</th><th className="r">Phòng khám hủy</th><th className="r">Vắng</th><th className="r">Vãng lai</th></tr></thead>
    <tbody>{rows.map((r) => <tr key={r.name}><td>{r.name}</td><td className="r">{r.total}</td><td className="r">{r.completed}</td><td className="r">{r.cancelledByPatient}</td><td className="r">{r.cancelledByClinic}</td><td className="r">{r.noShow}</td><td className="r">{r.walkIn}</td></tr>)}</tbody>
  </table></div>
);
