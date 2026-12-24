import type { PaymentPart } from '@/api/schema';

export type Way = 'CASH' | 'TRANSFER' | 'BOTH';

/** “250.000đ” → 250000. */
export const digits = (text: string) => Number(text.replace(/\D/g, '').slice(0, 12) || 0);

/** Tách một lần thu thành các khoản; phần 0đ thì bỏ. */
export function partsOf(way: Way, amount: number, cash: number, ref: string): PaymentPart[] {
  const inCash = way === 'CASH' ? amount : way === 'TRANSFER' ? 0 : Math.min(cash, amount);
  const parts: PaymentPart[] = [{ method: 'CASH', amount: inCash, bankRef: null }, { method: 'TRANSFER', amount: amount - inCash, bankRef: ref.trim() || null }];
  return parts.filter((p) => p.amount > 0);
}
