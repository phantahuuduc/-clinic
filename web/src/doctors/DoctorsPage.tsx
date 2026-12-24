import { useQueries, useQuery } from '@tanstack/react-query';
import { useDeferredValue } from 'react';
import { Link, useSearchParams } from 'react-router';
import { useServices, useSpecialties, useClinic } from '@/api/queries';
import { catalog, type DoctorCard, type Service } from '@/api/schema';
import { bookingLink, firstDay, mainService, openings } from '@/booking/slots';
import { vnd } from '@/lib/format';
import { addDays, dayName, dmy, hm, today } from '@/lib/time';
import { Avatar, Head, Loaded } from '@/ui/Bits';
import { Select, TextField } from '@/ui/Form';
import { Rating } from '@/ui/Stars';

/** Bộ lọc nằm trên đường dẫn để gửi được cho người khác và quay lại không mất. */
export function DoctorsPage() {
  const [params, setParams] = useSearchParams();
  const { data: clinic } = useClinic();
  const specialties = useSpecialties();
  const { data: services = [] } = useServices();
  const get = (key: string) => params.get(key) ?? '';
  const set = (key: string) => (value: string) => setParams((p) => { if (value) p.set(key, value); else p.delete(key); return p; }, { replace: true });
  const filter = useDeferredValue({ q: get('tim'), specialty: get('khoa'), priceMax: get('gia') ? Number(get('gia')) : null, date: get('ngay') });
  const doctors = useQuery({ queryKey: ['doctors', filter], queryFn: () => catalog.doctors(filter), placeholderData: (old) => old });
  const prices = [...new Set(services.filter((s) => s.kind === 'EXAM').map((s) => s.price))].sort((a, b) => a - b);
  return (
    <div className="page">
      <Head title="Bác sĩ" />
      <div className="filters">
        <TextField label="Tên hoặc bệnh cần khám" value={get('tim')} onText={set('tim')} placeholder="Ví dụ: viêm xoang" />
        <Select label="Chuyên khoa" value={get('khoa')} onText={set('khoa')}>
          <option value="">Tất cả</option>{specialties.data?.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
        </Select>
        <Select label="Phí khám tối đa" value={get('gia')} onText={set('gia')}>
          <option value="">Không giới hạn</option>{prices.map((p) => <option key={p} value={p}>{vnd(p)}</option>)}
        </Select>
        <TextField label="Còn trống ngày" type="date" value={get('ngay')} onText={set('ngay')} min={today()} max={addDays(today(), clinic?.maxAheadDays ?? 30)} />
      </div>
      <Loaded query={doctors} empty={<p className="loading">Không có bác sĩ nào khớp bộ lọc. <button type="button" className="t" onClick={() => setParams({})}>Bỏ hết bộ lọc</button></p>}>
        {(list) => <List doctors={list} services={services} date={get('ngay')} />}
      </Loaded>
    </div>
  );
}

function List({ doctors, services, date }: { doctors: DoctorCard[]; services: Service[]; date: string }) {
  const main = new Map([...new Set(doctors.map((d) => d.specialtyId))].map((id) => [id, mainService(services, id)?.id]));
  const ids = [...new Set(main.values())].filter((id) => id !== undefined);
  const from = date || today();
  const free = useQueries({
    queries: ids.map((service) => ({ queryKey: ['availability', service, from, 'list'], queryFn: () => catalog.availability({ service, from, to: date || addDays(from, 13) }) })),
    combine: (r) => ({ ready: r.every((x) => x.data), all: openings(r.flatMap((x) => x.data ?? [])) }),
  });
  return (
    <div className="doctor-list">
      {doctors.map((d) => {
        const service = main.get(d.specialtyId);
        const times = firstDay(free.all.filter((o) => o.doctorId === d.id), 5);
        const price = d.services.find((s) => s.serviceId === service)?.price ?? d.services[0]?.price;
        return (
          <article className="docr" key={d.id}>
            <Avatar name={d.fullName} />
            <div>
              <span className="tag">{d.specialtyName}</span>
              <h2 className="h3"><Link to={`/bac-si/${d.id}`}>{d.title} {d.fullName}</Link></h2>
              <p className="mute sm">{d.yearsPractising} năm hành nghề <Rating value={d.rating} count={d.reviewCount} /></p>
              <p className="sm">{d.bio}</p>
            </div>
            <div>{price !== undefined && <><b>{vnd(price)}</b><br /><span className="mute sm">Phí khám</span></>}</div>
            <div>
              <span className="mute sm">{!free.ready ? 'Đang tìm giờ trống…' : times[0] ? `${dayName(times[0].date)}, ${dmy(times[0].date)}` : 'Kín lịch hai tuần tới'}</span>
              <div className="times">{times.map((o) => <Link key={o.at} className="tm" to={bookingLink({ service, doctor: d.id, at: o.at })}>{hm(o.at)}</Link>)}</div>
            </div>
          </article>
        );
      })}
    </div>
  );
}
