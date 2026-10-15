import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ShoppingBag, TicketPercent, ArrowLeft } from 'lucide-react';
import { api, errorText, money, dateText } from '../api';
import { Notice, Loading } from '../components/Layout';

/** Ví coupon của Customer — coupon hóa đơn, tách biệt với promotions của sản phẩm. */
export default function MyCoupons() {
  const [available, setAvailable] = useState([]);
  const [owned, setOwned] = useState([]);
  const [inputCode, setInputCode] = useState('');
  const [busyCode, setBusyCode] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const load = useCallback(async () => {
    try {
      const [a, b] = await Promise.all([api.get('/coupons/available'), api.get('/coupons/mine')]);
      setAvailable(a.data || []);
      setOwned(b.data || []);
      setError('');
    } catch (e) {
      setError(errorText(e));
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    load();
  }, [load]);
  async function claim(code) {
    const cleanCode = String(code || '').trim().toUpperCase();
    if (!cleanCode) {
      setError('Vui lòng nhập mã giảm giá.');
      return;
    }
    setBusyCode(cleanCode);
    setError('');
    setSuccess('');
    try {
      await api.post('/coupons/claim', {
        code: cleanCode
      });
      setSuccess(`Đã lưu mã ${cleanCode} vào tài khoản.`);
      setInputCode('');
      await load();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusyCode('');
    }
  }
  const activeOwned = owned.filter(c => !c.used && !c.exhausted);
  return <main className="container section ms-my-coupons">
    <div className="page-heading">
      <span className="eyebrow dark">ƯU ĐÃI DÀNH CHO BẠN</span>
      <h1><TicketPercent size={32} aria-hidden="true" /> Mã giảm giá của tôi</h1>
      <p>Mã được giảm trên tổng tiền hóa đơn sau khi tính khuyến mãi của từng sản phẩm.</p>
    </div>
    <Link to="/account" className="text-link"><ArrowLeft size={16} /> Trở về tài khoản</Link>
    <Notice error={error} success={success} />
    {loading ? <Loading /> : <>
      <section className="panel form-panel ms-coupons-section">
        <h2><ShoppingBag size={20} /> Mã đã lưu ({activeOwned.length} có thể sử dụng)</h2>
        {!owned.length ? <p className="muted">Bạn chưa lưu mã nào. Chọn một ưu đãi bên dưới.</p> : <div className="ms-wallet-cards">
          {owned.map(c => <CouponCard key={c.id} c={c} saved />)}
        </div>}
      </section>
      <section className="panel form-panel ms-coupons-section">
        <h2>Khám phá mã giảm giá</h2>
        <p className="muted">Chọn Lưu mã để thêm vào tài khoản. Mỗi đơn chỉ áp dụng một mã giảm giá hóa đơn.</p>
        {available.length === 0 ? <p className="muted">Chưa có mã nào đang diễn ra.</p> : <div className="ms-wallet-cards">
          {available.map(c => <CouponCard
            key={c.id}
            c={c}
            onClaim={() => claim(c.code)}
            busy={!!busyCode}
          />)}
        </div>}
        <form
          className="ms-coupon-claim-form"
          onSubmit={e => {
            e.preventDefault();
            claim(inputCode);
          }}
        >
          <label htmlFor="claim-coupon">Nhập mã bạn đã nhận được</label>
          <div className="ms-inline-coupon">
            <input
              id="claim-coupon"
              value={inputCode}
              placeholder="Ví dụ: STUDENT10"
              onChange={e => setInputCode(e.target.value.toUpperCase())}
            />
            <button className="btn primary small" type="submit" disabled={!!busyCode}>Lưu mã</button>
          </div>
        </form>
      </section>
    </>}
  </main>;
}
function CouponCard({
  c,
  saved = false,
  onClaim,
  busy = false
}) {
  const unavailable = c.used || c.exhausted;
  return <div className="ms-wallet-card">
    <b>
      {c.code}
    </b>
    <span>
      {c.description}
    </span>
    <small>Hóa đơn tối thiểu: {money(c.minOrderAmount)} · Hạn: {dateText(c.endAt)}</small>
    {c.discountType === 'PERCENT' && <small>
      Giảm {Number(c.discountValue)}%
      {c.maxDiscount == null ? ' · Không giới hạn trần giảm' : ` · Tối đa ${money(c.maxDiscount)}`}
    </small>}
    {saved ? <span className={unavailable ? 'ms-coupon-status-off' : 'ms-coupon-status-on'}>
      {c.used ? 'Đã sử dụng' : c.exhausted ? 'Đã hết lượt' : 'Đã lưu · Sẵn sàng sử dụng'}
    </span> : <button
      type="button"
      className="btn outline small"
      disabled={c.owned || unavailable || busy}
      onClick={onClaim}
    >
      {c.owned ? 'Đã lưu' : c.used ? 'Đã sử dụng' : c.exhausted ? 'Đã hết lượt' : 'Lưu mã'}
    </button>}
  </div>;
}
