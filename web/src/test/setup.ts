import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach, vi } from 'vitest';
import { queryClient } from '@/api/queries';
import { session } from '@/api/session';

// jsdom chưa có những thứ này.
HTMLDialogElement.prototype.showModal = function () { this.open = true; };
HTMLDialogElement.prototype.close = function () { this.open = false; };
Element.prototype.scrollIntoView = () => {};
window.scrollTo = () => {};
vi.stubGlobal('matchMedia', (query: string) => ({ matches: query.includes('reduce'), addEventListener() {}, removeEventListener() {} }));

afterEach(() => {
  cleanup();
  queryClient.clear();
  session.close();
});
