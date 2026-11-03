import { useAuth } from '../context/AuthContext';
import { employeeNotificationPath } from '../components/notificationRoutes.mjs';
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Bell, Package, MessageCircle, Tag } from 'lucide-react';
import { api, dateText, errorText } from '../api';
export default function Notifications() {
  const { user } = useAuth();
  const [filter, F] = useState('ALL'),
    [page, P] = useState(0),
    [data, D] = useState(null),
    [error, E] = useState(''),
    [busy, B] = useState(false),
    [rev, R] = useState(0),
    nav = useNavigate();
  useEffect(() => {
    let live = true;
    D(null);
    E('');
    api.get('/notifications/page', {
      params: {
        type: filter === 'UNREAD' ? 'ALL' : filter,
        unread: filter === 'UNREAD',
        page,
        size: 20
      }
    }).then(r => {
      if (live) {
        D(r.data);
        if (page > 0 && !r.data.items.length) P(x => x - 1);
      }
    }).catch(e => {
      if (live) E(errorText(e));
    });
    return () => {
      live = false;
    };
  }, [filter, page, rev]);
  async function read(n) {
    try {
      if (!n.read_at) await api.put(`/notifications/${n.id}/read`);
      R(x => x + 1);
      window.dispatchEvent(new Event('musicstore:notifications-refresh'));
      window.dispatchEvent(new Event('musicstore:notifications-read'));
      if (user?.role !== 'CUSTOMER') nav(employeeNotificationPath(user?.role, n));
      else if (n.order_id) nav(`/orders/${n.order_id}`);
    } catch (e) {
      E(errorText(e));
    }
  }
  async function all() {
    B(true);
    try {
      await api.post('/notifications/read-all');
      P(0);
      R(x => x + 1);
      window.dispatchEvent(new Event('musicstore:notifications-refresh'));
      window.dispatchEvent(new Event('musicstore:notifications-read'));
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  return <main className="container section ms-ops">
    <Link to={user?.role === 'CUSTOMER' ? '/account' : user?.role === 'ADMIN' ? '/admin' : '/staff'}>← Quay lại</Link>
    <div className="section-title">
      <h1>Thông báo</h1>
      <span>{data?.unread ?? '—'} chưa đọc</span>
    </div>
    <section className="panel form-panel">
      <div className="ms-ops-filters">
        {[
          ['ALL', 'Tất cả'],
          ['UNREAD', 'Chưa đọc'],
          ['ORDER', 'Đơn hàng'],
          ['CASE', 'Khiếu nại & bảo hành'],
          ['PROMO', 'Ưu đãi'],
          ['OTHER', 'Khác']
        ].map(([k, t]) => <button
          className={'btn small ' + (filter === k ? 'primary' : 'outline')}
          key={k}
          onClick={() => {
            F(k);
            P(0);
          }}
        >
          {t}
        </button>)}
        <button className="btn outline small" disabled={busy || !data?.unread} onClick={all}>Đọc tất cả</button>
      </div>
      {error && <p className="alert error">
        {error}
      </p>}
      {!data ? <p>
        {error ? 'Không tải được thông báo.' : 'Đang tải…'}
      </p> : data.items.length ? data.items.map(n => {
        const Icon = n.notification_type === 'CASE' ? MessageCircle : n.notification_type === 'ORDER' ? Package : n.notification_type === 'PROMO' ? Tag : Bell;
        return <button
          type="button"
          className={'ms-center-note ' + (!n.read_at ? 'unread' : '')}
          key={n.id}
          onClick={() => read(n)}
        >
          <Icon size={21} />
          <span>
            <strong>
              {n.title}
            </strong>
            <span>
              {n.message}
            </span>
            <small>
              {dateText(n.created_at)}
            </small>
          </span>
          {!n.read_at && <i aria-label="Chưa đọc" />}
        </button>;
      }) : <p>Không có thông báo phù hợp.</p>}
      <div className="table-actions">
        <button className="btn outline small" disabled={!page} onClick={() => P(x => x - 1)}>Trước</button>
        <span>Trang {page + 1} · {data?.total ?? 0} thông báo</span>
        <button
          className="btn outline small"
          disabled={(page + 1) * 20 >= Number(data?.total || 0)}
          onClick={() => P(x => x + 1)}
        >Sau</button>
      </div>
    </section>
  </main>;
}
