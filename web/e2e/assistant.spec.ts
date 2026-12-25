import { expect, test } from '@playwright/test';
import { signIn } from './helpers';

/** CI không có khóa Gemini nên đây là đường của bộ quy tắc; đường AI được kiểm thử với máy chủ giả ở tầng máy chủ. */
test('Kể triệu chứng cho trợ lý, bấm một giờ trống là sang bước xác nhận đặt lịch', async ({ browser }) => {
  const page = await signIn(browser, 'thuha');
  await page.getByRole('button', { name: 'Hỏi trợ lý' }).click();
  const box = page.getByLabel('Câu hỏi của bạn');
  await box.fill('Tuần sau tôi muốn khám, hay bị ù tai');
  await box.press('Enter');
  const chat = page.getByRole('dialog', { name: 'Trợ lý phòng khám' });
  await expect(chat.getByText(/nên khám Tai Mũi Họng/)).toBeVisible();
  const time = chat.locator('.tm').first();
  const label = await time.innerText();
  await time.click();
  await expect(page).toHaveURL(/\/dat-lich\?.*gio=/);
  await expect(page.locator('.sumry .big')).toHaveText(label);
  await box.fill('mẹ tôi khó thở');
  await box.press('Enter');
  await expect(chat.getByRole('link', { name: 'Gọi 115' })).toHaveAttribute('href', 'tel:115');
  await page.keyboard.press('Escape');
  await expect(chat).toBeHidden();
});
