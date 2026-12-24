import type { AppointmentStatus, Gender, InvoiceStatus, OrderStatus, PriorityReason, Relation, TicketStatus } from '@/api/schema';

export const vnd = (amount: number) => `${amount.toLocaleString('vi-VN')}đ`;

/** 0905550111 → 0905 550 111; số bàn 02855500126 → 028 5550 0126. */
export function phone(raw: string | null | undefined) {
  if (!raw) return '';
  if (/^02\d{9}$/.test(raw)) return `${raw.slice(0, 3)} ${raw.slice(3, 7)} ${raw.slice(7)}`;
  return /^0\d{9}$/.test(raw) ? `${raw.slice(0, 4)} ${raw.slice(4, 7)} ${raw.slice(7)}` : raw;
}

export const plain = (text: string) =>
  text.normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase();

export const initials = (name: string) => name.trim().split(/\s+/).slice(-2).map((w) => w[0]).join('').toUpperCase();

export const APPOINTMENT: Record<AppointmentStatus, string> = {
  PENDING: 'Chờ xác nhận', CONFIRMED: 'Đã xác nhận', CHECKED_IN: 'Đã tiếp đón', IN_PROGRESS: 'Đang khám',
  COMPLETED: 'Hoàn tất', CANCELLED: 'Đã hủy', NO_SHOW: 'Vắng mặt',
};

export const TICKET: Record<TicketStatus, string> = {
  WAITING: 'Đang chờ', CALLED: 'Đang gọi', IN_ROOM: 'Đang khám', WAITING_RESULT: 'Chờ kết quả', SKIPPED: 'Đã bỏ qua', DONE: 'Đã xong', CANCELLED: 'Đã hủy',
};

export const INVOICE: Record<InvoiceStatus, string> = { DRAFT: 'Đang khám', ISSUED: 'Chưa thu', PARTIAL: 'Còn nợ', PAID: 'Đã thu', VOID: 'Đã hủy' };

export const ORDER: Record<OrderStatus, string> = { ORDERED: 'Đang chờ làm', DONE: 'Đã có kết quả', RESULT_LATER: 'Đã làm, kết quả gửi sau', NOT_DONE: 'Không làm' };

export const RELATION: Record<Relation, string> = { SELF: 'bản thân', CHILD: 'con', SPOUSE: 'vợ hoặc chồng', PARENT: 'cha hoặc mẹ', OTHER: 'người thân' };

export const GENDER: Record<Gender, string> = { FEMALE: 'Nữ', MALE: 'Nam', OTHER: 'Khác' };

export const PRIORITY: Record<PriorityReason, string> = {
  EMERGENCY: 'Cấp cứu', UNDER_6: 'Trẻ dưới 6 tuổi', PREGNANT: 'Phụ nữ có thai', SEVERE_DISABILITY: 'Khuyết tật nặng', OVER_75: 'Từ 75 tuổi',
};
