import type { SignedLink } from '@/api/schema';

/** Mở thẻ mới ngay trong cú bấm, rồi mới tải, để trình duyệt không coi là cửa sổ bật lên lạ. */
async function inNewTab(work: () => Promise<string>) {
  const tab = window.open('', '_blank');
  try {
    const url = await work();
    if (tab) {
      tab.opener = null;
      tab.location.replace(url);
    } else location.assign(url);
  } catch (e) {
    tab?.close();
    throw e;
  }
}

export const openPdf = (load: () => Promise<Blob>) =>
  inNewTab(async () => {
    const url = URL.createObjectURL(new Blob([await load()], { type: 'application/pdf' }));
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
    return url;
  });

export const openFile = (link: () => Promise<SignedLink>) => inNewTab(async () => (await link()).url);
