import { employeeNotificationPath } from './notificationRoutes.mjs';
import { useEffect, useRef, useState } from 'react';
import { Bell, Package, MessageCircle, X } from 'lucide-react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { api, dateText, errorText } from '../api';
import { useAuth } from '../context/AuthContext';
export default function NotificationBell() {
  const {
    user
  } = useAuth(),
    nav = useNavigate(),
    location = useLocation();
  const [open, setOpen] = useState(false),
    [data, setData] = useState({
      items: [],
      unread: 0
    }),
    [err, setErr] = useState('');
  const root = useRef(null),
    alive = useRef(false),
    generation = useRef(0);
  async function load() {
    const request = ++generation.current;
    try {
      const r = await api.get('/notifications/summary');
      if (alive.current && request === generation.current) {
        setData(r.data);
        setErr('');
      }
    } catch (e) {
      if (alive.current && request === generation.current) setErr(errorText(e));
    }
  }
  useEffect(() => {
    if (!['CUSTOMER', 'STAFF', 'STAFF_LEADER', 'ADMIN'].includes(user?.role)) return;
    alive.current = true;
    setData({
      items: [],
      unread: 0
    });
    load();
    const timer = setInterval(() => {
      if (!document.hidden) load();
    }, 15000);
    const resume = () => {
      if (!document.hidden) load();
    };
    window.addEventListener('focus', resume);
    document.addEventListener('visibilitychange', resume);
    window.addEventListener('musicstore:notifications-refresh', load);
    return () => {
      alive.current = false;
      generation.current++;
      clearInterval(timer);
      window.removeEventListener('focus', resume);
      document.removeEventListener('visibilitychange', resume);
      window.removeEventListener('musicstore:notifications-refresh', load);
    };
  }, [user?.id, user?.role]);
  useEffect(() => setOpen(false), [location.pathname, user?.id]);
  useEffect(() => {
    if (!open) return;
    const click = e => {
      if (!root.current?.contains(e.target)) setOpen(false);
    },
      key = e => {
        if (e.key === 'Escape') setOpen(false);
      };
    document.addEventListener('pointerdown', click);
    document.addEventListener('keydown', key);
    return () => {
      document.removeEventListener('pointerdown', click);
      document.removeEventListener('keydown', key);
    };
  }, [open]);
  if (!['CUSTOMER', 'STAFF', 'STAFF_LEADER', 'ADMIN'].includes(user?.role)) return null;
  async function read(n) {
    try {
      if (!n.read_at) await api.put(`/notifications/${n.id}/read`);
      await load();
      if (user.role !== 'CUSTOMER') {
        setOpen(false);
        nav(employeeNotificationPath(user.role, n));
      } else if (n.order_id) {
        setOpen(false);
        nav(`/orders/${n.order_id}`);
        window.dispatchEvent(new Event('musicstore:order-refresh'));
      }
    } catch (e) {
      setErr(errorText(e));
    }
  }
  async function markAll() {
    try {
      await api.post('/notifications/read-all');
      await load();
      window.dispatchEvent(new Event('musicstore:notifications-read'));
    } catch (e) {
      setErr(errorText(e));
    }
  }
  return <div className="ms-bell" ref={root}>
    <button
      type="button"
      className="icon-btn ms-bell-trigger"
      aria-label={`Thông báo, ${data.unread || 0} chưa đọc`}
      aria-expanded={open}
      onClick={() => {
        setOpen(x => !x);
        if (!open) load();
      }}
    >
      <Bell size={21} />
      {data.unread > 0 && <b className="bubble">
        {data.unread > 99 ? '99+' : data.unread}
      </b>}
    </button>
    {open && <section className="ms-notify-panel" aria-label="Thông báo của bạn">
      <header>
        <strong>Thông báo</strong>
        <button
          type="button"
          className="ms-bell-close"
          onClick={() => setOpen(false)}
          aria-label="Đóng thông báo"
        >
          <X size={18} />
        </button>
      </header>
      <button
        type="button"
        className="text-link"
        disabled={!data.unread}
        onClick={markAll}
      >Đánh dấu tất cả là đã đọc</button>
      {err && <p role="alert" className="alert error">
        {err}
      </p>}
      <div className="ms-notify-list">
        {!data.items.length ? <p className="muted">Chưa có thông báo.</p> : data.items.slice(0, 12).map(n => <button
          type="button"
          className={'ms-notify-item ' + (!n.read_at ? 'unread' : '')}
          key={n.id}
          onClick={() => read(n)}
        >
          {/hồ sơ|khiếu nại|bảo hành/i.test(n.title) ? <MessageCircle size={19} /> : <Package size={19} />}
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
        </button>)}
      </div>
      <Link to="/notifications" onClick={() => setOpen(false)} className="ms-notify-all">Xem tất cả thông báo</Link>
    </section>}
  </div>;
}
