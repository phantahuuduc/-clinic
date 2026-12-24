import { type FormEvent, type ReactNode, useState } from 'react';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router';
import { queryClient, useClinic, useSession } from '@/api/queries';
import { account, type Gender, type SessionBody } from '@/api/schema';
import { session } from '@/api/session';
import { safeNext } from '@/layout/Guard';
import { NAV } from '@/layout/nav';
import { GENDER, phone } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { Alert, Check, Segment, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

/** Nửa trái là biểu mẫu, nửa phải là ảnh phòng khám kèm điều cần biết. */
function Frame({ title, note, children }: { title: string; note?: ReactNode; children: ReactNode }) {
  const { data: clinic } = useClinic();
  return (
    <div className="auth">
      <div><h1>{title}</h1>{note && <p className="mute">{note}</p>}{children}</div>
      <div className="who">
        <img src="/img/quay.webp" alt="Quầy tiếp đón của phòng khám" width={1500} height={1000} />
        <p>Cần giúp đỡ về tài khoản, gọi {clinic ? <a href={`tel:${clinic.hotline}`}>{phone(clinic.hotline)}</a> : 'quầy tiếp đón'}. Nhân viên phòng khám không bao giờ hỏi mật khẩu hay mã xác minh của bạn.</p>
      </div>
    </div>
  );
}

const submit = (run: () => unknown) => (e: FormEvent) => { e.preventDefault(); void run(); };

function useEnter() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  return (body: SessionBody) => {
    queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== 'clinic' });
    session.open(body);
    void navigate(safeNext(params.get('tiep'), NAV[body.me.role][0]![0]), { replace: true });
  };
}

export function LoginPage() {
  const { me } = useSession();
  const [params] = useSearchParams();
  const [login, setLogin] = useState('');
  const [password, setPassword] = useState('');
  const enter = useEnter();
  const send = useAction(async () => enter(await account.login({ login, password })));
  if (me) return <Navigate to={safeNext(params.get('tiep'), NAV[me.role][0]![0])} replace />;
  return (
    <Frame title="Đăng nhập" note={params.has('tiep') ? 'Đăng nhập để tiếp tục việc đang làm.' : undefined}>
      <form className="stack" onSubmit={submit(send.run)}>
        <Alert>{send.message}</Alert>
        <TextField label="Email hoặc số điện thoại" value={login} onText={setLogin} autoComplete="username" required error={send.fields.login} />
        <TextField label="Mật khẩu" type="password" value={password} onText={setPassword} autoComplete="current-password" required error={send.fields.password} />
        <button className="b p" disabled={send.busy}>Đăng nhập</button>
        <p><Link to="/quen-mat-khau">Quên mật khẩu</Link></p>
        <p>Chưa có tài khoản? <Link to={`/dang-ky?${params}`}>Tạo tài khoản bệnh nhân</Link></p>
      </form>
    </Frame>
  );
}

export function RegisterPage() {
  const [params] = useSearchParams();
  const [form, setForm] = useState({ fullName: '', dob: '', gender: null as Gender | null, phone: '', email: '', password: '', consent: false });
  const [sent, setSent] = useState(false);
  const set = (key: keyof typeof form) => (value: string) => setForm((f) => ({ ...f, [key]: value }));
  const send = useAction(async () => { await account.register(form); setSent(true); });
  if (sent) return <VerifyStep email={form.email} onBack={() => setSent(false)} resend={() => account.register(form)} />;
  const e = send.fields;
  return (
    <Frame title="Tạo tài khoản" note="Một tài khoản đặt lịch được cho cả gia đình.">
      <form className="stack" onSubmit={submit(send.run)}>
        <Alert>{send.message}</Alert>
        <TextField label="Họ và tên" value={form.fullName} onText={set('fullName')} autoComplete="name" required error={e.fullName} />
        <TextField label="Ngày sinh" type="date" value={form.dob} onText={set('dob')} autoComplete="bday" required error={e.dob} />
        <Segment label="Giới tính" value={form.gender} options={Object.entries(GENDER) as [Gender, string][]} onPick={set('gender')} error={e.gender} />
        <TextField label="Số điện thoại" inputMode="tel" value={form.phone} onText={set('phone')} autoComplete="tel" required error={e.phone} />
        <TextField label="Email nhận mã xác minh" type="email" value={form.email} onText={set('email')} autoComplete="email" required error={e.email} />
        <TextField label="Mật khẩu" type="password" value={form.password} onText={set('password')} autoComplete="new-password" required error={e.password} hint="Từ 8 ký tự, có cả chữ và số" />
        <Check checked={form.consent} onCheck={(consent) => setForm((f) => ({ ...f, consent }))} error={e.consent}>
          Tôi đồng ý để phòng khám lưu và dùng dữ liệu sức khỏe của tôi cho việc khám chữa bệnh. Tôi có thể rút đồng ý trong mục Hồ sơ gia đình.
        </Check>
        <button className="b p" disabled={send.busy}>Gửi mã xác minh</button>
        <p>Đã có tài khoản? <Link to={`/dang-nhap?${params}`}>Đăng nhập</Link></p>
      </form>
    </Frame>
  );
}

function VerifyStep({ email, onBack, resend }: { email: string; onBack: () => void; resend: () => Promise<unknown> }) {
  const [otp, setOtp] = useState('');
  const enter = useEnter();
  const send = useAction(async () => enter(await account.verify({ email, otp })));
  const again = useAction(async () => { await resend(); toast('Đã gửi mã mới'); });
  return (
    <Frame title="Nhập mã xác minh" note={<>Mã gồm 6 chữ số đã gửi tới <b>{email}</b>, dùng được trong 10 phút.</>}>
      <form className="stack" onSubmit={submit(send.run)}>
        <Alert>{send.message ?? again.message}</Alert>
        <TextField label="Mã xác minh" className="otp" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={otp} onText={(v) => setOtp(v.replace(/\D/g, ''))} autoFocus required />
        <button className="b p" disabled={send.busy || otp.length < 6}>Xác minh và đăng nhập</button>
        <div className="row"><button type="button" className="t" disabled={again.busy} onClick={() => void again.run()}>Gửi lại mã</button><button type="button" className="t" onClick={onBack}>Sửa email</button></div>
      </form>
    </Frame>
  );
}

export function ForgotPage() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState(false);
  const send = useAction(async () => { await account.forgot({ email }); setSent(true); });
  return (
    <Frame title="Quên mật khẩu">
      {sent ? (
        <div className="stack form"><p>Nếu email này có tài khoản, liên kết đặt mật khẩu mới đã được gửi đi. Liên kết dùng được một lần. Nhớ xem cả mục thư rác.</p><Link className="b" to="/dang-nhap">Về trang đăng nhập</Link></div>
      ) : (
        <form className="stack" onSubmit={submit(send.run)}>
          <Alert>{send.message}</Alert>
          <TextField label="Email của tài khoản" type="email" value={email} onText={setEmail} autoComplete="email" required error={send.fields.email} />
          <button className="b p" disabled={send.busy}>Gửi liên kết đặt mật khẩu mới</button>
          <p><Link to="/dang-nhap">Quay lại đăng nhập</Link></p>
        </form>
      )}
    </Frame>
  );
}

/** Mã nằm sau dấu # nên không bị gửi tới máy chủ hay lọt vào nhật ký truy cập. */
export function SetPasswordPage() {
  const [token] = useState(() => location.hash.slice(1));
  const [password, setPassword] = useState('');
  const navigate = useNavigate();
  const send = useAction(async () => {
    await account.reset({ token, password });
    toast('Đã đặt mật khẩu mới, mời đăng nhập');
    void navigate('/dang-nhap', { replace: true });
  });
  return (
    <Frame title="Đặt mật khẩu mới" note="Mọi thiết bị đang đăng nhập tài khoản này sẽ phải đăng nhập lại.">
      <form className="stack" onSubmit={submit(send.run)}>
        <Alert>{token ? send.message : 'Liên kết thiếu mã. Mở lại đúng liên kết trong email.'}</Alert>
        <TextField label="Mật khẩu mới" type="password" value={password} onText={setPassword} autoComplete="new-password" required error={send.fields.password} hint="Từ 8 ký tự, có cả chữ và số" />
        <button className="b p" disabled={send.busy || !token}>Lưu mật khẩu</button>
      </form>
    </Frame>
  );
}
