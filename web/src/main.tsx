import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { refresh } from '@/api/http';
import { loadClinic, queryClient } from '@/api/queries';
import { session } from '@/api/session';
import { App } from './App';
import './styles/base.css';
import './styles/home.css';
import './styles/pages.css';
import './styles/staff.css';
import './styles/extra.css';
import './styles/responsive.css';
import './styles/assistant.css';

// Lấy giờ máy chủ và phiên cũ trước khi vẽ, để không nháy từ “Đăng nhập” sang tên người dùng.
void Promise.allSettled([queryClient.prefetchQuery({ queryKey: ['clinic'], queryFn: loadClinic, staleTime: Infinity }), session.mayExist() ? refresh() : null]).then(() => {
  if (session.get().status === 'loading') session.close();
  createRoot(document.getElementById('root')!).render(<StrictMode><App /></StrictMode>);
});
