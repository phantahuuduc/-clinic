import { screen } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { safeNext } from '@/layout/Guard';
import { openApp, Refusal, serve } from '@/test/server';

const signIn = async () => {
  await user.type(await screen.findByLabelText('Email hoặc số điện thoại'), 'ha@khach.test');
  await user.type(screen.getByLabelText('Mật khẩu'), 'matkhau1');
  await user.click(screen.getByRole('button', { name: 'Đăng nhập' }));
};
const opened = { accessToken: 't', expiresAt: '', me: { id: 'u1', fullName: 'Nguyễn Thu Hà', email: null, phone: null, role: 'PATIENT' } };

test('TK-02: chưa đăng nhập thì được dẫn tới trang đăng nhập, xong quay lại trang đang mở', async () => {
  serve({ 'POST /auth/login': opened, 'GET /me/patients': [] });
  const router = openApp('/ho-so');
  await signIn();
  expect(await screen.findByRole('heading', { name: 'Hồ sơ gia đình' })).toBeVisible();
  expect(router.state.location.pathname).toBe('/ho-so');
});

test('TK-02: sai mật khẩu hiện đúng câu của máy chủ', async () => {
  serve({ 'POST /auth/login': new Refusal(401, 'BAD_CREDENTIALS', 'Email, số điện thoại hoặc mật khẩu không đúng.') });
  openApp('/dang-nhap');
  await signIn();
  expect(await screen.findByRole('alert')).toHaveTextContent('mật khẩu không đúng');
});

test('TK-01: đăng ký, lỗi hiện cạnh từng ô, rồi nhập mã xác minh', async () => {
  let first = true;
  const api = serve({
    'POST /auth/register': () => { if (first) { first = false; return new Refusal(422, 'INVALID', 'Kiểm tra lại các ô được đánh dấu.', { password: 'Mật khẩu cần 8 đến 72 ký tự, có cả chữ và số.' }); } return null; },
    'POST /auth/verify': opened,
  });
  openApp('/dang-ky');
  await user.type(await screen.findByLabelText('Họ và tên'), 'Nguyễn Thu Hà');
  await user.type(screen.getByLabelText('Ngày sinh'), '1990-05-20');
  expect(screen.queryByRole('button', { pressed: true })).toBeNull(); // giới tính không được chọn sẵn
  await user.click(screen.getByRole('button', { name: 'Nữ' }));
  await user.type(screen.getByLabelText('Số điện thoại'), '0905550118');
  await user.type(screen.getByLabelText(/Email nhận mã/), 'ha@khach.test');
  await user.type(screen.getByLabelText('Mật khẩu'), 'ngan');
  await user.click(screen.getByRole('checkbox'));
  await user.click(screen.getByRole('button', { name: 'Gửi mã xác minh' }));
  expect(await screen.findByText(/Mật khẩu cần 8 đến 72 ký tự/)).toBeVisible();
  expect(screen.getByLabelText('Mật khẩu')).toHaveAttribute('aria-invalid', 'true');
  await user.click(screen.getByRole('button', { name: 'Gửi mã xác minh' }));
  await user.type(await screen.findByLabelText('Mã xác minh'), '12a3456');
  await user.click(screen.getByRole('button', { name: 'Xác minh và đăng nhập' }));
  expect(await screen.findByText('Bệnh nhân')).toBeVisible();
  expect(api.sent('POST', '/auth/verify')[0]!.body).toEqual({ email: 'ha@khach.test', otp: '123456' });
});

test('không cho chuyển hướng ra trang ngoài sau khi đăng nhập', () => {
  expect(safeNext('/lich-hen?the=1', '/')).toBe('/lich-hen?the=1');
  for (const bad of ['//la.example', 'https://la.example', '/\\la.example', 'javascript:alert(1)', null]) expect(safeNext(bad, '/')).toBe('/');
});
