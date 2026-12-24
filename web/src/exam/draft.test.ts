import { expect, test } from 'vitest';
import type { Encounter, Medicine } from '@/api/schema';
import { appointment } from '@/test/server';
import { isFilled, newLine, suggested, toDraft, toNotes, toPrescription } from './draft';

const encounter: Encounter = {
  id: 'e1', status: 'DRAFT', version: 3, appointment: { ...appointment, reason: 'Đau đầu' },
  patient: { id: 'p1', code: 'BN1', fullName: 'Hà', dob: '1990-01-01', age: '36 tuổi', gender: 'FEMALE', allergyStatus: 'NONE', allergies: [], chronicNotes: null, needsWeight: false },
  notes: { vitals: { temperature: 36.5, pulse: 80, systolic: 120, diastolic: 80, spo2: null, respiration: null, heightCm: null }, symptoms: null, examination: null, diagnosis: null, icd10: null, advice: null, followUpDate: null, followUpNote: null },
  weightKg: 12.5, companionName: null, orders: [], files: [], prescriptions: [], addenda: [], completedAt: null, editable: true,
};
const medicine: Medicine = { id: 'm', name: 'X', ingredient: 'x', strength: '1', unit: 'viên', route: 'Uống', hidden: false };

test('đổi qua lại giữa phiếu và bản đang gõ, số thập phân viết kiểu Việt Nam', () => {
  const d = toDraft(encounter);
  expect(d).toMatchObject({ temperature: '36,5', pressure: '120/80', weightKg: '12,5', symptoms: 'Đau đầu' });
  expect(toNotes(d).vitals).toEqual(encounter.notes.vitals);
  expect(toPrescription(d).weightKg).toBe(12.5);
  expect(toNotes({ ...d, pressure: '', temperature: 'abc' }).vitals).toMatchObject({ systolic: null, diastolic: null, temperature: null });
});

test('KB-04: số lượng gợi ý làm tròn lên; dòng thuốc dở dang chưa được lưu', () => {
  const line = { ...newLine(medicine), morning: 0.5, evening: 1, days: 3 };
  expect(suggested(line)).toBe(5);
  expect(isFilled(line)).toBe(true);
  expect(isFilled(newLine(medicine))).toBe(false);
  expect(isFilled({ ...newLine(medicine), instruction: 'Bôi khi ngứa', quantity: 1 })).toBe(true);
  expect(isFilled({ ...newLine(medicine), instruction: 'Bôi khi ngứa' })).toBe(false);
});
