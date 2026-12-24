import { screen, waitFor } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import type { Ticket } from '@/api/schema';
import { appointment, openApp, serve, ticket } from '@/test/server';

const done: Ticket = { ...ticket, qr: null, canCancel: false, canReschedule: false, appointment: { ...appointment, id: 'a0', status: 'COMPLETED', startAt: '2027-01-02T01:10:00Z' } };

test('LH-04: hủy lịch gửi lý do rồi tải lại danh sách', async () => {
  let tickets = [ticket];
  const api = serve({ 'GET /me/appointments': () => tickets, 'GET /me/follow-ups': [], 'POST /me/appointments/a1/cancel': () => { tickets = []; return ticket; } });
  openApp('/lich-hen', 'PATIENT');
  await user.click(await screen.findByRole('button', { name: 'Hủy lịch' }));
  await user.selectOptions(screen.getByLabelText('Lý do'), 'Đã khỏi bệnh');
  await user.click(screen.getByRole('button', { name: 'Hủy lịch này' }));
  expect(await screen.findByText('Chưa có lịch nào sắp tới.')).toBeVisible();
  expect(api.sent('POST', '/me/appointments/a1/cancel')[0]!.body).toEqual({ reason: 'Đã khỏi bệnh' });
});

test('sát giờ khám thì không còn nút đổi, hủy mà chỉ cách gọi phòng khám', async () => {
  serve({ 'GET /me/appointments': [{ ...ticket, canCancel: false, canReschedule: false }], 'GET /me/follow-ups': [] });
  openApp('/lich-hen', 'PATIENT');
  expect(await screen.findByText(/gọi 028 5550 0126 để đổi hoặc hủy/)).toBeVisible();
  expect(screen.queryByRole('button', { name: 'Hủy lịch' })).toBeNull();
  expect(screen.queryByRole('link', { name: 'Đổi giờ' })).toBeNull();
});

test('LH-05: đã tiếp đón thì thẻ hiện số thứ tự và số người còn trước', async () => {
  serve({ 'GET /me/appointments': [{ ...ticket, appointment: { ...appointment, status: 'CHECKED_IN', startAt: '2027-01-04T02:30:00Z', delayMin: 15 }, queue: { label: 'P1-04', status: 'WAITING', ahead: 2, delayMin: 15 } }], 'GET /me/follow-ups': [] });
  openApp('/lich-hen', 'PATIENT');
  expect(await screen.findByText('P1-04')).toBeVisible();
  expect(screen.getByText('Còn 2 người trước bạn')).toBeVisible();
  expect(screen.getByText('Bác sĩ đang trễ khoảng 15 phút')).toBeVisible();
});

test('DG-01: đánh giá ca đã khám', async () => {
  const api = serve({
    'GET /me/appointments': [done], 'GET /me/follow-ups': [], 'GET /me/patients/p1/timeline': [{ encounterId: 'e1', appointmentId: 'a0', at: '2027-01-02T01:10:00Z', doctorName: 'x', serviceName: 'x', diagnosis: 'x', prescriptionId: null, fileCount: 0 }],
    'GET /me/appointments/a0/review': { stars: null, comment: null, open: true, closesAt: '2027-02-01T00:00:00Z' }, 'PUT /me/appointments/a0/review': { stars: 4, comment: null, open: true, closesAt: '' },
  });
  openApp('/lich-hen', 'PATIENT');
  expect(await screen.findByRole('link', { name: 'Kết quả và đơn thuốc' })).toHaveAttribute('href', '/ket-qua/e1');
  await user.click(await screen.findByRole('button', { name: 'Đánh giá' }));
  expect(screen.getByRole('button', { name: 'Gửi đánh giá' })).toBeDisabled();
  await user.click(screen.getByRole('radio', { name: '4 sao' }));
  await user.click(screen.getByRole('button', { name: 'Gửi đánh giá' }));
  await waitFor(() => expect(api.sent('PUT', '/me/appointments/a0/review')[0]?.body).toEqual({ stars: 4, comment: null }));
});
