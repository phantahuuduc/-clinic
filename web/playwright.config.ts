import { defineConfig, devices } from '@playwright/test';

/** Chạy trên hệ thống thật đã bật DEMO=true. Các kịch bản dùng chung một phòng khám nên chạy lần lượt. */
export default defineConfig({
  testDir: 'e2e',
  workers: 1,
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: process.env.E2E_URL ?? 'http://localhost:5173', locale: 'vi-VN', trace: 'retain-on-failure', screenshot: 'only-on-failure',
    launchOptions: { executablePath: process.env.CHROME_PATH, args: ['--enable-unsafe-swiftshader'] },
  },
  projects: [{ name: 'chrome', use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } } }],
});
