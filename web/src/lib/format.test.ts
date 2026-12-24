import { expect, test } from 'vitest';
import { initials, phone, plain, vnd } from './format';

test('định dạng tiền, số điện thoại, tên', () => {
  expect(vnd(1250000)).toBe('1.250.000đ');
  expect(phone('0905550111')).toBe('0905 550 111');
  expect(phone('02855500126')).toBe('028 5550 0126');
  expect(phone(null)).toBe('');
  expect(plain('Đỗ Thanh Tùng')).toBe('do thanh tung');
  expect(initials('Lê Thị Minh Châu')).toBe('MC');
});
