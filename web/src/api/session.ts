import type { Me, SessionBody } from './schema';

/** Access token chỉ nằm trong bộ nhớ; tải lại trang thì xin lại bằng cookie HttpOnly. */
export interface SessionState {
  status: 'loading' | 'guest' | 'signedIn';
  me: Me | null;
}

/** Chỉ đánh dấu máy này từng đăng nhập, để khách lần đầu không phải gọi làm mới phiên. Không chứa gì bí mật. */
const HINT = 'st-signed-in';
const hint = (on?: boolean) => {
  try {
    if (on === undefined) return localStorage.getItem(HINT) !== null;
    if (on) localStorage.setItem(HINT, '1');
    else localStorage.removeItem(HINT);
  } catch { /* trình duyệt chặn bộ nhớ thì thôi */ }
  return true;
};

let token: string | null = null;
let state: SessionState = { status: 'loading', me: null };
const listeners = new Set<() => void>();

export const session = {
  get: () => state,
  mayExist: () => hint(),
  token: () => token,
  subscribe(listener: () => void) {
    listeners.add(listener);
    return () => void listeners.delete(listener);
  },
  open(body: SessionBody) {
    token = body.accessToken;
    hint(true);
    change({ status: 'signedIn', me: body.me });
  },
  close() {
    token = null;
    hint(false);
    change({ status: 'guest', me: null });
  },
};

function change(next: SessionState) {
  state = next;
  listeners.forEach((l) => l());
}
