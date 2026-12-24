import { screen } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { appointment, openApp, Refusal, serve } from '@/test/server';

const empty = { items: [], page: 0, size: 50, total: 0 };
const base = { 'GET /desk/queue': [], 'GET /desk/appointments': empty, 'GET /desk/calls': [] };
const found = { appointment, problemCode: null, problem: null, missing: ['identityNo'], debt: 50000, position: null };

test('TD-01, TD-02: quét QR, đối chiếu, hỏi thông tin còn thiếu rồi cấp số', async () => {
  const token = 'q'.repeat(43);
  const api = serve({ ...base, 'GET /desk/lookup': [found], 'POST /desk/appointments/a1/check-in': { label: 'P1-07' } });
  openApp('/quay', 'RECEPTIONIST');
  await user.type(await screen.findByLabelText(/Quét mã QR/), `${token}{Enter}`);
  expect(await screen.findByText('20/05/1990')).toBeVisible();
  expect(api.sent('GET', '/desk/lookup')[0]!.query.get('qr')).toBe(token);
  expect(screen.getByText(/Còn nợ 50.000đ/)).toBeVisible();
  await user.type(screen.getByLabelText('Số định danh'), '079190000001');
  await user.click(screen.getByRole('button', { name: 'Đúng người, cấp số' }));
  expect(await screen.findByText('Đã cấp số P1-07 cho Nguyễn Thu Hà')).toBeVisible();
  expect(api.sent('POST', '/desk/appointments/a1/check-in')[0]!.body).toMatchObject({ identityNo: '079190000001' });
});

test('TD-01: chưa tới giờ tiếp đón thì nói rõ lý do, không cho cấp số', async () => {
  serve({ ...base, 'GET /desk/lookup': [{ ...found, problemCode: 'TOO_EARLY', problem: 'Tiếp đón được từ 09:50.' }] });
  openApp('/quay', 'RECEPTIONIST');
  await user.type(await screen.findByLabelText(/Quét mã QR/), 'ST-ABC234{Enter}');
  expect(await screen.findByText('Tiếp đón được từ 09:50.')).toBeVisible();
  expect(screen.queryByRole('button', { name: /cấp số/ })).toBeNull();
});

test('TD-01: không thấy lịch thì gợi ý nhận như khách vãng lai', async () => {
  serve({ ...base, 'GET /desk/lookup': new Refusal(404, 'NOT_FOUND', 'Không tìm thấy lịch hẹn.') });
  openApp('/quay', 'RECEPTIONIST');
  await user.type(await screen.findByLabelText(/Quét mã QR/), 'ST-KHONG1{Enter}');
  expect(await screen.findByRole('alert')).toHaveTextContent('nhận như khách vãng lai');
});
