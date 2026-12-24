export type Search = { kind: 'qr' | 'code' | 'name'; text: string };

/** Máy quét gõ chuỗi QR như bàn phím, nên một ô nhập nhận được cả QR, mã hẹn, số điện thoại và tên. */
export function readSearch(raw: string): Search {
  const text = raw.trim();
  if (/^[\w-]{40,}$/.test(text)) return { kind: 'qr', text };
  return /^st-?\w{4,}$/i.test(text) || /^\+?[\d .]{8,}$/.test(text) ? { kind: 'code', text } : { kind: 'name', text };
}
