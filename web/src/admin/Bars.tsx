export interface Bar { key: string; tick: string; name: string; value: number }

/** Mốc trên cùng của trục: số tròn 1, 2 hoặc 5 nhân lũy thừa của 10. */
export function niceMax(value: number) {
  if (value <= 0) return 1;
  const base = 10 ** Math.floor(Math.log10(value));
  return [1, 2, 5, 10].find((m) => m * base >= value)! * base;
}

/** Biểu đồ cột một chuỗi số. Rê chuột hoặc dùng phím Tab để xem số của từng cột; bảng số liệu nằm ngay dưới. */
export function Bars({ data, unit, label }: { data: Bar[]; unit: (value: number) => string; label: string }) {
  const max = niceMax(Math.max(...data.map((d) => d.value), 0));
  const every = Math.ceil(data.length / 12);
  return (
    <div className="bars" role="group" aria-label={label}>
      <div className="grid" aria-hidden="true">{[1, 0.5, 0].map((f) => <span key={f} style={{ bottom: `${f * 100}%` }}>{unit(max * f)}</span>)}</div>
      <div className="cols">
        {data.map((d, i) => (
          <div className="col" key={d.key} tabIndex={0} role="img" aria-label={`${d.name}: ${unit(d.value)}`}>
            <i style={{ height: `${Math.max(0, (d.value / max) * 100)}%` }} />
            <span className="tip" style={{ bottom: `${Math.min(76, (d.value / max) * 100 + 3)}%` }}>{d.name}<br /><b>{unit(d.value)}</b></span>
            {i % every === 0 && <span className="tick">{d.tick}</span>}
          </div>
        ))}
      </div>
    </div>
  );
}
