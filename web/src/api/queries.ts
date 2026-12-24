import { QueryClient, useQuery } from '@tanstack/react-query';
import { useSyncExternalStore } from 'react';
import { syncClock } from '@/lib/time';
import { ApiError } from './http';
import { catalog } from './schema';
import { session } from './session';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 15_000,
      // Chỉ thử lại khi mất mạng hoặc máy chủ hỏng; lỗi nghiệp vụ thử lại cũng vậy.
      retry: (count, error) => count < 2 && error instanceof ApiError && (error.status === 0 || error.status >= 500),
    },
  },
});

export const useSession = () => useSyncExternalStore(session.subscribe, session.get);

export async function loadClinic() {
  const clinic = await catalog.clinic();
  syncClock(clinic.now);
  return clinic;
}

export const useClinic = () => useQuery({ queryKey: ['clinic'], queryFn: loadClinic, staleTime: Infinity });

export const useSpecialties = () => useQuery({ queryKey: ['specialties'], queryFn: catalog.specialties, staleTime: 300_000 });

export const useServices = () => useQuery({ queryKey: ['services'], queryFn: catalog.services, staleTime: 300_000 });
