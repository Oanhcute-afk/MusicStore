import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, Eye, EyeOff, KeyRound, LockKeyhole, Mail, ShieldCheck } from 'lucide-react';
import { api, errorText } from '../api';
import './forgot-password.css';
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Quên mật khẩu: email -> OTP 6 số -> mật khẩu mới. */
export default function ForgotPassword() {
  const navigate = useNavigate();
  const [step, setStep] = useState(1);
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [resetToken, setResetToken] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = window.setInterval(() => setCooldown(value => Math.max(0, value - 1)), 1000);
    return () => window.clearInterval(timer);
  }, [cooldown > 0]);
  const withRequest = async action => {
    setBusy(true);
    setError('');
    setMessage('');
    try {
      await action();
    } catch (err) {
      const status = err.response?.status;
      if (status === 503) {
        setError('Không thể gửi email lúc này. Hãy kiểm tra cấu hình SMTP hoặc liên hệ quản trị viên.');
      } else if (status === 429) {
        setError('Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau.');
      } else if (status === 400 && step === 2) {
        setError('Mã OTP không đúng, đã hết hạn hoặc vượt số lần thử. Hãy kiểm tra lại hoặc yêu cầu mã mới.');
      } else if (status === 400 && step === 3) {
        setError('Phiên đặt lại mật khẩu đã hết hạn. Hãy yêu cầu mã OTP mới.');
      } else {
        setError(errorText(err));
      }
    } finally {
      setBusy(false);
    }
  };
  const requestCode = event => {
    event?.preventDefault();
    if (!EMAIL_PATTERN.test(email.trim())) {
      setError('Vui lòng nhập địa chỉ email hợp lệ.');
      return;
    }
    if (cooldown > 0) return;
    withRequest(async () => {
      const response = await api.post('/auth/password-reset/request', {
        email: email.trim()
      });
      setStep(2);
      setCooldown(60);
      setMessage(response.data?.message || 'Nếu email hợp lệ, mã OTP sẽ được gửi đến hộp thư.');
    });
  };
  const verifyCode = event => {
    event.preventDefault();
    if (!/^\d{6}$/.test(otp)) {
      setError('Mã OTP phải có đúng 6 chữ số.');
      return;
    }
    withRequest(async () => {
      const {
        data
      } = await api.post('/auth/password-reset/verify', {
        email: email.trim(),
        otp
      });
      setResetToken(data.resetToken);
      setOtp('');
      setStep(3);
      setMessage('Xác thực OTP thành công. Hãy tạo mật khẩu mới.');
    });
  };
  const confirmReset = event => {
    event.preventDefault();
    if (newPassword.length < 8) {
      setError('Mật khẩu mới phải có ít nhất 8 ký tự.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Mật khẩu xác nhận không trùng khớp.');
      return;
    }
    withRequest(async () => {
      await api.post('/auth/password-reset/confirm', {
        email: email.trim(),
        resetToken,
        newPassword
      });
      setNewPassword('');
      setConfirmPassword('');
      setResetToken('');
      setStep(4);
    });
  };
  return <div className="ms-forgot-page">
    <div className="ms-forgot-card">
      <Link to="/login" className="ms-forgot-back"><ArrowLeft size={16} /> Quay lại đăng nhập</Link>
      <div className="ms-forgot-emblem">♫</div>
      <p className="ms-forgot-brand">MUSICSTORE · BẢO MẬT TÀI KHOẢN</p>
      <h1>
        {step === 1 ? 'Quên mật khẩu?' : step === 2 ? 'Xác thực mã OTP' : step === 3 ? 'Tạo mật khẩu mới' : 'Khôi phục thành công'}
      </h1>
      <p className="ms-forgot-intro">
        {step === 1 && 'Nhập email bạn đã dùng để đăng ký. MusicStore sẽ gửi mã OTP bảo mật gồm 6 số.'}
        {step === 2 && <>Nhập mã gồm 6 chữ số gửi tới <strong>
          {email}
        </strong>. Mã chỉ có hiệu lực 10 phút.</>}
        {step === 3 && 'Mật khẩu mới sẽ thay thế mật khẩu cũ. Các phiên đăng nhập cũ sẽ hết hiệu lực.'}
        {step === 4 && 'Mật khẩu đã được cập nhật. Bạn có thể đăng nhập lại bằng tài khoản của mình.'}
      </p>
      {step < 4 && <div className="ms-forgot-steps" aria-label="Các bước khôi phục mật khẩu">
        {[1, 2, 3].map(number => <span key={number} className={number <= step ? 'active' : ''} />)}
      </div>}
      {error && <div className="ms-forgot-alert error" role="alert">
        {error}
      </div>}
      {message && <div className="ms-forgot-alert success" role="status">
        {message}
      </div>}
      {step === 1 && <form onSubmit={requestCode}>
        <label htmlFor="reset-email">Email đã đăng ký</label>
        <div className="ms-forgot-field">
          <Mail size={18} />
          <input
            id="reset-email"
            type="email"
            autoComplete="email"
            required
            maxLength={150}
            placeholder="vidu@gmail.com"
            value={email}
            onChange={e => setEmail(e.target.value)}
          />
        </div>
        <button className="ms-forgot-button" type="submit" disabled={busy}>
          {busy ? 'Đang gửi mã...' : 'Gửi mã OTP qua email'}
        </button>
      </form>}
      {step === 2 && <form onSubmit={verifyCode}>
        <label htmlFor="reset-otp">Mã xác thực 6 số</label>
        <div className="ms-forgot-field">
          <KeyRound size={18} />
          <input
            id="reset-otp"
            className="ms-forgot-otp"
            inputMode="numeric"
            autoComplete="one-time-code"
            required
            pattern="[0-9]{6}"
            maxLength={6}
            placeholder="000000"
            value={otp}
            onChange={e => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
          />
        </div>
        <button className="ms-forgot-button" type="submit" disabled={busy || otp.length !== 6}>
          {busy ? 'Đang kiểm tra...' : 'Xác nhận OTP'}
        </button>
        <div className="ms-forgot-resend">
          <button
            type="button"
            onClick={() => {
              setError('');
              requestCode();
            }}
            disabled={busy || cooldown > 0}
          >
            {cooldown > 0 ? `Gửi lại sau ${cooldown}s` : 'Gửi lại mã OTP'}
          </button>
          <button
            type="button"
            onClick={() => {
              setStep(1);
              setOtp('');
              setError('');
              setMessage('');
            }}
          >
            Đổi email
          </button>
        </div>
      </form>}
      {step === 3 && <form onSubmit={confirmReset}>
        <label htmlFor="reset-new-password">Mật khẩu mới</label>
        <div className="ms-forgot-field">
          <LockKeyhole size={18} />
          <input
            id="reset-new-password"
            type={showPassword ? 'text' : 'password'}
            autoComplete="new-password"
            minLength={8}
            maxLength={72}
            required
            placeholder="Ít nhất 8 ký tự"
            value={newPassword}
            onChange={e => setNewPassword(e.target.value)}
          />
          <button
            className="ms-forgot-eye"
            type="button"
            aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
            onClick={() => setShowPassword(value => !value)}
          >
            {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
          </button>
        </div>
        <label htmlFor="reset-confirm-password">Nhập lại mật khẩu mới</label>
        <div className="ms-forgot-field">
          <ShieldCheck size={18} />
          <input
            id="reset-confirm-password"
            type={showPassword ? 'text' : 'password'}
            autoComplete="new-password"
            required
            placeholder="Nhập lại mật khẩu"
            value={confirmPassword}
            onChange={e => setConfirmPassword(e.target.value)}
          />
        </div>
        <button className="ms-forgot-button" type="submit" disabled={busy}>
          {busy ? 'Đang cập nhật...' : 'Đặt lại mật khẩu'}
        </button>
        <button
          className="ms-forgot-restart"
          type="button"
          onClick={() => {
            setStep(1);
            setResetToken('');
            setNewPassword('');
            setConfirmPassword('');
            setError('');
            setMessage('');
          }}
        >Yêu cầu mã OTP mới</button>
      </form>}
      {step === 4 && <div className="ms-forgot-finished">
        <CheckCircle2 size={46} color="#23785e" />
        <button
          className="ms-forgot-button"
          type="button"
          onClick={() => navigate('/login', {
            replace: true
          })}
        >
          Đến trang đăng nhập
        </button>
      </div>}
      <p className="ms-forgot-note"><ShieldCheck size={15} /> MusicStore không bao giờ yêu cầu bạn cung cấp OTP cho nhân viên hỗ trợ.</p>
    </div>
  </div>;
}
