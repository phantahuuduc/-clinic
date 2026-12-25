import { QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { createMemoryRouter, RouterProvider } from 'react-router';
import { vi } from 'vitest';
import { queryClient } from '@/api/queries';
import type { AppointmentView, ClinicInfo, Profile, Role, Service, Specialty, Ticket } from '@/api/schema';
import { session } from '@/api/session';
import { routes } from '@/App';
import { syncClock } from '@/lib/time';

export const NOW = '2027-01-04T02:20:00Z';

export interface Call { method: string; path: string; query: URLSearchParams; body: unknown; headers: Record<string, string> }
type Answer = unknown | ((call: Call) => unknown);

/** Lỗi nghiệp vụ như máy chủ trả. */
export class Refusal {
  constructor(readonly status: number, readonly code: string, readonly message: string, readonly fields = {}, readonly data = {}) {}
}

/** Máy chủ giả: khóa là “GET /đường-dẫn”. Lời gọi không khai báo trả 404 để không bị bỏ sót. */
export function serve(answers: Record<string, Answer>) {
  const calls: Call[] = [];
  const all: Record<string, Answer> = { 'GET /clinic': clinic, 'GET /specialties': [specialty], 'GET /services': [service], 'GET /board': [], ...answers };
  vi.stubGlobal('fetch', async (url: string, init: RequestInit) => {
    const u = new URL(url, 'http://x');
    const call: Call = {
      method: init.method!, path: u.pathname.replace('/api/v1', ''), query: u.searchParams,
      body: typeof init.body === 'string' ? JSON.parse(init.body) : init.body, headers: init.headers as Record<string, string>,
    };
    calls.push(call);
    const found = all[`${call.method} ${call.path}`];
    const answer = found === undefined ? new Refusal(404, 'NOT_FOUND', `Chưa khai báo ${call.method} ${call.path}`) : typeof found === 'function' ? await (found as (c: Call) => unknown)(call) : found;
    const refused = answer instanceof Refusal;
    return new Response(answer === null ? '' : JSON.stringify(answer), { status: refused ? answer.status : 200, headers: { 'content-type': 'application/json' } });
  });
  return { calls, sent: (method: string, path: string) => calls.filter((c) => c.method === method && c.path === path) };
}

export function openApp(path: string, role: Role | null = null) {
  syncClock(NOW);
  if (role) session.open({ accessToken: 't', expiresAt: '', me: { id: 'u1', fullName: 'Nguyễn Thu Hà', email: null, phone: null, role } });
  else session.close();
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  render(<QueryClientProvider client={queryClient}><RouterProvider router={router} /></QueryClientProvider>);
  return router;
}

export const clinic: ClinicInfo = {
  name: 'Phòng khám tư nhân', address: '128 Nguyễn Tri Phương', hotline: '02855500126', email: 'x@y.z', cancelHours: 2, minLeadHours: 2, maxAheadDays: 30, policyVersion: '1', now: NOW,
  openingHours: Object.fromEntries(['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'].map((d) => [d, { open: '07:30:00', close: '20:00:00' }])),
};

export const specialty: Specialty = { id: 'noi', name: 'Nội tổng quát', description: 'Sốt, ho', hidden: false };

export const service: Service = { id: 's1', specialtyId: 'noi', specialtyName: 'Nội tổng quát', name: 'Khám nội', description: null, kind: 'EXAM', price: 200000, durationMin: 20, hidden: false, itemIds: [] };

export const profile: Profile = {
  id: 'p1', code: 'BN000001', relation: 'SELF', fullName: 'Nguyễn Thu Hà', dob: '1990-05-20', age: '36 tuổi', gender: 'FEMALE', phone: '0905550111', identityLast4: null, address: null,
  guardianName: null, allergyStatus: 'UNKNOWN', allergies: [], chronicNotes: null, consentStatus: 'GRANTED',
};

export const appointment: AppointmentView = {
  id: 'a1', code: 'PK-ABC234', patientId: 'p1', patientCode: 'BN000001', patientName: 'Nguyễn Thu Hà', patientDob: '1990-05-20', patientPhone: '0905550111', doctorId: 'd1', doctorName: 'Lê Minh Châu',
  serviceId: 's1', serviceName: 'Khám nội', durationMin: 20, shiftId: 'sh1', roomCode: 'P1', roomName: 'Phòng khám 1', startAt: '2027-01-05T01:10:00Z', endAt: '2027-01-05T01:30:00Z',
  status: 'CONFIRMED', source: 'ONLINE', price: 200000, reason: null, confirmDeadline: null, rescheduleCount: 0, overbook: false, cancelBy: null, cancelReason: null, checkedInAt: null, delayMin: 0, shiftStatus: 'PUBLISHED',
};

export const ticket: Ticket = { appointment, qr: 'qr-1', canReschedule: true, canCancel: true, changeBefore: '2027-01-04T23:10:00Z', reschedulesLeft: 2, queue: null };
