import { type FormEvent, useState } from 'react';
import { useNavigate } from 'react-router';
import { queryClient, useSession } from '@/api/queries';
import { account } from '@/api/schema';
import { session } from '@/api/session';
import { ROLE_NAME } from '@/layout/nav';
import { phone } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { Head } from '@/ui/Bits';
import { Alert, TextField } from '@/ui/Form';
import { toast } from '@/ui/Toast';

export function AccountPage() {
  const { me } = useSession();
  const navigate = useNavigate();
  const [current, setCurrent] = useState('');
  const [password, setPassword] = useState('');
  const leave = () => { session.close(); queryClient.clear(); void navigate('/dang-nhap', { replace: true }); };
  const change = useAction(async () => {
    await account.changePassword({ current, password });
    toast('Đã đổi mật khẩu, mời đăng nhập lại');
    leave();
  });
  const logout = useAction(async () => { await account.logout(); leave(); });
  if (!me) return null;
  return (
    <div className="page">
      <Head title="Tài khoản"><button type="button" className="b" disabled={logout.busy} onClick={() => void logout.run()}>Đăng xuất</button></Head>
      <Alert>{logout.message}</Alert>
      <div className="two">
        <section className="box">
          <h2 className="h3">{me.fullName}</h2>
          <dl className="facts">
            <div><dt>Vai trò</dt><dd>{ROLE_NAME[me.role]}</dd></div>
            {me.email && <div><dt>Email</dt><dd>{me.email}</dd></div>}
            {me.phone && <div><dt>Số điện thoại</dt><dd>{phone(me.phone)}</dd></div>}
          </dl>
          <p className="mute sm">Muốn đổi email hoặc số điện thoại đăng nhập, liên hệ quầy tiếp đón và mang giấy tờ tùy thân.</p>
        </section>
        <section className="box">
          <h2 className="h3">Đổi mật khẩu</h2>
          <form className="stack" onSubmit={(e: FormEvent) => { e.preventDefault(); void change.run(); }}>
            <Alert>{change.message}</Alert>
            <TextField label="Mật khẩu hiện tại" type="password" autoComplete="current-password" value={current} onText={setCurrent} required error={change.fields.current} />
            <TextField label="Mật khẩu mới" type="password" autoComplete="new-password" value={password} onText={setPassword} required error={change.fields.password} hint="Từ 8 ký tự, có cả chữ và số" />
            <button className="b p" disabled={change.busy}>Đổi mật khẩu</button>
          </form>
        </section>
      </div>
    </div>
  );
}
