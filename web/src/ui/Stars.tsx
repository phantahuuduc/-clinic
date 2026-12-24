const Star = ({ on }: { on: boolean }) => (
  <svg viewBox="0 0 20 20" className={on ? 'star on' : 'star'} aria-hidden="true"><path d="M10 1.800l2.500 5.200 5.700.8-4.100 4 1 5.700-5.100-2.700-5.100 2.700 1-5.700-4.100-4 5.700-.8z" /></svg>
);

export const Stars = ({ value }: { value: number }) => (
  <span className="stars" role="img" aria-label={`${value} trên 5 sao`}>{[1, 2, 3, 4, 5].map((n) => <Star key={n} on={n <= value} />)}</span>
);

export const Rating = ({ value, count }: { value: number | null; count: number }) =>
  value === null ? null : <span className="rating"><Star on /> {value.toLocaleString('vi-VN')} ({count} đánh giá)</span>;

/** Chọn số sao bằng chuột hoặc phím mũi tên. */
export function StarPicker({ value, onPick }: { value: number; onPick: (value: number) => void }) {
  return (
    <fieldset className="pickstars">
      <legend>Bạn hài lòng mức nào?</legend>
      {[1, 2, 3, 4, 5].map((n) => (
        <label key={n}><input type="radio" name="stars" value={n} checked={value === n} onChange={() => onPick(n)} /><Star on={n <= value} /><span className="hide">{n} sao</span></label>
      ))}
      <span className="mute sm">{['', 'Rất không hài lòng', 'Không hài lòng', 'Bình thường', 'Hài lòng', 'Rất hài lòng'][value]}</span>
    </fieldset>
  );
}
