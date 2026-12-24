import { expect, test } from 'vitest';
import type { Availability } from '@/api/schema';
import { bookingLink, firstDay, inPeriod, openings } from './slots';

const list: Availability[] = [
  { doctorId: 'a', doctorName: 'An', date: '2027-01-05', price: 1, starts: ['2027-01-05T01:00:00Z'] },
  { doctorId: 'b', doctorName: 'Bình', date: '2027-01-04', price: 2, starts: ['2027-01-04T03:00:00Z', '2027-01-04T07:00:00Z', '2027-01-04T11:00:00Z'] },
];

test('giờ sớm nhất đứng trước, chỉ lấy trong ngày đầu tiên còn trống', () => {
  const all = openings(list);
  expect(all.map((o) => o.doctorId)).toEqual(['b', 'b', 'b', 'a']);
  expect(firstDay(all, 2)).toHaveLength(2);
  expect(firstDay(all, 9)).toHaveLength(3);
  expect(firstDay([], 5)).toEqual([]);
});

test('chia buổi theo giờ Việt Nam', () => {
  expect(inPeriod('2027-01-04T03:00:00Z', '00:00', '12:00')).toBe(true);
  expect(inPeriod('2027-01-04T11:00:00Z', '17:30', '24:00')).toBe(true);
  expect(inPeriod('2027-01-04T07:00:00Z', '17:30', '24:00')).toBe(false);
});

test('liên kết đặt lịch mang theo lựa chọn', () => {
  expect(bookingLink({ service: 's', at: '2027-01-04T03:00:00Z' })).toBe('/dat-lich?dich-vu=s&gio=2027-01-04T03%3A00%3A00Z');
});
