import type { Availability, Service } from '@/api/schema';
import { hm } from '@/lib/time';

export interface Opening { doctorId: string; doctorName: string; date: string; at: string; price: number }

/** Trải lịch trống thành từng giờ, sớm nhất đứng trước. */
export const openings = (list: Availability[]): Opening[] =>
  list.flatMap((a) => a.starts.map((at) => ({ doctorId: a.doctorId, doctorName: a.doctorName, date: a.date, at, price: a.price })))
    .sort((a, b) => a.at.localeCompare(b.at));

/** Vài giờ đầu của ngày sớm nhất còn trống. */
export function firstDay(list: Opening[], count: number): Opening[] {
  const day = list[0]?.date;
  return list.filter((o) => o.date === day).slice(0, count);
}

/** Dịch vụ khám thường của một chuyên khoa, dùng khi khách chưa chọn dịch vụ cụ thể. */
export const mainService = (services: Service[], specialtyId: string) =>
  services.find((s) => s.specialtyId === specialtyId && s.kind === 'EXAM') ?? services.find((s) => s.specialtyId === specialtyId && s.kind === 'PACKAGE');

export const PERIODS = [['Buổi sáng', '00:00', '12:00'], ['Buổi chiều', '12:00', '17:30'], ['Buổi tối', '17:30', '24:00']] as const;

export const inPeriod = (at: string, from: string, to: string) => hm(at) >= from && hm(at) < to;

/** Đường dẫn mở trang đặt lịch với lựa chọn sẵn. */
export const bookingLink = (pick: { service?: string; doctor?: string; at?: string }) => {
  const q = new URLSearchParams();
  if (pick.service) q.set('dich-vu', pick.service);
  if (pick.doctor) q.set('bac-si', pick.doctor);
  if (pick.at) q.set('gio', pick.at);
  return `/dat-lich?${q}`;
};
