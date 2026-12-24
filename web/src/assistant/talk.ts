import { useSyncExternalStore } from 'react';
import { ApiError } from '@/api/http';
import { assistant, type AssistantSource, type Card } from '@/api/schema';
import { session } from '@/api/session';

export interface Line { id: number; mine: boolean; text: string; cards: Card[]; source?: AssistantSource }

export interface Talk { lines: Line[]; suggestions: string[]; busy: boolean; error: string | null }

const EMPTY: Talk = { lines: [], suggestions: [], busy: false, error: null };
const SENT = 12;

/**
 * Cuộc trò chuyện chỉ nằm trong bộ nhớ của thẻ trình duyệt: chuyển trang thì còn, tải lại, đăng nhập hay đăng xuất thì mất.
 * Người bệnh hay kể chuyện sức khỏe ở đây nên không ghi xuống máy.
 */
let talk = EMPTY;
let owner: string | null = null;
let round = 0;
const listeners = new Set<() => void>();
const change = (next: Partial<Talk>) => { talk = { ...talk, ...next }; listeners.forEach((l) => l()); };

session.subscribe(() => {
  const me = session.get().me?.id ?? null;
  if (me !== owner) { owner = me; restart(); }
});

export function restart() {
  round++;
  change(EMPTY);
}

export async function say(text: string) {
  const clean = text.trim();
  if (!clean || talk.busy) return;
  change({ lines: [...talk.lines, { id: talk.lines.length, mine: true, text: clean, cards: [] }], suggestions: [], error: null });
  await ask();
}

/** Gửi lại câu cuối sau khi mất mạng; không thêm dòng mới. */
export async function ask() {
  const mine = ++round;
  change({ busy: true, error: null });
  try {
    const reply = await assistant.chat({ messages: talk.lines.slice(-SENT).map(({ mine: m, text }) => ({ mine: m, text })) });
    if (mine !== round) return; // người dùng đã bắt đầu cuộc khác
    change({ busy: false, suggestions: reply.suggestions, lines: [...talk.lines, { id: talk.lines.length, mine: false, text: reply.text, cards: reply.cards, source: reply.source }] });
  } catch (e) {
    if (mine === round) change({ busy: false, error: e instanceof ApiError ? e.message : 'Chưa gửi được câu hỏi.' });
  }
}

export const useTalk = () => useSyncExternalStore((l) => { listeners.add(l); return () => void listeners.delete(l); }, () => talk);
