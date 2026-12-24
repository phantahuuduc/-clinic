import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { expect, test } from 'vitest';
import { ACTIONS, detailText } from './actions';

test('viết chi tiết nhật ký dễ đọc, bỏ mã nội bộ', () => {
  expect(detailText('{"amount":200000,"reason":"Khách quen"}')).toBe('Số tiền 200.000đ, lý do Khách quen');
  expect(detailText('{"fileId":"078N6GK121WRW","from":"078N6GK121WRW"}')).toBe('');
  expect(detailText('{"from":"2026-12-28T06:30:00Z"}')).toBe('Từ 13:30, 28/12/2026');
  expect(detailText(null)).toBe('');
});

test('QT-A4: mọi việc máy chủ ghi nhật ký đều có tên tiếng Việt', () => {
  const files = (dir: string): string[] => readdirSync(dir).flatMap((f) => (statSync(join(dir, f)).isDirectory() ? files(join(dir, f)) : [join(dir, f)]));
  const source = files('../server/application/src/main').map((f) => readFileSync(f, 'utf8')).join('\n');
  const written = [...source.matchAll(/audit\.record\([^;]*;/g)].flatMap((m) => [...m[0].matchAll(/"([A-Z][A-Z_]{4,})"/g)].map((x) => x[1]!));
  expect(written.length).toBeGreaterThan(30);
  expect([...new Set(written)].filter((a) => !ACTIONS[a])).toEqual([]);
});
