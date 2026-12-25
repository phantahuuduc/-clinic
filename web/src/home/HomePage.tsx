import { useQueries, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { useClinic, useServices, useSession, useSpecialties } from '@/api/queries';
import { booking, catalog, type ClinicInfo, type DoctorCard, type Service, type Specialty } from '@/api/schema';
import { bookingLink, firstDay, mainService, type Opening, openings } from '@/booking/slots';
import { openingText } from '@/layout/Shell';
import { phone, vnd } from '@/lib/format';
import { addDays, dayName, dmy, hm, now, today, weekday } from '@/lib/time';
import { Avatar, Loaded } from '@/ui/Bits';
import { TicketCard } from '@/ui/TicketCard';
import { SpecialtyTile, TileBand } from '@/ui/tiles';
import { PREPARE, questions, roomPhoto } from './content';
import { Walk } from './Walk';

const scrollTo = (id: string) =>
  document.getElementById(id)?.scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });

export function HomePage() {
  const { data: clinic } = useClinic();
  const specialties = useSpecialties();
  const services = useServices();
  const doctors = useQuery({ queryKey: ['doctors'], queryFn: () => catalog.doctors(), staleTime: 60_000 });
  const main = (specialties.data ?? []).map((s) => mainService(services.data ?? [], s.id));
  const free = useQueries({
    queries: main.filter((s) => s !== undefined).map((s) => ({
      queryKey: ['availability', s.id, 'home'],
      queryFn: () => catalog.availability({ service: s.id, from: today(), to: addDays(today(), 13) }),
    })),
    combine: (results) => new Map(results.map((r, i) => [main.filter((s) => s !== undefined)[i]!.id, r.data ? openings(r.data) : undefined])),
  });

  const soonest = [...free.values()].flat().filter((o) => o !== undefined).sort((x, y) => x.at.localeCompare(y.at))[0];
  const soonestDoctor = doctors.data?.find((d) => d.id === soonest?.doctorId);

  return (
    <>
      <Walk
        services={services.data ?? []}
        intro={
          <div className="intro">
            {clinic && <OpenSign clinic={clinic} />}
            <h1>Đặt lịch khám, chọn đúng giờ bạn rảnh</h1>
            <p>
              {specialties.data ? `Phòng khám có ${listText(specialties.data.map((s) => s.name))}. ` : ''}
              Nhận mã QR và theo dõi số thứ tự ngay trên điện thoại.
            </p>
            <div className="row">
              <Link className="b p big" to="/dat-lich">Đặt lịch khám</Link>
              <button type="button" className="b big" onClick={() => scrollTo('gio')}>Xem giờ trống</button>
            </div>
            {soonest && soonestDoctor && (
              <Link className="soon" to={linkFor(soonest, main, soonestDoctor)}>
                <time>{hm(soonest.at)}</time>
                <span><b>Giờ trống sớm nhất, {dayName(soonest.date).toLowerCase()}</b><br />{soonestDoctor.title} {soonestDoctor.fullName}, {soonestDoctor.specialtyName}</span>
              </Link>
            )}
          </div>
        }
      />
      <TileBand rows={3} />
      <section className="band" id="gio">
        <div className="in">
          <h2>Bạn cần khám khoa nào?</h2>
          <Loaded query={specialties}>{(list) => <OpenTimes specialties={list} main={main} free={free} doctors={doctors.data ?? []} />}</Loaded>
        </div>
      </section>
      <section className="band tintb">
        <div className="in">
          <div className="row sp hd"><h2>Bác sĩ của phòng khám</h2><Link className="b" to="/bac-si">Tìm và lọc bác sĩ</Link></div>
          <Loaded query={doctors}>{(list) => (
            <div className="dcs">
              {list.map((d) => {
                const next = [...free.values()].flat().find((o) => o?.doctorId === d.id);
                return (
                  <article key={d.id}>
                    <Avatar name={d.fullName} />
                    <div><h3><Link to={`/bac-si/${d.id}`}>{d.title} {d.fullName}</Link></h3><p className="mute"><b>{d.specialtyName}</b>. {d.bio}</p></div>
                    {next && <Link className="tm" to={linkFor(next, main, d)}>{hm(next.at)}<small>{dayName(next.date).toLowerCase()}</small></Link>}
                  </article>
                );
              })}
            </div>
          )}</Loaded>
        </div>
      </section>
      <Prices services={services.data ?? []} />
      <section className="band">
        <div className="in tkb">
          <div>
            <h2>Trước khi đến phòng khám</h2>
            <Prepare />
            <p className="mute">Thẻ hẹn có mã QR luôn nằm trong mục Lịch hẹn, không cần in ra.</p>
            <Link className="b after" to="/lich-hen">Xem lịch hẹn của tôi</Link>
          </div>
          <MyNextTicket />
        </div>
      </section>
      <section className="band tintb">
        <div className="in two">
          <div><h2>Câu hỏi thường gặp</h2>{clinic && <p className="lead">Cần đổi hoặc hủy khi còn dưới {clinic.cancelHours} giờ, gọi {phone(clinic.hotline)}.</p>}</div>
          <div>{questions(clinic?.cancelHours ?? 2).map(([q, a]) => <details key={q}><summary>{q}</summary><p>{a}</p></details>)}</div>
        </div>
      </section>
    </>
  );
}

const DAY_KEYS = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];

/** Bảng treo cửa: đang mở hay đóng ngay lúc này. */
function OpenSign({ clinic }: { clinic: ClinicInfo }) {
  const day = clinic.openingHours[DAY_KEYS[weekday(today())]!];
  const time = hm(now());
  const open = day && time >= day.open.slice(0, 5) && time < day.close.slice(0, 5);
  return (
    <p className={open ? 'osign yes' : 'osign'}>
      <b>{open ? 'Đang mở cửa' : 'Đang đóng cửa'}</b>
      <span>{open ? `đến ${day.close.slice(0, 5)} hôm nay` : openingText(clinic).join('; ')}</span>
    </p>
  );
}

/** Danh sách đánh dấu được, chỉ giữ trong lúc xem trang. */
function Prepare() {
  const [ready, setReady] = useState<string[]>([]);
  return (
    <ul className="prep">
      {PREPARE.map(([what, why, icon]) => (
        <li key={what}>
          <label>
            <input type="checkbox" checked={ready.includes(what)} onChange={(e) => setReady((r) => (e.target.checked ? [...r, what] : r.filter((x) => x !== what)))} />
            <svg viewBox="0 0 48 48" aria-hidden="true"><path d={icon} /><path className="tick" pathLength={1} d="M10 25l10 10L39 13" /></svg>
            <span><b>{what}</b>{why}</span>
          </label>
        </li>
      ))}
    </ul>
  );
}

const listText = (names: string[]) => (names.length < 2 ? names.join('') : `${names.slice(0, -1).join(', ')} và ${names.at(-1)}`);

const linkFor = (o: Opening, main: (Service | undefined)[], d: DoctorCard) =>
  bookingLink({ service: main.find((s) => s?.specialtyId === d.specialtyId)?.id, doctor: o.doctorId, at: o.at });

function OpenTimes({ specialties, main, free, doctors }: {
  specialties: Specialty[]; main: (Service | undefined)[]; free: Map<string, Opening[] | undefined>; doctors: DoctorCard[];
}) {
  const [picked, setPicked] = useState(0);
  const service = main[picked];
  const all = service ? free.get(service.id) : [];
  const first = all?.[0];
  const doctor = doctors.find((d) => d.id === first?.doctorId);
  const times = firstDay((all ?? []).filter((o) => o.doctorId === first?.doctorId), 4);
  const current = specialties[picked];
  if (!current) return null;
  return (
    <div className="sp4">
      <div className="sl" role="group" aria-label="Chuyên khoa">
        {specialties.map((s, i) => (
          <button key={s.id} type="button" aria-pressed={i === picked} onClick={() => setPicked(i)}>
            <SpecialtyTile name={s.name} /><b>{s.name}</b><span className="mute sm">{s.description}</span>
          </button>
        ))}
      </div>
      <div className="sr">
        <figure>
          {specialties.map((s, i) => <img key={s.id} className={i === picked ? 'on' : ''} src={roomPhoto(i)} alt={i === picked ? `Phòng khám ${s.name}` : ''} width={1400} height={933} loading="lazy" />)}
          <figcaption>{current.name}</figcaption>
        </figure>
        {!all ? <p className="loading">Đang tải giờ trống…</p> : !first ? (
          <p className="loading">Hai tuần tới đã kín lịch. <Link to="/dat-lich">Xem các ngày sau</Link></p>
        ) : (
          <div className="si">
            <div><span className="mute sm">Bác sĩ có giờ sớm nhất</span><h3>{doctor?.title} {first.doctorName}</h3><span className="mute">{dayName(first.date)}, {dmy(first.date)}</span></div>
            <div className="times">{times.map((o) => <Link key={o.at} className="tm" to={bookingLink({ service: service?.id, doctor: o.doctorId, at: o.at })}>{hm(o.at)}</Link>)}</div>
            <div className="fe"><span className="mute sm">Phí khám</span><b>{vnd(first.price)}</b></div>
          </div>
        )}
      </div>
    </div>
  );
}

function Prices({ services }: { services: Service[] }) {
  const name = (id: string) => services.find((s) => s.id === id)?.name.toLowerCase();
  return (
    <section className="band fees">
      <div className="in">
        <div className="sheet">
          <h2>Bảng giá</h2>
          <p className="lead">Một số bác sĩ có mức phí riêng. Dịch vụ thêm chỉ tính tiền khi đã thực hiện.</p>
          <em className="stamp">Giá chốt<br />lúc đặt lịch</em>
          <div className="cols2">
            <PriceList title="Khám" items={services.filter((s) => s.kind !== 'ADDON')} note={(s) => `${s.durationMin} phút${s.itemIds.length > 0 ? `, gồm ${s.itemIds.map(name).filter(Boolean).join(', ')}` : ''}`} />
            <PriceList title="Dịch vụ thêm" items={services.filter((s) => s.kind === 'ADDON')} />
          </div>
        </div>
      </div>
    </section>
  );
}

const PriceList = ({ title, items, note }: { title: string; items: Service[]; note?: (s: Service) => string }) => (
  <div>
    <h3>{title}</h3>
    <dl className="pl">{items.map((s) => <div key={s.id}><dt>{s.name}</dt><dd>{vnd(s.price)}</dd>{note && <dd className="mute">{note(s)}</dd>}</div>)}</dl>
  </div>
);

function MyNextTicket() {
  const { me } = useSession();
  const mine = useQuery({ queryKey: ['tickets'], queryFn: booking.mine, enabled: me?.role === 'PATIENT' });
  const next = mine.data?.filter((t) => ['PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS'].includes(t.appointment.status))
    .sort((a, b) => a.appointment.startAt.localeCompare(b.appointment.startAt))[0];
  return next ? <TicketCard ticket={next} /> : <img className="waiting" src="/img/cho.webp" alt="Khu chờ của phòng khám với hai dãy ghế" width={1500} height={1000} loading="lazy" />;
}
