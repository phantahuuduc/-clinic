#!/usr/bin/env node
/**
 * SRS 8.2 mục 2: 100 người cùng đặt một khung giờ, đúng một người được. Cần hệ thống chạy với DEMO=true.
 *   node tools/load/tranh-chap.mjs [http://localhost:8088] [100]
 */
const [base = 'http://localhost:8088', count = '100'] = process.argv.slice(2);
const api = async (method, path, { token, body, key } = {}) => {
  const r = await fetch(`${base}/api/v1${path}`, {
    method, body: body && JSON.stringify(body),
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }), ...(key && { 'Idempotency-Key': key }) },
  });
  return { status: r.status, body: await r.json().catch(() => null) };
};
const must = (r) => { if (r.status >= 400) throw new Error(`${r.status} ${JSON.stringify(r.body)}`); return r.body; };

const { accessToken: token } = must(await api('POST', '/auth/login', { body: { login: 'letan@songtu.example', password: 'SongTu2026' } }));
const people = new Map();
for (const q of ['Võ', 'Huỳnh', 'Đặng', 'Bùi', 'Phan', 'Mai', 'Dương', 'Châu', 'Lâm', 'Trương', 'Phước', 'Trâm', 'Yến', 'Thảo'].filter((x) => x.length > 2)) {
  for (const p of must(await api('GET', `/desk/patients?q=${encodeURIComponent(q)}`, { token }))) people.set(p.id, p);
}
const service = must(await api('GET', '/services')).find((s) => s.name === 'Khám tai mũi họng');
const now = Date.parse(must(await api('GET', '/clinic')).now);
const day = (n) => new Date(now + n * 86_400_000).toISOString().slice(0, 10);
const open = must(await api('GET', `/desk/availability?service=${service.id}&from=${day(5)}&to=${day(12)}`, { token }))[0];
const startAt = open.starts.at(-1);
const list = [...people.values()];

const began = performance.now();
const results = await Promise.all(Array.from({ length: Number(count) }, (_, i) =>
  api('POST', '/desk/appointments', { token, key: `race-${Date.now()}-${i}`, body: { patientId: list[i % list.length].id, serviceId: service.id, doctorId: open.doctorId, startAt, expectedPrice: open.price } })));
const tally = {};
for (const r of results) { const k = r.status < 400 ? 'ĐƯỢC' : r.body?.code ?? r.status; tally[k] = (tally[k] ?? 0) + 1; }
console.log(`${count} yêu cầu từ ${list.length} người bệnh vào khung ${startAt}, xong sau ${Math.round(performance.now() - began)} ms`, tally);
const won = results.filter((r) => r.status < 400);
for (const r of won) must(await api('POST', `/desk/appointments/${r.body.id}/cancel`, { token, body: { reason: 'Kiểm thử tải', byPatient: false } }));
if (won.length !== 1) { console.error('SAI: phải có đúng một người đặt được.'); process.exit(1); }
if (results.some((r) => r.status >= 500)) { console.error('SAI: có lỗi máy chủ.'); process.exit(1); }
