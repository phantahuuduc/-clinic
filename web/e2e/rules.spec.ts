import { expect, test } from '@playwright/test';
import { signIn, toast } from './helpers';

test('Khách đặt lịch khi chưa đăng nhập, đăng nhập xong giữ nguyên lựa chọn; đổi giờ rồi hủy', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Đặt lịch khám, chọn đúng giờ bạn rảnh');
  await page.goto('/dat-lich');
  await page.getByRole('button', { name: /^Nội tổng quát/ }).click();
  await page.getByRole('button', { name: /Lê Thị Minh Châu/ }).click();
  await page.locator('.days button:enabled').nth(3).click();
  await page.locator('.times .tm').nth(2).click();
  await page.getByRole('main').getByRole('link', { name: 'Đăng nhập' }).click();
  await page.getByLabel('Email hoặc số điện thoại').fill('khach40@songtu.example');
  await page.getByLabel('Mật khẩu').fill('SongTu2026');
  await page.getByRole('main').getByRole('button', { name: 'Đăng nhập' }).click();
  await page.getByRole('button', { name: /bản thân/ }).click();
  await page.getByRole('button', { name: 'Đặt lịch', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Đã đặt lịch' })).toBeVisible();
  const code = (await page.locator('.tk .lt span').last().innerText()).trim();
  await expect(page.locator('.tk .qr svg')).toBeVisible();

  await page.goto('/lich-hen');
  const row = page.locator('.al').filter({ hasText: 'Lê Thị Minh Châu' }).filter({ has: page.getByRole('link', { name: 'Đổi giờ' }) }).first();
  await row.getByRole('link', { name: 'Đổi giờ' }).click();
  await expect(page.getByText(code)).toBeVisible();
  await page.locator('.days button:enabled').nth(4).click();
  await page.locator('.times .tm').first().click();
  await page.getByRole('button', { name: 'Đổi sang giờ này' }).click();
  await toast(page, 'Đã đổi giờ khám');
  await row.getByRole('button', { name: 'Hủy lịch' }).click();
  await page.getByRole('button', { name: 'Hủy lịch này' }).click();
  await toast(page, /Đã hủy lịch/);
});

test('Trùng dị ứng: chặn kê đơn cho đến khi bác sĩ ghi lý do', async ({ browser }) => {
  const doctor = await signIn(browser, 'bs.an');
  await expect(doctor.locator('form legend').first()).toBeVisible();
  await doctor.getByRole('button', { name: 'Cập nhật dị ứng, bệnh nền' }).click();
  await doctor.getByRole('button', { name: 'Có dị ứng', exact: true }).click();
  await doctor.getByLabel('Thuốc hoặc hoạt chất').first().fill('Amoxicillin');
  await doctor.getByRole('button', { name: 'Lưu', exact: true }).click();
  await expect(doctor.locator('.ctx .alg')).toContainText('Amoxicillin');
  await doctor.getByLabel('Thêm thuốc').fill('amoxi');
  await doctor.getByRole('button', { name: /Amoxicillin 500 mg/ }).click();
  const drug = doctor.getByRole('group', { name: 'Amoxicillin 500 mg' });
  await drug.getByLabel('Sáng').fill('1');
  await expect(drug.getByText(/trùng dị ứng đã khai/)).toBeVisible();
  await doctor.getByLabel('Chẩn đoán', { exact: true }).fill('Viêm tai giữa');
  await doctor.getByRole('button', { name: 'Hoàn tất khám' }).click();
  await expect(drug.getByText(/trùng dị ứng đã khai/)).toBeVisible();
  await drug.getByRole('button', { name: 'Bỏ Amoxicillin 500 mg' }).click();
  await doctor.getByLabel('Cân nặng (kg)').fill('14');
  await doctor.getByRole('button', { name: 'Hoàn tất khám' }).click();
  await toast(doctor, /Đã hoàn tất/);
});

test('Giảm giá phải được chủ phòng khám duyệt; đóng ca lệch tiền phải giải trình', async ({ browser }) => {
  const [desk, admin] = await Promise.all([signIn(browser, 'letan'), signIn(browser, 'chu')]);
  await admin!.goto('/duyet');
  await admin!.getByRole('button', { name: 'Duyệt', exact: true }).first().click();
  await toast(admin!, 'Đã duyệt');
  await desk!.goto('/thu-phi');
  await expect(desk!.getByText('Tiền mặt phải có')).toBeVisible();
  await desk!.getByRole('button', { name: 'Đếm tiền và đóng ca' }).click();
  const dialog = desk!.getByRole('dialog');
  await dialog.getByLabel('Tiền mặt đếm được').fill('1000');
  await expect(dialog.getByText(/^Thiếu/)).toBeVisible();
  await expect(dialog.getByLabel('Giải trình chênh lệch')).toBeVisible();
  await dialog.getByRole('button', { name: 'Đóng', exact: true }).click();
});

test('Bác sĩ nghỉ đột xuất: khóa giờ trống, chuyển lịch rồi mới đóng được ca', async ({ browser }) => {
  const admin = await signIn(browser, 'chu');
  await admin.goto('/ca-truc');
  await admin.getByRole('button', { name: 'Tuần sau' }).click();
  const row = admin.locator('.wk tbody tr').filter({ hasText: 'Đỗ Thanh Tùng' });
  await row.locator('.sh').filter({ hasText: 'khung đã đặt' }).first().click();
  await admin.getByRole('button', { name: 'Cho nghỉ hoặc rút ngắn ca' }).click();
  await admin.getByLabel(/Lý do/).fill('Bác sĩ ốm');
  await admin.getByRole('button', { name: 'Khóa giờ trống' }).click();
  await admin.getByRole('button', { name: 'Hủy và báo khách' }).first().click();
  await admin.getByRole('button', { name: 'Hủy lịch', exact: true }).click();
  await expect(admin.getByText('Đã xử lý xong mọi lịch.')).toBeVisible();
  await admin.getByRole('button', { name: 'Đóng ca' }).click();
  await toast(admin, 'Đã đóng ca');
});

test('Mỗi vai trò chỉ vào được khu của mình', async ({ browser, page }) => {
  await page.goto('/nhat-ky');
  await expect(page).toHaveURL(/dang-nhap/);
  const patient = await signIn(browser, 'khach02');
  await patient.goto('/thu-phi');
  await expect(patient).toHaveURL(/\/$/);
  const doctor = await signIn(browser, 'bs.tung');
  await doctor.goto('/bao-cao');
  await expect(doctor).toHaveURL(/\/kham$/);
});
