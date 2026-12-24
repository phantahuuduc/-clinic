import { screen, within } from '@testing-library/react';
import user from '@testing-library/user-event';
import { expect, test } from 'vitest';
import type { CashShift, InvoiceDetail } from '@/api/schema';
import { openApp, Refusal, serve } from '@/test/server';

const invoice = {
  id: 'i1', code: 'PT27000001', status: 'ISSUED' as const, appointmentId: 'a1', appointmentCode: 'ST-ABC234', patientId: 'p1', patientName: 'Nguyễn Thu Hà', patientPhone: '0905550111', doctorName: 'Lê Minh Châu',
  serviceName: 'Khám nội', subtotal: 420000, discount: 0, total: 420000, paid: 0, refunded: 0, createdAt: '2027-01-04T01:00:00Z', issuedAt: '2027-01-04T02:00:00Z',
};
const detail: InvoiceDetail = { invoice, lines: [{ name: 'Khám nội', amount: 200000 }, { name: 'Siêu âm bụng', amount: 220000 }], payments: [], requests: [], remaining: 420000, vietQr: '000201', bankAccount: '1', bankHolder: 'ST', otherDebt: 0 };
const shift: CashShift = { id: 's', cashierName: 'Thảo', openedAt: '2027-01-04T00:00:00Z', openingCash: 500000, closedAt: null, cashIn: 0, cashOut: 0, transferIn: 0, transferOut: 0, expectedCash: 500000, countedCash: null, diffReason: null, handoverNote: null, unpaidInvoices: 1 };
const base = {
  'GET /desk/invoices': (c: { query: URLSearchParams }) => ({ items: c.query.get('status') === 'ISSUED' ? [invoice] : [], page: 0, size: 100, total: 1 }),
  'GET /desk/invoices/i1': detail, 'GET /desk/cash-shifts/current': { shift }, 'GET /desk/requests': [],
};

test('QT-17, TP-02: thu kết hợp gửi đúng hai khoản kèm khóa chống lặp; mã giao dịch trùng thì báo tại chỗ', async () => {
  const api = serve({ ...base, 'POST /desk/invoices/i1/payments': new Refusal(409, 'DUPLICATE_REF', 'Mã giao dịch FT1 đã được dùng cho một lần thu khác.') });
  openApp('/thu-phi', 'RECEPTIONIST');
  await user.click(await screen.findByRole('button', { name: 'Cả hai' }));
  const cash = screen.getByLabelText('Trong đó tiền mặt');
  await user.clear(cash);
  await user.type(cash, '200000');
  await user.type(screen.getByLabelText('Mã giao dịch ngân hàng'), 'FT1');
  await user.click(screen.getByRole('button', { name: /Ghi nhận đã thu/ }));
  expect(await screen.findByRole('alert')).toHaveTextContent('đã được dùng');
  const [sent] = api.sent('POST', '/desk/invoices/i1/payments');
  expect(sent!.body).toEqual({ parts: [{ method: 'CASH', amount: 200000, bankRef: null }, { method: 'TRANSFER', amount: 220000, bankRef: 'FT1' }] });
  expect(sent!.headers['Idempotency-Key']).toBeTruthy();
});

test('QT-18: chưa mở ca thì không có ô thu tiền', async () => {
  serve({ ...base, 'GET /desk/cash-shifts/current': { shift: null } });
  openApp('/thu-phi', 'RECEPTIONIST');
  expect(await screen.findByText(/Mở ca thu ngân ở khung bên phải trước khi thu tiền/)).toBeVisible();
  expect(screen.queryByRole('button', { name: /Ghi nhận đã thu/ })).toBeNull();
});

test('TP-04: đóng ca lệch tiền phải giải trình và bàn giao phiếu chưa thu', async () => {
  const api = serve({ ...base, 'POST /desk/cash-shifts/current/close': shift });
  openApp('/thu-phi', 'RECEPTIONIST');
  await user.click(await screen.findByRole('button', { name: 'Đếm tiền và đóng ca' }));
  const dialog = within(screen.getByRole('dialog'));
  expect(dialog.queryByLabelText('Giải trình chênh lệch')).toBeNull();
  await user.type(dialog.getByLabelText('Tiền mặt đếm được'), '450000');
  expect(dialog.getByText('Thiếu 50.000đ')).toBeVisible();
  await user.type(dialog.getByLabelText('Giải trình chênh lệch'), 'Thối nhầm');
  await user.type(dialog.getByLabelText(/Bàn giao 1 phiếu/), 'Phiếu chị Hà');
  await user.click(dialog.getByRole('button', { name: 'Đóng ca' }));
  await screen.findByText('Đã đóng ca thu ngân');
  expect(api.sent('POST', '/desk/cash-shifts/current/close')[0]!.body).toEqual({ countedCash: 450000, diffReason: 'Thối nhầm', handoverNote: 'Phiếu chị Hà' });
});
