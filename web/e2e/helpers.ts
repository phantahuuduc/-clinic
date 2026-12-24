import { type Browser, expect, type Page } from '@playwright/test';

export const PASSWORD = 'SongTu2026';

const open = new Map<string, Page>();

/** Mỗi vai một cửa sổ riêng, như bốn người ngồi bốn máy. Dùng lại cửa sổ đã đăng nhập để không chạm giới hạn đăng nhập mỗi phút. */
export async function signIn(browser: Browser, account: string): Promise<Page> {
  const old = open.get(account);
  if (old && !old.isClosed()) {
    await old.goto('/tai-khoan');
    await old.locator('.logo').click();
    return old;
  }
  const page = await (await browser.newContext()).newPage();
  page.on('pageerror', (e) => { throw e; });
  await page.goto('/dang-nhap');
  await page.getByLabel('Email hoặc số điện thoại').fill(`${account}@songtu.example`);
  await page.getByLabel('Mật khẩu').fill(PASSWORD);
  await page.getByRole('main').getByRole('button', { name: 'Đăng nhập' }).click();
  await expect(page).not.toHaveURL(/dang-nhap/);
  open.set(account, page);
  return page;
}

export const toast = (page: Page, text: string | RegExp) => expect(page.locator('.toast')).toHaveText(text);

/** “1.250.000đ” → 1250000. */
export const money = (text: string) => Number(text.replace(/\D/g, ''));
