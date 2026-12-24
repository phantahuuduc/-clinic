import { screen, waitFor, within } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { openApp, profile, Refusal, serve, ticket } from '@/test/server';

const doctor = { id: 'd1', fullName: 'Lê Minh Châu', title: 'BS.CKI', specialtyId: 'noi', specialtyName: 'Nội tổng quát', bio: null, yearsPractising: 10, services: [{ serviceId: 's1', name: 'Khám nội', price: 200000, durationMin: 20 }], rating: null, reviewCount: 0 };
const slot = '2027-01-05T01:10:00Z';
const base = {
  'GET /doctors': [doctor],
  'GET /availability': [{ doctorId: 'd1', doctorName: 'Lê Minh Châu', date: '2027-01-05', price: 200000, starts: [slot, '2027-01-05T07:00:00Z'] }],
  'GET /me/patients': [profile],
};

async function pickTime() {
  await user.click(await screen.findByRole('button', { name: /Nội tổng quát/ }));
  await user.click(await screen.findByRole('button', { name: /Lê Minh Châu/ }));
  await user.click(await screen.findByRole('button', { name: '08:10' }));
}

test('LH-01: ba bước, gửi đúng giá đã thấy và khóa chống lặp, rồi hiện thẻ có mã', async () => {
  const api = serve({ ...base, 'POST /me/appointments': ticket });
  openApp('/dat-lich', 'PATIENT');
  await pickTime();
  await user.type(screen.getByLabelText(/Lý do khám/), 'Đau đầu');
  await user.click(screen.getByRole('button', { name: 'Đặt lịch' }));
  expect(await screen.findByRole('heading', { name: 'Đã đặt lịch' })).toBeVisible();
  const [sent] = api.sent('POST', '/me/appointments');
  expect(sent!.body).toMatchObject({ patientId: 'p1', serviceId: 's1', doctorId: 'd1', startAt: slot, reason: 'Đau đầu', expectedPrice: 200000 });
  expect(sent!.headers['Idempotency-Key']).toHaveLength(32);
  expect(within(screen.getByRole('complementary', { name: 'Thẻ hẹn' })).getByText('ST-ABC234')).toBeVisible();
});

test('QT-04: giờ vừa có người đặt thì tải lại lịch trống và mời chọn giờ khác', async () => {
  const api = serve({ ...base, 'POST /me/appointments': new Refusal(409, 'SLOT_TAKEN', 'Khung 08:10 vừa có người đặt. Chọn giờ khác.') });
  openApp('/dat-lich', 'PATIENT');
  await pickTime();
  const before = api.sent('GET', '/availability').length;
  await user.click(screen.getByRole('button', { name: 'Đặt lịch' }));
  expect(await screen.findByRole('alert')).toHaveTextContent('Khung 08:10 vừa có người đặt');
  await waitFor(() => expect(api.sent('GET', '/availability').length).toBeGreaterThan(before));
  await user.click(screen.getByRole('button', { name: 'Chọn giờ khác' }));
  expect(await screen.findByRole('button', { name: '14:00' })).toBeVisible();
});

test('khách chưa đăng nhập: đi đăng nhập rồi quay lại đúng lựa chọn cũ', async () => {
  serve(base);
  const router = openApp('/dat-lich');
  await pickTime();
  await user.click(within(screen.getByRole('main')).getByRole('link', { name: 'Đăng nhập' }));
  const next = new URLSearchParams(router.state.location.search).get('tiep')!;
  expect(new URL(next, 'http://x').searchParams.get('gio')).toBe(slot);
  expect(new URL(next, 'http://x').searchParams.get('bac-si')).toBe('d1');
});

test('QT-20: mở từ thư nhắc tái khám thì chọn sẵn bác sĩ, dịch vụ, người khám', async () => {
  const api = serve({ ...base, 'GET /me/follow-ups': [{ id: 'f1', patientId: 'p1', patientName: 'Nguyễn Thu Hà', doctorId: 'd1', doctorName: 'Lê Minh Châu', serviceId: 's1', serviceName: 'Khám nội', suggestedDate: '2027-01-05', note: null }], 'POST /me/appointments': ticket });
  openApp('/dat-lich?tai-kham=f1', 'PATIENT');
  await user.click(await screen.findByRole('button', { name: '14:00' }));
  await user.click(await screen.findByRole('button', { name: 'Đặt lịch' }));
  await screen.findByRole('heading', { name: 'Đã đặt lịch' });
  expect(api.sent('POST', '/me/appointments')[0]!.body).toMatchObject({ followUpId: 'f1', doctorId: 'd1', patientId: 'p1' });
});
