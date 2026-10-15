import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
export default function VerificationResend({
  initialEmail = ''
}) {
  const [email, E] = useState(initialEmail),
    [until, U] = useState(0),
    [now, N] = useState(Date.now()),
    [busy, B] = useState(false),
    [notice, S] = useState(''),
    [error, X] = useState('');
  const left = Math.max(0, Math.ceil((until - now) / 1000));
  useEffect(() => {
    const t = setInterval(() => N(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  async function send(e) {
    e.preventDefault();
    if (busy || left) return;
    B(true);
    X('');
    S('');
    try {
      const r = await api.post('/auth/resend-verification', {
        email: email.trim()
      });
      U(Date.now() + 60000);
      N(Date.now());
      S(r.data.message);
    } catch (e) {
      X(errorText(e));
      if (e.response?.status === 429) U(Date.now() + 60000);
    } finally {
      B(false);
    }
  }
  return <form className="ms-resend" onSubmit={send}>
    <label>Email đã đăng ký<input
      type="email"
      maxLength={150}
      required
      value={email}
      onChange={e => E(e.target.value)}
    /></label>
    <button type="submit" className="btn outline full" disabled={busy || left > 0}>
      {busy ? 'Đang gửi…' : left ? `Gửi lại sau ${left}s` : 'Gửi lại email xác thực'}
    </button>
    {notice && <p role="status">
      {notice}
    </p>}
    {error && <p role="alert" className="alert error">
      {error}
    </p>}
    <small>Liên kết mới thay thế liên kết cũ; tối đa 5 yêu cầu mỗi giờ cho một email.</small>
  </form>;
}
