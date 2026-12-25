import { useEffect, useRef } from 'react';
import { Link, NavLink, Outlet, ScrollRestoration, useLocation, useNavigate } from 'react-router';
import { useClinic, useSession } from '@/api/queries';
import type { ClinicInfo } from '@/api/schema';
import { phone } from '@/lib/format';
import { Assistant } from '@/assistant/Assistant';
import { Logo } from '@/ui/Bits';
import { Toaster } from '@/ui/Toast';
import { NAV, ROLE_NAME } from './nav';

export function Shell() {
  const { me } = useSession();
  const { data: clinic } = useClinic();
  const { pathname } = useLocation();
  const area = me && me.role !== 'PATIENT' ? 'staff' : 'patient';
  const links = NAV[me?.role ?? 'GUEST'];
  const name = clinic?.name ?? 'Phòng khám tư nhân';
  const label = links.find(([to]) => to === pathname)?.[1];
  useEffect(() => { document.title = label && pathname !== '/' ? `${label} | ${name}` : name; }, [label, name, pathname]);

  const bar = useRef<HTMLElement>(null);
  // Trên điện thoại thanh mục cuộn ngang; mục đang mở phải nằm trong tầm nhìn.
  useEffect(() => { bar.current?.querySelector('[aria-current]')?.scrollIntoView?.({ block: 'nearest', inline: 'center' }); }, [pathname, links]);

  return (
    <div className={area}>
      <a className="skip" href="#noi-dung">Tới nội dung chính</a>
      <header className="top">
        <Link className="logo" aria-label={name} to={area === 'staff' ? links[0]![0] : '/'}><Logo /><span>{name}</span></Link>
        <nav aria-label="Chính" ref={bar}>
          {links.map(([to, text]) => <NavLink key={to} to={to} end={to === '/'}>{text}</NavLink>)}
        </nav>
        {me ? <Link className="me" to="/tai-khoan">{me.fullName}<span className="mute sm role">{ROLE_NAME[me.role]}</span></Link>
          : <Link className="me b s" to="/dang-nhap">Đăng nhập</Link>}
      </header>
      <main id="noi-dung" tabIndex={-1}><Outlet /></main>
      {area === 'patient' && clinic && <Foot clinic={clinic} />}
      {area === 'patient' && (
        <nav className="tabs" aria-label="Điều hướng nhanh">
          <NavLink to="/" end>Trang chủ</NavLink>
          <NavLink to="/bac-si">Bác sĩ</NavLink>
          <NavLink to="/dat-lich">Đặt lịch</NavLink>
          <NavLink to="/lich-hen">Lịch hẹn</NavLink>
          <NavLink to="/ho-so">Hồ sơ</NavLink>
        </nav>
      )}
      <Assistant quiet={area === 'staff'} />
      <Toaster />
      <ScrollRestoration />
    </div>
  );
}

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const DAY_TEXT = ['Thứ hai', 'Thứ ba', 'Thứ tư', 'Thứ năm', 'Thứ sáu', 'Thứ bảy', 'Chủ nhật'];

/** Gộp các ngày liền nhau có cùng giờ: “Thứ hai đến thứ bảy, 07:30–20:00”. */
export function openingText(clinic: ClinicInfo): string[] {
  const out: { from: number; to: number; hours: string }[] = [];
  DAYS.forEach((day, i) => {
    const h = clinic.openingHours[day];
    if (!h) return;
    const hours = `${h.open.slice(0, 5)}–${h.close.slice(0, 5)}`;
    const last = out.at(-1);
    if (last && last.to === i - 1 && last.hours === hours) last.to = i;
    else out.push({ from: i, to: i, hours });
  });
  return out.map((o) => `${DAY_TEXT[o.from]}${o.to > o.from ? ` đến ${DAY_TEXT[o.to]!.toLowerCase()}` : ''}, ${o.hours}`);
}

const Foot = ({ clinic }: { clinic: ClinicInfo }) => (
  <footer className="foot">
    <div className="tilefloor" aria-hidden="true"><i /></div>
    <div className="in">
      <div className="where"><b>{clinic.name}</b>{clinic.address}</div>
      <div><b>Giờ mở cửa</b>{openingText(clinic).map((t) => <span key={t}>{t}<br /></span>)}</div>
      <div><b>Liên hệ</b><a href={`tel:${clinic.hotline}`}>{phone(clinic.hotline)}</a><br />{clinic.email}</div>
      <div><b>Cấp cứu</b>Gọi 115, không chờ đặt lịch</div>
    </div>
  </footer>
);

export function NotFound() {
  const navigate = useNavigate();
  return (
    <div className="page">
      <div className="ph"><div><h1>Không có trang này</h1><p>Liên kết có thể đã cũ hoặc bị gõ sai.</p></div></div>
      <button type="button" className="b" onClick={() => void navigate(-1)}>Quay lại</button>
    </div>
  );
}
