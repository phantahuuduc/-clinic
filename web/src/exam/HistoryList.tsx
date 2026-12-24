import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { clinical } from '@/api/schema';
import { dayOf, dmy } from '@/lib/time';
import { Loaded } from '@/ui/Bits';

export function HistoryList({ patientId, except }: { patientId: string; except: string }) {
  const history = useQuery({ queryKey: ['history', patientId], queryFn: () => clinical.history(patientId) });
  return (
    <Loaded query={history}>{(list) => {
      const old = list.filter((h) => h.encounterId !== except);
      return old.length === 0 ? <p>Lần đầu khám tại đây</p> : (
        <ul className="tl">{old.map((h) => (
          <li key={h.encounterId}><b>{dmy(dayOf(h.at))}</b> {h.diagnosis ?? h.serviceName}<br /><Link className="sm" to={`/kham/phieu/${h.encounterId}`}>Xem phiếu</Link></li>
        ))}</ul>
      );
    }}</Loaded>
  );
}
