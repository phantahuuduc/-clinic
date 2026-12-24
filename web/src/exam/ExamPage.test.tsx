import { screen, waitFor } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import type { Encounter, QueueEntry } from '@/api/schema';
import { appointment, openApp, Refusal, serve } from '@/test/server';
import { sameDrug } from './PrescriptionEditor';

const entry: QueueEntry = {
  id: 't1', appointmentId: 'a1', label: 'P1-01', number: 1, status: 'IN_ROOM', priorityReason: null, orderAt: '2027-01-04T01:00:00Z', callCount: 1, calledAt: null, weightKg: null, companionName: null, patientId: 'p1', patientName: 'Nguyễn Thu Hà',
  patientDob: '1990-05-20', allergyStatus: 'NONE', doctorId: 'd1', doctorName: 'Lê Minh Châu', serviceName: 'Khám nội', startAt: '2027-01-04T01:00:00Z', checkedInAt: '2027-01-04T00:50:00Z', appointmentStatus: 'IN_PROGRESS', source: 'ONLINE', overbook: false, shiftId: 's',
};
const notes = { vitals: null, symptoms: null, examination: null, diagnosis: null, icd10: null, advice: null, followUpDate: null, followUpNote: null };
const encounter = (version: number, more: Partial<Encounter> = {}): Encounter => ({
  id: 'e1', status: 'DRAFT', version, appointment: { ...appointment, status: 'IN_PROGRESS' },
  patient: { id: 'p1', code: 'BN1', fullName: 'Nguyễn Thu Hà', dob: '1990-05-20', age: '36 tuổi', gender: 'FEMALE', allergyStatus: 'HAS', allergies: [{ label: 'Amoxicillin', reaction: null }], chronicNotes: null, needsWeight: false },
  notes, weightKg: null, companionName: null, orders: [], files: [], prescriptions: [], addenda: [], completedAt: null, editable: true, ...more,
});
const base = { 'GET /doctor/unfinished': [], 'GET /doctor/queue': [entry], 'GET /doctor/appointments/a1/encounter': encounter(1), 'GET /doctor/patients/p1/history': [] };

test('KB-02: tự lưu sau khi ngừng gõ; hoàn tất dùng đúng phiên bản vừa lưu', async () => {
  let version = 1;
  const api = serve({ ...base, 'PUT /doctor/encounters/e1': () => encounter(++version), 'POST /doctor/encounters/e1/complete': encounter(3, { status: 'COMPLETED' }) });
  openApp('/kham', 'DOCTOR');
  await user.type(await screen.findByLabelText('Chẩn đoán'), 'Viêm họng');
  await waitFor(() => expect(api.sent('PUT', '/doctor/encounters/e1')).toHaveLength(1), { timeout: 4000 });
  await user.type(screen.getByLabelText('Lời dặn'), 'Uống nước ấm');
  await user.click(screen.getByRole('button', { name: 'Hoàn tất khám' }));
  await waitFor(() => expect(api.sent('POST', '/doctor/encounters/e1/complete')[0]?.body).toEqual({ version: 3 }));
  expect(api.sent('PUT', '/doctor/encounters/e1').map((c) => (c.body as { version: number }).version)).toEqual([1, 2]);
});

test('KB-02: phiếu bị sửa ở nơi khác thì dừng lưu và mời lấy bản mới', async () => {
  const api = serve({ ...base, 'PUT /doctor/encounters/e1': new Refusal(409, 'STALE', 'Phiếu đã được sửa ở nơi khác.'), 'GET /doctor/encounters/e1': encounter(5, { notes: { ...notes, diagnosis: 'Bản mới' } }) });
  openApp('/kham', 'DOCTOR');
  await user.type(await screen.findByLabelText('Chẩn đoán'), 'Bản cũ');
  await user.click(await screen.findByRole('button', { name: 'Lấy bản mới nhất' }, { timeout: 4000 }));
  await waitFor(() => expect(screen.getByLabelText('Chẩn đoán')).toHaveValue('Bản mới'));
  expect(api.sent('PUT', '/doctor/encounters/e1')).toHaveLength(1);
});

test('QT-15b: trùng dị ứng thì hiện cảnh báo ngay tại dòng thuốc và ô ghi lý do', async () => {
  serve({
    ...base, 'GET /staff/medicines': [{ id: 'm1', name: 'Amoxicillin 500 mg', ingredient: 'Amoxicillin', strength: '500 mg', unit: 'viên', route: 'Uống', hidden: false }],
    'PUT /doctor/encounters/e1/prescription': new Refusal(422, 'ALLERGY', 'x', {}, { hits: [{ index: 0, drug: 'Amoxicillin 500 mg', allergy: 'Amoxicillin' }] }),
  });
  openApp('/kham', 'DOCTOR');
  await user.type(await screen.findByLabelText('Thêm thuốc'), 'amox');
  await user.click(await screen.findByRole('button', { name: /Amoxicillin 500 mg/ }));
  await user.type(screen.getByLabelText('Sáng'), '1');
  expect(await screen.findByText(/trùng dị ứng đã khai/, {}, { timeout: 4000 })).toBeVisible();
  expect(screen.getByLabelText(/Lý do vẫn kê/)).toBeVisible();
});

test('QT-28: phiếu bỏ dở từ hôm trước hiện riêng, mở ra và hoàn tất được', async () => {
  const old = { ...encounter(1), appointment: { ...encounter(1).appointment, id: 'a0', patientName: 'Lý Hữu Phước', startAt: '2027-01-02T02:00:00Z' } };
  const api = serve({
    ...base, 'GET /doctor/queue': [], 'GET /doctor/unfinished': [old.appointment], 'GET /doctor/appointments/a0/encounter': old,
    'PUT /doctor/encounters/e1': encounter(2), 'POST /doctor/encounters/e1/complete': encounter(3, { status: 'COMPLETED' }),
  });
  openApp('/kham', 'DOCTOR');
  await user.click(await screen.findByRole('button', { name: /Lý Hữu Phước/ }));
  await user.type(await screen.findByLabelText('Chẩn đoán'), 'Viêm họng');
  await user.click(screen.getByRole('button', { name: 'Hoàn tất khám' }));
  await waitFor(() => expect(api.sent('POST', '/doctor/encounters/e1/complete')).toHaveLength(1));
});

test('QT-29b: hai thuốc cùng hoạt chất thì nhắc kiểm tra tổng liều', () => {
  expect(sameDrug('Paracetamol', 'Paracetamol, Caffeine')).toBe(true);
  expect(sameDrug('Paracetamol', 'Ibuprofen')).toBe(false);
  expect(sameDrug('Paracetamol', null)).toBe(false);
});
