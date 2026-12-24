import { expect, type Page, test } from '@playwright/test';
import { signIn } from './helpers';

const PAGES = {
  thuha: ['/', '/bac-si', '/dat-lich', '/lich-hen', '/ho-so', '/tai-khoan'],
  letan: ['/quay', '/lich-kham', '/dat-ho', '/thu-phi'],
  'bs.vinh': ['/kham', '/ca-truc', '/luot-kham'],
  chu: ['/bao-cao', '/duyet', '/ca-truc', '/danh-muc', '/nhan-su', '/quy-dinh', '/nhat-ky'],
};

const overflow = (page: Page) => page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);

test('Không trang nào cuộn ngang trên điện thoại rộng 360 điểm ảnh', async ({ browser }) => {
  test.setTimeout(120_000);
  const wide: string[] = [];
  for (const [account, pages] of Object.entries(PAGES)) {
    const page = await signIn(browser, account);
    await page.setViewportSize({ width: 360, height: 740 });
    for (const path of pages) {
      await page.goto(path);
      await expect(page.locator('h1').first()).toBeVisible();
      await expect(page.locator('.loading')).toHaveCount(0);
      const extra = await overflow(page);
      if (extra > 0) wide.push(`${path} thừa ${extra}px`);
    }
    await page.setViewportSize({ width: 1440, height: 900 });
  }
  expect(wide).toEqual([]);
});
