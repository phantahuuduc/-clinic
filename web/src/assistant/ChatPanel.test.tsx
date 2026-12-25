import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, expect, test } from 'vitest';
import type { Reply } from '@/api/schema';
import { session } from '@/api/session';
import { openApp, Refusal, serve } from '@/test/server';
import { restart } from './talk';

const user = userEvent.setup();
const reply = (more: Partial<Reply> = {}): Reply => ({ text: 'Bé nên khám khoa Nhi.', cards: [], suggestions: [], source: 'AI', ...more });

beforeEach(restart);

async function openChat() {
  await user.click(await screen.findByRole('button', { name: 'Hỏi trợ lý' }));
  return screen.findByLabelText('Câu hỏi của bạn');
}

test('TL-01: hỏi bằng Enter, thẻ giờ trống dẫn tới bước đặt lịch với lựa chọn sẵn', async () => {
  const link = '/dat-lich?dich-vu=s1&bac-si=d1&gio=2027-01-05T03:00:00Z';
  const api = serve({
    'POST /assistant/chat': reply({ cards: [{ kind: 'OPENINGS', title: 'Giờ còn trống', items: [{ title: 'BS.CKI Lê Minh Châu', note: 'Thứ ba', link: '/bac-si/d1', chips: [{ label: '10:00', link }] }] }], suggestions: ['Cần mang theo gì?'] }),
    'GET /doctors': [],
  });
  openApp('/bac-si');
  await user.type(await openChat(), 'Bé nhà mình sốt{Enter}');
  expect(await screen.findByRole('link', { name: '10:00' })).toHaveAttribute('href', link);
  expect(api.sent('POST', '/assistant/chat')[0]!.body).toEqual({ messages: [{ mine: true, text: 'Bé nhà mình sốt' }] });
  await user.click(screen.getByRole('button', { name: 'Cần mang theo gì?' }));
  await waitFor(() => expect(api.sent('POST', '/assistant/chat')).toHaveLength(2));
  expect((api.sent('POST', '/assistant/chat')[1]!.body as { messages: unknown[] }).messages).toHaveLength(3);
});

test('TL-03: hướng dẫn cấp cứu có nút gọi 115', async () => {
  serve({ 'GET /doctors': [], 'POST /assistant/chat': reply({ source: 'SAFETY', cards: [{ kind: 'EMERGENCY', title: 'Gọi cấp cứu ngay', items: [{ title: 'Gọi 115', note: null, link: 'tel:115', chips: [] }] }] }) });
  openApp('/bac-si');
  await user.type(await openChat(), 'khó thở{Enter}');
  expect(await screen.findByRole('link', { name: 'Gọi 115' })).toHaveAttribute('href', 'tel:115');
});

test('TL-05: gửi hỏng thì báo và gửi lại được, không lặp câu hỏi', async () => {
  let first = true;
  const api = serve({ 'GET /doctors': [], 'POST /assistant/chat': () => { if (first) { first = false; return new Refusal(429, 'RATE_LIMITED', 'Bạn thao tác quá nhanh.'); } return reply(); } });
  openApp('/bac-si');
  await user.type(await openChat(), 'Bảng giá{Enter}');
  await user.click(await screen.findByRole('button', { name: 'Gửi lại' }));
  expect(await screen.findByText('Bé nên khám khoa Nhi.')).toBeVisible();
  expect(api.sent('POST', '/assistant/chat')[1]!.body).toEqual({ messages: [{ mine: true, text: 'Bảng giá' }] });
});

test('TL-02: đăng nhập hoặc đăng xuất thì cuộc trò chuyện cũ bị xóa; Esc đóng và trả con trỏ về nút mở', async () => {
  serve({ 'GET /doctors': [], 'POST /assistant/chat': reply() });
  openApp('/bac-si');
  await user.type(await openChat(), 'Tôi bị đau dạ dày{Enter}');
  await screen.findByText('Bé nên khám khoa Nhi.');
  act(() => session.open({ accessToken: 't', expiresAt: '', me: { id: 'u9', fullName: 'Người khác', email: null, phone: null, role: 'PATIENT' } }));
  await waitFor(() => expect(screen.queryByText('Tôi bị đau dạ dày')).toBeNull());
  await user.keyboard('{Escape}');
  await waitFor(() => expect(screen.getByRole('button', { name: 'Hỏi trợ lý' })).toHaveFocus());
});
