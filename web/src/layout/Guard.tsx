import { Navigate, Outlet, useLocation } from 'react-router';
import { useSession } from '@/api/queries';
import type { Role } from '@/api/schema';
import { NAV } from './nav';

/** Chỉ để điều hướng cho đúng; quyền thật do máy chủ kiểm tra ở từng lời gọi. */
export function Guard({ roles }: { roles: Role[] }) {
  const { status, me } = useSession();
  const { pathname, search } = useLocation();
  if (status === 'loading') return <p className="loading" role="status">Đang tải…</p>;
  if (!me) return <Navigate to={`/dang-nhap?tiep=${encodeURIComponent(pathname + search)}`} replace />;
  return roles.includes(me.role) ? <Outlet /> : <Navigate to={NAV[me.role][0]![0]} replace />;
}

/** Chỉ nhận đường dẫn trong trang này, để liên kết lạ không dẫn người dùng đi nơi khác sau khi đăng nhập. */
export const safeNext = (raw: string | null, fallback: string) => (raw && /^\/(?![/\\])/.test(raw) ? raw : fallback);
