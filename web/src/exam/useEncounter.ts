import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiError } from '@/api/http';
import { queryClient } from '@/api/queries';
import { clinical, type Encounter } from '@/api/schema';
import { hm, now } from '@/lib/time';
import { type Draft, isFilled, NOTE_KEYS, toDraft, toNotes, toPrescription } from './draft';

const PAUSE = 1200;

const notesOf = (d: Draft) => JSON.stringify(NOTE_KEYS.map((k) => d[k]));
const rxOf = (d: Draft) => JSON.stringify([d.items, d.longTerm, d.rxNote, d.weightKg, d.companionName]);

/**
 * Phiếu khám đang mở. Gõ xong 1,2 giây thì tự lưu; các lần lưu xếp hàng để số phiên bản luôn đúng.
 * Nơi khác sửa trước (STALE) thì dừng lưu và để bác sĩ chọn.
 */
export function useEncounter(initial: Encounter) {
  const [encounter, setEncounter] = useState(initial);
  const [draft, setDraft] = useState(() => toDraft(initial));
  const [saved, setSaved] = useState('');
  const [error, setError] = useState<ApiError | null>(null);
  const latest = useRef({ draft, version: initial.version, notes: notesOf(toDraft(initial)), rx: rxOf(toDraft(initial)) });
  const line = useRef<Promise<unknown>>(Promise.resolve());

  const accept = useCallback((e: Encounter) => {
    latest.current.version = e.version;
    setEncounter(e);
    queryClient.setQueryData(['encounter', e.appointment.id], e);
    return e;
  }, []);

  /** Chạy một thao tác sau khi mọi lần lưu trước đã xong. */
  const inTurn = useCallback(<T,>(work: () => Promise<T>): Promise<T> => {
    const next = line.current.then(work, work);
    line.current = next.catch(() => undefined);
    return next;
  }, []);

  const saveNow = useCallback(async (strict: boolean) => {
    const l = latest.current;
    const notes = notesOf(l.draft);
    if (notes !== l.notes) {
      accept(await clinical.saveNotes(initial.id, { version: l.version, notes: toNotes(l.draft) }));
      l.notes = notes;
    }
    const rx = rxOf(l.draft);
    if (rx !== l.rx && (strict || l.draft.items.every(isFilled))) {
      accept(await clinical.prescription(initial.id, toPrescription(l.draft)));
      l.rx = rx;
    }
  }, [accept, initial.id]);

  const save = useCallback(async (strict: boolean) => {
    try {
      await inTurn(() => saveNow(strict));
      setError(null);
      setSaved(`Đã lưu lúc ${hm(now())}`);
    } catch (e) {
      const known = e instanceof ApiError ? e : new ApiError(0, 'UNKNOWN', 'Chưa lưu được phiếu.');
      setError(known);
      setSaved('Chưa lưu được');
      throw known;
    }
  }, [inTurn, saveNow]);

  useEffect(() => {
    latest.current.draft = draft;
    if (!initial.editable || error?.code === 'STALE' || (notesOf(draft) === latest.current.notes && rxOf(draft) === latest.current.rx)) return;
    const timer = setTimeout(() => void save(false).catch(() => undefined), PAUSE);
    return () => clearTimeout(timer);
    // Lỗi cũ không được làm mất lần tự lưu sau khi bác sĩ gõ tiếp.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [draft, save]);

  // Đóng thẻ khi còn chữ chưa lưu thì trình duyệt hỏi lại.
  useEffect(() => {
    const warn = (e: BeforeUnloadEvent) => { if (notesOf(latest.current.draft) !== latest.current.notes || rxOf(latest.current.draft) !== latest.current.rx) e.preventDefault(); };
    addEventListener('beforeunload', warn);
    return () => removeEventListener('beforeunload', warn);
  }, []);

  const edit = (change: Partial<Draft>) => { setSaved(''); setDraft((d) => ({ ...d, ...change })); };

  const reload = async () => {
    const e = accept(await clinical.encounter(initial.id));
    const d = toDraft(e);
    Object.assign(latest.current, { draft: d, notes: notesOf(d), rx: rxOf(d) });
    setError(null);
    setDraft(d);
  };

  /** Chỉ định, tệp, dị ứng: lưu phần đang gõ trước rồi mới làm. */
  const change = async (work: () => Promise<Encounter>) => {
    await save(false).catch(() => undefined);
    return accept(await inTurn(work));
  };

  const complete = async () => {
    await save(true);
    return inTurn(() => clinical.complete(initial.id, { version: latest.current.version }));
  };

  return { encounter, draft, edit, saved, error, reload, change, complete };
}
