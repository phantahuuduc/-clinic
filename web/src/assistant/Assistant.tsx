import { lazy, Suspense, useRef, useState } from 'react';
import { Mark } from '@/ui/tiles';

// Phần lớn lượt xem không mở trợ lý, nên khung chat chỉ tải khi cần.
const ChatPanel = lazy(async () => ({ default: (await import('./ChatPanel')).ChatPanel }));

/** Màn hình đủ rộng thì khung chat ở lại khi chuyển trang, để vừa hỏi vừa xem. */
const covers = () => matchMedia('(max-width: 640px)').matches;

export function Assistant({ quiet }: { quiet: boolean }) {
  const [open, setOpen] = useState(false);
  const button = useRef<HTMLButtonElement>(null);
  const close = () => { setOpen(false); setTimeout(() => button.current?.focus()); };
  return (
    <div className="helper">
      {open ? <Suspense fallback={null}><ChatPanel onClose={close} onAway={() => { if (covers()) setOpen(false); }} /></Suspense>
        : <button ref={button} type="button" className={quiet ? 'opener quiet' : 'opener'} aria-label="Hỏi trợ lý" onClick={() => setOpen(true)}><Mark /><span>Hỏi trợ lý</span></button>}
    </div>
  );
}
