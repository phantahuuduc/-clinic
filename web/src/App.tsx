import { QueryClientProvider } from '@tanstack/react-query';
import { type ComponentType, lazy, Suspense } from 'react';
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

// Phần nhân viên tải riêng, bệnh nhân không phải tải.
const page = <K extends string>(load: () => Promise<Record<K, ComponentType>>, name: K) => lazy(async () => ({ default: (await load())[name] }));
const DeskPage = page(() => import('@/desk/DeskPage'), 'DeskPage');
const DeskBookingPage = page(() => import('@/desk/DeskBookingPage'), 'DeskBookingPage');
const SchedulePage = page(() => import('@/desk/SchedulePage'), 'SchedulePage');
const BillingPage = page(() => import('@/billing/BillingPage'), 'BillingPage');
const ExamPage = page(() => import('@/exam/ExamPage'), 'ExamPage');
const RecordPage = page(() => import('@/exam/RecordPage'), 'RecordPage');
const ShiftsPage = page(() => import('@/shifts/ShiftsPage'), 'ShiftsPage');
const ReportPage = page(() => import('@/admin/ReportPage'), 'ReportPage');
const ApprovalPage = page(() => import('@/admin/ApprovalPage'), 'ApprovalPage');
const CatalogPage = page(() => import('@/admin/CatalogPage'), 'CatalogPage');
const StaffPage = page(() => import('@/admin/StaffPage'), 'StaffPage');
const SettingsPage = page(() => import('@/admin/SettingsPage'), 'SettingsPage');
const AuditPage = page(() => import('@/admin/AuditPage'), 'AuditPage');
const BoardPage = page(() => import('@/board/BoardPage'), 'BoardPage');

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
      <Route element={<Guard roles={['RECEPTIONIST']} />}>
        <Route path="quay" element={<DeskPage />} />
        <Route path="dat-ho" element={<DeskBookingPage />} />
        <Route path="thu-phi" element={<BillingPage />} />
      </Route>
      <Route element={<Guard roles={['RECEPTIONIST', 'ADMIN']} />}>
        <Route path="lich-kham" element={<SchedulePage />} />
      </Route>
      <Route element={<Guard roles={['DOCTOR']} />}>
        <Route path="kham" element={<ExamPage />} />
        <Route path="kham/phieu/:id" element={<RecordPage />} />
        <Route path="luot-kham" element={<ReportPage />} />
      </Route>
      <Route element={<Guard roles={['DOCTOR', 'ADMIN']} />}>
        <Route path="ca-truc" element={<ShiftsPage />} />
      </Route>
      <Route element={<Guard roles={['ADMIN']} />}>
        <Route path="bao-cao" element={<ReportPage />} />
        <Route path="duyet" element={<ApprovalPage />} />
        <Route path="danh-muc" element={<CatalogPage />} />
        <Route path="nhan-su" element={<StaffPage />} />
        <Route path="quy-dinh" element={<SettingsPage />} />
        <Route path="nhat-ky" element={<AuditPage />} />
        <Route path="benh-an/:id" element={<RecordPage />} />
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
