import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import type { AllergyStatus, AppointmentStatus } from '@/api/schema';
import { APPOINTMENT, initials } from '@/lib/format';
import { messageOf } from '@/lib/useAction';

export const Logo = () => (
  <svg viewBox="0 0 34 34" aria-hidden="true">
    <rect x="3" y="3" width="13" height="28" rx="6.5" fill="#0f5f94" />
    <rect x="18" y="3" width="13" height="28" rx="6.5" fill="#0f5f94" />
    <path d="M9.5 17h15" stroke="#fff" strokeWidth="3.4" strokeLinecap="round" />
  </svg>
);

export const Avatar = ({ name }: { name: string }) => <span className="av" aria-hidden="true">{initials(name)}</span>;

export const StatusTag = ({ status }: { status: AppointmentStatus }) => <span className={`st ${status}`}>{APPOINTMENT[status]}</span>;

export function AllergyNote({ status, allergies }: { status: AllergyStatus; allergies: { label: string; reaction: string | null }[] }) {
  if (status === 'HAS') return <div className="alg">Dị ứng: {allergies.map((a) => (a.reaction ? `${a.label} (${a.reaction.toLowerCase()})` : a.label)).join(', ')}</div>;
  return <div className="info">{status === 'NONE' ? 'Không có dị ứng thuốc đã biết' : 'Chưa khai thác dị ứng thuốc'}</div>;
}

/** Ba trạng thái của một lần tải: đang tải, lỗi kèm nút thử lại, và có dữ liệu. */
export function Loaded<T>({ query, children, empty }: { query: UseQueryResult<T>; children: (data: T) => ReactNode; empty?: ReactNode }) {
  if (query.data !== undefined) return Array.isArray(query.data) && query.data.length === 0 && empty ? <>{empty}</> : <>{children(query.data)}</>;
  if (query.isError) {
    return (
      <div className="note" role="alert">
        {messageOf(query.error)} <button type="button" className="t" onClick={() => void query.refetch()}>Thử lại</button>
      </div>
    );
  }
  return <p className="loading" role="status">Đang tải…</p>;
}

export const Head = ({ title, note, children }: { title: string; note?: ReactNode; children?: ReactNode }) => (
  <div className="ph">
    <div>
      <h1>{title}</h1>
      {note && <p>{note}</p>}
    </div>
    {children && <div className="row">{children}</div>}
  </div>
);
