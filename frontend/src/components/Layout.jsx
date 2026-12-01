import { CompareButton, CompareTray } from '../context/CompareContext';
import { LoadingSkeleton } from "./Feedback";
import QuickSupport from './QuickSupport';
import NotificationBell from './NotificationBell';
import SearchSuggestions from './SearchSuggestions';
import { StoreFooter } from '../pages/StorePolicies';
import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { Guitar, ShoppingCart, UserRound, Menu, X, Search, LayoutDashboard, LogOut, MessageCircle, BookOpen, Heart, Sparkles, TrendingUp, Trophy } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
import MegaCatalogNav from './MegaCatalogNav';
export function Layout({
  children
}) {
  const {
    user,
    logout
  } = useAuth(),
    {
      count
    } = useCart(),
    [open, setOpen] = useState(false),
    [cartToast, setCartToast] = useState(null),
    nav = useNavigate();
  useEffect(() => {
    function onCartAdded(event) {
      setCartToast({
        ...event.detail,
        createdAt: Date.now()
      });
    }
    window.addEventListener('musicstore:cart-added', onCartAdded);
    return () => window.removeEventListener('musicstore:cart-added', onCartAdded);
  }, []);
  useEffect(() => {
    if (!cartToast) return;
    const timer = window.setTimeout(() => setCartToast(null), 4000);
    return () => window.clearTimeout(timer);
  }, [cartToast]);
  const staff = ['ADMIN', 'STAFF', 'STAFF_LEADER'].includes(user?.role);
  return <div className="app">
    <header className="topbar">
      <div className="container nav">
        <Link to="/" className="logo">
          <Guitar size={27} />
          <span>music<span className="brand-accent">store.</span></span>
        </Link>
        <SearchSuggestions onNavigate={() => setOpen(false)} />
        <nav className={open ? 'links open' : 'links'}>
          <NavLink to="/" onClick={() => setOpen(false)}>Trang chủ</NavLink>
          <NavLink to="/products" onClick={() => setOpen(false)}>Sản phẩm</NavLink>
          <NavLink to="/promotions" onClick={() => setOpen(false)}>Khuyến mãi</NavLink>
          <NavLink to="/articles" onClick={() => setOpen(false)}>Bài viết</NavLink>
          <NavLink to="/ai" onClick={() => setOpen(false)}><Sparkles size={15} /> AI tư vấn</NavLink>
          {user?.role === 'CUSTOMER' && <NavLink to="/chat" onClick={() => setOpen(false)}>Hỗ trợ</NavLink>}
          {staff && <NavLink to={user.role === 'ADMIN' ? '/admin' : '/staff'} onClick={() => setOpen(false)}><LayoutDashboard size={16} /> Quản trị</NavLink>}
        </nav>
        <div className="nav-actions">
          <Link aria-label="Giỏ hàng" to="/cart" className="icon-link">
            <ShoppingCart size={21} />
            {count > 0 && <b className="bubble">
              {count}
            </b>}
          </Link>
          <NotificationBell />
          {user ? <div className="user-actions">
            <Link to="/account" title="Tài khoản">
              <UserRound size={20} />
              <span>
                {user.fullName?.split(' ').at(-1)}
              </span>
            </Link>
            <button
              title="Đăng xuất"
              className="icon-btn"
              onClick={() => {
                logout();
                nav('/');
              }}
            >
              <LogOut size={18} />
            </button>
          </div> : <Link to="/login" className="btn btn-light small">Đăng nhập</Link>}
          <button className="icon-btn mobile-menu" onClick={() => setOpen(!open)}>
            {open ? <X /> : <Menu />}
          </button>
        </div>
      </div>
      <MegaCatalogNav />
    </header>
    <main>
      {children}
    </main>
    {cartToast && <section
      key={cartToast.createdAt}
      className="ms-cart-toast"
      role="status"
      aria-live="polite"
      aria-label="Thông báo giỏ hàng"
    >
      <div className="ms-cart-toast-head">
        <span>✓ Đã thêm vào giỏ hàng thành công!</span>
        <button
          type="button"
          className="ms-cart-toast-close"
          onClick={() => setCartToast(null)}
          aria-label="Đóng thông báo"
        >×</button>
      </div>
      <div className="ms-cart-toast-product">
        <img
          src={cartToast.image}
          alt={cartToast.name}
          onError={e => repairPhotoError(e, {
            id: cartToast.productId,
            name: cartToast.name,
            image: cartToast.image
          })}
          {...photoAttributes(cartToast.image)}
        />
        <div>
          <Link onClick={() => setCartToast(null)} to={`/product/${cartToast.productId}`}>
            {cartToast.name}
          </Link>
          <strong>
            {new Intl.NumberFormat('vi-VN', {
              style: 'currency',
              currency: 'VND',
              maximumFractionDigits: 0
            }).format(cartToast.price)}
          </strong>
          <small>Số lượng: {cartToast.quantity}</small>
        </div>
      </div>
      <div className="ms-cart-toast-actions">
        <Link className="btn primary small" to="/cart" onClick={() => setCartToast(null)}>Xem giỏ hàng</Link>
        <button className="btn outline small" type="button" onClick={() => setCartToast(null)}>Tiếp tục mua sắm</button>
      </div>
    </section>}
    <StoreFooter />
    <QuickSupport />
    <CompareTray />
  </div>;
}
export function Loading() {
  return <LoadingSkeleton />;
}
export function Empty({
  text = 'Không có dữ liệu'
}) {
  return <div className="empty">
    <Guitar size={37} />
    <h3>
      {text}
    </h3>
    <Link className="btn primary" to="/products">Khám phá nhạc cụ</Link>
  </div>;
}
export function Notice({
  error,
  success,
  autoHideMs = 10000
}) {
  const [visibleSuccess, setVisibleSuccess] = useState(success || '');
  useEffect(() => {
    setVisibleSuccess(success || '');
    if (!success || !autoHideMs) return;
    const t = setTimeout(() => setVisibleSuccess(''), autoHideMs);
    return () => clearTimeout(t);
  }, [success, autoHideMs]);
  return <>
    {error && <p role="alert" className="alert error">
      {error}
    </p>}
    {visibleSuccess && <p className="alert success ms-success-notice" role="status" aria-live="polite">
      {visibleSuccess}
    </p>}
  </>;
}
export function ProductCard({
  p
}) {
  const image = mediaForProduct(p).main;
  const {
    add
  } = useCart();
  const [buying, setBuying] = useState(false);
  const [buyError, setBuyError] = useState('');
  async function buyNow() {
    setBuying(true);
    setBuyError('');
    try {
      const {
        data
      } = await api.get(`/catalog/products/${p.id}`);
      const choice = (data.variants || []).find(v => Number(v.stock) > 0);
      if (!choice) throw new Error('Không còn biến thể có hàng');
      await add(choice.id, 1);
      window.dispatchEvent(new CustomEvent('musicstore:cart-added', {
        detail: {
          productId: p.id,
          name: data.name || p.name,
          image: mediaForProduct(data).main,
          price: Number(choice.price ?? p.price),
          quantity: 1
        }
      }));
    } catch (e) {
      setBuyError(errorText(e));
    } finally {
      setBuying(false);
    }
  }
  return <div className="product-card">
    <Link className="ms-product-card-link" to={`/product/${p.id}`}>
      <div className="product-visual">
        <img
          key={p.id + image}
          loading="lazy"
          src={image}
          onError={e => repairPhotoError(e, p)}
          {...photoAttributes(image)}
          alt={`Hình ảnh ${p.name}`}
        />
        {p.hotTrend && <span className="tag">🔥 Hot Trend</span>}
        {!p.hotTrend && p.bestSeller && <span className="tag">🏆 Best Seller</span>}
        {!p.hotTrend && !p.bestSeller && p.featured && <span className="tag">Nổi bật</span>}
        {Number(p.originalPrice) > Number(p.price) && <span className="ms-sale-tag">-{Math.round((1 - Number(p.price) / Number(p.originalPrice)) * 100)}%</span>}
      </div>
      <div className="product-body">
        <h3>
          {p.name}
        </h3>
        <div className="muted small">
          {p.stock > 0 ? `Còn ${p.stock} sản phẩm` : 'Tạm hết hàng'}
        </div>
        {(Number(p.views30d || 0) > 0 || Number(p.sold30d || 0) > 0) && <div className="muted small">👁 {p.views30d || 0} lượt xem · 🛍 {p.sold30d || 0} đã bán / 30 ngày</div>}
        <div className="ms-card-price-row">
          <strong className="price">
            {new Intl.NumberFormat('vi-VN', {
              style: 'currency',
              currency: 'VND',
              maximumFractionDigits: 0
            }).format(p.price)}
          </strong>
          {Number(p.originalPrice) > Number(p.price) && <del className="ms-original-price">
            {new Intl.NumberFormat('vi-VN', {
              style: 'currency',
              currency: 'VND',
              maximumFractionDigits: 0
            }).format(p.originalPrice)}
          </del>}
        </div>
      </div>
    </Link>
    <div className="ms-product-actions">
      <button
        type="button"
        className="btn primary small"
        onClick={buyNow}
        disabled={buying || Number(p.stock || 0) < 1}
      >
        {buying ? 'Đang xử lý...' : 'Mua ngay'}
      </button>
      <Link className="btn outline small" to={`/product/${p.id}`}>Chi tiết</Link>
    </div>
    <CompareButton product={p} />
    {buyError && <p className="alert error small" role="alert">
      {buyError}
    </p>}
  </div>;
}
