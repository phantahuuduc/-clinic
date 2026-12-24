import { expect, test, vi } from 'vitest';
import { addDays, dayName, dayOf, dmy, hm, mondayOf, syncClock, today } from './time';

test('luôn dùng ngày giờ Việt Nam dù trình duyệt ở múi giờ khác', () => {
  expect(dayOf('2027-01-03T17:30:00Z')).toBe('2027-01-04');
  expect(hm('2027-01-03T17:30:00Z')).toBe('00:30');
  expect(dmy('2027-01-04')).toBe('04/01/2027');
});

test('theo đồng hồ máy chủ khi máy khách sai giờ', () => {
  vi.useFakeTimers({ now: new Date('2020-01-01T00:00:00Z') });
  syncClock('2027-01-04T02:20:00Z');
  expect(today()).toBe('2027-01-04');
  expect([dayName('2027-01-04'), dayName('2027-01-05'), dayName('2027-01-10')]).toEqual(['Hôm nay', 'Ngày mai', 'Chủ nhật']);
  vi.useRealTimers();
});

test('cộng ngày qua tháng, qua năm; tuần bắt đầu thứ hai', () => {
  expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
  expect(mondayOf('2027-01-10')).toBe('2027-01-04');
  expect(mondayOf('2027-01-04')).toBe('2027-01-04');
});
