import { useCallback, useRef, useState } from 'react';
import { ApiError } from '@/api/http';

const UNKNOWN = 'Có lỗi ngoài dự kiến. Tải lại trang rồi thử lại.';

export const messageOf = (error: unknown) => (error instanceof ApiError ? error.message : UNKNOWN);

/** Một thao tác ghi: khóa nút khi đang gửi, giữ câu báo lỗi chung và lỗi của từng ô. */
export function useAction<A extends unknown[], R>(work: (...args: A) => Promise<R>) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const running = useRef(false);

  const run = async (...args: A): Promise<R | undefined> => {
    if (running.current) return undefined;
    running.current = true;
    setBusy(true);
    setError(null);
    try {
      return await work(...args);
    } catch (e) {
      if (!(e instanceof ApiError)) console.error(e);
      setError(e instanceof ApiError ? e : new ApiError(0, 'UNKNOWN', UNKNOWN));
      return undefined;
    } finally {
      running.current = false;
      setBusy(false);
    }
  };

  const reset = useCallback(() => setError(null), []);
  const fields = error?.fields ?? {};
  /** Câu hiện trên đầu biểu mẫu; lỗi đã hiện cạnh ô thì không lặp lại. */
  const message = error && Object.keys(fields).length === 0 ? error.message : null;
  return { run, busy, error, message, fields, reset };
}

/** Khóa chống lặp cho một lần gửi. */
export function newKey() {
  // randomUUID không có khi mở bằng http qua địa chỉ mạng nội bộ.
  return Array.from(crypto.getRandomValues(new Uint8Array(16)), (b) => b.toString(16).padStart(2, '0')).join('');
}
