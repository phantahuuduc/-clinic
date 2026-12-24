import { QueryClientProvider } from '@tanstack/react-query';
import { lazy, Suspense } from 'react';
import { createBrowserRouter, createRoutesFromElements, Outlet, Route, RouterProvider } from 'react-router';
import { queryClient } from '@/api/queries';
import type { Role } from '@/api/schema';
import { AppointmentsPage } from '@/appointments/AppointmentsPage';
import { AccountPage } from '@/auth/AccountPage';
import { ForgotPage, LoginPage, RegisterPage, SetPasswordPage } from '@/auth/AuthPages';
import { BookingPage } from '@/booking/BookingPage';
import { ReschedulePage } from '@/booking/ReschedulePage';
import { DoctorPage } from '@/doctors/DoctorPage';
import { DoctorsPage } from '@/doctors/DoctorsPage';
import { FamilyPage } from '@/family/FamilyPage';
import { HomePage } from '@/home/HomePage';
import { Guard } from '@/layout/Guard';
import { NotFound, Shell } from '@/layout/Shell';
import { ResultPage } from '@/results/ResultPage';

const BoardPage = lazy(() => import('@/board/BoardPage').then((m) => ({ default: m.BoardPage })));

const EVERYONE: Role[] = ['PATIENT', 'RECEPTIONIST', 'DOCTOR', 'ADMIN'];

export const routes = createRoutesFromElements(
  <Route element={<Suspense fallback={<p className="loading">Đang tải…</p>}><Outlet /></Suspense>}>
    <Route path="/goi-so" element={<BoardPage />} />
    <Route element={<Shell />}>
      <Route index element={<HomePage />} />
      <Route path="bac-si" element={<DoctorsPage />} />
      <Route path="bac-si/:id" element={<DoctorPage />} />
      <Route path="dat-lich" element={<BookingPage />} />
      <Route path="dang-nhap" element={<LoginPage />} />
      <Route path="dang-ky" element={<RegisterPage />} />
      <Route path="quen-mat-khau" element={<ForgotPage />} />
      <Route path="dat-mat-khau" element={<SetPasswordPage />} />
      <Route element={<Guard roles={['PATIENT']} />}>
        <Route path="lich-hen" element={<AppointmentsPage />} />
        <Route path="lich-hen/:id/doi-gio" element={<ReschedulePage />} />
        <Route path="ho-so" element={<FamilyPage />} />
        <Route path="ket-qua/:id" element={<ResultPage />} />
      </Route>
      <Route element={<Guard roles={EVERYONE} />}>
        <Route path="tai-khoan" element={<AccountPage />} />
      </Route>
      <Route path="*" element={<NotFound />} />
    </Route>
  </Route>,
);

let router: ReturnType<typeof createBrowserRouter> | undefined;

export function App() {
  router ??= createBrowserRouter(routes);
  return <QueryClientProvider client={queryClient}><RouterProvider router={router} /></QueryClientProvider>;
}
