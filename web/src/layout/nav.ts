import type { Role } from '@/api/schema';

export const ROLE_NAME: Record<Role, string> = { PATIENT: 'Bệnh nhân', RECEPTIONIST: 'Lễ tân', DOCTOR: 'Bác sĩ', ADMIN: 'Chủ phòng khám' };

const PATIENT: [string, string][] = [['/', 'Trang chủ'], ['/bac-si', 'Bác sĩ'], ['/dat-lich', 'Đặt lịch'], ['/lich-hen', 'Lịch hẹn'], ['/ho-so', 'Hồ sơ gia đình']];

/** Mục đầu tiên là trang mở ra sau khi đăng nhập. */
export const NAV: Record<Role | 'GUEST', [string, string][]> = {
  GUEST: PATIENT.slice(0, 3),
  PATIENT,
  RECEPTIONIST: PATIENT.slice(0, 1),
  DOCTOR: PATIENT.slice(0, 1),
  ADMIN: PATIENT.slice(0, 1),
};
