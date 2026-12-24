import { vnd } from '@/lib/format';
import { full } from '@/lib/time';

/** Tên việc trong nhật ký, viết cho người đọc. */
export const ACTIONS: Record<string, string> = {
  APPOINTMENT_CANCELLED: 'Hủy lịch hẹn', PATIENT_CREATED: 'Tạo hồ sơ', PATIENT_UPDATED: 'Sửa hồ sơ', PATIENT_HIDDEN: 'Ẩn hồ sơ', PATIENT_LINKED: 'Gắn hồ sơ vào tài khoản', PATIENT_MEDICAL_UPDATED: 'Sửa dị ứng, bệnh nền',
  PATIENT_TRANSFERRED: 'Chuyển khách sang bác sĩ khác', PRIORITY_SET: 'Đánh dấu ưu tiên', PRIORITY_REMOVED: 'Bỏ ưu tiên', SHIFT_DELAYED: 'Báo bác sĩ trễ',
  ENCOUNTER_COMPLETED: 'Hoàn tất khám', ADDENDUM_ADDED: 'Bổ sung phiếu khám', ALLERGY_OVERRIDDEN: 'Kê thuốc trùng dị ứng', PRESCRIPTION_REPLACED: 'Thay đơn thuốc', PRESCRIPTION_PRINTED: 'In đơn thuốc', FILE_ADDED: 'Thêm tệp kết quả', BREAK_GLASS: 'Mở bệnh án khẩn cấp',
  CASH_SHIFT_OPENED: 'Mở ca thu ngân', CASH_SHIFT_CLOSED: 'Đóng ca thu ngân', PAYMENT_TAKEN: 'Thu tiền', DISCOUNT_REQUESTED: 'Xin giảm giá', DISCOUNT_APPROVED: 'Duyệt giảm giá', DISCOUNT_REJECTED: 'Từ chối giảm giá',
  REFUND_REQUESTED: 'Xin hoàn tiền', REFUND_APPROVED: 'Duyệt hoàn tiền', REFUND_REJECTED: 'Từ chối hoàn tiền', REFUND_PAID: 'Chi tiền hoàn',
  SHIFTS_DRAFTED: 'Đăng ký ca trực', SHIFTS_PUBLISHED: 'Công bố ca trực', SHIFT_CANCEL_STARTED: 'Cho nghỉ ca trực', SHIFT_CANCELLED: 'Đóng ca đã nghỉ', SHIFT_TRIMMED: 'Rút ngắn ca trực', HOLIDAY_ADDED: 'Thêm ngày nghỉ', HOLIDAY_REMOVED: 'Bỏ ngày nghỉ',
  CATALOG_SAVED: 'Sửa danh mục', SERVICE_PRICE_CHANGED: 'Đổi giá dịch vụ', SETTINGS_CHANGED: 'Đổi quy định', STAFF_CREATED: 'Thêm nhân viên', STAFF_UPDATED: 'Sửa nhân viên', STAFF_DISABLED: 'Khóa nhân viên', STAFF_ENABLED: 'Mở lại nhân viên',
  REVIEW_HIDDEN: 'Ẩn đánh giá', REVIEW_SHOWN: 'Hiện lại đánh giá', USER_REGISTERED: 'Đăng ký tài khoản', PASSWORD_CHANGED: 'Đổi mật khẩu', PASSWORD_RESET: 'Đặt lại mật khẩu', LOGIN_LOCKED: 'Khóa tạm vì sai mật khẩu',
  REFRESH_REUSED: 'Phát hiện phiên bị dùng lại', FIRST_ADMIN_CREATED: 'Tạo chủ phòng khám đầu tiên',
};

const FIELDS: Record<string, string> = {
  amount: 'Số tiền', reason: 'Lý do', openingCash: 'Tiền đầu ca', expected: 'Phải có', counted: 'Đếm được', from: 'Từ', to: 'Thành', code: 'Mã', minutes: 'Phút', count: 'Số lượng', name: 'Tên', by: 'Bên hủy', drug: 'Thuốc',
};
const MONEY = new Set(['amount', 'openingCash', 'expected', 'counted']);
const isId = (v: unknown) => typeof v === 'string' && /^[0-9A-Z]{13}$/.test(v);

/** Chi tiết dạng JSON → “Số tiền 200.000đ, lý do …”. Mã nội bộ thì bỏ. */
export function detailText(detail: string | null): string {
  if (!detail) return '';
  try {
    const parts = Object.entries(JSON.parse(detail) as Record<string, unknown>)
      .filter(([k, v]) => FIELDS[k] && !isId(v) && typeof v !== 'object')
      .map(([k, v]) => `${FIELDS[k]} ${MONEY.has(k) || (typeof v === 'number' && v >= 1000) ? vnd(Number(v)) : /^\d{4}-\d\d-\d\dT/.test(String(v)) ? full(String(v)) : String(v)}`);
    return parts.map((p, i) => (i === 0 ? p : p[0]!.toLowerCase() + p.slice(1))).join(', ');
  } catch {
    return detail;
  }
}
