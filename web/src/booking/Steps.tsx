import { useQuery } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { useServices, useSpecialties } from '@/api/queries';
import { booking, catalog, type Service } from '@/api/schema';
import { roomPhoto } from '@/home/content';
import { vnd } from '@/lib/format';
import { addDays, dayName, dm, hm, today, weekday } from '@/lib/time';
import { Avatar, Loaded } from '@/ui/Bits';
import { inPeriod, mainService, type Opening, openings, PERIODS } from './slots';

/** “Bác sĩ nào cũng được”: hiện giờ trống của mọi bác sĩ, chọn giờ xong mới biết là ai. */
export const ANY = 'bat-ky';

const DAYS_SHOWN = 21;

export function useOpenings(service: string, desk: boolean) {
  const from = today();
  return useQuery({
    queryKey: ['availability', service, from, desk ? 'desk' : 'web'],
    queryFn: async () => openings(await (desk ? catalog.deskAvailability : catalog.availability)({ service, from, to: addDays(from, DAYS_SHOWN - 1) })),
    enabled: service !== '',
    refetchInterval: 30_000,
  });
}

/** Giờ trống để đổi một lịch đã đặt; máy chủ trả đúng số tiền sẽ áp dụng, màn hình không tự tính (QT-27b). */
export function useMoveOpenings(appointmentId: string, desk: boolean) {
  const from = today();
  return useQuery({
    queryKey: ['availability', 'move', appointmentId, from],
    queryFn: async () => openings(await (desk ? booking.openings : booking.myOpenings)(appointmentId, { from, to: addDays(from, DAYS_SHOWN - 1) })),
    refetchInterval: 30_000,
  });
}

export function Step({ title, done, open, onOpen, children }: { title: string; done?: ReactNode; open: boolean; onOpen?: () => void; children: ReactNode }) {
  return (
    <section className={open || done ? 'step' : 'step dim'}>
      <h2><span>{title}</span>{!open && done && onOpen && <button type="button" className="t" onClick={onOpen}>Đổi</button>}</h2>
      {!open && done && <p className="mute">{done}</p>}
      {open && <div className="bd">{children}</div>}
    </section>
  );
}

export function ServiceStep({ service, doctor, desk = false, onService, onDoctor }: {
  service: Service | undefined; doctor: string; desk?: boolean; onService: (id: string) => void; onDoctor: (id: string) => void;
}) {
  const specialties = useSpecialties();
  const { data: services = [] } = useServices();
  const doctors = useQuery({ queryKey: ['doctors', { service: service?.id }], queryFn: () => catalog.doctors({ service: service!.id }), enabled: service !== undefined });
  const free = useOpenings(service?.id ?? '', desk);
  return (
    <div className="stack">
      <Loaded query={specialties}>{(list) => (
        <div className="quick" role="group" aria-label="Chuyên khoa">
          {list.map((s, i) => {
            const main = mainService(services, s.id);
            return main && (
              <button key={s.id} type="button" aria-pressed={service?.specialtyId === s.id} onClick={() => onService(main.id)}>
                <img src={roomPhoto(i)} alt="" width={1400} height={933} /><b>{s.name}</b><span>{s.description}</span>
              </button>
            );
          })}
        </div>
      )}</Loaded>
      {!service ? <p className="mute">Chưa rõ khám khoa nào? Người lớn chọn Nội tổng quát, trẻ dưới 16 tuổi chọn Nhi.</p> : (
        <>
          <div className="opt" role="group" aria-label="Dịch vụ">
            {services.filter((s) => s.specialtyId === service.specialtyId && s.kind !== 'ADDON').map((s) => (
              <button key={s.id} type="button" aria-pressed={s.id === service.id} onClick={() => onService(s.id)}>
                <b>{s.name}</b><span>{vnd(s.price)}</span><span className="mute sm">{s.durationMin} phút</span>
              </button>
            ))}
          </div>
          <h3>Chọn bác sĩ</h3>
          <Loaded query={doctors} empty={<p className="note">Hiện chưa có bác sĩ nào nhận dịch vụ này.</p>}>{(list) => (
            <div className="opt" role="group" aria-label="Bác sĩ">
              {list.map((d) => {
                const next = free.data?.find((o) => o.doctorId === d.id);
                const price = d.services.find((s) => s.serviceId === service.id)?.price ?? service.price;
                return (
                  <button key={d.id} type="button" className="wa" aria-pressed={d.id === doctor} onClick={() => onDoctor(d.id)}>
                    <Avatar name={d.fullName} /><b>{d.title} {d.fullName}</b>
                    <span className="sm">{!free.data ? '' : next ? `Sớm nhất ${hm(next.at)} ${dayName(next.date).toLowerCase()}` : 'Kín lịch'}</span>
                    <span className="mute sm">{d.bio}{price !== service.price && `. Phí ${vnd(price)}`}</span>
                  </button>
                );
              })}
              {list.length > 1 && <button type="button" aria-pressed={doctor === ANY} onClick={() => onDoctor(ANY)}><b>Bác sĩ nào cũng được</b><span className="mute sm whole">Xem giờ trống của tất cả bác sĩ</span></button>}
            </div>
          )}</Loaded>
        </>
      )}
    </div>
  );
}

/** @param openHere các thứ trong tuần phòng khám mở cửa, để phân biệt ngày nghỉ với ngày kín lịch */
export function TimeStep({ list, date, at, openHere, onDate, onTime }: {
  list: Opening[]; date: string; at: string; openHere: (weekday: number) => boolean; onDate: (date: string) => void; onTime: (o: Opening) => void;
}) {
  const start = today();
  // Nhiều bác sĩ cùng trống một giờ thì lấy người có phí thấp hơn.
  const byTime = new Map<string, Opening>();
  for (const o of list) {
    const old = byTime.get(o.at);
    if (o.date === date && (!old || o.price < old.price)) byTime.set(o.at, o);
  }
  const times = [...byTime.values()];
  if (list.length === 0) return <p className="note">Ba tuần tới đã kín lịch. Chọn bác sĩ khác hoặc gọi phòng khám.</p>;
  return (
    <>
      <div className="days" role="group" aria-label="Ngày khám">
        {Array.from({ length: DAYS_SHOWN }, (_, i) => addDays(start, i)).map((d) => {
          const count = new Set(list.filter((o) => o.date === d).map((o) => o.at)).size;
          return (
            <button key={d} type="button" aria-pressed={d === date} disabled={count === 0} onClick={() => onDate(d)}>
              {dayName(d)}<b>{dm(d)}</b>{count > 0 ? `${count} giờ` : openHere(weekday(d)) ? 'Kín' : 'Nghỉ'}
            </button>
          );
        })}
      </div>
      {PERIODS.map(([name, from, to]) => {
        const part = times.filter((o) => inPeriod(o.at, from, to));
        return part.length > 0 && (
          <div className="per" key={name}>
            <h3>{name}</h3>
            <div className="times">{part.map((o) => <button key={o.at} type="button" className="tm" aria-pressed={o.at === at} onClick={() => onTime(o)}>{hm(o.at)}</button>)}</div>
          </div>
        );
      })}
    </>
  );
}

/** Tóm tắt đi theo suốt các bước. */
export function Summary({ date, at, service, doctor, patient, price, note }: {
  date: string; at: string; service?: string; doctor?: string; patient?: string; price?: number; note: string;
}) {
  return (
    <aside className="tk sumry" aria-label="Tóm tắt lịch hẹn">
      <div className="a">
        <span className="lt">{date ? `${dayName(date)}, ${dm(date)}` : 'Chưa chọn ngày'}</span>
        <div className="big">{at ? hm(at) : '--:--'}</div>
        <dl>
          <div><dt>Dịch vụ</dt><dd>{service ?? 'Chưa chọn'}</dd></div>
          <div><dt>Bác sĩ</dt><dd>{doctor ?? 'Chưa chọn'}</dd></div>
          <div><dt>Người khám</dt><dd>{patient ?? 'Chưa chọn'}</dd></div>
        </dl>
      </div>
      <div className="z">
        <div className="row sp"><span>Phí khám</span><b className="price">{price === undefined ? 'Chưa có' : vnd(price)}</b></div>
        <p className="sm lt">{note}</p>
      </div>
    </aside>
  );
}

const NAMES = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];

export const openOn = (hours: Record<string, unknown> | undefined) => (day: number) => !hours || NAMES[day]! in hours;
