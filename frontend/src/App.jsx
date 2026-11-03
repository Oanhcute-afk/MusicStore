import Loyalty from './pages/Loyalty';
import ComparePage from './pages/ComparePage';
import { AccountCenter, AccountSecurity } from './components/AccountCenter';
import OrderConfirmation from './pages/OrderConfirmation';
import Invoice from './components/Invoice';
import Notifications from './pages/Notifications';
import StorePolicy from './pages/StorePolicies';
import ViewHistory from './pages/ViewHistory';
import { useLayoutEffect } from 'react';
import { Warranty } from "./components/Operations";
import { ConfirmHost } from "./components/Feedback";
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { Layout, Loading } from './components/Layout';
import { useAuth } from './context/AuthContext';
import { Home, Catalog, Articles, ArticleDetail, Promotions } from './pages/Public';
import ProductDetail from './pages/ProductDetail';
import AiAdvisor from './pages/AiAdvisor';
import { Login, Register, Verify, Cart, Checkout, Account, Orders, OrderDetail, Wishlist, Chat } from './pages/Account';
import { Admin, Staff } from './pages/Admin';
import MyCoupons from './pages/MyCoupons';
import ForgotPassword from './pages/ForgotPassword';
function NotificationPage() {
  const { user } = useAuth();
  return user?.role === 'CUSTOMER' ? <AccountCenter><Notifications /></AccountCenter> : <Notifications />;
}

function Secure({
  children,
  roles
}) {
  const {
    user,
    loading
  } = useAuth();
  if (loading) return <Loading />;
  if (!user) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role)) return <div className="container section">
    <h1>403 — Không có quyền truy cập</h1>
    <p>Tài khoản của bạn không được sử dụng chức năng này.</p>
  </div>;
  return children;
}
/**
 * Cuộn về đầu trang khi chuyển route (Trang chủ, Sản phẩm, Khuyến mãi, Bài viết, ...).
 * Không theo dõi hash để giữ nguyên hành vi mục lục/điểm neo bên trong bài viết.
 */
function ScrollToTopOnRouteChange() {
  const {
    pathname,
    hash
  } = useLocation();
  useLayoutEffect(() => {
    if (!hash) {
      window.scrollTo({
        top: 0,
        left: 0,
        behavior: 'instant'
      });
    }
  }, [pathname]);
  return null;
}
export default function App() {
  return <>
    <ScrollToTopOnRouteChange />
    <ConfirmHost />
    <Layout>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/compare" element={<ComparePage />} />
        <Route path="/products" element={<Catalog />} />
        <Route path="/product/:id" element={<ProductDetail />} />
        <Route path="/ai" element={<AiAdvisor />} />
        <Route path="/semantic-search" element={<Navigate to="/ai" replace />} />
        <Route path="/promotions" element={<Promotions />} />
        <Route path="/articles" element={<Articles />} />
        <Route path="/articles/:id" element={<ArticleDetail />} />
        <Route path="/login" element={<Login />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/register" element={<Register />} />
        <Route path="/verify" element={<Verify />} />
        <Route path="/cart" element={<Cart />} />
        <Route
          path="/checkout"
          element={<Secure roles={['CUSTOMER']}>
            <Checkout />
          </Secure>}
        />
        <Route
          path="/account"
          element={<Secure>
            <AccountCenter><Account /></AccountCenter>
          </Secure>}
        />
        <Route
          path="/account/addresses"
          element={<Secure><AccountCenter><Account section="addresses" /></AccountCenter></Secure>}
        />
        <Route
          path="/account/security"
          element={<Secure><AccountCenter><AccountSecurity /></AccountCenter></Secure>}
        />
        <Route
          path="/order-confirmation/:id"
          element={<Secure roles={['CUSTOMER']}><OrderConfirmation /></Secure>}
        />
        <Route path="/policy/:slug" element={<StorePolicy />} />
        <Route
          path="/account/warranty"
          element={<Secure roles={['CUSTOMER']}><AccountCenter><Warranty /></AccountCenter></Secure>}
        />
        <Route
          path="/account/history"
          element={<Secure roles={['CUSTOMER']}><AccountCenter><ViewHistory /></AccountCenter></Secure>}
        />
        <Route
          path="/account/loyalty"
          element={<Secure roles={['CUSTOMER']}><AccountCenter><Loyalty /></AccountCenter></Secure>}
        />
        <Route
          path="/account/coupons"
          element={<Secure roles={['CUSTOMER']}>
            <AccountCenter><MyCoupons /></AccountCenter>
          </Secure>}
        />
        <Route
          path="/notifications"
          element={<Secure roles={['CUSTOMER', 'STAFF', 'STAFF_LEADER', 'ADMIN']}><NotificationPage /></Secure>}
        />
        <Route path="/invoice/:id" element={<Secure><Invoice /></Secure>} />
        <Route
          path="/orders"
          element={<Secure roles={['CUSTOMER']}>
            <AccountCenter><Orders /></AccountCenter>
          </Secure>}
        />
        <Route
          path="/orders/:id"
          element={<Secure roles={['CUSTOMER']}>
            <OrderDetail />
          </Secure>}
        />
        <Route
          path="/wishlist"
          element={<Secure roles={['CUSTOMER']}>
            <AccountCenter><Wishlist /></AccountCenter>
          </Secure>}
        />
        <Route path="/chat" element={<Secure roles={['CUSTOMER']}>
          <Chat />
        </Secure>} />
        <Route path="/admin" element={<Secure roles={['ADMIN']}>
          <Admin />
        </Secure>} />
        <Route
          path="/staff"
          element={<Secure roles={['STAFF', 'STAFF_LEADER', 'ADMIN']}>
            <Staff />
          </Secure>}
        />
        <Route
          path="*"
          element={<div className="container section">
            <h1>404 — Không tìm thấy trang</h1>
          </div>}
        />
      </Routes>
    </Layout>
  </>;
}
