import { type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes, type TextareaHTMLAttributes, useId } from 'react';

interface Common {
  label: ReactNode;
  error?: string;
  hint?: ReactNode;
}

function Frame({ label, error, hint, id, children }: Common & { id: string; children: ReactNode }) {
  return (
    <div className={error ? 'field bad' : 'field'}>
      <label htmlFor={id}>{label}</label>
      {children}
      {error ? <p className="ferr" id={`${id}-e`}>{error}</p> : hint ? <p className="mute sm" id={`${id}-e`}>{hint}</p> : null}
    </div>
  );
}

const describe = (id: string, { error, hint }: Pick<Common, 'error' | 'hint'>) => ({
  id, 'aria-invalid': error ? true : undefined, 'aria-describedby': error || hint ? `${id}-e` : undefined,
});

export function TextField({ label, error, hint, onText, ...rest }: Common & InputHTMLAttributes<HTMLInputElement> & { onText: (value: string) => void }) {
  const id = useId();
  return (
    <Frame {...{ label, error, hint, id }}>
      <input {...rest} {...describe(id, { error, hint })} onChange={(e) => onText(e.target.value)} />
    </Frame>
  );
}

export function TextArea({ label, error, hint, onText, ...rest }: Common & TextareaHTMLAttributes<HTMLTextAreaElement> & { onText: (value: string) => void }) {
  const id = useId();
  return (
    <Frame {...{ label, error, hint, id }}>
      <textarea {...rest} {...describe(id, { error, hint })} onChange={(e) => onText(e.target.value)} />
    </Frame>
  );
}

export function Select({ label, error, hint, onText, children, ...rest }: Common & SelectHTMLAttributes<HTMLSelectElement> & { onText: (value: string) => void }) {
  const id = useId();
  return (
    <Frame {...{ label, error, hint, id }}>
      <select {...rest} {...describe(id, { error, hint })} onChange={(e) => onText(e.target.value)}>{children}</select>
    </Frame>
  );
}

export function Check({ checked, onCheck, error, children }: { checked: boolean; onCheck: (value: boolean) => void; error?: string; children: ReactNode }) {
  return (
    <div className="field">
      <label className="ck">
        <input type="checkbox" checked={checked} onChange={(e) => onCheck(e.target.checked)} />
        <span>{children}</span>
      </label>
      {error && <p className="ferr">{error}</p>}
    </div>
  );
}

/** Nhóm nút chọn một. */
export function Segment<T extends string>({ label, value, options, error, onPick }: { label: string; value: T | null; options: [T, ReactNode][]; error?: string; onPick: (value: T) => void }) {
  return (
    <div className="seg" role="group" aria-label={label}>
      {options.map(([v, text]) => (
        <button key={v} type="button" aria-pressed={v === value} onClick={() => onPick(v)}>{text}</button>
      ))}
      {error && <p className="ferr" role="alert">{error}</p>}
    </div>
  );
}

export const Alert = ({ children }: { children: ReactNode }) => (children ? <p className="note" role="alert">{children}</p> : null);
