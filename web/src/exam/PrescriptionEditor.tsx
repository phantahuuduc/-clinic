import { useQuery } from '@tanstack/react-query';
import { useDeferredValue, useState } from 'react';
import type { ApiError } from '@/api/http';
import { catalog, type DrugLine } from '@/api/schema';
import { Check, TextField } from '@/ui/Form';
import { newLine, suggested } from './draft';

interface Hit { index: number; drug: string; allergy: string }

export const allergyHits = (error: ApiError | null): Hit[] => (error?.code === 'ALLERGY' ? (error.data.hits as Hit[]) : []);

/** Hai thuốc có chung ít nhất một hoạt chất, ví dụ Hapacol và Panadol Extra. */
export const sameDrug = (a: string, b: string | null) => {
  const parts = (s: string) => s.toLowerCase().split(/[,+;]/).map((x) => x.trim()).filter(Boolean);
  return b !== null && parts(a).some((x) => parts(b).includes(x));
};

const DOSES = [['morning', 'Sáng'], ['noon', 'Trưa'], ['afternoon', 'Chiều'], ['evening', 'Tối']] as const;

export function PrescriptionEditor({ items, longTerm, note, error, onChange }: {
  items: DrugLine[]; longTerm: boolean; note: string; error: ApiError | null; onChange: (change: { items?: DrugLine[]; longTerm?: boolean; rxNote?: string }) => void;
}) {
  const hits = allergyHits(error);
  const set = (index: number, change: Partial<DrugLine>) => onChange({ items: items.map((d, i) => (i === index ? { ...d, ...change } : d)) });
  const problem = (index: number) => Object.entries(error?.fields ?? {}).filter(([k]) => k.startsWith(`items[${index}].`)).map(([, v]) => v)[0];
  return (
    <>
      {items.map((d, i) => {
        const hit = hits.find((h) => h.index === i);
        const twin = items.find((o, n) => n < i && o.ingredient && sameDrug(o.ingredient, d.ingredient));
        return (
          <div className="rx" key={d.medicineId} role="group" aria-label={d.name}>
            <b className="rxn">{d.name}<span className="mute sm">{d.ingredient}</span></b>
            {DOSES.map(([key, label]) => <Amount key={key} label={label} value={d[key]} onValue={(v) => set(i, { [key]: v, quantity: null })} />)}
            <Amount label="Số ngày" value={d.days} onValue={(v) => set(i, { days: Math.round(v), quantity: null })} />
            <Amount label={`Tổng (${d.unit})`} value={d.quantity ?? suggested(d)} onValue={(v) => set(i, { quantity: Math.round(v) })} />
            <button type="button" className="b s x" aria-label={`Bỏ ${d.name}`} onClick={() => onChange({ items: items.filter((_, n) => n !== i) })}>Bỏ</button>
            <div className="nt"><TextField label="Cách dùng" value={d.instruction ?? ''} maxLength={300} placeholder="Uống sau ăn, bôi buổi tối…" onText={(v) => set(i, { instruction: v || null })} /></div>
            {(hit || d.allergyReason !== null) && (
              <div className="nt clash">
                {hit && <p className="alg">{hit.drug} trùng dị ứng đã khai: {hit.allergy}. Đổi thuốc khác, hoặc ghi lý do nếu vẫn kê.</p>}
                <TextField label="Lý do vẫn kê (ghi vào nhật ký)" value={d.allergyReason ?? ''} maxLength={300} onText={(v) => set(i, { allergyReason: v || null })} />
              </div>
            )}
            {twin && <p className="nt note">Cùng hoạt chất với {twin.name}. Kiểm tra tổng liều mỗi ngày trước khi kê cả hai.</p>}
            {problem(i) && <p className="ferr nt">{problem(i)}</p>}
          </div>
        );
      })}
      <MedicinePicker taken={items.map((d) => d.medicineId)} onPick={(d) => onChange({ items: [...items, d] })} />
      {items.length > 0 && (
        <>
          <TextField label="Ghi chú trên đơn (không bắt buộc)" value={note} onText={(v) => onChange({ rxNote: v })} />
          {items.some((d) => d.days > 30) && <Check checked={longTerm} onCheck={(v) => onChange({ longTerm: v })}>Bệnh thuộc danh mục được kê đơn dài ngày, tối đa 90 ngày.</Check>}
        </>
      )}
    </>
  );
}

/** Ô số cho phép gõ dở “0,” mà không bị xóa chữ. */
function Amount({ label, value, onValue }: { label: string; value: number; onValue: (v: number) => void }) {
  const [raw, setRaw] = useState<string | null>(null);
  return (
    <TextField label={label} inputMode="decimal" value={raw ?? (value === 0 ? '' : String(value).replace('.', ','))} onBlur={() => setRaw(null)}
      onText={(v) => { setRaw(v); const n = Number(v.replace(',', '.')); if (!Number.isNaN(n)) onValue(n); }} />
  );
}

function MedicinePicker({ taken, onPick }: { taken: string[]; onPick: (d: DrugLine) => void }) {
  const [q, setQ] = useState('');
  const text = useDeferredValue(q.trim());
  const found = useQuery({ queryKey: ['medicines', text], queryFn: () => catalog.medicines({ q: text }), staleTime: 60_000, enabled: text.length > 0 });
  const list = (found.data ?? []).filter((m) => !m.hidden && !taken.includes(m.id)).slice(0, 6);
  return (
    <div className="medpick">
      <TextField label="Thêm thuốc" value={q} onText={setQ} autoComplete="off" placeholder="Tên thuốc hoặc hoạt chất" />
      {text && (
        <div className="opt pick">
          {list.map((m) => <button key={m.id} type="button" onClick={() => { onPick(newLine(m)); setQ(''); }}><b>{m.name}</b><span className="mute sm">{m.ingredient}</span></button>)}
          {found.data && list.length === 0 && <p className="mute sm">Không có thuốc nào khớp trong danh mục.</p>}
        </div>
      )}
    </div>
  );
}
