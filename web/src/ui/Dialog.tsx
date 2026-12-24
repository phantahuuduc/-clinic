import { type ReactNode, useEffect, useRef } from 'react';

/** Hộp thoại gốc của trình duyệt: tự giữ tiêu điểm bên trong, Esc để đóng. */
export function Dialog({ title, wide, onClose, children }: { title: string; wide?: boolean; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current!;
    if (!dialog.open) dialog.showModal();
    return () => dialog.close();
  }, []);
  return (
    <dialog
      ref={ref}
      className={wide ? 'wide' : undefined}
      aria-label={title}
      onCancel={(e) => { e.preventDefault(); onClose(); }}
      onMouseDown={(e) => { if (e.target === e.currentTarget) onClose(); }}
    >
      <div className="dh">
        <h2>{title}</h2>
        <button type="button" className="b s" onClick={onClose}>Đóng</button>
      </div>
      <div className="db">{children}</div>
    </dialog>
  );
}
