import CheckoutVoucherPicker from '../components/CheckoutVoucherPicker.jsx';
import { DeliveryTracking, dateRange } from '../components/DeliveryTracking.jsx';
import WishlistPanel from '../components/WishlistPanel';
import { CustomerSupportChat } from '../components/SupportChat';
import VerificationResend from '../components/VerificationResend';
import ShippingAddress, { canonicalProvince } from '../components/ShippingAddress';
import { AccountOverview } from '../components/AccountCenter';
import { InvoiceButton } from '../components/Invoice';
import { CustomerCases } from '../components/OrderCases';
import { useEffect, useState, useRef } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ShoppingBag, Trash2, Plus, Minus, MapPin, Package, CheckCircle2, Heart, Star, UserRound } from 'lucide-react';
import { api, errorText, money, dateText, statusLabel, orderDisplay } from '../api';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { Empty, Loading, Notice } from '../components/Layout';
import { mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
const NOTIFICATION_PAGE_SIZE = 4;
const MIN_CANCEL_REASON_LENGTH = 5;
const VALID_VN_PHONE = /^(?:0[35789]\d{8}|\+84[35789]\d{8})$/;
export function Login() {
    const [loginParams] = useSearchParams();
    const nav = useNavigate(),
        {
            login
        } = useAuth(),
        [form, setForm] = useState({
            username: '',
            password: ''
        }),
        [error, setError] = useState(''),
        [busy, setBusy] = useState(false);
    async function submit(e) {
        e.preventDefault();
        setBusy(true);
        try {
            const user = await login(form.username, form.password);
            const next = loginParams.get('next');
            nav(next === '/checkout' && user.role === 'CUSTOMER' ? '/checkout' : user.role === 'ADMIN' ? '/admin' : user.role === 'STAFF' || user.role === 'STAFF_LEADER' ? '/staff' : '/account');
        } catch (err) {
            setError(errorText(err));
        } finally {
            setBusy(false);
        }
    }
    return <div className="auth-wrap">
        <div className="auth-card panel">
            <div className="auth-icon">♫</div>
            <h1>Chào mừng trở lại</h1>
            <p className="muted">Đăng nhập để tiếp tục hành trình âm nhạc</p>
            <Notice
                error={error}
                success={loginParams.has('registered') ? 'Đăng ký thành công. Hãy đăng nhập.' : loginParams.has('verify') ? 'Vui lòng xác thực email (nếu được yêu cầu), sau đó đăng nhập.' : ''}
            />
            <form onSubmit={submit}>
                <label>Tên đăng nhập<input
                    autoFocus
                    required
                    value={form.username}
                    onChange={e => setForm({
                        ...form,
                        username: e.target.value
                    })}
                /></label>
                <label>Mật khẩu<input
                    type="password"
                    required
                    value={form.password}
                    onChange={e => setForm({
                        ...form,
                        password: e.target.value
                    })}
                /></label>
                <button className="btn primary full" disabled={busy}>
                    {busy ? 'Đang đăng nhập...' : 'Đăng nhập'}
                </button>
            </form>
            <p style={{
                textAlign: 'right',
                margin: '8px 0 0'
            }}>
                <Link to="/forgot-password" style={{
                    color: '#8c5839',
                    fontSize: 13
                }}>
                    Quên mật khẩu?
                </Link>
            </p>
            <p>Chưa có tài khoản? <Link to="/register">Đăng ký ngay</Link></p>
            <p className="muted small">Tài khoản demo: customer1 / 123456</p>
        </div>
    </div>;
}
export function Register() {
    const nav = useNavigate(),
        [form, setForm] = useState({
            username: '',
            email: '',
            password: '',
            fullName: '',
            phone: ''
        }),
        [error, setError] = useState(''),
        [success, setSuccess] = useState('');
    async function submit(e) {
        e.preventDefault();
        try {
            if (form.phone.trim() && !VALID_VN_PHONE.test(form.phone.trim())) {
                setError('Số điện thoại phải gồm 10 chữ số hợp lệ hoặc bắt đầu +84');
                return;
            }
            const r = await api.post('/auth/register', form);
            setSuccess(r.data.message);
            setError('');
            nav(r.data.verificationRequired ? '/login?verify=1' : '/login?registered=1', {
                replace: true
            });
        } catch (e) {
            setError(errorText(e));
        }
    }
    return <div className="auth-wrap">
        <div className="auth-card panel">
            <div className="auth-icon">♫</div>
            <h1>Tạo tài khoản</h1>
            <p className="muted">Tham gia cộng đồng yêu âm nhạc</p>
            <Notice error={error} success={success} />
            <form onSubmit={submit}>
                {[
                    ['fullName', 'Họ và tên', 'text'],
                    ['username', 'Tên đăng nhập', 'text'],
                    ['email', 'Email', 'email'],
                    ['phone', 'Số điện thoại', 'tel'],
                    ['password', 'Mật khẩu (từ 8 đến 72 ký tự)', 'password']
                ].map(([key, label, type]) => <label key={key}>
                    {label}
                    <input
                        required={key !== 'phone'}
                        minLength={key === 'password' ? 8 : undefined}
                        maxLength={key === 'password' ? 72 : undefined}
                        type={type}
                        pattern={key === 'phone' ? '(0[35789][0-9]{8}|\+84[35789][0-9]{8})' : undefined}
                        title={key === 'phone' ? 'Ví dụ: 0912345678 hoặc +84912345678' : undefined}
                        value={form[key]}
                        onChange={e => setForm({
                            ...form,
                            [key]: e.target.value
                        })}
                    />
                </label>)}
                <button className="btn primary full">Đăng ký</button>
            </form>
            <p>Đã có tài khoản? <Link to="/login">Đăng nhập</Link></p>
        </div>
    </div>;
}
export function Verify() {
    const [params] = useSearchParams(),
        [status, setStatus] = useState('Đang xác thực...');
    const requested = useRef(null);
    useEffect(() => {
        const key = JSON.stringify([params.get('email'), params.get('token')]);
        if (requested.current === key) return;
        requested.current = key;
        if (!params.get('email') || !params.get('token')) {
            setStatus('Liên kết thiếu thông tin. Hãy yêu cầu gửi lại email.');
            return;
        }
        api.get('/auth/verify', {
            params: {
                email: params.get('email'),
                token: params.get('token')
            }
        }).then(() => {
            if (requested.current === key) setStatus('Xác nhận email thành công, bạn có thể đăng nhập.');
        }).catch(e => {
            if (requested.current === key) setStatus(errorText(e));
        });
    }, [params]);
    return <div className="container section panel">
        <h1>Xác thực email</h1>
        <p>
            {status}
        </p>
        <VerificationResend initialEmail={params.get('email') || ''} />
        <Link to="/login" className="btn primary">Đăng nhập</Link>
    </div>;
}
export function Cart() {
    const {
            items,
            qty,
            remove,
            reload
        } = useCart(),
        [error, setError] = useState(''),
        [selection, setSelection] = useState(null),
        {
            user
        } = useAuth();
    useEffect(() => {
        reload();
    }, []); // Refresh availability when entering the cart.
    const purchasable = items.filter(i => i.available !== false && Number(i.stock) >= Number(i.quantity));
    const selectedIds = selection === null ? purchasable.map(i => i.id) : selection.filter(id => purchasable.some(i => i.id === id));
    const selectedItems = items.filter(i => selectedIds.includes(i.id));
    const subtotal = selectedItems.reduce((s, i) => s + Number(i.price) * i.quantity, 0);
    const saveSelection = () => sessionStorage.setItem('musicstore_cart_checkout_ids', JSON.stringify(selectedIds));
    return <div className="container section">
        <div className="page-heading">
            <span className="eyebrow dark">GIỎ HÀNG CỦA BẠN</span>
            <h1>Giỏ hàng ({items.length})</h1>
        </div>
        <Notice error={error} />
        {!items.length ? <Empty text="Giỏ hàng của bạn đang trống" /> : <div className="cart-layout">
            <div className="panel">
                <label className="ms-cart-select-all"><input
                    type="checkbox"
                    checked={purchasable.length > 0 && selectedIds.length === purchasable.length}
                    disabled={!purchasable.length}
                    onChange={e => setSelection(e.target.checked ? purchasable.map(i => i.id) : [])}
                />
                    Chọn tất cả ({selectedIds.length}/{items.length})</label>
                {items.map(i => <div className="cart-item" key={i.id}>
                    <label className="ms-cart-checkbox" title="Chọn mua món này">
                        <input
                            type="checkbox"
                            checked={selectedIds.includes(i.id)}
                            disabled={!purchasable.some(p => p.id === i.id)}
                            onChange={e => setSelection(e.target.checked ? [...selectedIds, i.id] : selectedIds.filter(id => id !== i.id))}
                        />
                    </label>
                    <Link to={`/product/${i.productId}`}>
                        <img
                            src={mediaForProduct({
                                id: i.productId,
                                name: i.name,
                                image: i.image
                            }).main}
                            onError={e => repairPhotoError(e, {
                                id: i.productId,
                                name: i.name,
                                image: i.image
                            })}
                            alt={i.name}
                        />
                    </Link>
                    <div className="cart-info">
                        <Link to={`/product/${i.productId}`}>
                            <strong>
                                {i.name}
                            </strong>
                        </Link>
                        <p className="muted small">{i.variantName} · {i.available === false ? "Tạm ngừng kinh doanh" : `Tồn kho: ${i.stock}`}</p>
                        {i.available === false && <small role="status" className="muted">Không thể thanh toán món này. Bạn có thể xóa khỏi giỏ.</small>}
                        <b className="price">
                            {money(i.price)}
                        </b>
                        {Number(i.originalPrice) > Number(i.price) && <del className="ms-original-price">
                            {money(i.originalPrice)}
                        </del>}
                    </div>
                    <div className="cart-line-total">
                        <small className="muted">Thành tiền</small>
                        <strong>
                            {money(Number(i.price) * Number(i.quantity))}
                        </strong>
                    </div>
                    <div className="qty">
                        <button
                            disabled={i.available === false}
                            onClick={() => qty(i.id, i.quantity - 1).catch(e => setError(errorText(e)))}
                        >
                            <Minus size={15} />
                        </button>
                        <span>
              {i.quantity}
            </span>
                        <button
                            disabled={i.available === false || i.quantity >= i.stock}
                            onClick={() => qty(i.id, i.quantity + 1).catch(e => setError(errorText(e)))}
                        >
                            <Plus size={15} />
                        </button>
                    </div>
                    <button className="icon-btn danger" onClick={() => remove(i.id).catch(e => setError(errorText(e)))}>
                        <Trash2 size={19} />
                    </button>
                </div>)}
            </div>
            <aside className="panel order-summary">
                <h3>Thông tin đơn hàng</h3>
                <div className="summary-line">Tạm tính <strong>
                    {money(subtotal)}
                </strong></div>
                <div className="summary-line">Phí vận chuyển <strong>Tính khi thanh toán</strong></div>
                <div className="summary-line total">Tạm tính <strong>
                    {money(subtotal)}
                </strong></div>
                {user ? <Link
                    aria-disabled={!selectedIds.length}
                    className={`btn primary full ${!selectedIds.length ? 'disabled' : ''}`}
                    to={selectedIds.length ? '/checkout' : '#'}
                    onClick={e => {
                        if (!selectedIds.length) e.preventDefault(); else saveSelection();
                    }}
                >
                    Thanh toán {selectedIds.length} món đã chọn</Link> : <Link className="btn primary full" to="/login" onClick={saveSelection}>Đăng nhập để thanh toán</Link>}
                <p className="muted small">Món chưa chọn được giữ lại trong giỏ sau khi thanh toán.</p>
                <p className="muted small">Khách chưa đăng nhập vẫn có thể thêm, sửa và xóa giỏ hàng.</p>
            </aside>
        </div>}
    </div>;
}
export function Checkout() {
    const {
        user
    } = useAuth();
    const attemptStorage = `musicstore_checkout_attempt_${user?.id}`;
    const [attempt, setAttempt] = useState(() => {
        try {
            return JSON.parse(sessionStorage.getItem(attemptStorage) || 'null');
        } catch {
            return null;
        }
    });
    const submitLock = useRef(false);
    const nav = useNavigate(),
        {
            items,
            reload
        } = useCart(),
        [form, setForm] = useState({
            recipientName: '',
            recipientPhone: '',
            shippingAddress: '',
            province: '',
            ward: '',
            addressLine: '',
            customerNote: '',
            deliveryWindow: '',
            paymentMethod: 'COD',
            couponCode: ''
        }),
        [totals, setTotals] = useState(null),
        [error, setError] = useState(''),
        [busy, setBusy] = useState(false),
        [addresses, setAddresses] = useState([]),
        [bestMessage, setBestMessage] = useState('');
    const savedIds = (() => {
        try {
            const raw = sessionStorage.getItem('musicstore_cart_checkout_ids');
            return raw ? JSON.parse(raw) : null;
        } catch {
            return null;
        }
    })();
    const selected = savedIds === null ? items.filter(i => i.available !== false && Number(i.stock) >= Number(i.quantity)) : items.filter(i => savedIds.includes(i.id));
    const unavailable = savedIds !== null && selected.length !== savedIds.length || selected.some(i => i.available === false || Number(i.stock) < Number(i.quantity));
    const selectedIdString = selected.map(i => i.id).join(',');
    const selectedFingerprint = selected.map(i => `${i.id}-${i.quantity}-${i.price}-${i.available}-${i.stock}`).join('|');
    useEffect(() => {
        reload();
        api.get('/auth/addresses').then(r => setAddresses(r.data));
        api.get('/auth/me').then(r => setForm(f => ({
            ...f,
            recipientName: r.data.fullName || '',
            recipientPhone: r.data.phone || ''
        })));
    }, []);
    useEffect(() => {
        if (attempt) return;
        if (unavailable || !selected.length) {
            setTotals(null);
            setError(unavailable ? "Một số sản phẩm không còn bán hoặc không đủ hàng. Vui lòng quay lại giỏ hàng." : "");
            return;
        }
        const ac = new AbortController();
        setTotals(null);
        api.get('/orders/preview', {
            signal: ac.signal,
            params: {
                coupon: form.couponCode || undefined,
                cartItemIds: selectedIdString,
                province: form.province || undefined
            }
        }).then(r => {
            if (!ac.signal.aborted) {
                setTotals(r.data);
                setError('');
            }
        }).catch(e => {
            if (!ac.signal.aborted) {
                setError(errorText(e));
                setTotals(null);
            }
        });
        return () => ac.abort();
    }, [form.couponCode, form.province, selectedFingerprint, attempt?.checkoutKey, unavailable]);
    async function chooseBestCoupon() {
        setBestMessage('');
        try {
            // Preview từ Backend để dùng đúng giá hiện hành sau khuyến mãi (không tin vào giá cũ trên trình duyệt).
            const {
                data: freshPreview
            } = await api.get('/orders/preview', {
                params: {
                    cartItemIds: selectedIdString
                }
            });
            const {
                data
            } = await api.get('/coupons/best', {
                params: {
                    subtotal: freshPreview.subtotal
                }
            });
            if (!data.code) {
                setBestMessage('Chưa có mã nào đủ điều kiện. Hãy vào Tài khoản → Mã giảm giá của tôi để lưu mã.');
                return;
            }
            setForm(f => ({
                ...f,
                couponCode: data.code
            }));
            setBestMessage(`Đã chọn mã ${data.code} (dự kiến giảm ${money(data.discount)}).`);
        } catch (e) {
            setBestMessage(errorText(e));
        }
    }
    function chooseAddress(id) {
        const a = addresses.find(x => String(x.id) === id);
        if (a) setForm({
            ...form,
            recipientName: a.recipientName,
            recipientPhone: a.recipientPhone,
            province: canonicalProvince(a.province),
            ward: a.ward || '',
            addressLine: [a.addressLine, a.district].filter(Boolean).join(', '),
            shippingAddress: [a.addressLine, a.ward, a.district, a.province].filter(Boolean).join(', ')
        });
    }
    async function submitAttempt(body) {
        if (submitLock.current) return;
        submitLock.current = true;
        setBusy(true);
        setError('');
        try {
            const r = await api.post('/orders/checkout', body);
            sessionStorage.removeItem(attemptStorage);
            setAttempt(null);
            sessionStorage.removeItem('musicstore_cart_checkout_ids');
            await reload().catch(() => { });
            nav(`/order-confirmation/${r.data.order.id}`, {
                replace: true
            });
        } catch (e) {
            setError(errorText(e));
            // Keep exactly the same request on transport failure, timeout, throttling or server errors.
            if ([400, 403, 404, 409, 422].includes(e.response?.status)) {
                sessionStorage.removeItem(attemptStorage);
                setAttempt(null);
            }
        } finally {
            submitLock.current = false;
            setBusy(false);
        }
    }
    async function checkout(e) {
        e.preventDefault();
        if (submitLock.current || attempt || !totals || unavailable || !selected.length) return;
        if (!form.province || !form.ward.trim() || !form.addressLine.trim()) {
            setError('Vui lòng chọn tỉnh/thành, phường/xã và nhập địa chỉ cụ thể.');
            return;
        }
        const {
            ward,
            addressLine,
            ...fields
        } = form;
        const body = {
            ...fields,
            shippingAddress: [addressLine.trim(), ward.trim(), form.province].join(', '),
            couponCode: form.couponCode || null,
            cartItemIds: selected.map(i => i.id),
            checkoutKey: crypto.randomUUID(),
            expectedTotal: totals.total,
            expectedQuantities: Object.fromEntries(selected.map(i => [i.id, i.quantity]))
        };
        try {
            sessionStorage.setItem(attemptStorage, JSON.stringify(body));
        } catch {
            setError('Không thể lưu mã giao dịch an toàn trên trình duyệt.');
            return;
        }
        setAttempt(body);
        await submitAttempt(body);
    }
    if (attempt) return <div className="container section">
        <div className="panel form-panel"><h2>Kiểm tra lần đặt hàng</h2><p>Đang xác nhận một lần đặt hàng đã gửi. Hệ thống sẽ sử dụng lại đúng mã giao dịch để không tạo trùng đơn.</p><Notice error={error} /><button className="btn primary" disabled={busy} onClick={() => submitAttempt(attempt)}>
            {busy ? 'Đang kiểm tra…' : 'Thử lại / tìm đơn đã tạo'}
        </button> <Link to="/orders">Xem lịch sử đơn hàng</Link></div>
    </div>;
    if (!selected.length) return <div className="container section">
        <Notice error={error} />
        <Empty text="Giỏ hàng trống, chưa thể thanh toán" />
    </div>;
    return <div className="container section">
        <div className="page-heading">
            <h1>Thanh toán</h1>
            <p>Kiểm tra thông tin trước khi xác nhận đơn hàng</p>
        </div>
        <form className="checkout-layout" onSubmit={checkout}>
            <div className="panel form-panel">
                <h3><MapPin size={19} /> Thông tin nhận hàng</h3>
                {addresses.length > 0 && <label>Chọn địa chỉ đã lưu<select defaultValue="" onChange={e => chooseAddress(e.target.value)}>
                    <option value="">Nhập thủ công</option>
                    {addresses.map(a => <option key={a.id} value={a.id}>{a.addressLine}, {a.province}</option>)}
                </select></label>}
                <label>Người nhận<input
                    required
                    value={form.recipientName}
                    onChange={e => setForm({
                        ...form,
                        recipientName: e.target.value
                    })}
                /></label>
                <label>Số điện thoại<input
                    required
                    type="tel"
                    pattern="(0[35789][0-9]{8}|\+84[35789][0-9]{8})"
                    value={form.recipientPhone}
                    onChange={e => setForm({
                        ...form,
                        recipientPhone: e.target.value
                    })}
                /></label>
                <ShippingAddress
                    province={form.province}
                    ward={form.ward}
                    line={form.addressLine}
                    onChange={v => setForm(f => ({
                        ...f,
                        province: v.province,
                        ward: v.ward,
                        addressLine: v.line
                    }))}
                />
                <label>Ghi chú<textarea
                    rows="2"
                    value={form.customerNote}
                    onChange={e => setForm({
                        ...form,
                        customerNote: e.target.value
                    })}
                /></label>
                <label>Khung giờ nhận hàng mong muốn (không bắt buộc)
                    <select value={form.deliveryWindow} onChange={e => setForm(f => ({ ...f, deliveryWindow: e.target.value }))}>
                        <option value="">Linh hoạt</option><option value="MORNING">08:00–12:00</option><option value="AFTERNOON">12:00–17:00</option><option value="EVENING">17:00–20:00</option>
                    </select><small className="muted">Cửa hàng sẽ cố gắng sắp xếp, khung giờ không phải cam kết.</small>
                </label><h3>Phương thức thanh toán</h3>
                <div className="pay-options">
                    {[
                        ['COD', 'Thanh toán khi nhận hàng (COD)'],
                        ['BANK_TRANSFER', 'Chuyển khoản (demo)'],
                        ['VNPAY', 'VNPay (mô phỏng)'],
                        ['MOMO', 'MoMo (mô phỏng)']
                    ].map(([value, label]) => <label key={value}>
                        <input
                            type="radio"
                            checked={form.paymentMethod === value}
                            onChange={() => setForm({
                                ...form,
                                paymentMethod: value
                            })}
                        />
                        {label}
                    </label>)}
                </div>
                {form.paymentMethod !== 'COD' && <p className="alert">
                    Thanh toán mô phỏng: hàng được giữ trong 10 phút; giỏ chỉ cập nhật khi thanh toán thành công.
                    Sau đó bạn vào chi tiết đơn để thanh toán thử, đổi phương thức hoặc thử lại. Không chuyển tiền thật.
                </p>}
            </div>
            <aside className="panel order-summary">
                <h3>Đơn hàng</h3>
                {selected.map(i => <div key={i.id} className="summary-line">
                    <span>{i.name} × {i.quantity}</span>
                    <strong>
                        {money(Number(i.price) * i.quantity)}
                    </strong>
                </div>)}
                <div className="ms-checkout-coupon">
                    <h4>Mã giảm giá hóa đơn</h4>
                    <p className="muted small">Áp dụng sau ưu đãi của từng sản phẩm, theo điều kiện của mã.</p>
                    <CheckoutVoucherPicker selectedIds={selectedIdString} province={form.province} selectedCode={form.couponCode} fingerprint={selectedFingerprint} onApply={code => { setBestMessage(''); setForm(f => ({...f, couponCode: code})); }} />
                    <button type="button" className="btn outline small ms-best-coupon" onClick={chooseBestCoupon}>
                        Chọn mã giảm nhiều nhất
                    </button>
                    {bestMessage && <p className="muted small" role="status">
                        {bestMessage}
                    </p>}
                    <label htmlFor="checkout-coupon-code">Hoặc nhập mã bạn đã sở hữu
                        <input
                            id="checkout-coupon-code"
                            autoComplete="off"
                            placeholder="Nhập mã giảm giá"
                            value={form.couponCode}
                            onChange={e => {
                                setBestMessage('');
                                setForm(f => ({
                                    ...f,
                                    couponCode: e.target.value.trim().toUpperCase()
                                }));
                            }}
                        />
                    </label>
                    <Link className="ms-wallet-redirect" to="/account/coupons">Xem và lưu mã giảm giá của tôi →</Link>
                </div>
                <hr />
                <div className="summary-line">Tổng giá gốc <strong>
                    {money(totals?.originalSubtotal ?? totals?.subtotal)}
                </strong></div>
                <div className="summary-line">Khuyến mãi sản phẩm <strong>−{money(totals?.promotionDiscount)}</strong></div>
                <div className="summary-line">Tạm tính sau ưu đãi <strong>
                    {money(totals?.subtotal)}
                </strong></div>
                <div className="summary-line">Voucher <strong>−{money(totals?.discount)}</strong></div>
                <div className="summary-line">Vận chuyển <strong>
                    {money(totals?.shippingFee)}
                </strong></div>
                {Number(totals?.loyaltyShippingDiscount || 0) > 0 && <p className="muted small">Đã giảm {money(totals.loyaltyShippingDiscount)} phí vận chuyển theo hạng thành viên.</p>}
                <div className="summary-line total">Tổng cộng <strong>
                    {money(totals?.total)}
                </strong></div>
                {totals?.deliveryMinDays > 0 && <p className="muted">Dự kiến giao tới: {dateRange(new Date().toLocaleDateString("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" }), totals.deliveryMinDays, totals.deliveryMaxDays)}{totals.bulky ? ' · Có hàng cồng kềnh, phụ phí không được miễn' : ''}</p>}
                {!form.province && <p className="muted">Chọn tỉnh/thành để tính phí giao hàng chính xác.</p>}
                {totals && <p className="ms-saving">Bạn tiết kiệm {money(Number(totals.promotionDiscount || 0) + Number(totals.discount || 0))}</p>}
                <Notice error={error} />
                <button
                    disabled={!totals || busy || unavailable || !form.province || !form.ward.trim() || !form.addressLine.trim()}
                    className="btn primary full"
                >
                    {busy ? 'Đang xử lý...' : 'Đặt hàng ngay'}
                </button>
            </aside>
        </form>
    </div>;
}
export function Account({
                            section = "profile"
                        } = {}) {
    const {
            user,
            refresh
        } = useAuth(),
        [form, setForm] = useState({
            fullName: user?.fullName || '',
            phone: user?.phone || ''
        }),
        [addr, setAddr] = useState([]),
        [a, setA] = useState({
            recipientName: '',
            recipientPhone: '',
            province: 'TP. Hồ Chí Minh',
            district: '',
            ward: '',
            addressLine: '',
            isDefault: false
        }),
        [error, setError] = useState(''),
        [success, setSuccess] = useState('');
    const [editAddress, setEditAddress] = useState(null),
        [addressBusy, setAddressBusy] = useState(false);
    const load = () => api.get('/auth/addresses').then(r => setAddr(r.data));
    useEffect(() => {
        if (section === 'addresses') load().catch(e => setError(errorText(e)));
    }, [section]);
    const save = async e => {
        e.preventDefault();
        try {
            await api.put('/auth/me', form);
            await refresh();
            setSuccess('Đã cập nhật hồ sơ');
        } catch (e) {
            setError(errorText(e));
        }
    };
    const saveAddr = async e => {
        e.preventDefault();
        try {
            if (addressBusy) return;
            if (!canonicalProvince(a.province) || !a.ward.trim()) {
                setError('Chọn tỉnh/thành và phường/xã hiện hành.');
                return;
            }
            setAddressBusy(true);
            setError('');
            setSuccess('');
            if (editAddress) await api.put('/auth/addresses/' + editAddress, a); else await api.post('/auth/addresses', a);
            await load();
            setEditAddress(null);
            setA({
                recipientName: '',
                recipientPhone: '',
                province: 'TP. Hồ Chí Minh',
                district: '',
                ward: '',
                addressLine: '',
                isDefault: false
            });
            setSuccess('Đã lưu địa chỉ');
        } catch (e) {
            setError(errorText(e));
        } finally {
            setAddressBusy(false);
        }
    };
    return <div className="ms-account-profile">
        <Notice error={error} success={success} />
        {section === 'profile' && user.role === 'CUSTOMER' && <AccountOverview />}
        {section === 'profile' && <form className="panel form-panel" onSubmit={save}>
            <h3><UserRound /> Thông tin cá nhân</h3>
            <label>Tên tài khoản<input disabled value={user.username} /></label>
            <label>Email<input disabled value={user.email} /></label>
            <label>Họ và tên<input
                value={form.fullName}
                onChange={e => setForm({
                    ...form,
                    fullName: e.target.value
                })}
            /></label>
            <label>Số điện thoại<input
                value={form.phone}
                onChange={e => setForm({
                    ...form,
                    phone: e.target.value
                })}
            /></label>
            <button className="btn primary">Lưu thông tin</button>
        </form>}
        {section === 'addresses' && <div className="panel form-panel">
            <h3><MapPin /> Địa chỉ nhận hàng</h3>
            {addr.map(x => <div className="saved-address" key={x.id}>
                <b>
                    {x.recipientName}
                </b>
                <p>{x.addressLine}, {x.ward}, {x.district}, {x.province}</p>
                <div className="table-actions">
                    <button
                        type="button"
                        className="btn outline small"
                        onClick={() => {
                            setEditAddress(x.id);
                            setA({
                                recipientName: x.recipientName || '',
                                recipientPhone: x.recipientPhone || '',
                                province: x.province || '',
                                district: x.district || '',
                                ward: x.ward || '',
                                addressLine: x.addressLine || '',
                                isDefault: !!x.isDefault
                            });
                            setError('');
                            setSuccess('');
                        }}
                    >Chỉnh sửa</button>
                    <button
                        type="button"
                        disabled={addressBusy}
                        className="text-link"
                        onClick={async () => {
                            try {
                                await api.delete('/auth/addresses/' + x.id);
                                if (editAddress === x.id) {
                                    setEditAddress(null);
                                    setA({
                                        recipientName: '',
                                        recipientPhone: '',
                                        province: 'TP. Hồ Chí Minh',
                                        district: '',
                                        ward: '',
                                        addressLine: '',
                                        isDefault: false
                                    });
                                }
                                await load();
                            } catch (e) {
                                setError(errorText(e));
                            }
                        }}
                    >Xóa</button>
                </div>
            </div>)}
            <form onSubmit={saveAddr}>
                <h4>
                    {editAddress ? 'Chỉnh sửa địa chỉ' : 'Thêm địa chỉ mới'}
                </h4>
                {[['recipientName', 'Người nhận'], ['recipientPhone', 'Điện thoại']].map(([key, label]) => <label key={key}>
                    {label}
                    <input
                        required={['recipientName', 'recipientPhone', 'province', 'addressLine'].includes(key)}
                        value={a[key]}
                        onChange={e => setA({
                            ...a,
                            [key]: e.target.value
                        })}
                    />
                </label>)}
                {a.district && <p className="muted">Địa chỉ cũ: {a.district}. Kiểm tra phường/xã mới trước khi lưu.</p>}
                <ShippingAddress
                    province={a.province}
                    ward={a.ward}
                    line={a.addressLine}
                    onChange={v => setA(old => ({
                        ...old,
                        province: v.province,
                        ward: v.ward,
                        addressLine: v.line,
                        district: ''
                    }))}
                />
                <button className="btn primary" disabled={addressBusy}>
                    {addressBusy ? 'Đang lưu…' : editAddress ? 'Lưu thay đổi' : '+ Thêm địa chỉ'}
                </button>
                {editAddress && <button
                    type="button"
                    className="btn outline"
                    onClick={() => {
                        setEditAddress(null);
                        setA({
                            recipientName: '',
                            recipientPhone: '',
                            province: 'TP. Hồ Chí Minh',
                            district: '',
                            ward: '',
                            addressLine: '',
                            isDefault: false
                        });
                    }}
                >Hủy chỉnh sửa</button>}
            </form>
        </div>}
    </div>;
}
function CustomerNotifications() {
    const [items, setItems] = useState([]);
    const [visibleCount, setVisibleCount] = useState(NOTIFICATION_PAGE_SIZE);
    const [unread, setUnread] = useState(0),
        [reading, setReading] = useState(false);
    const [error, setError] = useState('');
    useEffect(() => {
        const load = () => api.get('/notifications/summary').then(r => {
            setItems(r.data.items || []);
            setUnread(r.data.unread || 0);
        }).catch(e => setError(errorText(e)));
        load();
        window.addEventListener('musicstore:notifications-read', load);
        return () => window.removeEventListener('musicstore:notifications-read', load);
    }, []);
    async function read(id) {
        try {
            await api.put(`/notifications/${id}/read`);
            setItems(list => list.map(n => n.id === id ? {
                ...n,
                read_at: new Date().toISOString()
            } : n));
            window.dispatchEvent(new Event('musicstore:notifications-read'));
            window.dispatchEvent(new Event('musicstore:notifications-refresh'));
        } catch (e) {
            setError(errorText(e));
        }
    }
    return <div className="panel ms-notifications">
        <div className="section-title">
            <h3>Thông báo đơn hàng {unread > 0 && `(${unread} chưa đọc)`}</h3>
            <Link className="text-link" to="/notifications">Trung tâm thông báo</Link>
            <button
                type="button"
                className="btn outline small"
                disabled={!unread || reading}
                onClick={async () => {
                    setReading(true);
                    try {
                        await api.post('/notifications/read-all');
                        window.dispatchEvent(new Event('musicstore:notifications-read'));
                        window.dispatchEvent(new Event('musicstore:notifications-refresh'));
                    } catch (e) {
                        setError(errorText(e));
                    } finally {
                        setReading(false);
                    }
                }}
            >
                {reading ? 'Đang cập nhật…' : 'Đọc tất cả'}
            </button>
        </div>
        <Notice error={error} />
        {items.length === 0 ? <p className="muted small">Chưa có thông báo mới.</p> : items.slice(0, visibleCount).map(n => <div key={n.id} className={`ms-notification ${n.read_at ? '' : 'unread'}`}>
            <div>
                <strong>
                    {n.title}
                </strong>
                <p>
                    {n.message}
                </p>
                <small>
                    {dateText(n.created_at)}
                </small>
            </div>
            {!n.read_at && <button className="btn outline small" onClick={() => read(n.id)}>Đã đọc</button>}
        </div>)}
        {items.length > NOTIFICATION_PAGE_SIZE && <div
            style={{
                display: 'flex',
                flexWrap: 'wrap',
                gap: 8,
                justifyContent: 'center',
                alignItems: 'center',
                marginTop: 12
            }}
        >
            <small className="muted" aria-live="polite">Đang hiển thị {Math.min(visibleCount, items.length)}/{items.length} thông báo</small>
            {visibleCount < items.length && <button
                type="button"
                className="btn outline small"
                onClick={() => setVisibleCount(count => Math.min(count + NOTIFICATION_PAGE_SIZE, items.length))}
            >Xem thêm</button>}
            {visibleCount > NOTIFICATION_PAGE_SIZE && <button
                type="button"
                className="btn outline small"
                onClick={() => setVisibleCount(NOTIFICATION_PAGE_SIZE)}
            >Thu gọn</button>}
        </div>}
    </div>;
}
const orderTabs = [
    ['', 'Tất cả'],
    ['processing', 'Chờ xử lý'],
    ['ready', 'Chờ giao'],
    ['shipping', 'Đang giao'],
    ['delivered', 'Đã giao'],
    ['completed', 'Hoàn tất'],
    ['cancelled', 'Đã hủy'],
    ['refunded', 'Đã hoàn tiền'],
    ['partial', 'Hoàn tiền một phần'],
    ['expired', 'Hết hạn thanh toán']
];
function orderState(o) {
    return orderDisplay(o);
}
function OrderPhoto({
                        p
                    }) {
    if (!p) return <div className="ms-order-thumb">
        <Package size={22} />
    </div>;
    const src = mediaForProduct(p).main;
    return <img
        className="ms-order-thumb"
        src={src}
        alt={p.name}
        {...photoAttributes(src)}
        onError={e => repairPhotoError(e, p)}
    />;
}
export function Orders() {
    const [rows, setRows] = useState([]),
        [error, setError] = useState(''),
        [loading, setLoading] = useState(true),
        [status, setStatus] = useState(''),
        [keyword, setKeyword] = useState(''),
        [from, setFrom] = useState(''),
        [to, setTo] = useState(''),
        [page, setPage] = useState(0),
        [totalPages, setTotalPages] = useState(0),
        [total, setTotal] = useState(0),
        [buying, setBuying] = useState(null);
    const {
            reload
        } = useCart(),
        nav = useNavigate();
    useEffect(() => {
        const ac = new AbortController();
        setLoading(true);
        setError('');
        const timer = setTimeout(() => api.get('/orders/cards', {
            params: {
                page,
                size: 10,
                status,
                q: keyword,
                from: from || undefined,
                to: to || undefined
            },
            signal: ac.signal
        }).then(r => {
            if (!ac.signal.aborted) {
                setRows(r.data.items || []);
                setTotalPages(r.data.totalPages || 0);
                setTotal(r.data.total || 0);
                if (page > 0 && page >= r.data.totalPages) setPage(Math.max(0, r.data.totalPages - 1));
            }
        }).catch(e => {
            if (!ac.signal.aborted) {
                setError(errorText(e));
                setRows([]);
            }
        }).finally(() => {
            if (!ac.signal.aborted) setLoading(false);
        }), 300);
        return () => {
            clearTimeout(timer);
            ac.abort();
        };
    }, [page, status, keyword, from, to]);
    const filtered = rows;
    async function again(id) {
        if (buying) return;
        setBuying(id);
        setError('');
        try {
            await api.post(`/orders/${id}/buy-again`);
            await reload();
            nav('/cart');
        } catch (e) {
            setError(errorText(e));
        } finally {
            setBuying(null);
        }
    }
    return <div className="container section ms-order-history">
        <div className="page-heading">
            <h1>Đơn hàng đã mua</h1>
            <p>Quản lý đơn hàng và theo dõi tiến độ giao hàng.</p>
        </div>
        <Notice error={error} />
        <CustomerNotifications />
        <div className="panel ms-order-search">
            <div className="ms-order-tabs" role="group" aria-label="Trạng thái đơn">
                {orderTabs.map(([k, label]) => <button
                    key={k}
                    className={status === k ? 'active' : ''}
                    aria-pressed={status === k}
                    onClick={() => {
                        setStatus(k);
                        setPage(0);
                    }}
                >
                    {label}
                </button>)}
            </div>
            <input
                value={keyword}
                onChange={e => {
                    setKeyword(e.target.value);
                    setPage(0);
                }}
                placeholder="Tìm mã đơn hàng, tên nhạc cụ hoặc SKU…"
                aria-label="Tìm đơn hàng"
            />
            <div className="ms-order-date">
                <label>Từ ngày<input
                    type="date"
                    value={from}
                    onChange={e => {
                        setFrom(e.target.value);
                        setPage(0);
                    }}
                /></label>
                <label>Đến ngày<input
                    type="date"
                    min={from || undefined}
                    value={to}
                    onChange={e => {
                        setTo(e.target.value);
                        setPage(0);
                    }}
                /></label>
                <button
                    type="button"
                    className="btn outline small"
                    onClick={() => {
                        setStatus('');
                        setKeyword('');
                        setFrom('');
                        setTo('');
                        setPage(0);
                    }}
                >Xóa lọc</button>
            </div>
        </div>
        {loading ? <Loading /> : !filtered.length ? <div className="panel form-panel">Không có đơn hàng phù hợp.</div> : filtered.map(({
                                                                                                                                           order: o,
                                                                                                                                           items,
                                                                                                                                           productMediaByItem: media
                                                                                                                                       }) => <article className="panel ms-order-card" key={o.id}>
            <header>
                <div>
                    <strong>
                        {o.orderCode}
                    </strong>
                    <small>
                        {dateText(o.createdAt)}
                    </small>
                </div>
                <span className="status">
            {orderState(o)}
          </span>
            </header>
            {items.map(i => <div className="ms-order-product" key={i.id}>
                <OrderPhoto p={media?.[i.id]} />
                <div>
                    {media?.[i.id] ? <Link to={`/product/${media[i.id].id}`}>
                        <strong>
                            {i.productName}
                        </strong>
                    </Link> : <strong>
                        {i.productName}
                    </strong>}
                    <small>{i.sku} · SL {i.quantity}{i.refundedQuantity > 0 ? ` · Đã hoàn ${i.refundedQuantity}` : ''}</small>
                </div>
                <b>
                    {money(i.lineTotal)}
                </b>
            </div>)}
            <footer>
                <div>
                    <small>Tổng tiền</small>
                    <strong className="price">
                        {money(o.totalAmount)}
                    </strong>
                    {Number(o.refundedAmount) > 0 && <small>Đã hoàn: {money(o.refundedAmount)}</small>}
                </div>
                <div className="table-actions">
                    <Link className="btn outline small" to={`/orders/${o.id}`}>Xem chi tiết</Link>
                    <InvoiceButton order={o} />
                    {o.status === 'DELIVERED' && items.some(i => i.quantity > i.refundedQuantity) && <Link className="btn outline small" to={`/orders/${o.id}?review=1`}>Đánh giá</Link>}
                    {o.status === 'DELIVERED' && o.finalizedAt && <button className="btn primary small" disabled={buying !== null} onClick={() => again(o.id)}>Mua lại</button>}
                </div>
            </footer>
        </article>)}
        <div className="table-actions ms-customer-pagination">
            <button
                className="btn outline"
                disabled={loading || page === 0}
                onClick={() => setPage(p => p - 1)}
            >Trang trước</button>
            <span>
        {total ? `Trang ${page + 1}/${totalPages} · ${total} đơn hàng` : '0 đơn hàng'}
      </span>
            <button
                className="btn outline"
                disabled={loading || page + 1 >= totalPages}
                onClick={() => setPage(p => p + 1)}
            >Trang sau</button>
        </div>
    </div>;
}
export function OrderDetail() {
    const [params] = useSearchParams();
    const [ownReviews, setOwnReviews] = useState({}),
        [openReview, setOpenReview] = useState(null);
    const {
            id
        } = useParams(),
        [data, setData] = useState(null),
        [error, setError] = useState(''),
        [success, setSuccess] = useState(''),
        [rating, setRating] = useState({}),
        [content, setContent] = useState({}),
        [paymentMethod, setPaymentMethod] = useState('VNPAY'),
        [paymentBusy, setPaymentBusy] = useState(false),
        [clock, setClock] = useState(Date.now()),
        [clockOffset, setClockOffset] = useState(0),
        [reviewPhotos, setReviewPhotos] = useState({}),
        [reviewBusy, setReviewBusy] = useState(false),
        [cancelReason, setCancelReason] = useState(''),
        [cancelBusy, setCancelBusy] = useState(false),
        [receiptBusy, setReceiptBusy] = useState(false),
        {
            reload: reloadCart
        } = useCart(),
        nav = useNavigate();
    const load = () => api.get(`/orders/${id}`).then(r => {
        setData(r.data);
        setClockOffset((r.data.serverNow || Date.now()) - Date.now());
        if (['VNPAY', 'MOMO', 'BANK_TRANSFER'].includes(r.data.order?.paymentMethod)) setPaymentMethod(r.data.order.paymentMethod);
    }).catch(e => setError(errorText(e)));
    const loadOwnReviews = () => api.get(`/reviews/mine/order/${id}`).then(r => setOwnReviews(Object.fromEntries((r.data || []).map(x => [x.orderItemId, x])))).catch(() => { });
    useEffect(() => {
        setOpenReview(null);
        setOwnReviews({});
        load();
        loadOwnReviews();
        const refresh = () => load();
        window.addEventListener('musicstore:order-refresh', refresh);
        return () => window.removeEventListener('musicstore:order-refresh', refresh);
    }, [id]);
    useEffect(() => {
        if (data && params.get('review') === '1') document.getElementById('ms-order-items')?.scrollIntoView({
            block: 'start',
            behavior: 'smooth'
        });
    }, [data?.order?.id, params]);
    useEffect(() => {
        const timer = setInterval(() => setClock(Date.now()), 1000);
        return () => clearInterval(timer);
    }, []);
    const cancellationPending = data?.order?.status === 'CANCEL_REQUESTED';
    useEffect(() => {
        if (!cancellationPending) return undefined;
        const timer = window.setInterval(load, 10000);
        return () => window.clearInterval(timer);
    }, [id, cancellationPending]);
    const deadline = data?.paymentExpiresAt;
    const remaining = Math.max(0, Math.ceil((deadline - clock - clockOffset) / 1000));
    const waiting = data && ['PENDING', 'INFO_INVALID'].includes(data.order.status) && data.order.paymentMethod !== 'COD' && !data.payments.some(p => ['PAID', 'REFUND_PENDING', 'REFUNDED'].includes(p.status));
    useEffect(() => {
        if (!waiting || !deadline || remaining > 0) return;
        const timer = setInterval(load, 3000);
        load();
        return () => clearInterval(timer);
    }, [waiting, deadline, remaining === 0, id]);
    const awaitingFinalize = data?.order?.status === 'DELIVERED' && !data.order.finalizedAt && (!data.order.complaintAt || data.order.complaintResolvedAt) && data.complaintDeadlineAt && clock + clockOffset >= data.complaintDeadlineAt;
    useEffect(() => {
        if (!awaitingFinalize) return;
        const timer = setInterval(load, 5000);
        load();
        return () => clearInterval(timer);
    }, [Boolean(awaitingFinalize), id]);
    async function review(line) {
        if (reviewBusy) return;
        setReviewBusy(true);
        setError('');
        try {
            const form = new FormData();
            form.append('orderItemId', line.id);
            form.append('rating', rating[line.id] || 5);
            form.append('content', content[line.id] || '');
            if (reviewPhotos[line.id]) form.append('image', reviewPhotos[line.id]);
            await api.post('/reviews', form);
            setSuccess('Đã gửi đánh giá');
            setOpenReview(null);
            setReviewPhotos(x => ({
                ...x,
                [line.id]: null
            }));
            await loadOwnReviews();
            load();
        } catch (e) {
            setError(errorText(e));
        } finally {
            setReviewBusy(false);
        }
    }
    async function paymentAction(url, payload, message) {
        if (remaining <= 0) {
            setError("Đã hết thời gian thanh toán");
            return;
        }
        setPaymentBusy(true);
        setError('');
        setSuccess('');
        try {
            await api.post(`/orders/${id}/payment/${url}`, payload || {});
            await reloadCart();
            await load();
            setSuccess(message);
            if (url === 'demo-success') nav(`/order-confirmation/${id}`, {
                replace: true
            });
        } catch (e) {
            setError(errorText(e));
        } finally {
            setPaymentBusy(false);
        }
    }
    async function cancel() {
        if (cancelReason.trim().length < MIN_CANCEL_REASON_LENGTH) {
            setError(`Vui lòng nhập lý do hủy ít nhất ${MIN_CANCEL_REASON_LENGTH} ký tự.`);
            return;
        }
        if (!confirm('Xác nhận gửi yêu cầu hủy đơn với lý do đã nhập?')) return;
        setCancelBusy(true);
        try {
            await api.post(`/orders/${id}/cancel`, {
                reason: cancelReason.trim()
            });
            setSuccess('Đã ghi nhận lý do và cập nhật yêu cầu hủy.');
            setCancelReason('');
            await load();
        } catch (e) {
            setError(errorText(e));
        } finally {
            setCancelBusy(false);
        }
    }
    async function confirmReceived() {
        if (receiptBusy || !data?.order) return;
        const o = data.order;
        if (o.status !== 'DELIVERED' || o.finalizedAt || o.complaintAt && !o.complaintResolvedAt) return;
        const afterComplaint = Boolean(o.complaintAt && o.complaintResolvedAt);
        if (!confirm(afterComplaint ? 'Xác nhận hoàn tất đơn hàng sau khi xử lý khiếu nại? Thao tác này kết thúc thời hạn khiếu nại của đơn; quyền bảo hành vẫn theo chính sách hiện có.' : 'Xác nhận đã nhận đủ hàng? Đơn sẽ hoàn tất và kết thúc thời hạn khiếu nại.')) return;
        setReceiptBusy(true);
        setError('');
        setSuccess('');
        try {
            const {
                data: updated
            } = await api.post(`/orders/${id}/confirm-received`);
            const resolved = Boolean(updated.order?.complaintAt && updated.order?.complaintResolvedAt);
            setSuccess(resolved ? 'Đã hoàn tất đơn hàng sau khi xử lý khiếu nại. Cảm ơn bạn!' : 'Đã xác nhận nhận hàng. Cảm ơn bạn!');
            setData(updated);
            await load();
            window.dispatchEvent(new Event('musicstore:notifications-refresh'));
        } catch (e) {
            setError(errorText(e));
            await load();
        } finally {
            setReceiptBusy(false);
        }
    }
    if (!data) return <div className="container section">
        <Notice error={error} />
        <Loading />
    </div>;
    const {
        order,
        items,
        payments,
        timeline
    } = data;
    const afterComplaint = Boolean(order.complaintAt && order.complaintResolvedAt);
    const paid = payments.some(p => p.status === 'PAID' || p.status === 'REFUND_PENDING' || p.status === 'REFUNDED');
    const paymentPending = payments.some(p => p.status === 'PENDING');
    const onlineWaiting = ['PENDING', 'INFO_INVALID'].includes(order.status) && order.paymentMethod !== 'COD' && !paid;
    const canCancel = ['CONFIRMED', 'PREPARING'].includes(order.status);
    return <div className="container section">
        <Link to="/orders">← Quay lại đơn hàng</Link>
        <div className="section-title">
            <div>
                <h1>Đơn hàng {order.orderCode}</h1>
                <span className="status">
          {orderState(order)}
        </span>
            </div>
            <div>
                <strong className="detail-price">
                    {money(order.totalAmount)}
                </strong>
                <div>
                    <InvoiceButton order={order} />
                </div>
            </div>
        </div>
        <Notice error={error} success={success} />
        <div className="two-panels">
            <div className="panel form-panel">
                <h3 id="ms-order-items"><ShoppingBag /> Danh sách sản phẩm</h3>
                {items.map(i => {
                    const previous = ownReviews[i.id],
                        canReview = order.status === 'DELIVERED' && i.quantity > Number(i.refundedQuantity || 0);
                    const media = data.productMediaByItem?.[i.id];
                    return <article className="ms-order-detail-item" key={i.id}>
                        <div className="ms-order-product">
                            <OrderPhoto p={media} />
                            <div>
                                <b>
                                    {data.productIdsByItem?.[i.id] ? <Link to={`/product/${data.productIdsByItem[i.id]}`}>{i.productName} ↗</Link> : i.productName}
                                </b>
                                <small>{i.sku} · Số lượng: {i.quantity}</small>
                                {i.refundedQuantity > 0 && <small>Đã hoàn {i.refundedQuantity} sản phẩm · {money(i.refundedAmount)}</small>}
                            </div>
                            <b>
                                {money(i.lineTotal)}
                            </b>
                        </div>
                        {canReview && <div className="ms-order-review-action">
                            {previous && <span className="muted small">{previous.isVisible === false ? 'Đánh giá đang ẩn' : 'Đã đánh giá'} · {previous.rating} ★</span>}
                            <button
                                type="button"
                                className="btn outline small"
                                onClick={() => {
                                    setOpenReview(openReview === i.id ? null : i.id);
                                    setRating(x => ({
                                        ...x,
                                        [i.id]: previous?.rating || 5
                                    }));
                                    setContent(x => ({
                                        ...x,
                                        [i.id]: previous?.content || ''
                                    }));
                                    setReviewPhotos(x => ({
                                        ...x,
                                        [i.id]: null
                                    }));
                                }}
                            >
                                {openReview === i.id ? 'Thu gọn' : previous ? 'Sửa đánh giá' : 'Viết đánh giá'}
                            </button>
                            {previous && data.productIdsByItem?.[i.id] && <Link className="text-link" to={`/product/${data.productIdsByItem[i.id]}?tab=reviews`}>Xem đánh giá</Link>}
                        </div>}
                        {canReview && openReview === i.id && <div className="ms-order-review-editor">
                            <label>Chấm điểm</label>
                            <div className="ms-order-stars" role="group" aria-label="Chấm sao">{[1, 2, 3, 4, 5].map(v => <button
                                key={v}
                                type="button"
                                aria-label={`${v} sao`}
                                aria-pressed={(rating[i.id] || 5) === v}
                                onClick={() => setRating(x => ({
                                    ...x,
                                    [i.id]: v
                                }))}
                            >
                                <Star size={26} fill={v <= (rating[i.id] || 5) ? 'currentColor' : 'none'} />
                            </button>)} <strong>{rating[i.id] || 5}/5</strong></div>
                            <label>Nhận xét<textarea
                                rows={4}
                                maxLength={1500}
                                value={content[i.id] || ''}
                                onChange={e => setContent(x => ({
                                    ...x,
                                    [i.id]: e.target.value
                                }))}
                                placeholder="Chia sẻ trải nghiệm sử dụng nhạc cụ…"
                            /></label>
                            <label>Chọn ảnh đánh giá (Không bắt buộc)<input
                                type="file"
                                accept="image/jpeg,image/png"
                                onChange={e => {
                                    const file = e.target.files?.[0];
                                    if (file && (file.size > 1048576 || !['image/jpeg', 'image/png'].includes(file.type))) {
                                        setError('Chọn ảnh JPG/PNG tối đa 1 MB');
                                        e.target.value = '';
                                        setReviewPhotos(x => ({
                                            ...x,
                                            [i.id]: null
                                        }));
                                        return;
                                    }
                                    setReviewPhotos(x => ({
                                        ...x,
                                        [i.id]: file || null
                                    }));
                                }}
                            /></label>
                            <small className="muted">
                                {reviewPhotos[i.id]?.name || 'JPG/PNG, tối đa 1 MB'}
                            </small>
                            <button
                                type="button"
                                className="btn primary"
                                disabled={reviewBusy}
                                onClick={() => review(i)}
                            >
                                {reviewBusy ? 'Đang gửi…' : 'Gửi đánh giá'}
                            </button>
                        </div>}
                    </article>;
                })}
                {Number(order.refundedAmount) > 0 && <div className="alert">Đã hoàn tiền mô phỏng: {money(order.refundedAmount)} · Còn lại: {money(Number(order.totalAmount) - Number(order.refundedAmount))}</div>}
                <hr />
                <p><b>Người nhận: </b>{order.recipientName} - {order.recipientPhone}</p>
                <p>
                    <b>Địa chỉ: </b>
                    {order.shippingAddress}
                </p>
                <p><b>Phương thức: </b>{order.paymentMethod} ({payments[0]?.status || 'PENDING'})</p>
                {canCancel && <div className="ms-cancel-order-box">
                    <label>Lý do hủy đơn (bắt buộc)<textarea
                        rows={2}
                        maxLength={500}
                        placeholder={`Nhập ít nhất ${MIN_CANCEL_REASON_LENGTH} ký tự (ví dụ: Cần đổi địa chỉ giao hàng).`}
                        aria-describedby="cancel-reason-hint"
                        value={cancelReason}
                        onChange={e => setCancelReason(e.target.value)}
                    />
                        <small
                            id="cancel-reason-hint"
                            className="muted"
                            style={{
                                display: 'block',
                                marginTop: 6,
                                fontWeight: 400
                            }}
                        >Tối thiểu {MIN_CANCEL_REASON_LENGTH} ký tự (không tính khoảng trắng ở đầu và cuối) · {cancelReason.trim().length}/500</small>
                    </label>
                    <button
                        type="button"
                        disabled={cancelBusy || cancelReason.trim().length < MIN_CANCEL_REASON_LENGTH}
                        className="btn outline danger"
                        onClick={cancel}
                    >
                        {paid ? 'Gửi yêu cầu hủy / hoàn tiền' : 'Gửi yêu cầu hủy đơn'}
                    </button>
                    <p className="muted small">Yêu cầu sẽ được nhân viên xét duyệt. Đơn chỉ bị hủy khi được đồng ý; nếu từ chối, đơn tiếp tục ở trạng thái trước đó.</p>
                </div>}
                {order.status === 'DELIVERED' && <div className="ms-receipt-confirm">
                    {order.finalizedAt ? <p className="alert">✓ Đơn đã hoàn tất vào {dateText(order.finalizedAt)}. Đã kết thúc thời hạn khiếu nại.</p> : order.complaintAt && !order.complaintResolvedAt ? <p className="alert">Khiếu nại đang xử lý: {order.complaintReason}</p> : <>
                        {afterComplaint && <p className="muted small">Các khiếu nại của đơn đã được xử lý. Bạn có thể hoàn tất đơn hàng nếu không còn vấn đề cần giải quyết.</p>}
                        <button
                            type="button"
                            className="btn primary"
                            disabled={receiptBusy}
                            onClick={confirmReceived}
                        >
                            {receiptBusy ? 'Đang xử lý…' : afterComplaint ? 'Hoàn tất đơn hàng' : 'Tôi đã nhận đủ hàng'}
                        </button>
                    </>}
                </div>}
                {['DELIVERED', 'CANCELLED'].includes(order.status) && <CustomerCases
                    key={order.id}
                    order={order}
                    items={items}
                    deadline={data.complaintDeadlineAt}
                    serverNow={clock + clockOffset}
                    onChanged={load}
                />}
                {order.status === 'CANCEL_REQUESTED' && <div className="ms-cancellation-summary">
                    <strong>Đang chờ xét duyệt hủy đơn</strong>
                    <p>{order.cancelRequestOrigin === 'STAFF' ? 'Nhân viên đã đề nghị hủy, chờ trưởng nhóm hoặc Admin duyệt.' : 'Yêu cầu hủy của bạn đang chờ nhân viên xét duyệt.'}</p>
                    {order.cancelRequestOrigin === 'CUSTOMER' && <p>Lý do: {order.cancelRequestReason || order.cancelReason}</p>}
                </div>}
                {order.status === 'CANCELLED' && order.cancelReason && <div className="ms-cancellation-summary">
                    <strong>Lý do đơn bị hủy</strong><p>{order.cancelReason}</p>
                    {['APPROVED', 'EXPIRED'].includes(order.cancelDecision) && order.cancelDecisionNote && <p>Kết quả: {order.cancelDecisionNote}</p>}
                </div>}
                {order.cancelDecision === 'REJECTED' && order.status !== 'CANCELLED' && <div className="ms-cancellation-summary">
                    <strong>Yêu cầu hủy không được chấp nhận</strong>
                    <p>{order.cancelDecisionNote}</p><p>Đơn hàng tiếp tục được xử lý.</p>
                </div>}
                {payments.some(p => p.status === 'REFUND_PENDING') && <p className="alert">Hoàn tiền đang chờ nhân viên đánh dấu xử lý (mô phỏng, không phát tiền thật).</p>}
                {onlineWaiting && <div className="ms-pay-sim panel">
                    <h3>Thanh toán trực tuyến (MÔ PHỎNG)</h3>
                    <p className="alert" role="status">
                        {remaining > 0 ? `Thời gian còn lại: ${Math.floor(remaining / 60)}:${String(remaining % 60).padStart(2, "0")}` : "Hết hạn — đang cập nhật trạng thái hủy, giải phóng hàng và trả lượt voucher."}
                    </p>
                    <p className="muted small">Chỉ dùng để kiểm thử, không gửi tiền và không kết nối VNPay/MoMo thật.
                        Hàng được giữ trong thời hạn thanh toán; giỏ hàng cập nhật khi thanh toán thành công.</p>
                    {order.status === 'PENDING' && <>
                        <label>Đổi phương thức
                            <select value={paymentMethod} onChange={e => setPaymentMethod(e.target.value)}>
                                {[['VNPAY', 'VNPay'], ['MOMO', 'MoMo'], ['BANK_TRANSFER', 'Chuyển khoản']].map(([v, title]) => <option key={v} value={v}>
                                    {title}
                                </option>)}
                            </select>
                        </label>
                        <div className="table-actions">
                            <button
                                type="button"
                                className="btn outline small"
                                disabled={paymentBusy || remaining <= 0}
                                onClick={() => paymentAction('change-method', {
                                    method: paymentMethod
                                }, 'Đã đổi phương thức.')}
                            >
                                Đổi phương thức</button>
                            {!paymentPending && <button
                                type="button"
                                className="btn outline small"
                                disabled={paymentBusy || remaining <= 0}
                                onClick={() => paymentAction('retry', {}, 'Đã tạo lại giao dịch chờ thanh toán.')}
                            >Thanh toán lại</button>}
                            {paymentPending && <>
                                <button
                                    type="button"
                                    className="btn primary small"
                                    disabled={paymentBusy || remaining <= 0}
                                    onClick={() => paymentAction('demo-success', {}, 'Thanh toán mô phỏng thành công.')}
                                >Xác nhận thanh toán demo</button>
                                <button
                                    type="button"
                                    className="btn outline small"
                                    disabled={paymentBusy || remaining <= 0}
                                    onClick={() => paymentAction('demo-failure', {}, 'Mô phỏng thất bại, bạn có thể thanh toán lại.')}
                                >Mô phỏng thất bại</button>
                            </>}
                        </div>
                    </>}
                </div>}
                {order.status === 'DELIVERED' && order.finalizedAt && <button
                    type="button"
                    className="btn primary"
                    onClick={async () => {
                        try {
                            const {
                                data
                            } = await api.post(`/orders/${id}/buy-again`);
                            await reloadCart();
                            setSuccess(data.message || 'Đã đưa sản phẩm còn kinh doanh vào giỏ');
                            nav('/cart');
                        } catch (e) {
                            setError(errorText(e));
                        }
                    }}
                >Mua lại</button>}
            </div>
            <div className="panel form-panel">
                <h3><Package /> Theo dõi đơn hàng</h3>
                <DeliveryTracking order={order} delivery={data.delivery} />
                <div className="timeline">
                    {timeline.map(t => <div className="timeline-item" key={t.id}>
                        <b>
                            {t.newStatus === 'DELIVERED' ? t.oldStatus === 'DELIVERED' && /Khách đã xác nhận nhận đủ hàng|Hệ thống tự chốt đơn|Hoàn tất sau xử lý khiếu nại/i.test(t.note || '') ? 'Hoàn tất' : t.oldStatus === 'DELIVERED' ? 'Cập nhật sau giao hàng' : 'Giao thành công' : statusLabel(t.newStatus)}
                        </b>
                        <p>
                            {t.note || 'Cập nhật trạng thái'}
                        </p>
                        <small>
                            {dateText(t.changedAt)}
                        </small>
                    </div>)}
                </div>
            </div>
        </div>
    </div>;
}
export function Wishlist() {
    return <WishlistPanel />;
}
export function Chat(props) {
    return <CustomerSupportChat {...props} />;
}
