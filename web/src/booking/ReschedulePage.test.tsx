import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { appointment, openApp, serve } from '@/test/server';

const user = userEvent.setup();
const slot = '2027-01-05T03:00:00Z';

test('QT-27b: đổi giờ gửi đúng giá máy chủ báo, dù bảng giá đã tăng sau khi đặt', async () => {
  const ticket = { appointment, qr: 'q', canReschedule: true, canCancel: true, changeBefore: slot, reschedulesLeft: 2, queue: null };
  const api = serve({
    'GET /me/appointments': [ticket], [`GET /me/appointments/${appointment.id}`]: ticket, 'GET /me/follow-ups': [],
    [`GET /me/appointments/${appointment.id}/openings`]: [{ doctorId: appointment.doctorId, doctorName: appointment.doctorName, date: '2027-01-05', price: appointment.price, starts: [slot] }],
    'GET /availability': [{ doctorId: appointment.doctorId, doctorName: appointment.doctorName, date: '2027-01-05', price: 999000, starts: [slot] }],
    [`POST /me/appointments/${appointment.id}/reschedule`]: ticket,
  });
  openApp(`/lich-hen/${appointment.id}/doi-gio`, 'PATIENT');
  await user.click(await screen.findByRole('button', { name: '10:00' }));
  await user.click(screen.getByRole('button', { name: 'Đổi sang giờ này' }));
  await waitFor(() => expect(api.sent('POST', `/me/appointments/${appointment.id}/reschedule`)[0]?.body).toMatchObject({ startAt: slot, expectedPrice: appointment.price }));
});
