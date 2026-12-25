import { expect, test } from 'vitest';
import { readSearch } from './find';

test('nhận ra QR, mã hẹn, số điện thoại và tên trong cùng một ô', () => {
  expect(readSearch('q'.repeat(43)).kind).toBe('qr');
  expect(readSearch(' PK-ABC234 ').kind).toBe('code');
  expect(readSearch('ST-ABC234').kind).toBe('code');
  expect(readSearch('st-abc234').kind).toBe('code');
  expect(readSearch('0905 550 111').kind).toBe('code');
  expect(readSearch('Nguyễn Thu Hà').kind).toBe('name');
});
