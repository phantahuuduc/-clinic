import { beforeEach, expect, test, vi } from 'vitest';
import { ApiError, refresh, send } from './http';
import { session } from './session';

const me = { id: '1', fullName: 'Nguyễn Thu Hà', email: null, phone: null, role: 'PATIENT' as const };
const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { 'content-type': 'application/json' } });
const calls = () => vi.mocked(fetch).mock.calls.map(([url, init]) => `${init?.method} ${String(url)}`);

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn());
  session.open({ accessToken: 'cu', expiresAt: '', me });
});

test('gửi token, khóa chống lặp và bỏ tham số trống', async () => {
  vi.mocked(fetch).mockResolvedValue(json(200, { ok: 1 }));
  await send('POST', '/desk/x', { body: { a: 1 }, key: 'k1', query: { q: 'thu hà', page: 0, status: null, from: '' } });
  const [url, init] = vi.mocked(fetch).mock.calls[0]!;
  expect(url).toBe('/api/v1/desk/x?q=thu+h%C3%A0&page=0');
  expect(init?.headers).toMatchObject({ Authorization: 'Bearer cu', 'Idempotency-Key': 'k1' });
});

test('token hết hạn thì làm mới một lần cho mọi yêu cầu đang chờ rồi gửi lại', async () => {
  vi.mocked(fetch).mockImplementation(async (url, init) => {
    if (String(url).endsWith('/auth/refresh')) return json(200, { accessToken: 'moi', expiresAt: '', me });
    return (init?.headers as Record<string, string>).Authorization === 'Bearer moi' ? json(200, { ok: true }) : json(401, { code: 'SESSION_EXPIRED', message: '' });
  });
  await Promise.all([send('GET', '/me/a'), send('GET', '/me/b')]);
  expect(calls().filter((c) => c.includes('refresh'))).toHaveLength(1);
});

test('không làm mới được thì đóng phiên', async () => {
  vi.mocked(fetch).mockImplementation(async () => json(401, { code: 'SESSION_EXPIRED', message: 'Phiên đăng nhập đã hết hạn.' }));
  await expect(send('GET', '/me/a')).rejects.toMatchObject({ code: 'SESSION_EXPIRED' });
  expect(session.get().status).toBe('guest');
});

test('mất mạng lúc làm mới thì vẫn giữ phiên', async () => {
  vi.mocked(fetch).mockRejectedValue(new TypeError('network'));
  expect(await refresh()).toBe(false);
  expect(session.get().status).toBe('signedIn');
});

test('lỗi nghiệp vụ giữ nguyên mã, lỗi theo trường và dữ liệu kèm', async () => {
  vi.mocked(fetch).mockResolvedValue(json(409, { code: 'OVERPAID', message: 'Chỉ còn phải thu 10.000đ.', fields: { amount: 'x' }, data: { remaining: 10000 } }));
  const e = await send('POST', '/desk/x').catch((x: unknown) => x);
  expect(e).toBeInstanceOf(ApiError);
  expect(e).toMatchObject({ status: 409, code: 'OVERPAID', fields: { amount: 'x' }, data: { remaining: 10000 } });
});

test('sai mật khẩu không kích hoạt làm mới phiên', async () => {
  vi.mocked(fetch).mockResolvedValue(json(401, { code: 'BAD_CREDENTIALS', message: '' }));
  await expect(send('POST', '/auth/login', { body: {} })).rejects.toMatchObject({ code: 'BAD_CREDENTIALS' });
  expect(calls()).toHaveLength(1);
});
