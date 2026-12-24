import { useEffect, useState } from 'react';

type Listener = (message: string) => void;
let listener: Listener | null = null;

/** Báo kết quả ngắn sau một thao tác thành công. */
export const toast = (message: string) => listener?.(message);

export function Toaster() {
  const [message, setMessage] = useState('');
  const [shown, setShown] = useState(false);
  useEffect(() => {
    let timer = 0;
    listener = (m) => {
      setMessage(m);
      setShown(true);
      clearTimeout(timer);
      timer = window.setTimeout(() => setShown(false), 3800);
    };
    return () => { listener = null; clearTimeout(timer); };
  }, []);
  return <div className={shown ? 'toast on' : 'toast'} role="status" aria-live="polite">{message}</div>;
}
