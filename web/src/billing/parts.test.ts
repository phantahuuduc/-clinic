import { expect, test } from 'vitest';
import { digits, partsOf } from './parts';

test('QT-17: tách tiền mặt và chuyển khoản, bỏ khoản 0đ', () => {
  expect(partsOf('BOTH', 420000, 200000, ' FT1 ')).toEqual([{ method: 'CASH', amount: 200000, bankRef: null }, { method: 'TRANSFER', amount: 220000, bankRef: 'FT1' }]);
  expect(partsOf('CASH', 100, 0, 'x')).toEqual([{ method: 'CASH', amount: 100, bankRef: null }]);
  expect(partsOf('BOTH', 100, 500, '')).toEqual([{ method: 'CASH', amount: 100, bankRef: null }]);
  expect(partsOf('TRANSFER', 100, 0, '')).toEqual([{ method: 'TRANSFER', amount: 100, bankRef: null }]);
  expect(digits('250.000đ')).toBe(250000);
  expect(digits('')).toBe(0);
});
