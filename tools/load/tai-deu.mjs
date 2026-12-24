#!/usr/bin/env node
/**
 * SRS 6: 50 người dùng cùng lúc, 95% yêu cầu đọc dưới 500 ms. Mỗi người xem trang chủ, bác sĩ, giờ trống rồi nghỉ 1–3 giây.
 *   node tools/load/tai-deu.mjs [http://localhost:8088] [50 người] [600 giây]
 */
const [base = 'http://localhost:8088', users = '50', seconds = '600'] = process.argv.slice(2);
const times = new Map();
let errors = 0;
const get = async (name, path) => {
  const began = performance.now();
  try {
    const r = await fetch(`${base}/api/v1${path}`);
    const body = await r.json();
    if (!r.ok) throw new Error(`${r.status}`);
    times.set(name, [...(times.get(name) ?? []), performance.now() - began]);
    return body;
  } catch (e) {
    errors++;
    if (errors < 5) console.error(name, e.message);
    return null;
  }
};
const until = Date.now() + Number(seconds) * 1000;
const now = Date.parse((await get('clinic', '/clinic')).now);
const day = (n) => new Date(now + n * 86_400_000).toISOString().slice(0, 10);
const visit = async () => {
  while (Date.now() < until) {
    const [services, doctors] = await Promise.all([get('services', '/services'), get('doctors', '/doctors'), get('specialties', '/specialties'), get('board', '/board')]);
    const s = services?.filter((x) => x.kind === 'EXAM') ?? [];
    if (s.length) await get('availability', `/availability?service=${s[Math.floor(Math.random() * s.length)].id}&from=${day(0)}&to=${day(20)}`);
    if (doctors?.length) await get('doctor', `/doctors/${doctors[Math.floor(Math.random() * doctors.length)].id}`);
    await new Promise((ok) => setTimeout(ok, 1000 + Math.random() * 2000));
  }
};
await Promise.all(Array.from({ length: Number(users) }, visit));
const at = (list, p) => Math.round(list[Math.min(list.length - 1, Math.floor(list.length * p))]);
let slow = false;
for (const [name, list] of times) {
  list.sort((a, b) => a - b);
  slow ||= at(list, 0.95) > 500;
  console.log(name.padEnd(13), `${String(list.length).padStart(6)} lượt, giữa ${at(list, 0.5)} ms, 95% ${at(list, 0.95)} ms, chậm nhất ${at(list, 1)} ms`);
}
console.log(`Lỗi: ${errors}`);
process.exit(errors > 0 || slow ? 1 : 0);
