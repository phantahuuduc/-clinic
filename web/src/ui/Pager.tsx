import type { Page } from '@/api/schema';

export function Pager<T>({ page: { page, size, total }, onPage }: { page: Page<T>; onPage: (page: number) => void }) {
  if (total <= size) return null;
  const last = Math.ceil(total / size) - 1;
  return (
    <nav className="row pager" aria-label="Phân trang">
      <button type="button" className="b s" disabled={page === 0} onClick={() => onPage(page - 1)}>Trang trước</button>
      <span className="mute sm">Trang {page + 1} trên {last + 1}, {total.toLocaleString('vi-VN')} dòng</span>
      <button type="button" className="b s" disabled={page >= last} onClick={() => onPage(page + 1)}>Trang sau</button>
    </nav>
  );
}
