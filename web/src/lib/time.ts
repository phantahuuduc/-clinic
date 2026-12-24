/** Mọi ngày giờ hiện theo giờ Việt Nam và theo đồng hồ máy chủ, không theo máy của khách. Ngày viết dạng 'YYYY-MM-DD'. */
const ZONE = 'Asia/Ho_Chi_Minh';
const parts = new Intl.DateTimeFormat('en-CA', {
  timeZone: ZONE, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
});
const WEEKDAYS = ['Chủ nhật', 'Thứ hai', 'Thứ ba', 'Thứ tư', 'Thứ năm', 'Thứ sáu', 'Thứ bảy'];

let offset = 0;

export function syncClock(serverNow: string) {
  offset = Date.parse(serverNow) - Date.now();
}

export const now = () => new Date(Date.now() + offset);

const split = (at: string | Date) => {
  const found: Record<string, string> = {};
  for (const p of parts.formatToParts(typeof at === 'string' ? new Date(at) : at)) found[p.type] = p.value;
  return found;
};

export const dayOf = (at: string | Date) => {
  const p = split(at);
  return `${p.year}-${p.month}-${p.day}`;
};

export const hm = (at: string | Date) => {
  const p = split(at);
  return `${p.hour}:${p.minute}`;
};

export const today = () => dayOf(now());

const utc = (day: string) => new Date(`${day}T00:00:00Z`);

export function addDays(day: string, count: number) {
  const d = utc(day);
  d.setUTCDate(d.getUTCDate() + count);
  return d.toISOString().slice(0, 10);
}

export const weekday = (day: string) => utc(day).getUTCDay();

/** Thứ hai của tuần chứa ngày đã cho. */
export const mondayOf = (day: string) => addDays(day, -((weekday(day) + 6) % 7));

export const weekdayName = (day: string) => WEEKDAYS[weekday(day)]!;

export function dayName(day: string) {
  if (day === today()) return 'Hôm nay';
  return day === addDays(today(), 1) ? 'Ngày mai' : weekdayName(day);
}

export const dm = (day: string) => `${day.slice(8, 10)}/${day.slice(5, 7)}`;

export const dmy = (day: string) => `${dm(day)}/${day.slice(0, 4)}`;

export const full = (at: string) => `${hm(at)}, ${dmy(dayOf(at))}`;

export const minutesUntil = (at: string) => Math.round((Date.parse(at) - now().getTime()) / 60_000);
