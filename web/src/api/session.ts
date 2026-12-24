import type { Me, SessionBody } from './schema';

/** Access token chỉ nằm trong bộ nhớ; tải lại trang thì xin lại bằng cookie HttpOnly. */
export interface SessionState {
  status: 'loading' | 'guest' | 'signedIn';
  me: Me | null;
}

let token: string | null = null;
let state: SessionState = { status: 'loading', me: null };
const listeners = new Set<() => void>();

export const session = {
  get: () => state,
  token: () => token,
  subscribe(listener: () => void) {
    listeners.add(listener);
    return () => void listeners.delete(listener);
  },
  open(body: SessionBody) {
    token = body.accessToken;
    change({ status: 'signedIn', me: body.me });
  },
  close() {
    token = null;
    change({ status: 'guest', me: null });
  },
};

function change(next: SessionState) {
  state = next;
  listeners.forEach((l) => l());
}
