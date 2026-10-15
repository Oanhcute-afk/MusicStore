import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { UserRound, MapPin, Lock, Package, ShieldCheck, Ticket, Heart, History, Bell, MessageCircle, Award } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { api, orderDisplay, money } from '../api';
const links = [
  ['/account', 'Thông tin cá nhân', UserRound],
  ['/account/addresses', 'Địa chỉ nhận hàng', MapPin],
  ['/account/security', 'Bảo mật tài khoản', Lock],
  ['/orders', 'Đơn đã mua', Package],
  ['/account/warranty', 'Bảo hành của tôi', ShieldCheck],
  ['/account/coupons', 'Mã giảm giá', Ticket],
  ['/account/loyalty', 'Khách hàng thân thiết', Award],
  ['/wishlist', 'Sản phẩm yêu thích', Heart],
  ['/account/history', 'Lịch sử xem', History],
  ['/notifications', 'Thông báo', Bell]
];
export function AccountCenter({
  children
}) {
  const {
    user
  } = useAuth();
  const {
    pathname
  } = useLocation();
  return <div className="container section ms-account-center">
    <header className="ms-account-header">
      <span className="ms-account-avatar">
        <UserRound size={27} />
      </span>
      <div>
        <h1>Tài khoản của tôi</h1>
        <p>Xin chào, {user?.fullName} · Quản lý trải nghiệm mua sắm</p>
      </div>
    </header>
    <div className="ms-account-layout">
      <aside className="ms-account-sidebar" aria-label="Quản lý tài khoản">
        {links.filter((_, i) => user?.role === 'CUSTOMER' || i < 3).map(([to, label, Icon]) => <NavLink
          key={to}
          to={to}
          end={to !== '/orders'}
          className={({
            isActive
          }) => isActive ? 'active' : ''}
        >
          <Icon size={19} />
          {label}
        </NavLink>)}
        {user?.role === 'CUSTOMER' && <Link className="ms-account-help" to="/chat"><MessageCircle size={19} /> Chat hỗ trợ</Link>}
      </aside>
      <div className="ms-account-body" key={pathname}>
        {children}
      </div>
    </div>
  </div>;
}
export function AccountOverview() {
  const [data, D] = useState(null);
  useEffect(() => {
    let live = true;
    const count = status => api.get('/orders/cards', {
      params: {
        page: 0,
        size: 1,
        status
      }
    }).then(r => r.data);
    Promise.allSettled([
      count('shipping'),
      count('completed'),
      api.get('/warranties'),
      api.get('/coupons/available'),
      count('')
    ]).then(r => {
      if (live) D(r.map(x => x.status === 'fulfilled' ? x.value : null));
    });
    return () => {
      live = false;
    };
  }, []);
  const d = data || [],
    latest = d[4]?.items?.[0];
  return <section className="panel form-panel ms-account-overview">
    <h2>Tổng quan tài khoản</h2>
    <div className="ms-account-stats">
      {[
        ['Đang giao', d[0]?.total, '/orders'],
        ['Đã mua (hoàn tất)', d[1]?.total, '/orders'],
        ['Sản phẩm bảo hành', d[2]?.data?.length, '/account/warranty'],
        [
          'Voucher chưa sử dụng',
          d[3]?.data?.filter(c => c.owned && !c.used && !c.exhausted).length,
          '/account/coupons'
        ]
      ].map(([label, n, to]) => <Link key={label} to={to}>
        <span>
          {label}
        </span>
        <strong>
          {n ?? '—'}
        </strong>
      </Link>)}
    </div>
    <h3>Đơn hàng gần nhất</h3>
    {latest ? <Link className="ms-account-latest" to={'/orders/' + latest.order.id}>
      <strong>
        {latest.order.orderCode}
      </strong>
      <span>
        {latest.items?.map(i => i.productName).join(', ')}
      </span>
      <span>{orderDisplay(latest.order)} · {money(latest.order.totalAmount)}</span>
    </Link> : <p className="muted">
      {!data ? 'Đang tải…' : d[4] ? 'Chưa có đơn hàng.' : 'Không tải được đơn gần nhất.'}
    </p>}
  </section>;
}
export function AccountSecurity() {
  return <section className="panel form-panel">
    <h2>Bảo mật tài khoản</h2>
    <p>Đổi mật khẩu bằng quy trình xác minh email và mã OTP hiện có. Không chia sẻ mã xác minh với người khác.</p>
    <Link className="btn primary" to="/forgot-password">Đổi / đặt lại mật khẩu</Link>
  </section>;
}
