import { useEffect, useRef, useState } from 'react';
import { Dialog } from '@/ui/Dialog';

interface Detector { detect(source: HTMLVideoElement): Promise<{ rawValue: string }[]> }
type DetectorClass = new (options: { formats: string[] }) => Detector;

const detector = () => (globalThis as unknown as { BarcodeDetector?: DetectorClass }).BarcodeDetector;

/** Chỉ hiện nút khi trình duyệt đọc được mã vạch; máy quét cầm tay thì dùng thẳng ô nhập. */
export const canScan = () => detector() !== undefined && 'mediaDevices' in navigator;

export function Scanner({ onRead, onClose }: { onRead: (text: string) => void; onClose: () => void }) {
  const video = useRef<HTMLVideoElement>(null);
  const [error, setError] = useState('');
  const read = useRef(onRead);
  useEffect(() => { read.current = onRead; });
  useEffect(() => {
    let stream: MediaStream | undefined;
    let timer = 0;
    let gone = false;
    void (async () => {
      try {
        stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
        if (gone || !video.current) return stream.getTracks().forEach((t) => t.stop());
        video.current.srcObject = stream;
        await video.current.play();
        const scan = new (detector()!)({ formats: ['qr_code'] });
        timer = window.setInterval(() => void (async () => {
          const [hit] = video.current ? await scan.detect(video.current).catch(() => []) : [];
          if (hit && !gone) { gone = true; read.current(hit.rawValue); }
        })(), 250);
      } catch {
        setError('Không mở được camera. Cho phép trình duyệt dùng camera, hoặc nhập mã hẹn.');
      }
    })();
    return () => { gone = true; clearInterval(timer); stream?.getTracks().forEach((t) => t.stop()); };
  }, []);
  return (
    <Dialog title="Quét mã QR" onClose={onClose}>
      {error ? <p className="note" role="alert">{error}</p> : <video ref={video} className="cam" muted playsInline />}
      <p className="mute">Đưa mã trên điện thoại của khách vào giữa khung hình.</p>
    </Dialog>
  );
}
