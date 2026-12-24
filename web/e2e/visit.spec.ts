import { expect, test } from '@playwright/test';
import { money, signIn, toast } from './helpers';

test('Một lượt khám trọn vẹn: tiếp đón, khám, chỉ định, kê đơn, thu kết hợp, bệnh nhân xem kết quả và đánh giá, báo cáo khớp', async ({ browser }) => {
  const [desk, doctor, admin, patient] = await Promise.all(['letan', 'bs.diep', 'chu', 'thuha'].map((a) => signIn(browser, a)));

  const netOfWeek = async () => {
    await admin!.goto('/bao-cao');
    await admin!.getByRole('button', { name: '7 ngày' }).click();
    await expect(admin!.locator('[aria-busy=true]')).toHaveCount(0);
    await expect(admin!.getByRole('button', { name: '7 ngày' })).toHaveAttribute('aria-pressed', 'true');
    return money(await admin!.locator('.figs b').first().innerText());
  };
  const before = await netOfWeek();
  expect(before).toBeGreaterThan(0);

  // Quầy: khách đã có hồ sơ, đến không hẹn, khám da liễu.
  await desk!.getByRole('button', { name: 'Nhận khách vãng lai' }).click();
  const dialog = desk!.getByRole('dialog');
  await dialog.getByLabel(/Tên, số điện thoại/).fill('0905550111');
  await dialog.getByRole('button', { name: /Nguyễn Thu Hà/ }).click();
  await dialog.getByLabel('Dịch vụ', { exact: true }).selectOption({ label: 'Khám da liễu, 250.000đ' });
  await dialog.getByLabel('Lý do khám').fill('Nổi mẩn đỏ hai tay');
  await dialog.getByRole('button', { name: 'Cấp số' }).click();
  const chen = dialog.getByRole('button', { name: 'Chèn vào cuối hàng' });
  await expect(chen.or(desk!.locator('.toast.on'))).toBeVisible();
  if (await chen.isVisible()) await chen.click();
  await toast(desk!, /Đã cấp số P4-\d+ cho Nguyễn Thu Hà/);
  const label = (await desk!.locator('.toast').innerText()).match(/P4-\d+/)![0];

  // Bệnh nhân thấy số của mình trên thẻ hẹn.
  await patient!.goto('/lich-hen');
  await expect(patient!.getByRole('complementary', { name: 'Thẻ hẹn' })).toContainText(label);

  // Bác sĩ khám hết người phía trước rồi tới Hà.
  const queue = doctor!.locator('.ql');
  for (let guard = 0; guard < 12; guard++) {
    const name = await doctor!.locator('form legend').first().innerText();
    if (name.startsWith('Nguyễn Thu Hà')) break;
    await doctor!.getByLabel('Chẩn đoán', { exact: true }).fill('Viêm da tiếp xúc');
    await doctor!.getByRole('button', { name: 'Hoàn tất khám' }).click();
    await toast(doctor!, /Đã hoàn tất/);
    await doctor!.getByRole('button', { name: 'Gọi khách tiếp theo' }).click();
    await doctor!.getByRole('button', { name: 'Khách đã vào' }).click();
    await expect(doctor!.locator('form legend').first()).not.toHaveText(name);
  }
  await expect(queue.locator('.q.on')).toContainText('Nguyễn Thu Hà');
  await doctor!.getByLabel('Huyết áp').fill('118/76');
  await doctor!.getByLabel('Chẩn đoán', { exact: true }).fill('Viêm da tiếp xúc dị ứng');
  await doctor!.getByLabel('Chọn dịch vụ thêm').selectOption({ label: 'Soi da, 150.000đ' });
  await doctor!.getByRole('button', { name: 'Chỉ định', exact: true }).click();
  await doctor!.getByRole('button', { name: 'Hoàn tất khám' }).click();
  await expect(doctor!.getByRole('alert').last()).toContainText('chỉ định chưa có kết quả');
  await doctor!.getByLabel('Trạng thái Soi da').selectOption('DONE');
  await doctor!.getByLabel('Thêm thuốc').fill('cetirizin');
  await doctor!.getByRole('button', { name: /Cetirizin 10 mg/ }).click();
  const drug = doctor!.getByRole('group', { name: 'Cetirizin 10 mg' });
  await drug.getByLabel('Tối').fill('1');
  await drug.getByLabel('Số ngày').fill('7');
  await expect(drug.getByLabel(/Tổng/)).toHaveValue('7');
  await doctor!.getByRole('button', { name: 'Hoàn tất khám' }).click();
  await toast(doctor!, 'Đã hoàn tất, phiếu thu đã sang quầy');

  // Thu phí: 250.000 + 150.000, một phần tiền mặt, một phần chuyển khoản.
  await desk!.goto('/thu-phi');
  await desk!.getByLabel(/Mã phiếu, số điện thoại/).fill('0905550111');
  await desk!.locator('.bl .q').filter({ hasText: 'Nguyễn Thu Hà' }).first().click();
  await expect(desk!.locator('.sum b')).toHaveText('400.000đ');
  await desk!.getByRole('button', { name: 'Cả hai' }).click();
  await desk!.getByLabel('Trong đó tiền mặt').fill('100000');
  await desk!.getByLabel('Mã giao dịch ngân hàng').fill(`E2E${Date.now()}`);
  await desk!.getByRole('button', { name: /Ghi nhận đã thu/ }).click();
  await toast(desk!, 'Đã thu đủ');
  await expect(desk!.getByRole('button', { name: 'In biên lai' })).toBeVisible();

  // Bệnh nhân xem kết quả, tải đơn, đánh giá.
  await patient!.goto('/lich-hen');
  await patient!.getByRole('link', { name: 'Kết quả và đơn thuốc' }).first().click();
  await expect(patient!.getByRole('heading', { name: 'Viêm da tiếp xúc dị ứng' })).toBeVisible();
  await expect(patient!.getByText('Tối 1 viên. Dùng 7 ngày.')).toBeVisible();
  await expect(patient!.locator('.sum')).toContainText('Đã trả đủ');
  const pdf = patient!.waitForResponse((r) => r.url().endsWith('/pdf'));
  await patient!.getByRole('button', { name: 'Tải đơn thuốc PDF' }).click();
  expect((await pdf).headers()['content-type']).toContain('application/pdf');
  await patient!.goto('/lich-hen');
  await patient!.getByRole('button', { name: 'Đánh giá' }).first().click();
  await patient!.getByRole('radio', { name: '5 sao' }).check({ force: true });
  await patient!.getByRole('button', { name: 'Gửi đánh giá' }).click();
  await toast(patient!, 'Cảm ơn bạn đã đánh giá');

  // Báo cáo tăng đúng 400.000đ.
  expect(await netOfWeek()).toBe(before + 400_000);
});
