import type { ApiError as ApiErrorBody, SessionBody } from './errors';
import { session } from './session';

const BASE = '/api/v1';

/** Lỗi nghiệp vụ hoặc lỗi mạng, luôn có câu báo hiện được cho người dùng. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly fields: Record<string, string> = {},
    readonly data: Record<string, unknown> = {},
  ) {
    super(message);
  }
}

interface Options {
  body?: unknown;
  query?: Record<string, string | number | boolean | null | undefined>;
  /** Khóa chống lặp: bấm hai lần hoặc mạng gửi lại thì máy chủ chỉ làm một lần. */
  key?: string;
  file?: File;
}

export async function send<T>(method: string, path: string, options: Options = {}): Promise<T> {
  let response = await request(method, path, options);
  if (response.status === 401 && !path.startsWith('/auth/') && (await refresh())) response = await request(method, path, options);
  if (response.status === 401 && !path.startsWith('/auth/')) session.close();
  if (!response.ok) throw await failure(response);
  if (response.status === 204 || response.headers.get('content-length') === '0') return undefined as T;
  if (!response.headers.get('content-type')?.includes('json')) {
    const blob = await response.blob();
    return (blob.size === 0 ? undefined : blob) as T;
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

function request(method: string, path: string, { body, query, key, file }: Options): Promise<Response> {
  const headers: Record<string, string> = {};
  const token = session.token();
  if (token && !path.startsWith('/auth/')) headers.Authorization = `Bearer ${token}`;
  if (key) headers['Idempotency-Key'] = key;
  let payload: BodyInit | undefined;
  if (file) {
    const form = new FormData();
    form.append('file', file);
    payload = form;
  } else if (method !== 'GET') {
    headers['Content-Type'] = 'application/json';
    payload = body === undefined ? undefined : JSON.stringify(body);
  }
  const params = Object.entries(query ?? {}).filter(([, v]) => v !== null && v !== undefined && v !== '');
  const search = params.length ? `?${new URLSearchParams(params.map(([k, v]) => [k, String(v)]))}` : '';
  return fetch(BASE + path + search, { method, headers, body: payload, credentials: 'same-origin' }).catch(() => {
    throw new ApiError(0, 'OFFLINE', 'Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.');
  });
}

async function failure(response: Response): Promise<ApiError> {
  try {
    const e = (await response.json()) as ApiErrorBody;
    return new ApiError(response.status, e.code, e.message, e.fields ?? {}, e.data ?? {});
  } catch {
    return new ApiError(response.status, 'INTERNAL', 'Hệ thống gặp lỗi. Thử lại sau ít phút.');
  }
}

let refreshing: Promise<boolean> | null = null;

/** Mỗi lúc chỉ một lần làm mới. Token xoay vòng nên các thẻ trình duyệt phải xếp hàng, nếu không sẽ bị coi là dùng lại token cũ. */
export function refresh(): Promise<boolean> {
  refreshing ??= lock(async () => {
    const response = await request('POST', '/auth/refresh', {}).catch(() => null);
    // Mất mạng thì giữ nguyên phiên, đừng bắt đăng nhập lại.
    if (!response) return false;
    if (!response.ok) {
      session.close();
      return false;
    }
    session.open((await response.json()) as SessionBody);
    return true;
  }).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

function lock(work: () => Promise<boolean>): Promise<boolean> {
  return 'locks' in navigator ? navigator.locks.request('st-refresh', work) : work();
}
