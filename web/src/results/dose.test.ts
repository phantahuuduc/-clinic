import { expect, test } from 'vitest';
import type { DrugLine } from '@/api/schema';
import { doseText } from './dose';

const line = { medicineId: '1', name: 'X', ingredient: null, strength: null, unit: 'viên', route: null, morning: 1, noon: 0, afternoon: 0, evening: 0.5, days: 5, quantity: 8, instruction: 'Uống sau ăn.', allergyReason: null } satisfies DrugLine;

test('viết liều dùng đọc được', () => {
  expect(doseText(line)).toBe('Sáng 1 viên, tối 0,5 viên. Uống sau ăn. Dùng 5 ngày.');
  expect(doseText({ ...line, morning: 0, evening: 0, instruction: 'Bôi buổi tối' })).toBe('Bôi buổi tối. Dùng 5 ngày.');
});
