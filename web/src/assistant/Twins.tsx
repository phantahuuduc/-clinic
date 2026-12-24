/** Hai viên của biểu trưng Song Tử. Khi đang tra cứu, hai viên thay nhau nhấc lên. */
export const Twins = ({ busy = false }: { busy?: boolean }) => (
  <svg className={busy ? 'twins busy' : 'twins'} viewBox="0 0 34 34" aria-hidden="true">
    <rect x="3" y="3" width="13" height="28" rx="6.5" />
    <rect x="18" y="3" width="13" height="28" rx="6.5" />
    <path d="M9.5 17h15" />
  </svg>
);
