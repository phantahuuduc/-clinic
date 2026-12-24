import { screen, waitFor } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { openApp, serve } from '@/test/server';

const money = (net: number) => ({ from: null, name: null, cash: net, transfer: 0, refunded: 0, net });
const visits = { from: null, name: null, total: 0, completed: 0, cancelledByPatient: 0, cancelledByClinic: 0, noShow: 0, walkIn: 0 };

test('QT-A3: đổi khoảng ngày thì số cũ bị làm mờ cho tới khi có số mới', async () => {
  let release = () => {};
  serve({
    'GET /admin/reports/visits': { sum: visits, cancelRate: 0, noShowRate: 0, periods: [], doctors: [] },
    'GET /admin/reports/revenue': async (c: { query: URLSearchParams }) => {
      const week = c.query.get('from') === '2026-12-29';
      if (week) await new Promise<void>((ok) => { release = ok; });
      return { sum: money(week ? 7000 : 30000), discounted: 0, unpaid: 0, periods: [], doctors: [], services: [] };
    },
  });
  openApp('/bao-cao', 'ADMIN');
  const old = await screen.findAllByText('30.000đ');
  await user.click(screen.getByRole('button', { name: '7 ngày' }));
  expect(old[0]!.closest('[aria-busy]')).toHaveAttribute('aria-busy', 'true');
  release();
  await waitFor(() => expect(screen.getAllByText('7.000đ')[0]!.closest('[aria-busy]')).toHaveAttribute('aria-busy', 'false'));
});
