import type { Role } from '@/api/schema';

export const ROLE_NAME: Record<Role, string> = { PATIENT: 'Bệnh nhân', RECEPTIONIST: 'Lễ tân', DOCTOR: 'Bác sĩ', ADMIN: 'Chủ phòng khám' };

const PATIENT: [string, string][] = [['/', 'Trang chủ'], ['/bac-si', 'Bác sĩ'], ['/dat-lich', 'Đặt lịch'], ['/lich-hen', 'Lịch hẹn'], ['/ho-so', 'Hồ sơ gia đình']];

/** Mục đầu tiên là trang mở ra sau khi đăng nhập. */
export const NAV: Record<Role | 'GUEST', [string, string][]> = {
  GUEST: PATIENT.slice(0, 3),
  PATIENT,
  RECEPTIONIST: [['/quay', 'Tiếp đón'], ['/lich-kham', 'Lịch khám'], ['/dat-ho', 'Đặt hộ'], ['/thu-phi', 'Thu phí']],
  DOCTOR: [['/kham', 'Phòng khám'], ['/ca-truc', 'Ca trực'], ['/luot-kham', 'Lượt khám']],
  ADMIN: [['/bao-cao', 'Báo cáo'], ['/duyet', 'Duyệt'], ['/ca-truc', 'Ca trực'], ['/lich-kham', 'Lịch khám'], ['/danh-muc', 'Danh mục'], ['/nhan-su', 'Nhân sự'], ['/quy-dinh', 'Quy định'], ['/nhat-ky', 'Nhật ký']],
};
