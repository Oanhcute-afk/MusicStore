import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { CheckCircle2, Clock, AlertCircle, Package } from 'lucide-react';
import { api, money, errorText, orderDisplay } from '../api';
import { Loading, Notice } from '../components/Layout';
export default function OrderConfirmation() {
  const {
    id
  } = useParams();
  const [data, D] = useState(null),
    [error, E] = useState(''),
    [clock, C] = useState(Date.now());
  useEffect(() => {
    let live = true;
    let busy = false;
    const load = async () => {
      if (busy) return;
      busy = true;
      try {
        const {
          data
        } = await api.get('/orders/' + id);
        if (live) {
          D({
            ...data,
            receivedAt: Date.now()
          });
          E('');
        }
      } catch (e) {
        if (live) E(errorText(e));
      } finally {
        busy = false;
      }
    };
    D(null);
    load();
    const t = setInterval(load, 5000),
      c = setInterval(() => C(Date.now()), 1000);
    return () => {
      live = false;
      clearInterval(t);
      clearInterval(c);
    };
  }, [id]);
  if (!data) return <div className="container section">
    <Notice error={error} />
    {!error && <Loading />}
  </div>;
  const o = data.order,
    ps = data.payments || [],
    paid = ps.some(p => p.status === 'PAID'),
    cod = o.paymentMethod === 'COD',
    cancel = o.status === 'CANCELLED',
    refund = ps.some(p => ['REFUNDED', 'REFUND_PENDING'].includes(p.status)),
    remaining = Math.max(0, Math.ceil((Number(data.paymentExpiresAt || 0) - (Number(data.serverNow || data.receivedAt) + clock - data.receivedAt)) / 1000)),
    expired = !cod && !paid && remaining === 0,
    failed = !paid && ps[0]?.status === 'FAILED',
    ok = !cancel && !refund && (cod || paid) && !['CANCEL_REQUESTED', 'INFO_INVALID'].includes(o.status),
    title = cancel || ['CANCEL_REQUESTED', 'INFO_INVALID'].includes(o.status) ? orderDisplay(o) : refund ? 'Đơn hàng đang được xử lý hoàn tiền' : ok ? cod ? 'Đặt hàng thành công!' : 'Thanh toán thành công!' : expired ? 'Hết thời gian thanh toán' : failed ? 'Thanh toán chưa thành công' : 'Đơn hàng đang chờ thanh toán',
    Icon = ok ? CheckCircle2 : cancel || expired || failed ? AlertCircle : Clock;
  return <div className="container section ms-confirmation">
    <article className="panel ms-confirmation-card">
      <div className={'ms-confirmation-icon ' + (ok ? 'ok' : 'pending')}>
        <Icon size={35} />
      </div>
      <h1>
        {title}
      </h1>
      <p>
        {ok ? 'Cảm ơn bạn đã lựa chọn MusicStore.' : cancel ? 'Vui lòng xem chi tiết để biết kết quả xử lý.' : refund ? 'Theo dõi trạng thái trong chi tiết đơn hàng.' : 'Bạn có thể kiểm tra giao dịch trong chi tiết đơn hàng.'}
      </p>
      <Notice error={error} />
      <div className="ms-confirmation-facts">
        <div>
          <span><Package size={17} /> Mã đơn hàng</span>
          <strong>
            {o.orderCode}
          </strong>
        </div>
        <div>
          <span>Tổng đơn hàng</span>
          <strong>
            {money(o.totalAmount)}
          </strong>
        </div>
        <div>
          <span>Thanh toán</span>
          <strong>
            {refund || cancel ? orderDisplay(o) : paid ? cod ? 'Đã ghi nhận thanh toán COD' : 'Đã thanh toán mô phỏng' : cod ? 'Thanh toán khi nhận hàng (COD)' : failed ? 'Thất bại – có thể thử lại' : 'Chưa thanh toán'}
          </strong>
        </div>
        {!cod && !paid && !cancel && !refund && <div>
          <span>Thời gian giữ hàng còn lại</span>
          <strong>{Math.floor(remaining / 60)}:{String(remaining % 60).padStart(2, '0')}</strong>
        </div>}
      </div>
      {!cod && <p className="muted small">Thanh toán trực tuyến trong phiên bản hiện tại là mô phỏng, không chuyển tiền thật.</p>}
      <Link className="btn primary full" to={'/orders/' + id}>
        {ok || cancel || expired || refund ? 'Theo dõi đơn hàng' : failed ? 'Thử thanh toán lại' : 'Tiếp tục thanh toán'}
      </Link>
      <Link className="text-link" to="/products">Tiếp tục khám phá nhạc cụ</Link>
    </article>
  </div>;
}
