import { lazy, Suspense, useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ArrowUp, MessageCircle, Sparkles, X } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { api } from '../api';
const Advisor = lazy(() => import('../pages/AiAdvisor'));
const CustomerChat = lazy(() => import('../pages/Account').then(m => ({
  default: m.Chat
})));
export default function QuickSupport() {
  const {
    user
  } = useAuth(),
    loc = useLocation();
  const [active, setActive] = useState(''),
    [pageInfo, setPageInfo] = useState(null),
    [scrolled, setScrolled] = useState(false);
  const trigger = useRef(null),
    close = useRef(null);
  const isStaff = ['ADMIN', 'STAFF', 'STAFF_LEADER'].includes(user?.role),
    manage = /^\/(admin|staff)(\/|$)/.test(loc.pathname);
  useEffect(() => {
    const update = () => setScrolled(window.scrollY > 400);
    update();
    window.addEventListener('scroll', update, {
      passive: true
    });
    return () => window.removeEventListener('scroll', update);
  }, []);
  const match = loc.pathname.match(/^\/(product|articles)\/(\d+)\/?$/);
  const pageType = match ? match[1] === 'product' ? 'product' : 'article' : null;
  const pageId = match ? Number(match[2]) : null;
  const pageContext = pageType ? {
    type: pageType,
    id: pageId,
    name: pageInfo?.type === pageType && pageInfo?.id === pageId ? pageInfo.name : pageType === 'product' ? 'Nhạc cụ đang mở' : 'Bài viết đang đọc'
  } : null;
  useEffect(() => {
    setActive('');
    setPageInfo(null);
    if (!pageType) return;
    const abort = new AbortController();
    let live = true;
    api.get(pageType === 'product' ? `/catalog/products/${pageId}` : `/articles/${pageId}`, {
      signal: abort.signal
    }).then(r => {
      if (live) setPageInfo({
        type: pageType,
        id: pageId,
        name: r.data.name || r.data.title
      });
    }).catch(() => { });
    return () => {
      live = false;
      abort.abort();
    };
  }, [loc.pathname, user?.id]);
  useEffect(() => {
    if (!active) return;
    close.current?.focus();
    const key = e => {
      if (e.key === 'Escape') {
        setActive('');
        trigger.current?.focus();
      }
    };
    window.addEventListener('keydown', key);
    return () => window.removeEventListener('keydown', key);
  }, [active]);
  const toggle = (name, e) => {
    trigger.current = e.currentTarget;
    setActive(old => old === name ? '' : name);
  };
  if (manage || isStaff) return scrolled ? <aside className="ms-quick-actions" aria-label="Điều hướng nhanh">
    <button
      type="button"
      aria-label="Lên đầu trang"
      onClick={() => window.scrollTo({
        top: 0,
        behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
      })}
    >
      <span>Lên đầu trang</span>
      <i>
        <ArrowUp size={21} />
      </i>
    </button>
  </aside> : null;
  return <>
    <aside className="ms-quick-actions" aria-label="Hỗ trợ nhanh">
      {loc.pathname !== '/ai' && <button
        type="button"
        aria-expanded={active === 'ai'}
        aria-label="AI tư vấn"
        onClick={e => toggle('ai', e)}
      >
        <span>AI tư vấn</span>
        <i>
          <Sparkles size={21} />
        </i>
      </button>}
      {loc.pathname !== '/chat' && <button
        type="button"
        aria-expanded={active === 'chat'}
        aria-label="Chat hỗ trợ"
        onClick={e => toggle('chat', e)}
      >
        <span>Chat hỗ trợ</span>
        <i>
          <MessageCircle size={21} />
        </i>
      </button>}
      {scrolled && <button
        type="button"
        aria-label="Lên đầu trang"
        onClick={() => window.scrollTo({
          top: 0,
          behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
        })}
      >
        <span>Lên đầu trang</span>
        <i>
          <ArrowUp size={21} />
        </i>
      </button>}
    </aside>
    {active && <section
      className="ms-quick-panel"
      role="dialog"
      aria-label={active === 'ai' ? 'AI tư vấn nhanh' : 'Chat hỗ trợ nhanh'}
    >
      <header>
        <div>
          {active === 'ai' ? <Sparkles size={19} /> : <MessageCircle size={19} />}
          <strong>
            {active === 'ai' ? 'Trợ lý MusicStore' : 'Chat với nhân viên'}
          </strong>
        </div>
        <Link
          to={active === 'ai' ? pageContext ? `/ai?${pageContext.type === 'product' ? 'productId' : 'articleId'}=${pageContext.id}` : '/ai' : '/chat'}
          className="ms-quick-full"
        >Mở trang đầy đủ</Link>
        <button
          type="button"
          ref={close}
          aria-label="Đóng hỗ trợ"
          onClick={() => {
            setActive('');
            trigger.current?.focus();
          }}
        >
          <X size={20} />
        </button>
      </header>
      <div className="ms-quick-body">
        <Suspense fallback={<p className="muted">Đang tải…</p>}>
          {active === 'ai' ? <Advisor key={loc.pathname} compact pageContext={pageContext} /> : user?.role === 'CUSTOMER' ? <CustomerChat compact /> : <div className="ms-quick-login">
            <p>Đăng nhập để trò chuyện trực tiếp với nhân viên MusicStore.</p>
            <Link className="btn primary" to="/login">Đăng nhập</Link>
          </div>}
        </Suspense>
      </div>
    </section>}
  </>;
}
