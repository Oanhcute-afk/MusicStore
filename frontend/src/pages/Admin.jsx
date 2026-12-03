import { DelayEditor } from '../components/DeliveryTracking.jsx';
import { OrderAssignment, AssignmentHistory, canProcess } from '../components/OrderAssignment.jsx';
import OrderCancellationPanel, { canStaffRequest, canReviewCancellation } from '../components/OrderCancellationPanel';
import { EmployeeSupportChat, SupportRatings } from '../components/SupportChat.jsx';
import AdminSidebar, { adminTabs } from '../components/AdminSidebar';
import AdminLoyalty from '../components/AdminLoyalty';
import WorkDashboard from '../components/WorkDashboard';
import InventoryManager from '../components/InventoryManager';
import { OpsList, SerialEditor, RetryEditor, DocumentButton } from '../components/Operations';
import { confirmAction } from '../components/Feedback';
import { orderDisplay } from '../api';
import { InvoiceButton } from '../components/Invoice';
import AiSystemMonitor from '../components/AiSystemMonitor';
import FinancialReport from '../components/FinancialReport';
import { useManagementPage, ManagementPaging, StateFilter } from '../components/ManagementPaging';
import ShippingRateManager from '../components/ShippingRateManager';
import ProductContentManager from '../components/ProductContentManager';
import CatalogQualityOverview from '../components/CatalogQualityOverview';
import CatalogQuality from '../components/CatalogQuality';
import LeaderDashboard, { useDashboard, downloadCsv } from '../components/LeaderDashboard';
import { StaffCases } from '../components/OrderCases';
import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api, dateText, errorText, money, statusLabel } from '../api';
import { Notice, Loading } from '../components/Layout';
import { useAuth } from '../context/AuthContext';
import { LayoutDashboard, ShoppingBag, Truck, ShieldAlert, MessageSquare, Star, MessageCircle, PackagePlus, TrendingUp, History, BarChart3, Award, ArrowLeft } from 'lucide-react';
import './shipment-create.css';
import './order-transition-layout.css';
import '../components/staff-ui.css';
const catalogSchemas = {
    products: {
        label: 'Nhạc cụ',
        fields: {
            skuCode: 'text',
            name: 'text',
            slug: 'text',
            categoryId: 'number',
            instrumentType: 'select:guitar acoustic|guitar classic|guitar dien|guitar bass|smart guitar|piano dien|piano co|grand piano|keyboard|synthesizer|trong dien|trong co|cajon|snare|bo go|drum pad|violin|violin dien|cello|ukulele|saxophone|harmonica|trumpet|trombone|flute|recorder|sao|dan toc|day guitar|phu kien|ampli guitar|ampli bass|ampli acoustic|ampli keyboard|microphone|tai nghe|audio interface|loa kiem am|mixer|midi controller',
            shippingGroup: 'select:SMALL|REGULAR|LARGE|BULKY|SPECIAL',
            inputPorts: 'text',
            outputPorts: 'text',
            stringSpec: 'select:STEEL6|NYLON6|ELECTRIC6|BASS4|BASS5',
            micType: 'select:DYNAMIC|CONDENSER',
            phantomPower: 'boolean',
            brandId: 'number',
            promotionId: 'number',
            description: 'textarea',
            material: 'text',
            origin: 'text',
            skillLevel: 'text',
            basePrice: 'number',
            mainImageUrl: 'text',
            audioDemoUrl: 'text',
            warrantyMonths: 'number',
            isFeatured: 'boolean',
            isActive: 'boolean'
        }
    },
    variants: {
        label: 'Biến thể & tồn kho',
        fields: {
            productId: 'number',
            sku: 'text',
            variantName: 'text',
            color: 'text',
            price: 'number',
            isActive: 'boolean'
        }
    },
    categories: {
        label: 'Danh mục',
        fields: {
            name: 'text',
            slug: 'text',
            description: 'textarea',
            isActive: 'boolean'
        }
    },
    brands: {
        label: 'Thương hiệu',
        fields: {
            name: 'text',
            country: 'text',
            logoUrl: 'text',
            isActive: 'boolean'
        }
    },
    images: {
        label: 'Hình ảnh',
        fields: {
            productId: 'number',
            imageUrl: 'text',
            sortOrder: 'number'
        }
    },
    attributes: {
        label: 'Thuộc tính',
        fields: {
            name: 'text',
            unit: 'text'
        }
    },
    promotions: {
        label: 'Khuyến mãi',
        fields: {
            name: 'text',
            description: 'textarea',
            discountType: 'select:PERCENT|FIXED',
            discountValue: 'number',
            startAt: 'datetime-local',
            endAt: 'datetime-local',
            isActive: 'boolean'
        }
    },
    coupons: {
        label: 'Mã giảm giá',
        fields: {
            code: 'text',
            description: 'text',
            discountType: 'select:PERCENT|FIXED',
            discountValue: 'number',
            maxDiscount: 'number',
            minOrderAmount: 'number',
            usageLimit: 'number',
            startAt: 'datetime-local',
            endAt: 'datetime-local',
            isActive: 'boolean'
        }
    },
    'article-categories': {
        label: 'Danh mục bài viết',
        fields: {
            name: 'text',
            slug: 'text'
        }
    },
    articles: {
        label: 'Bài viết',
        fields: {
            categoryId: 'number',
            authorId: 'number',
            title: 'text',
            slug: 'text',
            summary: 'textarea',
            content: 'textarea',
            thumbnailUrl: 'text',
            referenceUrl: 'text',
            referenceTitle: 'text',
            status: 'select:DRAFT|PUBLISHED|HIDDEN',
            publishedAt: 'datetime-local'
        }
    },
    reviews: {
        label: 'Đánh giá',
        fields: {
            isVisible: 'boolean'
        }
    },
    comments: {
        label: 'Bình luận',
        fields: {
            isVisible: 'boolean'
        }
    }
};
const labels = {
    shippingGroup: 'Nhóm vận chuyển',
    instrumentType: 'Dòng nhạc cụ (theo danh mục)',
    inputPorts: 'Cổng vào (mã, cách nhau dấu phẩy)',
    outputPorts: 'Cổng ra (mã, cách nhau dấu phẩy)',
    stringSpec: 'Loại dây',
    micType: 'Loại microphone',
    phantomPower: 'Có nguồn phantom 48V',
    skuCode: 'Mã sản phẩm',
    name: 'Tên',
    slug: 'Đường dẫn',
    categoryId: 'Mã danh mục',
    brandId: 'Mã thương hiệu',
    promotionId: 'Mã khuyến mãi',
    description: 'Mô tả',
    material: 'Chất liệu',
    origin: 'Xuất xứ',
    skillLevel: 'Trình độ',
    basePrice: 'Giá bán',
    mainImageUrl: 'Ảnh chính (URL)',
    audioDemoUrl: 'Audio (URL)',
    isFeatured: 'Nổi bật',
    isActive: 'Kinh doanh',
    productId: 'Mã sản phẩm',
    warrantyMonths: 'Bảo hành (tháng, 0 = chưa xác nhận)',
    sku: 'SKU biến thể',
    variantName: 'Tên biến thể',
    color: 'Màu',
    price: 'Giá bán',
    unitCost: 'Giá vốn',
    stockQuantity: 'Tồn kho',
    country: 'Quốc gia',
    logoUrl: 'Logo',
    imageUrl: 'Ảnh (URL)',
    sortOrder: 'Thứ tự',
    unit: 'Đơn vị',
    discountType: 'Kiểu giảm',
    discountValue: 'Giá trị giảm',
    startAt: 'Bắt đầu',
    endAt: 'Kết thúc',
    isVisible: 'Hiển thị',
    code: 'Mã',
    maxDiscount: 'Giảm tối đa',
    minOrderAmount: 'Đơn tối thiểu',
    usageLimit: 'Lượt dùng',
    authorId: 'Mã tác giả',
    title: 'Tiêu đề',
    summary: 'Tóm tắt',
    content: 'Nội dung',
    thumbnailUrl: 'Ảnh bìa',
    status: 'Trạng thái',
    publishedAt: 'Ngày đăng'
};
const dateLocal = s => s ? String(s).slice(0, 16) : '';
function EditorField({
                         name,
                         type,
                         value,
                         onChange,
                         required = false,
                         invalid = false
                     }) {
    let val = value ?? '';
    if (type === 'boolean') return <label className="toggle">
        <input type="checkbox" checked={Boolean(val)} onChange={e => onChange(name, e.target.checked)} />
        {labels[name] || name}
    </label>;
    return <label className={invalid ? 'ms-invalid-field' : ''}>
        {labels[name] || name}
        {required ? ' *' : ''}
        {type === 'textarea' ? <textarea
            rows={name === 'content' ? 6 : 3}
            required={required}
            aria-invalid={invalid}
            value={val}
            onChange={e => onChange(name, e.target.value)}
        /> : type.startsWith('select:') ? <select
            required={required}
            aria-invalid={invalid}
            value={val}
            onChange={e => onChange(name, e.target.value)}
        >
            <option value="">Chọn</option>
            {type.slice(7).split('|').map(o => <option key={o} value={o}>
                {name === 'shippingGroup' ? {
                    SMALL: 'Hàng nhỏ',
                    REGULAR: 'Hàng thông thường',
                    LARGE: 'Hàng kích thước lớn',
                    BULKY: 'Hàng cồng kềnh',
                    SPECIAL: 'Vận chuyển đặc biệt'
                }[o] : o}
            </option>)}
        </select> : <input
            type={type}
            required={required}
            aria-invalid={invalid}
            step={type === 'number' ? 'any' : undefined}
            min={type === 'number' && [
                'basePrice',
                'price',
                'stockQuantity',
                'discountValue',
                'maxDiscount',
                'minOrderAmount',
                'usageLimit'
            ].includes(name) ? 0 : undefined}
            value={type === 'datetime-local' ? dateLocal(val) : val}
            onChange={e => onChange(name, type === 'number' ? e.target.value === '' ? null : Number(e.target.value) : e.target.value)}
        />}
    </label>;
}
export function CrudManager({
                                resource
                            }) {
    const schema = catalogSchemas[resource],
        [items, setItems] = useState([]),
        [editing, setEditing] = useState(null),
        [draft, setDraft] = useState({}),
        [err, setErr] = useState(''),
        [success, setSuccess] = useState(''),
        [filter, setFilter] = useState(''),
        [busy, setBusy] = useState(false),
        [invalidFields, setInvalidFields] = useState([]);
    const [categoryId, setCategoryId] = useState(''),
        [brandId, setBrandId] = useState(''),
        [status, setStatus] = useState(''),
        [stock, setStock] = useState(''),
        [categories, setCategories] = useState([]),
        [brands, setBrands] = useState([]);
    const paged = resource === 'products' || resource === 'variants';
    const paging = useManagementPage(paged ? `/admin/manage/${resource}/page` : null, {
        q: filter,
        categoryId: categoryId || undefined,
        brandId: brandId || undefined,
        status,
        stock
    });
    useEffect(() => {
        if (paged) Promise.all([api.get('/admin/manage/categories'), api.get('/admin/manage/brands')]).then(([c, b]) => {
            setCategories(c.data);
            setBrands(b.data);
        }).catch(e => setErr(errorText(e)));
    }, [paged]);
    const load = () => paged ? paging.reload() : api.get(`/admin/manage/${resource}`).then(r => setItems(r.data)).catch(e => setErr(errorText(e)));
    useEffect(() => {
        setEditing(null);
        setDraft({});
        setFilter('');
        setCategoryId('');
        setBrandId('');
        setStatus('');
        setStock('');
        if (!paged) load();
    }, [resource]);
    const start = i => {
        setEditing(i ? i.id : 'new');
        setDraft(i ? Object.fromEntries(Object.keys(schema.fields).map(k => [k, i[k] ?? (schema.fields[k] === 'boolean' ? false : '')])) : {});
        setInvalidFields([]);
        setErr('');
    };
    async function save(e) {
        e.preventDefault();
        if (resource === 'articles') {
            const requiredKeys = ['categoryId', 'authorId', 'title', 'slug', 'content'];
            const missing = requiredKeys.filter(k => draft[k] === undefined || draft[k] === null || String(draft[k]).trim() === '');
            setInvalidFields(missing);
            if (missing.length) {
                setErr('Các trường viền đỏ là bắt buộc: danh mục, tác giả, tiêu đề, đường dẫn và nội dung.');
                return;
            }
        }
        setBusy(true);
        try {
            const body = {};
            for (const [key, value] of Object.entries(draft)) {
                if (['instrumentType', 'inputPorts', 'outputPorts', 'stringSpec', 'micType'].includes(key)) body[key] = value || null; else if (value !== '' && value !== null) body[key] = value;
            }
            if (editing === 'new') await api.post(`/admin/manage/${resource}`, body); else await api.put(`/admin/manage/${resource}/${editing}`, body);
            setEditing(null);
            setSuccess(resource === 'products' && editing === 'new' ? 'Đã tạo sản phẩm ở trạng thái ẩn. Hoàn thiện thông tin rồi bật mở bán.' : 'Đã lưu dữ liệu');
            setErr('');
            await load();
        } catch (e) {
            setErr(errorText(e));
        } finally {
            setBusy(false);
        }
    }
    async function del(id) {
        if (!(await confirmAction('Bạn có chắc muốn xóa / ẩn mục này?'))) return;
        try {
            await api.delete(`/admin/manage/${resource}/${id}`);
            await load();
        } catch (e) {
            setErr(errorText(e));
        }
    }
    const columns = resource === 'products'
        ? ["skuCode", "name", "categoryName", "brandName", "availableStock", "isActive"]
        : resource === 'variants'
            ? ['sku', 'variantName', 'color', 'price', 'unitCost', 'stockQuantity', 'isActive']
            : Object.keys(schema.fields).slice(0, 5);
    const shown = resource === 'products'
        ? paging.data.items.map(r => ({
            ...r.product,
            categoryName: r.categoryName,
            brandName: r.brandName,
            availableStock: r.availableStock
        }))
        : resource === 'variants'
            ? paging.data.items.map(r => ({
                ...r.variant,
                unitCost: r.unitCost,
                productName: r.productName
            }))
            : items.filter(x => JSON.stringify(x).toLowerCase().includes(filter.toLowerCase()));
    return <section className="admin-section">
        <div className="section-title">
            <div>
                <h2>Quản lý {schema.label}</h2>
                <p className="muted">{paged ? paging.data.total : items.length} bản ghi — thao tác trực tiếp trên MariaDB qua REST API</p>
            </div>
            <button className="btn primary" onClick={() => start(null)}>+ Thêm mới</button>
        </div>
        <Notice error={err} success={success} />
        <input
            className="admin-search"
            placeholder="Lọc nhanh theo tên, mã..."
            value={filter}
            onChange={e => setFilter(e.target.value)}
        />
        {paged && <div className="ms-manage-filters">
            <select value={categoryId} onChange={e => setCategoryId(e.target.value)}>
                <option value="">Tất cả danh mục</option>
                {categories.map(c => <option key={c.id} value={c.id}>
                    {c.name}
                </option>)}
            </select>
            <select value={brandId} onChange={e => setBrandId(e.target.value)}>
                <option value="">Tất cả thương hiệu</option>
                {brands.map(b => <option key={b.id} value={b.id}>
                    {b.name}
                </option>)}
            </select>
            <StateFilter
                value={status}
                onChange={setStatus}
                options={[["active", "Đang bán"], ["inactive", "Đã ẩn"]]}
            />
            <StateFilter
                label="Tất cả tồn kho"
                value={stock}
                onChange={setStock}
                options={[["out", "Hết hàng"], ["low", "Sắp hết (1–5)"], ["available", "Còn nhiều (>5)"]]}
            />
        </div>}
        {editing !== null && <form onSubmit={save} noValidate={resource === 'articles'} className="panel form-panel editor">
            <div className="section-title">
                <h3>{editing === 'new' ? 'Thêm mới' : 'Chỉnh sửa'} {schema.label}</h3>
                <button type="button" className="btn outline small" onClick={() => setEditing(null)}>Đóng</button>
            </div>
            {resource === 'variants' && <p className="muted small">Biến thể mới có tồn 0. Điều chỉnh tồn kho ở menu Kho &amp; lịch sử.</p>}
            {resource === 'products' && <p className="muted small">{editing === 'new' ? 'Sản phẩm mới luôn được lưu ở trạng thái ẩn. Hoàn thiện chất lượng Catalog trước khi mở bán. ' : ''}Chọn đúng dòng theo danh mục. Cổng: INSTRUMENT_635 (guitar/bass), HEADPHONE_35, HEADPHONE_635, XLR, USB, LINE_635, MIDI. Để trống nếu chưa xác nhận, AI không tự đoán tương thích.</p>}
            <div className="form-grid">
                {Object.entries(schema.fields).map(([name, type]) => <EditorField
                    key={name}
                    name={name}
                    type={type}
                    value={draft[name]}
                    required={resource === 'articles' && ['categoryId', 'authorId', 'title', 'slug', 'content'].includes(name)}
                    invalid={invalidFields.includes(name)}
                    onChange={(k, v) => {
                        setInvalidFields(x => x.filter(field => field !== k));
                        setDraft(x => ({
                            ...x,
                            [k]: v
                        }));
                    }}
                />)}
            </div>
            <button className="btn primary" disabled={busy}>
                {busy ? 'Đang lưu...' : 'Lưu dữ liệu'}
            </button>
        </form>}
        {resource === 'products' && editing !== null && editing !== 'new' && <CatalogQuality id={editing} />}
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>ID</th>
                    {columns.map(x => <th key={x}>
                        {{
                            categoryName: "Danh mục",
                            brandName: "Thương hiệu",
                            availableStock: "Tồn khả dụng",
                            isActive: "Đang bán"
                        }[x] || labels[x] || x}
                    </th>)}
                    <th>Thao tác</th>
                </tr>
                </thead>
                <tbody>
                {shown.map(x => <tr key={x.id}>
                    <td>#{x.id}</td>
                    {columns.map(k => <td key={k} className="short-cell">
                        {typeof x[k] === 'boolean'
                            ? (x[k] ? 'Có' : 'Không')
                            : (k === 'price' || k === 'unitCost')
                                ? (x[k] === null || x[k] === undefined ? '—' : money(x[k]))
                                : String(x[k] ?? '—').slice(0, 65)}
                    </td>)}
                    <td>
                        <div className="table-actions">
                            <button className="text-link" onClick={() => start(x)}>Sửa</button>
                            {resource === 'variants' && <button
                                type="button"
                                className="text-link"
                                onClick={async () => {
                                    try {
                                        const r = await api.get(`/admin/variant-cost/${x.id}`);
                                        const raw = prompt('Giá vốn hiện tại theo đơn vị (VND, dùng cho đơn mới, không sửa lịch sử)', r.data.unitCost ?? '');
                                        if (raw === null || !raw.trim()) return;
                                        const n = Number(raw);
                                        if (!Number.isFinite(n) || n < 0) throw new Error('Giá vốn không hợp lệ');
                                        await api.put(`/admin/variant-cost/${x.id}`, {
                                            unitCost: n
                                        });
                                        await load();
                                        setSuccess('Đã cập nhật giá vốn cho đơn mới');
                                    } catch (e) {
                                        setErr(errorText(e));
                                    }
                                }}
                            >Giá vốn</button>}
                            <button className="text-link danger" onClick={() => del(x.id)}>Xóa/Ẩn</button>
                        </div>
                    </td>
                </tr>)}
                </tbody>
            </table>
            {!shown.length && <p className="muted text-center">Không có dữ liệu</p>}
        </div>
        {paged && <ManagementPaging paging={paging} />}
    </section>;
}
function UsersManager() {
    const {
        user: me
    } = useAuth();
    const [items, setItems] = useState([]);
    const [role, setRole] = useState('');
    const [search, setSearch] = useState('');
    const [draft, setDraft] = useState({});
    const [selected, setSelected] = useState(null);
    const [viewOrders, setViewOrders] = useState(null);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [activeFilter, setActiveFilter] = useState('');
    const paging = useManagementPage('/admin/users/page', {
        q: search,
        role,
        status: activeFilter
    });
    const load = paging.reload;
    const PHONE = /^(?:0[35789]\d{8}|\+84[35789]\d{8})$/;
    function openEdit(u) {
        setSelected(u.id);
        setDraft({
            username: u.username,
            email: u.email,
            fullName: u.fullName,
            phone: u.phone || '',
            employeeCode: u.employeeCode || '',
            role: u.role,
            active: u.isActive,
            password: ''
        });
        setError('');
    }
    async function save(e) {
        e.preventDefault();
        setError('');
        if (selected === me?.id && (!draft.active || draft.role !== 'ADMIN')) {
            setError('Không thể tự khóa hoặc hạ quyền Admin của chính mình.');
            return;
        }
        if (!draft.fullName?.trim() || !draft.email?.trim() || selected === 'new' && (!draft.username?.trim() || !draft.password || draft.password.length < 8 || draft.password.length > 72)) {
            setError('Vui lòng nhập đầy đủ tên, email, tài khoản và mật khẩu (từ 8 đến 72 ký tự khi tạo mới).');
            return;
        }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(draft.email)) {
            setError('Định dạng email không hợp lệ.');
            return;
        }
        if (draft.phone?.trim() && !PHONE.test(draft.phone.trim())) {
            setError('Số điện thoại không hợp lệ.');
            return;
        }
        if (draft.role !== 'CUSTOMER' && !draft.employeeCode?.trim()) {
            setError('Nhân viên phải có mã nhân viên.');
            return;
        }
        try {
            if (selected === 'new') await api.post('/admin/users', draft); else await api.put(`/admin/users/${selected}`, draft);
            setSelected(null);
            setDraft({});
            await load();
            setSuccess('Đã lưu thông tin tài khoản');
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function toggleActive(u) {
        const action = u.isActive ? 'khóa' : 'mở khóa';
        if (!(await confirmAction(`Bạn có chắc muốn ${action} tài khoản ${u.username} (${u.fullName})?`))) return;
        try {
            await api.put(`/admin/users/${u.id}`, {
                active: !u.isActive
            });
            await load();
            setSuccess(`Đã ${action} tài khoản ${u.username}`);
            setError('');
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function forceLogout(u) {
        if (!(await confirmAction(`Đăng xuất ${u.username} khỏi mọi thiết bị?`))) return;
        try {
            await api.post(`/admin/users/${u.id}/force-logout`);
            setSuccess('Đã đăng xuất tài khoản khỏi mọi thiết bị');
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function showOrders(u) {
        try {
            const {
                data
            } = await api.get(`/admin/users/${u.id}/orders`);
            setViewOrders({
                user: u,
                orders: data || []
            });
        } catch (e) {
            setError(errorText(e));
        }
    }
    const filtered = paging.data.items;
    return <div>
        <div className="section-title">
            <div>
                <h2>Quản lý Khách hàng / Nhân viên</h2>
                <p className="muted">Tìm tên, SĐT, mã nhân viên; xem lịch sử mua của Customer.</p>
            </div>
            <button
                className="btn primary"
                onClick={() => {
                    setSelected('new');
                    setDraft({
                        role: 'STAFF',
                        active: true,
                        employeeCode: ''
                    });
                    setError('');
                }}
            >
                + Tạo tài khoản
            </button>
        </div>
        <Notice error={error} success={success} />
        <div className="ms-admin-user-filter panel">
            <input
                placeholder="Tìm theo tên, SĐT, email, mã NV..."
                value={search}
                onChange={e => setSearch(e.target.value)}
            />
            <select value={role} onChange={e => setRole(e.target.value)}>
                <option value="">Tất cả tài khoản</option>
                {['CUSTOMER', 'STAFF', 'STAFF_LEADER', 'ADMIN'].map(r => <option key={r} value={r}>
                    {r}
                </option>)}
            </select>
            <StateFilter
                value={activeFilter}
                onChange={setActiveFilter}
                options={[["active", "Hoạt động"], ["inactive", "Đã khóa"]]}
            />
        </div>
        {selected !== null && <form className="panel form-panel" onSubmit={save}>
            <h3>
                {selected === 'new' ? 'Thêm tài khoản' : 'Chỉnh sửa tài khoản'}
            </h3>
            <div className="form-grid">
                {[
                    ['username', 'Tên đăng nhập'],
                    ['email', 'Email'],
                    ['password', 'Mật khẩu (để trống nếu giữ cũ)'],
                    ['fullName', 'Họ tên'],
                    ['phone', 'SĐT'],
                    ['employeeCode', 'Mã nhân viên']
                ].map(([k, label]) => <label key={k}>
                    {label}
                    <input
                        type={k === 'password' ? 'password' : k === 'email' ? 'email' : k === 'phone' ? 'tel' : 'text'}
                        required={['fullName', 'email'].includes(k) || selected === 'new' && ['username', 'password'].includes(k) || k === 'employeeCode' && draft.role !== 'CUSTOMER'}
                        pattern={k === 'phone' ? '(0[35789][0-9]{8}|\+84[35789][0-9]{8})' : undefined}
                        value={draft[k] ?? ''}
                        onChange={e => setDraft(x => ({
                            ...x,
                            [k]: e.target.value
                        }))}
                    />
                </label>)}
                <label>Quyền<select
                    value={draft.role || 'STAFF'}
                    onChange={e => setDraft(x => ({
                        ...x,
                        role: e.target.value,
                        employeeCode: e.target.value === 'CUSTOMER' ? '' : x.employeeCode
                    }))}
                >
                    {['CUSTOMER', 'STAFF', 'STAFF_LEADER', 'ADMIN'].map(x => <option key={x} disabled={Number(selected) === Number(me?.id) && x !== 'ADMIN'}>
                        {x}
                    </option>)}
                </select></label>
                <label className="toggle"><input
                    type="checkbox"
                    disabled={Number(selected) === Number(me?.id)}
                    checked={draft.active ?? true}
                    onChange={e => setDraft(x => ({
                        ...x,
                        active: e.target.checked
                    }))}
                /> Đang hoạt động</label>
            </div>
            <button className="btn primary">Lưu tài khoản</button>
            <button type="button" className="btn outline" onClick={() => setSelected(null)}>Đóng</button>
        </form>}
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>ID</th>
                    <th>Username</th>
                    <th>Họ tên</th>
                    <th>Email</th>
                    <th>SĐT</th>
                    <th>Điểm tích lũy</th>
                    <th>Mã NV</th>
                    <th>Vai trò</th>
                    <th>Trạng thái</th>
                    <th>Thao tác</th>
                </tr>
                </thead>
                <tbody>
                {filtered.map(u => <tr key={u.id}>
                    <td>
                        {u.id}
                    </td>
                    <td>
                        {u.username}
                    </td>
                    <td>
                        {u.fullName}
                    </td>
                    <td>
                        {u.email}
                    </td>
                    <td>
                        {u.phone || '—'}
                    </td>
                    <td>
                        {u.role === 'CUSTOMER' ? u.loyaltyPoints ?? 0 : '—'}
                    </td>
                    <td>
                        {u.employeeCode || '—'}
                    </td>
                    <td>
                        {u.role}
                    </td>
                    <td>
                        {u.isActive ? 'Hoạt động' : 'Đã khóa'}
                    </td>
                    <td>
                        <div className="table-actions">
                            <button type="button" className="text-link" onClick={() => openEdit(u)}>Sửa</button>
                            {Number(u.id) !== Number(me?.id) && <button type="button" className="text-link danger" onClick={() => toggleActive(u)}>
                                {u.isActive ? 'Khóa' : 'Mở khóa'}
                                {Number(u.id) !== Number(me?.id) && <button type="button" className="text-link" onClick={() => forceLogout(u)}>Đăng xuất thiết bị</button>}
                            </button>}
                            {u.role === 'CUSTOMER' && <button type="button" className="text-link" onClick={() => showOrders(u)}>Lịch sử mua</button>}
                        </div>
                    </td>
                </tr>)}
                </tbody>
            </table>
            {!filtered.length && <p className="muted">Không tìm thấy tài khoản phù hợp.</p>}
        </div>
        <ManagementPaging paging={paging} />
        {viewOrders && <div className="panel form-panel">
            <div className="section-title">
                <h3>Lịch sử mua của {viewOrders.user.fullName}</h3>
                <button className="btn outline small" onClick={() => setViewOrders(null)}>Đóng</button>
            </div>
            <div className="table-scroll">
                <table>
                    <thead>
                    <tr>
                        <th>Mã đơn</th>
                        <th>Ngày</th>
                        <th>Trạng thái</th>
                        <th>Tổng tiền</th>
                    </tr>
                    </thead>
                    <tbody>
                    {viewOrders.orders.map(o => <tr key={o.id}>
                        <td>
                            {o.orderCode}
                        </td>
                        <td>
                            {dateText(o.createdAt)}
                        </td>
                        <td>
                            {statusLabel(o.status)}
                        </td>
                        <td>
                            {money(o.totalAmount)}
                        </td>
                    </tr>)}
                    </tbody>
                </table>
            </div>
            {!viewOrders.orders.length && <p>Khách hàng chưa có đơn mua.</p>}
        </div>}
    </div>;
}
// Luong trang thai don hang chung. Giao hang duoc xu ly rieng trong ShipmentsManager.
const ORDER_FLOW = {
    PENDING: ['CONFIRMED', 'INFO_INVALID'],
    CONFIRMED: ['PREPARING'],
    INFO_INVALID: [],
    CANCEL_REQUESTED: [],
    PREPARING: ['READY_TO_SHIP'],
    READY_TO_SHIP: [],
    SHIPPING: [],
    DELIVERED: [],
    DELIVERY_FAILED: [],
    WAITING_REDELIVERY: [],
    CANCELLED: []
};
const DELIVERY_FLOW = {
    WAITING: ['SHIPPING'],
    SHIPPING: ['DELIVERED', 'FAILED'],
    FAILED: ['WAITING_REDELIVERY'],
    WAITING_REDELIVERY: ['SHIPPING'],
    DELIVERED: [],
    CANCELLED: []
};
const deliveryStatusLabel = s => ({
    WAITING: 'Chờ giao',
    SHIPPING: 'Đang giao',
    DELIVERED: 'Giao thành công',
    FAILED: 'Giao thất bại',
    WAITING_REDELIVERY: 'Chờ giao lại',
    CANCELLED: 'Đã hủy chuyến'
})[s] || s;
export function StaffOrders({
                                initialAttention = false,
                                initialId,
                                initialQuery = ""
                            } = {}) {
    const [attentionOnly, setAttentionOnly] = useState(initialAttention),
        [attention, setAttention] = useState([]);
    const {
        user
    } = useAuth();
    const [recipientEdit, setRecipientEdit] = useState({});
    const [processingStaff, setProcessingStaff] = useState([]);
    useEffect(() => { api.get('/staff/orders/processing-staff').then(r => setProcessingStaff(r.data)).catch(e => setError(errorText(e))); }, []);
    const [items, setItems] = useState([]),
        [error, setError] = useState(''),
        [success, setSuccess] = useState(''),
        [filter, setFilter] = useState(initialQuery),
        [notes, setNotes] = useState({}),
        [statuses, setStatuses] = useState({}),
        [detail, setDetail] = useState(null);
    const [statusFilter, setStatusFilter] = useState('');
    const paging = useManagementPage('/staff/orders/page', {
        q: filter,
        status: statusFilter,
        attention: attentionOnly
    });
    const load = () => {
        paging.reload();
        window.dispatchEvent(new Event('musicstore:dashboard-refresh'));
    };
    async function update(id) {
        try {
            setError('');
            setSuccess('');
            await api.put(`/staff/orders/${id}/status`, {
                status: statuses[id],
                note: notes[id] || ''
            });
            setStatuses(old => ({
                ...old,
                [id]: ''
            }));
            setNotes(old => ({
                ...old,
                [id]: ''
            }));
            await load();
            if (detail?.order.id === id) await show(id);
            setSuccess('Đã cập nhật trạng thái và ghi lịch sử đơn hàng');
        } catch (e) {
            setError(errorText(e));
        }
    }
    useEffect(() => {
        if (initialId) show(initialId);
    }, [initialId]);
    async function show(id) {
        try {
            const res = (await api.get(`/staff/orders/${id}`)).data;
            setDetail(res);
            setRecipientEdit({
                recipientName: res.order.recipientName,
                recipientPhone: res.order.recipientPhone,
                shippingAddress: res.order.shippingAddress
            });
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function saveRecipient() {
        try {
            await api.put(`/staff/orders/${detail.order.id}/recipient`, recipientEdit);
            await load();
            await show(detail.order.id);
            setSuccess('Đã sửa thông tin nhận hàng và đưa đơn trở lại quy trình xử lý.');
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function refundDemo(id) {
        if (!(await confirmAction('Xác nhận đánh dấu HOÀN TIỀN MÔ PHỎNG? Không chuyển tiền thật.'))) return;
        try {
            await api.post(`/admin/payments/${id}/refund-demo`);
            setSuccess('Đã đánh dấu hoàn tiền mô phỏng.');
            await load();
            await show(id);
        } catch (e) {
            setError(errorText(e));
        }
    }
    const shown = paging.data.items;
    return <div>
        <h2>Quản lý / xử lý đơn hàng</h2>
        {user?.role !== 'STAFF_LEADER' && (
            <p className="muted">Đơn đang <b>Chờ giao hàng</b> phải được tạo đơn vận chuyển trong tab <b>Giao hàng</b>. Sau đó cập nhật <b>Đang giao</b> ngay tại tab Giao hàng để đồng bộ cả hai trạng thái.</p>
        )}
        <Notice error={error} success={success} />
        <input
            className="admin-search"
            placeholder="Tìm mã đơn, tên khách hoặc trạng thái"
            value={filter}
            onChange={e => setFilter(e.target.value)}
        />
        <div className="ms-case-actions">
            <StateFilter
                value={statusFilter}
                onChange={setStatusFilter}
                options={[
                    ...Object.keys(ORDER_FLOW),
                    "COMPLETED",
                    "DELIVERED",
                    "CANCELLED",
                    "REFUNDED_ALL",
                    "REFUNDED_PART",
                    "EXPIRED"
                ].filter((v, i, a) => a.indexOf(v) === i).map(v => [v, statusLabel(v)])}
            />
            <button type="button" className="btn outline small" onClick={() => setAttentionOnly(v => !v)}>
                {attentionOnly ? 'Xem tất cả đơn' : `Đơn cần xử lý (${paging.data.attentionCount || 0})`}
            </button>
        </div>
        <div className="panel table-scroll ms-staff-order-table ms-order-table-layout">
            <table>
                <thead>
                <tr>
                    <th>Mã đơn</th>
                    <th>ID nội bộ</th>
                    <th>Ngày</th>
                    <th>Người nhận</th>
                    <th>Tổng tiền</th>
                    <th>Trạng thái</th>
                    <th>Phụ trách</th>
                    <th>Chuyển trạng thái</th>
                </tr>
                </thead>
                <tbody>
                {shown.map(o => {
                    const options = canProcess(o, user) ? ORDER_FLOW[o.status] || [] : [];
                    return <tr key={o.id}>
                        <td>
                            <button className="text-link" onClick={() => show(o.id)}>
                                {o.orderCode}
                            </button>
                        </td>
                        <td>#{o.id}</td>
                        <td>
                            {dateText(o.createdAt)}
                        </td>
                        <td>
                            {o.recipientName}
                        </td>
                        <td>
                            {money(o.totalAmount)}
                        </td>
                        <td>
                <span className="status">
                  {orderDisplay(o)}
                </span>
                            {o.complaintAt && !o.complaintResolvedAt && <p className="muted small">⚠ Có khiếu nại đang xử lý</p>}
                        </td>
                        <td><OrderAssignment order={o} user={user} staff={processingStaff} onChanged={async () => { await load(); if (detail?.order.id === o.id) await show(o.id); }} /></td>
                        <td className="ms-order-transition-cell">
                            <div className="ms-order-transition">
                                {options.length ? <>
                                    <select
                                        aria-label={`Trạng thái mới của ${o.orderCode}`}
                                        value={statuses[o.id] || ''}
                                        onChange={e => setStatuses(old => ({
                                            ...old,
                                            [o.id]: e.target.value
                                        }))}
                                    >
                                        <option value="">Chọn...</option>
                                        {options.map(s => <option key={s} value={s}>
                                            {statusLabel(s)}
                                        </option>)}
                                    </select>
                                    <input
                                        placeholder="Ghi chú"
                                        aria-label={`Ghi chú cho ${o.orderCode}`}
                                        value={notes[o.id] || ''}
                                        onChange={e => setNotes(old => ({
                                            ...old,
                                            [o.id]: e.target.value
                                        }))}
                                    />
                                </> : <span className="muted">
                    {['SHIPPING', 'DELIVERY_FAILED', 'WAITING_REDELIVERY'].includes(o.status) ? 'Cập nhật tại Giao hàng' : 'Không có trạng thái tiếp theo'}
                  </span>}
                                {options.length > 0 && <button disabled={!statuses[o.id]} className="btn primary small" onClick={() => update(o.id)}>Cập nhật</button>}
                                <button type="button" className="btn outline small" onClick={() => show(o.id)}>Kiểm tra đơn</button>
                                {(canStaffRequest(user?.role, o) || canReviewCancellation(user?.role, o) || o.status === 'CANCEL_REQUESTED') && <button type="button" className="btn outline small" onClick={() => show(o.id)}>
                                    {o.status === 'CANCEL_REQUESTED' ? 'Xem yêu cầu hủy' : 'Đề nghị hủy'}
                                </button>}
                            </div>
                        </td>
                    </tr>;
                })}
                </tbody>
            </table>
        </div>
        <ManagementPaging paging={paging} />
        {detail && <div className="panel form-panel">
            <div className="section-title">
                <h3>Chi tiết {detail.order.orderCode} (ID #{detail.order.id})</h3>
                <InvoiceButton order={detail.order} />
                <button onClick={() => setDetail(null)} className="btn outline small">Đóng</button>
            </div>
            <div className="panel" style={{ padding: '0.9rem 1rem', marginBottom: '0.9rem' }}>
                <h4 style={{ marginTop: 0 }}>Thông tin kiểm tra đơn hàng</h4>
                <p><strong>Trạng thái hiện tại:</strong> <span className="status">{orderDisplay(detail.order)}</span> · <strong>Ngày đặt:</strong> {dateText(detail.order.createdAt)}</p>
                <p><strong>Người nhận:</strong> {detail.order.recipientName || 'Chưa có'} · <strong>SĐT:</strong> {detail.order.recipientPhone || 'Chưa có'}</p>
                <p><strong>Địa chỉ giao hàng:</strong> {detail.order.shippingAddress || 'Chưa có'}{detail.order.shippingProvince ? ` (${detail.order.shippingProvince})` : ''}</p>
                {detail.order.deliveryWindow && <p><strong>Khung giờ nhận hàng:</strong> {{ MORNING: 'Buổi sáng', AFTERNOON: 'Buổi chiều', EVENING: 'Buổi tối' }[detail.order.deliveryWindow] || detail.order.deliveryWindow}</p>}
                <p><strong>Ghi chú khách hàng:</strong> {detail.order.customerNote || 'Không có'}</p>
                <p>
                    <strong>Thanh toán:</strong> {detail.order.paymentMethod}
                    {detail.payments?.[0] ? ` (${detail.payments[0].status}${detail.payments[0].paidAt ? ` · ${dateText(detail.payments[0].paidAt)}` : ''})` : ''}
                    {' · '}<strong>Tạm tính:</strong> {money(detail.order.subtotal)}
                    {Number(detail.order.discountAmount) > 0 ? ` · Giảm giá: -${money(detail.order.discountAmount)}` : ''}
                    {' · '}<strong>Phí ship:</strong> {money(detail.order.shippingFee)}
                    {' · '}<strong>Tổng thanh toán:</strong> {money(detail.order.totalAmount)}
                </p>
                {canProcess(detail.order, user) && (ORDER_FLOW[detail.order.status] || []).length > 0 && (
                    <div className="ms-order-transition" style={{ marginTop: '0.75rem' }}>
                        <select
                            aria-label={`Chuyển trạng thái chi tiết ${detail.order.orderCode}`}
                            value={statuses[detail.order.id] || ''}
                            onChange={e => setStatuses(old => ({ ...old, [detail.order.id]: e.target.value }))}
                        >
                            <option value="">Chọn trạng thái sau khi kiểm tra...</option>
                            {(ORDER_FLOW[detail.order.status] || []).map(s => (
                                <option key={s} value={s}>{statusLabel(s)}</option>
                            ))}
                        </select>
                        <input
                            placeholder="Ghi chú kiểm tra / lý do không hợp lệ"
                            value={notes[detail.order.id] || ''}
                            onChange={e => setNotes(old => ({ ...old, [detail.order.id]: e.target.value }))}
                        />
                        <button
                            type="button"
                            disabled={!statuses[detail.order.id]}
                            className="btn primary small"
                            onClick={() => update(detail.order.id)}
                        >
                            Xác nhận chuyển trạng thái
                        </button>
                    </div>
                )}
            </div>
            <OrderCancellationPanel key={detail.order.id + ':' + detail.order.cancelRequestedAt} order={detail.order} role={canProcess(detail.order, user) ? user?.role : null} onChanged={async () => {
                load();
                await show(detail.order.id);
            }} />
            {detail.order.deliveryMinDays != null && <p>Khu vực: {{
                HCM: "TP. Hồ Chí Minh",
                SOUTH: "Miền Nam",
                OTHER: "Khu vực còn lại"
            }[detail.order.shippingRegion] || detail.order.shippingRegion} · Dự kiến tại lúc đặt: {detail.order.deliveryMinDays}–{detail.order.deliveryMaxDays} ngày giao tới · Phí vận chuyển: {money(detail.order.shippingFee)}</p>}
            {detail.order.complaintAt && <div className="panel form-panel">
                <h4>Khiếu nại giao hàng</h4>
                <p>
                    {detail.order.complaintReason}
                </p>
                <p>
                    {detail.order.complaintResolvedAt ? 'Đã xử lý' : 'Đang xử lý'}
                </p>
                {!detail.order.complaintResolvedAt && <p className="muted">Mở mục Khiếu nại &amp; bảo hành để tiếp nhận và xử lý hồ sơ.</p>}
            </div>}
            {canProcess(detail.order, user) && detail.order.status === 'INFO_INVALID' && <div className="panel ms-recipient-fix">
                <h4>Sửa thông tin không hợp lệ</h4>
                <label>Người nhận<input
                    value={recipientEdit.recipientName || ''}
                    onChange={e => setRecipientEdit(x => ({
                        ...x,
                        recipientName: e.target.value
                    }))}
                /></label>
                <label>SĐT<input
                    type="tel"
                    value={recipientEdit.recipientPhone || ''}
                    onChange={e => setRecipientEdit(x => ({
                        ...x,
                        recipientPhone: e.target.value
                    }))}
                /></label>
                <label>Địa chỉ<input
                    value={recipientEdit.shippingAddress || ''}
                    onChange={e => setRecipientEdit(x => ({
                        ...x,
                        shippingAddress: e.target.value
                    }))}
                /></label>
                <button type="button" className="btn primary small" onClick={saveRecipient}>Lưu và tiếp tục xử lý</button>
            </div>}
            {user?.role === 'ADMIN' && detail.payments?.some(p => p.status === 'REFUND_PENDING') && <button type="button" className="btn outline small" onClick={() => refundDemo(detail.order.id)}>
                Xác nhận hoàn tiền mô phỏng
            </button>}
            {detail.items.map(i => <p key={i.id}>{i.productName} × {i.quantity} — {money(i.lineTotal)}</p>)}
            <AssignmentHistory id={detail.order.id} owner={detail.order.processingStaffId} />
            <h4>Timeline</h4>
            {detail.timeline.map(t => <p key={t.id} className="small">{dateText(t.changedAt)} · {statusLabel(t.newStatus)} · {t.note}</p>)}
        </div>}
    </div>;
}
export function ShipmentsManager({
                                     initialId,
                                     initialQuery = "",
                                     initialReadyCode = ""
                                 } = {}) {
    const {
        user
    } = useAuth();
    const canCreate = ['ADMIN', 'STAFF_LEADER'].includes(user?.role);
    const [items, setItems] = useState([]),
        [orders, setOrders] = useState([]),
        [staffOptions, setStaffOptions] = useState([]);
    const [orderCode, setOrderCode] = useState(initialReadyCode),
        [staffId, setStaffId] = useState('');
    const [shipmentDetail, setShipmentDetail] = useState(null);
    const [states, setStates] = useState({}),
        [reasons, setReasons] = useState({});
    const [error, setError] = useState(''),
        [success, setSuccess] = useState(''),
        [saving, setSaving] = useState(false);
    const [shipmentQuery, setShipmentQuery] = useState(initialQuery),
        [shipmentStatus, setShipmentStatus] = useState(''),
        [readyQuery, setReadyQuery] = useState(initialReadyCode);
    const paging = useManagementPage('/staff/shipments/page', {
        q: shipmentQuery,
        status: shipmentStatus
    });
    const loadOptions = async () => {
        if (!canCreate) return;
        try {
            const [os, staff] = await Promise.all([
                api.get('/staff/shipments/ready-orders', {
                    params: {
                        q: readyQuery
                    }
                }),
                api.get('/staff/shipments/staff-options')
            ]);
            setOrders(os.data);
            setStaffOptions(staff.data);
        } catch (e) {
            setError(errorText(e));
        }
    };
    const load = async () => {
        paging.reload();
        await loadOptions();
    };
    useEffect(() => {
        const t = setTimeout(loadOptions, 250);
        return () => clearTimeout(t);
    }, [canCreate, readyQuery]);
    const readyOrders = orders;
    const selectedOrder = readyOrders.find(o => o.orderCode.toLowerCase() === orderCode.trim().toLowerCase());
    async function create(e) {
        e.preventDefault();
        setSuccess('');
        setError('');
        if (!selectedOrder) {
            setError('Vui lòng chọn đúng mã đơn MS-... đang CHỜ GIAO và chưa có đơn vận chuyển.');
            return;
        }
        setSaving(true);
        try {
            await api.post('/staff/shipments', {
                orderId: Number(selectedOrder.id),
                assignedStaffId: staffId ? Number(staffId) : null
            });
            setOrderCode('');
            setStaffId('');
            await load();
            setSuccess(`Đã tạo đơn vận chuyển cho ${selectedOrder.orderCode}. Bây giờ có thể chuyển vận chuyển sang ĐANG GIAO ở bảng dưới.`);
        } catch (e) {
            setError(errorText(e));
        } finally {
            setSaving(false);
        }
    }
    async function cancelShipment(s) {
        const reason = window.prompt('Nhập lý do hủy chuyến giao đang WAITING (ít nhất 5 ký tự):');
        if (reason === null) return;
        if (reason.trim().length < 5) {
            setError('Lý do cần ít nhất 5 ký tự.');
            return;
        }
        if (!(await confirmAction(`Xác nhận hủy chuyến ${s.trackingCode}?`))) return;
        try {
            await api.post(`/staff/shipments/${s.id}/cancel-waiting`, {
                reason: reason.trim()
            });
            await load();
            setSuccess('Đã hủy chuyến. Có thể tạo lại chuyến cho đơn đang chờ giao hoặc xử lý hủy đơn.');
        } catch (e) {
            setError(errorText(e));
        }
    }
    useEffect(() => {
        if (initialId) showShipment(initialId);
    }, [initialId]);
    async function showShipment(id) {
        try {
            setShipmentDetail((await api.get(`/staff/shipments/${id}`)).data);
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function update(id) {
        setSuccess('');
        setError('');
        const next = states[id];
        if (!next) return;
        try {
            await api.put(`/staff/shipments/${id}/status`, {
                status: next,
                reason: reasons[id] || ''
            });
            setStates(old => ({
                ...old,
                [id]: ''
            }));
            setReasons(old => ({
                ...old,
                [id]: ''
            }));
            await load();
            setSuccess(next === 'FAILED' ? 'Đã ghi nhận giao thất bại, tự động chuyển Chờ giao lại và lưu thông báo cho Customer.' : 'Đã cập nhật vận chuyển và đồng bộ trạng thái đơn hàng.');
        } catch (e) {
            setError(errorText(e));
        }
    }
    return <div>
        <h2>Quản lý giao hàng</h2>
        <Notice error={error} success={success} />
        <div className="ms-manage-filters">
            <input
                placeholder="Mã vận chuyển, mã đơn, nhân viên…"
                value={shipmentQuery}
                onChange={e => setShipmentQuery(e.target.value)}
            />
            <StateFilter
                value={shipmentStatus}
                onChange={setShipmentStatus}
                options={["WAITING", "SHIPPING", "DELIVERED", "FAILED", "WAITING_REDELIVERY", "CANCELLED"].map(v => [v, deliveryStatusLabel(v)])}
            />
        </div>
        {canCreate && <form className="panel form-panel" onSubmit={create}>
            <h3>Tạo đơn vận chuyển</h3>
            <input
                className="admin-search"
                placeholder="Tìm mã đơn chờ giao (tối đa 100 kết quả)"
                value={readyQuery}
                onChange={e => setReadyQuery(e.target.value)}
            />
            <div className="compact-form ms-shipment-create">
                <label>Mã đơn hàng đang chờ giao (MS-...)
                    <input
                        type="text"
                        list="musicstore-ready-order-codes"
                        required
                        placeholder="Ví dụ: MS-D20D1173-D0B"
                        autoComplete="off"
                        value={orderCode}
                        onChange={e => setOrderCode(e.target.value)}
                    />
                    <datalist id="musicstore-ready-order-codes">
                        {readyOrders.map(o => <option key={o.id} value={o.orderCode}>{o.recipientName} - ID #{o.id}</option>)}
                    </datalist>
                </label>
                <label>Phân công nhân viên (không bắt buộc)
                    <select value={staffId} onChange={e => setStaffId(e.target.value)}>
                        <option value="">Chưa phân công (Leader/Admin xử lý)</option>
                        {staffOptions.map(s => <option key={s.id} value={s.id}>{s.fullName} - {s.role} (ID #{s.id})</option>)}
                    </select>
                </label>
                <button className="btn primary" type="submit" disabled={!selectedOrder || saving}>
                    {saving ? 'Đang tạo...' : 'Tạo đơn giao'}
                </button>
            </div>
            <p className="muted">{readyOrders.length ? `Có ${readyOrders.length} đơn đủ điều kiện:` : 'Hiện không có đơn READY_TO_SHIP nào chưa tạo vận chuyển.'} {readyOrders.slice(0, 8).map(o => o.orderCode).join(' · ')}</p>
            {selectedOrder && <p style={{
                color: '#047857'
            }}>Đã nhận diện: <b>
                {selectedOrder.orderCode}
            </b> → ID #{selectedOrder.id} · Người nhận: {selectedOrder.recipientName} · {money(selectedOrder.totalAmount)}</p>}
        </form>}
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>Mã vận chuyển</th>
                    <th>Mã đơn (MS-...)</th>
                    <th>Nhân viên</th>
                    <th>Trạng thái giao hàng</th>
                    <th>Cập nhật</th>
                    <th>Chi tiết</th>
                </tr>
                </thead>
                <tbody>
                {paging.data.items.map(row => {
                    const s = row.shipment;
                    const order = row;
                    const allowed = DELIVERY_FLOW[s.status] || [];
                    const canUpdate = ['ADMIN', 'STAFF_LEADER'].includes(user?.role) || Number(user?.id) === Number(s.assignedStaffId);
                    return <tr key={s.id}>
                        <td>
                            {s.trackingCode}
                        </td>
                        <td>
                            <b>
                                {order?.orderCode || `Đơn #${s.orderId}`}
                            </b>
                            <div className="muted">ID nội bộ #{s.orderId}</div>
                        </td>
                        <td>
                            {row.staffName || (s.assignedStaffId ? `Nhân viên #${s.assignedStaffId}` : 'Chưa phân công')}
                        </td>
                        <td>
                <span className="status">
                  {deliveryStatusLabel(s.status)}
                </span>
                        </td>
                        <td>
                            {canUpdate && allowed.length ? <div className="table-actions">
                                <select
                                    value={states[s.id] || ''}
                                    onChange={e => setStates(old => ({
                                        ...old,
                                        [s.id]: e.target.value
                                    }))}
                                >
                                    <option value="">Chọn...</option>
                                    {allowed.map(st => <option key={st} value={st}>
                                        {deliveryStatusLabel(st)}
                                    </option>)}
                                </select>
                                {states[s.id] === 'FAILED' && <input
                                    placeholder="Lý do giao thất bại (bắt buộc)"
                                    value={reasons[s.id] || ''}
                                    onChange={e => setReasons(old => ({
                                        ...old,
                                        [s.id]: e.target.value
                                    }))}
                                />}
                                <button
                                    type="button"
                                    className="btn small primary"
                                    disabled={!states[s.id] || states[s.id] === 'FAILED' && !reasons[s.id]?.trim()}
                                    onClick={() => update(s.id)}
                                >Lưu</button>
                            </div> : <span className="muted">
                  {s.status === 'DELIVERED' ? 'Đã giao thành công' : 'Không có quyền cập nhật / không có bước tiếp theo'}
                </span>}
                        </td>
                        <td>
                            <button type="button" className="btn outline small" onClick={() => showShipment(s.id)}>
                                Chi tiết giao
                            </button>
                            {canCreate && s.status === 'WAITING' && <button type="button" className="btn outline danger small" onClick={() => cancelShipment(s)}>Hủy chuyến chờ giao</button>}
                        </td>
                    </tr>;
                })}
                </tbody>
            </table>
            {!paging.data.items.length && <p className="muted text-center">Chưa có đơn vận chuyển nào</p>}
        </div>
        <ManagementPaging paging={paging} />
        {shipmentDetail && <div className="panel form-panel ms-shipment-detail">
            <div className="section-title">
                <h3>Thông tin giao hàng #{shipmentDetail.shipment.trackingCode}</h3>
                <button type="button" className="btn outline small" onClick={() => setShipmentDetail(null)}>Đóng</button>
            </div>
            <p><b>Người nhận:</b> {shipmentDetail.orderDetail.order.recipientName}</p>
            <p><b>Số điện thoại:</b> {shipmentDetail.orderDetail.order.recipientPhone}</p>
            <p><b>Địa chỉ:</b> {shipmentDetail.orderDetail.order.shippingAddress}</p>
            <p><b>Ghi chú:</b> {shipmentDetail.orderDetail.order.customerNote || 'Không có'}</p>
            <h4>Sản phẩm cần giao</h4>
            {shipmentDetail.orderDetail.items.map(i => <div key={i.id}>
                <p>{i.productName} · SKU {i.sku} · SL {i.quantity} · {money(i.lineTotal)}</p>
                {canCreate && <SerialEditor item={i} />}
            </div>)}
            <p><b>Tổng đơn:</b> {money(shipmentDetail.orderDetail.order.totalAmount)}</p>
            <p><b>Trạng thái:</b> {deliveryStatusLabel(shipmentDetail.shipment.status)}</p>
            <h4>Lịch sử lần giao · {shipmentDetail.failures || 0} lần thất bại</h4>
            {(shipmentDetail.attempts || []).map(a => <p key={a.id}>{a.tracking_code} · {deliveryStatusLabel(a.status)} · {dateText(a.started_at)} {a.reason || ''}</p>)}
            {canCreate && shipmentDetail.shipment.status === 'WAITING_REDELIVERY' && <RetryEditor
                id={shipmentDetail.shipment.id}
                detail={shipmentDetail}
                onChanged={async () => {
                    await load();
                    await showShipment(shipmentDetail.shipment.id);
                }}
            />}
            {shipmentDetail.orderDetail.order.deliveryWindow && <p>Khung giờ mong muốn: {{ MORNING: '08:00–12:00', AFTERNOON: '12:00–17:00', EVENING: '17:00–20:00' }[shipmentDetail.orderDetail.order.deliveryWindow]}</p>}
            {shipmentDetail.retry?.delay_reason && <p>Lý do chậm giao: {shipmentDetail.retry.delay_reason}</p>}
            {['WAITING', 'SHIPPING', 'WAITING_REDELIVERY'].includes(shipmentDetail.shipment.status) && <DelayEditor id={shipmentDetail.shipment.id} onChanged={() => showShipment(shipmentDetail.shipment.id)} />}
            {shipmentDetail.shipment.failureReason && <p><b>Lý do giao thất bại:</b> {shipmentDetail.shipment.failureReason}</p>}
        </div>}
    </div>;
}
export function StockManager() {
    const emptyLine = () => ({
        variantSku: '',
        quantity: '',
        unitCost: ''
    });
    const [items, setItems] = useState([]),
        [variants, setVariants] = useState([]),
        [openRow, setOpenRow] = useState(null),
        [lines, setLines] = useState([emptyLine()]),
        [note, setNote] = useState(''),
        [editing, setEditing] = useState(null),
        [detail, setDetail] = useState(null),
        [detailLoading, setDetailLoading] = useState(false),
        [error, setError] = useState(''),
        [success, setSuccess] = useState('');
    const load = () => Promise.all([
        api.get('/leader/stock').then(r => setItems(r.data || [])),
        api.get('/leader/stock/variants').then(r => setVariants(r.data || []))
    ]).catch(e => setError(errorText(e)));
    useEffect(() => {
        load();
    }, []);
    function resetForm() {
        setEditing(null);
        setNote('');
        setLines([emptyLine()]);
        setOpenRow(null);
    }
    function filterVariants(query) {
        const q = (query || '').trim().toLowerCase();
        if (!q) return variants.slice(0, 30);
        const starts = [];
        const contains = [];
        for (const v of variants) {
            const sku = (v.sku || '').toLowerCase();
            const pName = (v.productName || '').toLowerCase();
            const vName = (v.variantName || '').toLowerCase();
            if (sku.startsWith(q)) starts.push(v);
            else if (sku.includes(q) || pName.includes(q) || vName.includes(q)) contains.push(v);
        }
        return [...starts, ...contains].slice(0, 30);
    }
    function updateLine(index, patch) {
        setLines(xs => xs.map((v, j) => index === j ? {
            ...v,
            ...patch
        } : v));
    }
    async function viewDetail(id) {
        setError('');
        setDetailLoading(true);
        try {
            const r = await api.get(`/leader/stock/${id}`);
            setDetail(r.data);
        } catch (e) {
            setError(errorText(e));
        } finally {
            setDetailLoading(false);
        }
    }
    async function startEdit(id) {
        setError('');
        setSuccess('');
        try {
            const r = await api.get(`/leader/stock/${id}`);
            const data = r.data;
            if (data.receipt?.status !== 'DRAFT') {
                setError('Chỉ được sửa phiếu nhập ở trạng thái DRAFT');
                return;
            }
            setEditing({
                id: data.receipt.id,
                receiptCode: data.receipt.receiptCode
            });
            setNote(data.receipt.note || '');
            const nextLines = (data.items || []).map(x => ({
                variantSku: x.variantSku || '',
                quantity: x.quantity != null ? String(x.quantity) : '',
                unitCost: x.unitCost != null ? String(Number(x.unitCost)) : ''
            }));
            setLines(nextLines.length ? nextLines : [emptyLine()]);
            setOpenRow(null);
            setDetail(data);
            const formEl = document.getElementById('stock-receipt-form');
            if (formEl) formEl.scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function submit(e) {
        e.preventDefault();
        setError('');
        setSuccess('');
        const payload = {
            note,
            items: lines.map(x => ({
                variantSku: (x.variantSku || '').trim(),
                quantity: Number(x.quantity),
                unitCost: Number(x.unitCost)
            }))
        };
        try {
            if (editing) {
                const r = await api.put(`/leader/stock/${editing.id}`, payload);
                const code = editing.receiptCode;
                const editedId = editing.id;
                resetForm();
                await load();
                if (detail?.receipt?.id === editedId) setDetail(r.data);
                setSuccess(`Đã cập nhật phiếu nhập ${code}`);
            } else {
                const r = await api.post('/leader/stock', payload);
                resetForm();
                await load();
                setDetail(r.data);
                setSuccess('Đã tạo phiếu nhập DRAFT');
            }
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function removeReceipt(item) {
        if (!(await confirmAction(`Xóa phiếu nhập ${item.receiptCode}? Thao tác này không thể hoàn tác.`))) return;
        setError('');
        setSuccess('');
        try {
            await api.delete(`/leader/stock/${item.id}`);
            if (editing?.id === item.id) resetForm();
            if (detail?.receipt?.id === item.id) setDetail(null);
            await load();
            setSuccess(`Đã xóa phiếu nhập ${item.receiptCode}`);
        } catch (e) {
            setError(errorText(e));
        }
    }
    async function complete(id) {
        if (!(await confirmAction('Hoàn tất phiếu nhập và cộng kho?'))) return;
        setError('');
        setSuccess('');
        try {
            const r = await api.post(`/leader/stock/${id}/complete`);
            if (editing?.id === id) resetForm();
            if (detail?.receipt?.id === id) setDetail(r.data);
            await load();
            setSuccess('Đã cộng kho thành công');
        } catch (e) {
            setError(errorText(e));
        }
    }
    const receiptStatusLabel = s => s === 'COMPLETED' ? 'Đã nhập kho' : s === 'DRAFT' ? 'Nháp (DRAFT)' : s === 'CANCELLED' ? 'Đã hủy' : s;
    return <div>
        <h2>Phiếu nhập hàng & quản lý kho</h2>
        <p className="muted">Không có nhà cung cấp. Phiếu DRAFT có thể xem chi tiết, sửa hoặc xóa trước khi hoàn tất nhập kho.</p>
        <Notice error={error} success={success} />
        <form id="stock-receipt-form" className={`panel form-panel${editing ? ' stock-form-editing' : ''}`} onSubmit={submit}>
            {editing && <div className="stock-edit-banner">
                <strong>Đang chỉnh sửa phiếu nhập: {editing.receiptCode}</strong>
                <button type="button" className="btn outline small" onClick={resetForm}>Hủy sửa</button>
            </div>}
            <label>Ghi chú<input value={note} onChange={e => setNote(e.target.value)} /></label>
            {lines.map((l, i) => {
                const suggestions = openRow === i ? filterVariants(l.variantSku) : [];
                return <div className="stock-row" key={i}>
                    <label className="sku-combobox">
                        SKU biến thể
                        <input
                            required
                            type="text"
                            autoComplete="off"
                            placeholder="Nhập mã SKU (VD: GTR...)"
                            value={l.variantSku}
                            onFocus={() => setOpenRow(i)}
                            onBlur={() => setTimeout(() => setOpenRow(cur => cur === i ? null : cur), 150)}
                            onKeyDown={e => {
                                if (e.key === 'Escape') setOpenRow(null);
                            }}
                            onChange={e => {
                                updateLine(i, { variantSku: e.target.value });
                                setOpenRow(i);
                            }}
                        />
                        {openRow === i && <div className="sku-dropdown" role="listbox">
                            {suggestions.length === 0
                                ? <div className="sku-empty">Không tìm thấy SKU biến thể phù hợp</div>
                                : suggestions.map(v => <button
                                    type="button"
                                    key={v.id}
                                    className="sku-option"
                                    onMouseDown={e => {
                                        e.preventDefault();
                                        updateLine(i, { variantSku: v.sku });
                                        setOpenRow(null);
                                    }}
                                >
                                    <span className="sku-option-main">
                                        <strong>{v.sku}</strong>
                                        <span className="sku-option-stock">Tồn: {v.stockQuantity ?? 0}</span>
                                    </span>
                                    <span className="sku-option-sub">
                                        {v.productName || 'Sản phẩm'}{v.variantName ? ` — ${v.variantName}` : ''}{v.color ? ` (${v.color})` : ''}
                                    </span>
                                </button>)}
                        </div>}
                    </label>
                    <label>
                        Số lượng
                        <input
                            required
                            type="number"
                            min="1"
                            value={l.quantity}
                            onChange={e => updateLine(i, { quantity: e.target.value })}
                        />
                    </label>
                    <label className="stock-cost-field">
                        Giá nhập
                        <div className="stock-cost-wrap">
                            <input
                                required
                                type="number"
                                min="0"
                                value={l.unitCost}
                                onChange={e => updateLine(i, { unitCost: e.target.value })}
                            />
                            {lines.length > 1 && <button
                                type="button"
                                className="btn outline small stock-row-remove"
                                title="Xóa dòng"
                                onClick={() => {
                                    setLines(xs => xs.filter((_, j) => j !== i));
                                    setOpenRow(null);
                                }}
                            >×</button>}
                        </div>
                    </label>
                </div>;
            })}
            <div className="stock-form-actions">
                <button
                    type="button"
                    className="btn outline small"
                    onClick={() => setLines([...lines, emptyLine()])}
                >+ Thêm dòng</button>
                <button className="btn primary">{editing ? 'Lưu thay đổi' : 'Tạo phiếu nhập'}</button>
                {editing && <button type="button" className="btn outline" onClick={resetForm}>Hủy</button>}
            </div>
        </form>
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>Mã phiếu</th>
                    <th>Ngày tạo</th>
                    <th>Trạng thái</th>
                    <th>Ghi chú</th>
                    <th>Thao tác</th>
                </tr>
                </thead>
                <tbody>
                {items.map(i => <tr key={i.id} className={detail?.receipt?.id === i.id ? 'stock-row-selected' : ''}>
                    <td>
                        <strong>{i.receiptCode}</strong>
                    </td>
                    <td>
                        {dateText(i.createdAt)}
                    </td>
                    <td>
                        <span className={`badge ${i.status === 'COMPLETED' ? 'delivered' : 'pending'}`}>{receiptStatusLabel(i.status)}</span>
                    </td>
                    <td>
                        {i.note || '—'}
                    </td>
                    <td>
                        <div className="stock-table-actions">
                            <button type="button" onClick={() => viewDetail(i.id)} className="btn outline small">Xem chi tiết</button>
                            {i.status === 'DRAFT' && <>
                                <button type="button" onClick={() => startEdit(i.id)} className="btn outline small">Sửa</button>
                                <button type="button" onClick={() => removeReceipt(i)} className="btn outline small danger">Xóa</button>
                                <button type="button" onClick={() => complete(i.id)} className="btn primary small">Hoàn tất nhập kho</button>
                            </>}
                            {i.status === 'COMPLETED' && <DocumentButton type="stock" id={i.id} />}
                        </div>
                    </td>
                </tr>)}
                {!items.length && <tr><td colSpan={5} className="muted">Chưa có phiếu nhập kho nào.</td></tr>}
                </tbody>
            </table>
        </div>
        {detailLoading && <div className="panel"><p>Đang tải chi tiết phiếu nhập…</p></div>}
        {!detailLoading && detail?.receipt && <div className="panel stock-detail-panel">
            <div className="stock-detail-header">
                <div>
                    <h3>Chi tiết phiếu nhập {detail.receipt.receiptCode}</h3>
                    <div className="stock-detail-meta">
                        <span>Trạng thái: <b>{receiptStatusLabel(detail.receipt.status)}</b></span>
                        <span>Ngày tạo: <b>{dateText(detail.receipt.createdAt)}</b></span>
                        {detail.receipt.completedAt && <span>Hoàn tất: <b>{dateText(detail.receipt.completedAt)}</b></span>}
                        {detail.summary?.createdByName && <span>Người tạo: <b>{detail.summary.createdByName}</b></span>}
                    </div>
                    {detail.receipt.note && <p className="stock-detail-note"><b>Ghi chú:</b> {detail.receipt.note}</p>}
                </div>
                <button type="button" className="btn outline small" onClick={() => setDetail(null)}>Đóng</button>
            </div>
            <div className="table-scroll">
                <table>
                    <thead>
                    <tr>
                        <th>#</th>
                        <th>SKU</th>
                        <th>Sản phẩm / Biến thể</th>
                        <th>Tồn hiện tại</th>
                        <th>Số lượng nhập</th>
                        <th>Giá nhập</th>
                        <th>Thành tiền</th>
                    </tr>
                    </thead>
                    <tbody>
                    {(detail.items || []).map((item, idx) => <tr key={item.id || idx}>
                        <td>{idx + 1}</td>
                        <td><strong>{item.variantSku || `#${item.variantId}`}</strong></td>
                        <td>
                            {item.productName || 'Sản phẩm'}
                            {item.variantName ? ` — ${item.variantName}` : ''}
                            {item.color ? ` (${item.color})` : ''}
                        </td>
                        <td>{item.currentStock ?? 0}</td>
                        <td><strong>{item.quantity}</strong></td>
                        <td>{money(item.unitCost)}</td>
                        <td><strong>{money(item.lineTotal)}</strong></td>
                    </tr>)}
                    </tbody>
                    <tfoot>
                    <tr className="stock-detail-total-row">
                        <td colSpan={4}><strong>Tổng cộng ({detail.summary?.totalLines ?? (detail.items || []).length} dòng)</strong></td>
                        <td><strong>{detail.summary?.totalQuantity ?? 0}</strong></td>
                        <td></td>
                        <td><strong>{money(detail.summary?.totalAmount ?? 0)}</strong></td>
                    </tr>
                    </tfoot>
                </table>
            </div>
            <div className="stock-detail-footer">
                {detail.receipt.status === 'DRAFT' && <>
                    <button type="button" onClick={() => startEdit(detail.receipt.id)} className="btn outline small">Sửa phiếu</button>
                    <button type="button" onClick={() => removeReceipt(detail.receipt)} className="btn outline small danger">Xóa phiếu</button>
                    <button type="button" onClick={() => complete(detail.receipt.id)} className="btn primary small">Hoàn tất nhập kho</button>
                </>}
                {detail.receipt.status === 'COMPLETED' && <DocumentButton type="stock" id={detail.receipt.id} />}
            </div>
        </div>}
    </div>;
}
export function ReportsManager({
                                   leader = false
                               } = {}) {
    const kinds = {
            overview: 'Tổng quan đơn hàng',
            revenue: 'Doanh thu theo tháng',
            best: 'Sản phẩm bán chạy',
            stock: 'Tồn kho',
            orders: 'Danh sách đơn hàng'
        },
        [kind, setKind] = useState('overview'),
        [rows, setRows] = useState([]),
        [error, setError] = useState('');
    useEffect(() => {
        api.get(`/${leader ? 'leader' : 'admin'}/reports?kind=${kind}`).then(r => setRows(r.data)).catch(e => setError(errorText(e)));
    }, [kind]);
    const keys = Object.keys(rows[0] || {});
    const exportCsv = () => {
        if (rows.length) downloadCsv(`bao-cao-${kind}`, [keys, ...rows.map(r => keys.map(k => r[k]))]);
    };
    return <div>
        <div className="section-title">
            <h2>Thống kê & báo cáo</h2>
            <div className="table-actions">
                <button className="btn outline small" onClick={exportCsv}>Xuất CSV (Excel)</button>
                <button className="btn outline small" onClick={() => window.print()}>In / Lưu PDF</button>
            </div>
        </div>
        <FinancialReport />
        <select className="admin-search" value={kind} onChange={e => setKind(e.target.value)}>
            {Object.entries(kinds).map(([v, k]) => <option key={v} value={v}>
                {k}
            </option>)}
        </select>
        <Notice error={error} />
        {kind === 'overview' && <div className="stat-grid">
            {rows.map((x, i) => <div className="stat-card" key={i}>
                <strong>
                    {x.status}
                </strong>
                <h2>
                    {x.number_of_orders}
                </h2>
                <span>
          {money(x.total_amount)}
        </span>
            </div>)}
        </div>}
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    {keys.map(k => <th key={k}>
                        {k}
                    </th>)}
                </tr>
                </thead>
                <tbody>
                {rows.map((r, i) => <tr key={i}>
                    {keys.map(k => <td key={k}>
                        {String(r[k] ?? '')}
                    </td>)}
                </tr>)}
                </tbody>
            </table>
            {!rows.length && <p>Không có dữ liệu</p>}
        </div>
    </div>;
}
export function StaffChat() {
    return <EmployeeSupportChat />;
}
export function ReviewsManager() {
    const {
        user
    } = useAuth();
    const canReply = ['STAFF', 'STAFF_LEADER', 'ADMIN'].includes(user?.role);
    const [items, setItems] = useState([]);
    const [replyText, setReplyText] = useState({});
    const [editingIds, setEditingIds] = useState({});
    const [savingId, setSavingId] = useState(null);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const canModerate = ['ADMIN', 'STAFF_LEADER'].includes(user?.role);
    const [q, setQ] = useState(''),
        [status, setStatus] = useState(''),
        [rating, setRating] = useState('');
    const paging = useManagementPage('/staff/reviews/page', {
        q,
        status,
        rating: rating || 0
    });
    const load = paging.reload;
    async function toggle(review) {
        if (!canModerate) return;
        try {
            await api.put(`/staff/reviews/${review.id}/visibility`, {
                visible: !review.isVisible
            });
            await load();
        } catch (err) {
            setError(errorText(err));
        }
    }
    function startEdit(review) {
        setError('');
        setSuccess('');
        setReplyText(previous => ({
            ...previous,
            [review.id]: review.staffReply ?? ''
        }));
        setEditingIds(previous => ({
            ...previous,
            [review.id]: true
        }));
    }
    function cancelEdit(review) {
        setReplyText(previous => ({
            ...previous,
            [review.id]: review.staffReply ?? ''
        }));
        setEditingIds(previous => {
            const next = { ...previous };
            delete next[review.id];
            return next;
        });
    }
    async function reply(review) {
        const content = (replyText[review.id] ?? review.staffReply ?? '').trim();
        if (!content || savingId !== null) return;
        setSavingId(review.id);
        setError('');
        setSuccess('');
        try {
            await api.put(`/staff/reviews/${review.id}/reply`, {
                content
            });
            setReplyText(previous => ({
                ...previous,
                [review.id]: content
            }));
            setEditingIds(previous => {
                const next = { ...previous };
                delete next[review.id];
                return next;
            });
            await load();
            setSuccess(`Đã phản hồi đánh giá #${review.id}. Phản hồi xuất hiện trong trang sản phẩm.`);
        } catch (err) {
            setError(errorText(err));
        } finally {
            setSavingId(null);
        }
    }
    return <div>
        <h2>Quản lý đánh giá</h2>
        <p className="muted">STAFF và STAFF_LEADER có thể gửi hoặc cập nhật một phản hồi của cửa hàng cho mỗi đánh giá.</p>
        <Notice error={error} success={success} />
        <div className="ms-manage-filters">
            <input
                placeholder="Tên sản phẩm, người đánh giá, nội dung…"
                value={q}
                onChange={e => setQ(e.target.value)}
            />
            <StateFilter
                value={status}
                onChange={setStatus}
                options={[["visible", "Đang hiện"], ["hidden", "Đang ẩn"]]}
            />
            <StateFilter
                label="Tất cả số sao"
                value={rating}
                onChange={setRating}
                options={[1, 2, 3, 4, 5].map(n => [String(n), n + " sao"])}
            />
        </div>
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>ID</th>
                    <th>Sản phẩm</th>
                    <th>Khách</th>
                    <th>Sao</th>
                    <th>Nội dung đánh giá</th>
                    <th>Phản hồi của cửa hàng</th>
                    <th>Hiển thị</th>
                </tr>
                </thead>
                <tbody>
                {paging.data.items.map(row => ({
                    ...row.review,
                    productName: row.productName,
                    customerName: row.customerName
                })).map(i => <tr key={i.id}>
                    <td>
                        {i.id}
                    </td>
                    <td>
                        {i.productName}
                    </td>
                    <td>
                        {i.customerName}
                    </td>
                    <td>
                        {'★'.repeat(Number(i.rating || 0))}
                    </td>
                    <td>
                        {i.content || 'Khách hàng đã chấm điểm sản phẩm.'}
                    </td>
                    <td className="ms-staff-review-cell">
                        {canReply && i.isVisible ? (() => {
                            const hasReply = Boolean(i.staffReply && i.staffReply.trim());
                            const isEditing = Boolean(editingIds[i.id]);
                            const locked = hasReply && !isEditing;
                            const value = locked ? i.staffReply : (replyText[i.id] ?? i.staffReply ?? '');
                            return <>
                                <textarea
                                    rows={3}
                                    maxLength={2000}
                                    aria-label={`Trả lời đánh giá #${i.id}`}
                                    placeholder="Nhập phản hồi của cửa hàng..."
                                    value={value}
                                    disabled={locked || savingId === i.id}
                                    readOnly={locked}
                                    onChange={e => setReplyText(previous => ({
                                        ...previous,
                                        [i.id]: e.target.value
                                    }))}
                                />
                                {locked ? (
                                    <button
                                        className="btn primary small"
                                        type="button"
                                        disabled={savingId !== null}
                                        onClick={() => startEdit(i)}
                                    >
                                        Cập nhật trả lời
                                    </button>
                                ) : isEditing ? (
                                    <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                                        <button
                                            className="btn primary small"
                                            type="button"
                                            disabled={savingId !== null || !value.trim()}
                                            onClick={() => reply(i)}
                                        >
                                            {savingId === i.id ? 'Đang lưu...' : 'Xác nhận'}
                                        </button>
                                        <button
                                            className="btn outline small"
                                            type="button"
                                            disabled={savingId === i.id}
                                            onClick={() => cancelEdit(i)}
                                        >
                                            Hủy
                                        </button>
                                    </div>
                                ) : (
                                    <button
                                        className="btn primary small"
                                        type="button"
                                        disabled={savingId !== null || !value.trim()}
                                        onClick={() => reply(i)}
                                    >
                                        {savingId === i.id ? 'Đang lưu...' : 'Trả lời'}
                                    </button>
                                )}
                            </>;
                        })() : i.staffReply ? <div className="ms-existing-reply">
                            {i.staffReply}
                        </div> : <span className="muted">Chưa có phản hồi</span>}
                    </td>
                    <td>
                        {canModerate ? <button type="button" className="btn outline small" onClick={() => toggle(i)}>
                            {i.isVisible ? 'Ẩn' : 'Hiện'}
                        </button> : i.isVisible ? 'Đang hiện' : 'Đang ẩn'}
                    </td>
                </tr>)}
                </tbody>
            </table>
        </div>
        <ManagementPaging paging={paging} />
    </div>;
}
export function TrendsManager() {
    const [hot, setHot] = useState([]);
    const [best, setBest] = useState([]);
    const [error, setError] = useState('');
    useEffect(() => {
        Promise.all([api.get('/trends/hot?limit=12'), api.get('/trends/best-sellers?limit=12')]).then(([h, b]) => {
            setHot(h.data);
            setBest(b.data);
        }).catch(e => setError(errorText(e)));
    }, []);
    function renderTable(items, measure, unit) {
        if (!items.length) return <p className="muted">Chưa có dữ liệu trong 30 ngày gần nhất.</p>;
        return <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>Hạng</th>
                    <th>Nhạc cụ</th>
                    <th>
                        {unit}
                    </th>
                    <th>Đánh dấu</th>
                </tr>
                </thead>
                <tbody>
                {items.map(p => <tr key={p.id}>
                    <td>#{p.rank}</td>
                    <td>
                        <Link to={`/product/${p.id}`}>
                            {p.name}
                        </Link>
                    </td>
                    <td>
                        {p[measure]}
                    </td>
                    <td>
                        {p.hotTrend && measure === 'views30d' ? '🔥 Hot Trend' : p.bestSeller && measure === 'sold30d' ? '🏆 Best Seller' : '—'}
                    </td>
                </tr>)}
                </tbody>
            </table>
        </div>;
    }
    return <div>
        <div className="section-title">
            <h2>Phân tích xu hướng nhạc cụ</h2>
        </div>
        <p className="muted">Dữ liệu 30 ngày: lượt xem riêng biệt theo trình duyệt/ngày; mua nhiều nhất chỉ tính đơn đã giao thành công.</p>
        <Notice error={error} />
        <h3>Hot Trend</h3>
        {renderTable(hot, 'views30d', 'Lượt xem')}
        <h3>Best Seller</h3>
        {renderTable(best, 'sold30d', 'Số lượng bán')}
    </div>;
}
export function Admin() {
    const [params, setParams] = useSearchParams();
    const [tab, setTab] = useState('overview');
    const [target, setTarget] = useState(null);
    useEffect(() => {
        const next = params.get('tab');
        if (adminTabs.some(([key]) => key === next)) {
            setTab(next);
            setTarget(Number(params.get('id')) || null);
        }
    }, [params]);
    const {
        data: alerts
    } = useDashboard('month');
    const tabs = adminTabs;
    const navigate = k => {
        setTarget(null);
        setParams({});
        setTab(k);
        window.scrollTo({
            top: 0,
            behavior: 'instant'
        });
    };
    return <div className="admin-layout ms-admin-grouped-layout">
        <AdminSidebar tab={tab} onTab={navigate} alerts={alerts} />
        <div className="admin-main">
            <div className="admin-title">
                <div>
                    <span className="eyebrow dark">QUẢN TRỊ HỆ THỐNG</span>
                    <h1>
                        {tabs.find(t => t[0] === tab)?.[1]}
                    </h1>
                </div>
                <span className="status">ADMIN</span>
            </div>
            {tab === 'audit' || tab === 'reorder' ? <OpsList key={tab} kind={tab} /> : tab === 'overview' ? <LeaderDashboard onTab={navigate} /> : tab === 'support-ratings' ? <SupportRatings /> : tab === 'ai-monitor' ? <AiSystemMonitor /> : tab === 'cases' ? <StaffCases key={target || 'cases'} initialId={target} /> : tab === 'catalog-quality' ? <CatalogQualityOverview /> : tab === 'loyalty' ? <AdminLoyalty /> : tab === 'shipping-rates' ? <ShippingRateManager /> : tab === 'editorials' ? <ProductContentManager /> : catalogSchemas[tab] ? <CrudManager resource={tab} /> : tab === 'category-brands' ? <ConnectionsManager type="brands" /> : tab === 'attribute-values' ? <ConnectionsManager type="attributes" /> : tab === 'comments-replies' ? <ProductCommentsManager /> : tab === 'users' ? <UsersManager /> : tab === 'orders' ? <StaffOrders key={target || 'orders'} initialAttention={!target} initialId={target} /> : tab === 'shipments' ? <ShipmentsManager key={target || 'shipments'} initialId={target} /> : tab === 'stock' ? <StockManager /> : tab === 'inventory' ? <InventoryManager /> : tab === 'reports' ? <ReportsManager /> : tab === 'trends' ? <TrendsManager /> : tab === 'reviews' ? <ReviewsManager /> : null}
        </div>
    </div>;
}
export function Staff() {
    const {
        user
    } = useAuth();
    const [params, setParams] = useSearchParams();
    const leader = ['STAFF_LEADER', 'ADMIN'].includes(user.role);
    const [tab, setTab] = useState('overview'),
        [task, setTask] = useState(null);
    const {
        data: alerts
    } = useDashboard('month', leader);
    const staffGroups = [
        {
            id: 'ops',
            label: 'Vận hành',
            items: [
                ['overview', 'Dashboard', LayoutDashboard, 'Tổng quan công việc ưu tiên và hiệu suất vận hành'],
                ['orders', 'Đơn hàng', ShoppingBag, 'Theo dõi, phân công và xử lý đơn đặt hàng'],
                ['shipments', 'Giao hàng', Truck, 'Tạo vận đơn và cập nhật tiến độ giao hàng'],
                ['cases', 'Khiếu nại & bảo hành', ShieldAlert, 'Tiếp nhận và giải quyết yêu cầu sau bán hàng']
            ]
        },
        {
            id: 'care',
            label: 'Chăm sóc khách hàng',
            items: [
                ['chat', 'Chat', MessageSquare, 'Hỗ trợ tư vấn và giải đáp khách hàng trực tuyến'],
                ['reviews', 'Đánh giá', Star, 'Kiểm duyệt và phản hồi đánh giá sản phẩm'],
                ['comments-replies', 'Bình luận', MessageCircle, 'Quản lý hỏi đáp và bình luận trên sản phẩm']
            ]
        },
        ...(leader ? [{
            id: 'leader',
            label: 'Quản lý & báo cáo',
            items: [
                ['stock', 'Nhập kho', PackagePlus, 'Ghi nhận phiếu nhập và cập nhật tồn kho'],
                ['reorder', 'Dự báo nhập kho', TrendingUp, 'Theo dõi SKU sắp hết hàng và đề xuất nhập thêm'],
                ['audit', 'Nhật ký hoạt động', History, 'Tra cứu lịch sử thao tác nghiệp vụ trong hệ thống'],
                ['reports', 'Báo cáo', BarChart3, 'Thống kê doanh thu và chỉ số kinh doanh'],
                ['support-ratings', 'Chất lượng hỗ trợ', Award, 'Đánh giá mức độ hài lòng của khách hàng khi hỗ trợ']
            ]
        }] : [])
    ];
    const tabs = staffGroups.flatMap(g => g.items);
    const currentTab = tabs.find(t => t[0] === tab);
    const roleLabel = user.role === 'ADMIN' ? 'Quản trị viên' : user.role === 'STAFF_LEADER' ? 'Trưởng nhóm' : 'Nhân viên';
    const initials = (user.fullName || user.email || 'NV')
        .trim()
        .split(/\s+/)
        .slice(-2)
        .map(w => w[0]?.toUpperCase() || '')
        .join('') || 'NV';
    useEffect(() => {
        const next = params.get('tab');
        if (tabs.some(([key]) => key === next)) {
            setTab(next);
            setTask({ tab: next, id: Number(params.get('id')) || undefined });
        }
    }, [params, leader]);
    const navigate = k => {
        setParams({});
        setTask(null);
        setTab(k);
        window.scrollTo({
            top: 0,
            behavior: 'instant'
        });
    };
    const open = t => {
        setTask(t);
        setTab(t.tab === 'ready' ? 'shipments' : t.tab);
        window.scrollTo({
            top: 0,
            behavior: 'instant'
        });
    };
    const content = ['audit', 'reorder'].includes(tab) ? <OpsList key={tab} kind={tab} /> : tab === 'overview' ? <>
        <WorkDashboard onOpen={open} />
        {leader && <LeaderDashboard onTab={navigate} />}
    </> : tab === 'support-ratings' ? <SupportRatings /> : tab === 'reports' ? <ReportsManager leader /> : tab === 'cases' ? <StaffCases key={task?.id || 'cases'} initialId={task?.id} initialQuery={task?.code} /> : tab === 'orders' ? <StaffOrders
        key={task?.id || 'orders'}
        initialAttention={leader && !task}
        initialId={task?.id}
        initialQuery={task?.code}
    /> : tab === 'shipments' ? <ShipmentsManager
        key={task?.id || 'shipments'}
        initialId={task?.tab === 'ready' ? undefined : task?.id}
        initialQuery={task?.code}
        initialReadyCode={task?.tab === 'ready' ? task.code : undefined}
    /> : tab === 'chat' ? <StaffChat /> : tab === 'reviews' ? <ReviewsManager /> : tab === 'comments-replies' ? <ProductCommentsManager /> : <StockManager />;
    return <div className="admin-layout ms-staff-layout">
        <aside className="admin-sidebar ms-staff-sidebar">
            <div className="ms-staff-brand">
                <h2>MusicStore <small>
                    {leader ? 'STAFF LEADER' : 'STAFF'}
                </small></h2>
            </div>
            <nav className="ms-staff-nav" aria-label="Điều hướng nhân viên">
                {staffGroups.map(group => <div className="ms-staff-group" key={group.id}>
                    <span className="ms-staff-group-title">{group.label}</span>
                    {group.items.map(([k, n, Icon]) => <button
                        type="button"
                        key={k}
                        className={tab === k ? 'active' : ''}
                        aria-current={tab === k ? 'page' : undefined}
                        onClick={() => navigate(k)}
                    >
                        <Icon size={17} aria-hidden="true" />
                        <span className="ms-staff-nav-label">{n}</span>
                        {k === 'orders' && alerts?.pending > 0 && <span className="ms-admin-count">
              {alerts.pending}
            </span>}
                        {k === 'cases' && alerts?.newComplaints > 0 && <span className="ms-admin-count">
              {alerts.newComplaints}
            </span>}
                    </button>)}
                </div>)}
            </nav>
            <div className="ms-staff-sidebar-footer">
                <div className="ms-staff-user">
                    <span className="ms-staff-avatar" aria-hidden="true">{initials}</span>
                    <div className="ms-staff-user-meta">
                        <strong>{user.fullName}</strong>
                        <span>{roleLabel}</span>
                    </div>
                </div>
                <Link to="/" className="ms-staff-back-link">
                    <ArrowLeft size={15} aria-hidden="true" />
                    <span>Trở về website</span>
                </Link>
            </div>
        </aside>
        <div className="admin-main">
            <header className="admin-title ms-staff-header">
                <div className="ms-staff-header-copy">
                    <span className="eyebrow dark">ĐIỀU HÀNH CỬA HÀNG</span>
                    <h1>
                        {currentTab?.[1]}
                    </h1>
                    {currentTab?.[3] && <p className="ms-staff-header-sub">{currentTab[3]}</p>}
                </div>
                <div className="ms-staff-header-right">
                    <div className="ms-staff-greeting">
                        <span>Xin chào,</span>
                        <strong>{user.fullName}</strong>
                    </div>
                    <span className="ms-staff-role-pill">
            <span className="ms-staff-role-dot" aria-hidden="true" />
                        {roleLabel}
          </span>
                </div>
            </header>
            {content}
        </div>
    </div>;
}
export function ProductCommentsManager() {
    const [productId, setProductId] = useState(''),
        [appliedProductId, setAppliedProductId] = useState(''),
        [page, setPage] = useState(0),
        [pageData, setPageData] = useState({ items: [], total: 0, page: 0, size: 10, pages: 0 }),
        [loading, setLoading] = useState(false),
        [busyId, setBusyId] = useState(null),
        [text, setText] = useState({}),
        [error, setError] = useState(''),
        [success, setSuccess] = useState('');

    async function load(targetPage = page, targetProductId = appliedProductId) {
        setLoading(true);
        setError('');
        try {
            const params = { page: targetPage, size: 10 };
            if (targetProductId && Number(targetProductId) > 0) {
                params.productId = Number(targetProductId);
            }
            const r = await api.get('/comments/staff', { params });
            setPageData(r.data);
            setPage(r.data.page ?? targetPage);
        } catch (e) {
            setError(errorText(e));
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        load(page, appliedProductId);
    }, [page, appliedProductId]);

    function applyFilter(e) {
        e?.preventDefault();
        const trimmed = String(productId || '').trim();
        setSuccess('');
        if (trimmed === appliedProductId && page === 0) {
            load(0, trimmed);
        } else {
            setPage(0);
            setAppliedProductId(trimmed);
        }
    }

    function clearFilter() {
        setProductId('');
        setSuccess('');
        if (appliedProductId === '' && page === 0) {
            load(0, '');
        } else {
            setPage(0);
            setAppliedProductId('');
        }
    }

    async function reply(parent) {
        const content = (text[parent.id] || '').trim();
        if (!content || busyId === parent.id) return;
        setBusyId(parent.id);
        setError('');
        setSuccess('');
        try {
            await api.post('/comments', {
                productId: Number(parent.productId),
                parentId: parent.id,
                content
            });
            setText(x => ({
                ...x,
                [parent.id]: ''
            }));
            await load(page, appliedProductId);
            setSuccess('Đã phản hồi bình luận');
        } catch (e) {
            setError(errorText(e));
        } finally {
            setBusyId(null);
        }
    }

    const comments = pageData.items || [];
    const roleLabel = r => ({ ADMIN: 'Quản trị', STAFF_LEADER: 'Trưởng nhóm', STAFF: 'Nhân viên', CUSTOMER: 'Khách hàng' }[r] || 'Thành viên');
    const isStaffRole = r => ['ADMIN', 'STAFF', 'STAFF_LEADER'].includes(r);
    const initialOf = (name, id) => String(name || `#${id}`).trim().charAt(0).toUpperCase() || '?';

    return <div className="ms-comments-manager">
        <div className="ms-comments-header">
            <div>
                <h2>Phản hồi bình luận sản phẩm</h2>
                <p className="muted">Mặc định hiển thị tất cả bình luận kèm phản hồi (10 bình luận/trang). Nhập ID sản phẩm nếu muốn lọc riêng.</p>
            </div>
        </div>
        <form className="compact-form ms-comments-toolbar" onSubmit={applyFilter}>
            <input
                type="number"
                min="1"
                placeholder="Lọc theo ID sản phẩm (để trống để xem tất cả)"
                value={productId}
                onChange={e => setProductId(e.target.value)}
            />
            <button type="submit" className="btn primary" disabled={loading}>Tải bình luận</button>
            {(appliedProductId || productId) && <button type="button" className="btn outline" onClick={clearFilter} disabled={loading}>Xem tất cả</button>}
        </form>
        <Notice error={error} success={success} />
        <div className="ms-manage-paging ms-comments-paging">
            <span>
                {loading ? 'Đang tải bình luận…' : `Trang ${pageData.pages > 0 ? pageData.page + 1 : 0}/${pageData.pages || 0} · Tổng ${pageData.total || 0} bình luận`}
            </span>
            <button
                type="button"
                className="btn outline small"
                disabled={loading || page <= 0}
                onClick={() => setPage(p => Math.max(0, p - 1))}
            >Trang trước</button>
            <button
                type="button"
                className="btn outline small"
                disabled={loading || pageData.pages <= 0 || page + 1 >= pageData.pages}
                onClick={() => setPage(p => p + 1)}
            >Trang sau</button>
        </div>
        {!loading && !comments.length && <div className="panel form-panel"><p className="muted" style={{ margin: 0 }}>Chưa có bình luận nào.</p></div>}
        <div className="ms-comment-thread-list">
            {comments.map(c => {
                const replies = Array.isArray(c.replies) ? c.replies : [];
                return <article key={c.id} className="panel ms-comment-thread">
                    <header className="ms-comment-thread-head">
                        <div className="ms-comment-thread-tags">
                            <span className="ms-comment-badge parent">Bình luận #{c.id}</span>
                            <span className="ms-comment-product-tag">
                                Sản phẩm #{c.productId}{c.productName ? ` · ${c.productName}` : ''}
                            </span>
                        </div>
                        <span className={`ms-comment-status ${replies.length ? 'replied' : 'pending'}`}>
                            {replies.length ? `Đã phản hồi (${replies.length})` : 'Chưa phản hồi'}
                        </span>
                    </header>

                    <div className="ms-comment-parent">
                        <div className="ms-comment-meta">
                            <span className={`ms-comment-avatar ${isStaffRole(c.authorRole) ? 'staff' : 'customer'}`}>
                                {initialOf(c.authorName, c.authorId)}
                            </span>
                            <div className="ms-comment-author">
                                <strong>{c.authorName || `Người dùng #${c.authorId}`}</strong>
                                <span className={`ms-comment-role ${isStaffRole(c.authorRole) ? 'staff' : 'customer'}`}>
                                    {roleLabel(c.authorRole)}
                                </span>
                                <small className="muted">#{c.authorId}{c.createdAt ? ` · ${dateText(c.createdAt)}` : ''}</small>
                            </div>
                        </div>
                        <p className="ms-comment-body">{c.content}</p>
                    </div>

                    <div className="ms-comment-replies">
                        <div className="ms-comment-replies-label">
                            Phản hồi ({replies.length})
                        </div>
                        {replies.length > 0 ? replies.map(r => (
                            <div key={r.id} className={`ms-comment-child ${isStaffRole(r.authorRole) ? 'is-staff' : ''}`}>
                                <div className="ms-comment-meta">
                                    <span className={`ms-comment-avatar small ${isStaffRole(r.authorRole) ? 'staff' : 'customer'}`}>
                                        {initialOf(r.authorName, r.authorId)}
                                    </span>
                                    <div className="ms-comment-author">
                                        <span className="ms-comment-badge child">↳ Phản hồi #{r.id}</span>
                                        <strong>{r.authorName || `Người dùng #${r.authorId}`}</strong>
                                        <span className={`ms-comment-role ${isStaffRole(r.authorRole) ? 'staff' : 'customer'}`}>
                                            {roleLabel(r.authorRole)}
                                        </span>
                                        <small className="muted">{r.createdAt ? dateText(r.createdAt) : ''}</small>
                                    </div>
                                </div>
                                <p className="ms-comment-body">{r.content}</p>
                            </div>
                        )) : (
                            <p className="muted ms-comment-no-reply">Chưa có phản hồi nào cho bình luận này.</p>
                        )}

                        <form className="chat-form ms-comment-reply-box" onSubmit={e => { e.preventDefault(); reply(c); }}>
                            <input
                                placeholder={`Nhập phản hồi cho bình luận #${c.id}...`}
                                value={text[c.id] || ''}
                                disabled={busyId === c.id}
                                onChange={e => setText(old => ({
                                    ...old,
                                    [c.id]: e.target.value
                                }))}
                            />
                            <button
                                type="submit"
                                disabled={busyId === c.id || !text[c.id]?.trim()}
                                className="btn small primary"
                            >{busyId === c.id ? 'Đang gửi…' : 'Gửi phản hồi'}</button>
                        </form>
                    </div>
                </article>;
            })}
        </div>
    </div>;
}
export function ConnectionsManager({
                                       type
                                   }) {
    const isBrand = type === 'brands';
    const [items, setItems] = useState([]),
        [left, setLeft] = useState([]),
        [right, setRight] = useState([]);
    const [first, setFirst] = useState(''),
        [second, setSecond] = useState(''),
        [val, setVal] = useState('');
    const [query, setQuery] = useState(''),
        [error, setError] = useState(''),
        [success, setSuccess] = useState(''),
        [busy, setBusy] = useState(false);
    const path = isBrand ? '/admin/category-brands' : '/admin/attribute-values';
    const leftKey = isBrand ? 'categoryId' : 'productId',
        rightKey = isBrand ? 'brandId' : 'attributeId';
    const load = () => api.get(path).then(r => setItems(r.data));
    useEffect(() => {
        let alive = true;
        setItems([]);
        setLeft([]);
        setRight([]);
        setFirst('');
        setSecond('');
        setVal('');
        setQuery('');
        setError('');
        setSuccess('');
        Promise.all([
            api.get(path),
            api.get('/admin/manage/' + (isBrand ? 'categories' : 'products')),
            api.get('/admin/manage/' + (isBrand ? 'brands' : 'attributes'))
        ]).then(([a, b, c]) => {
            if (alive) {
                setItems(a.data);
                setLeft(b.data);
                setRight(c.data);
            }
        }).catch(e => {
            if (alive) setError(errorText(e));
        });
        return () => {
            alive = false;
        };
    }, [type]);
    const name = (arr, id) => arr.find(x => String(x.id) === String(id))?.name || `#${id} (không tìm thấy)`;
    const shown = items.filter(x => [name(left, x[leftKey]), name(right, x[rightKey]), x.attributeValue].join(' ').toLocaleLowerCase('vi').includes(query.toLocaleLowerCase('vi')));
    async function save(e) {
        e.preventDefault();
        setBusy(true);
        setError('');
        setSuccess('');
        try {
            await api.post(path, {
                [leftKey]: Number(first),
                [rightKey]: Number(second),
                ...(!isBrand ? {
                    attributeValue: val.trim()
                } : {})
            });
            await load();
            setSuccess('Đã lưu dữ liệu');
        } catch (e) {
            setError(errorText(e));
        } finally {
            setBusy(false);
        }
    }
    async function remove(x) {
        if (!(await confirmAction(isBrand ? 'Bỏ gán thương hiệu khỏi danh mục này?' : 'Xóa giá trị thuộc tính này?'))) return;
        try {
            await api.delete(path, {
                params: {
                    [leftKey]: x[leftKey],
                    [rightKey]: x[rightKey]
                }
            });
            await load();
            setSuccess('Đã xóa liên kết');
        } catch (e) {
            setError(errorText(e));
        }
    }
    return <div>
        <h2>
            {isBrand ? 'Gán thương hiệu cho danh mục' : 'Giá trị thuộc tính sản phẩm'}
        </h2>
        <p className="muted">Chọn theo tên thay vì nhập ID. Bấm Sửa trên dòng dữ liệu để cập nhật.</p>
        <Notice error={error} success={success} />
        <form className="panel compact-form" onSubmit={save}>
            <label>
                {isBrand ? 'Danh mục' : 'Sản phẩm'}
                <select required value={first} onChange={e => setFirst(e.target.value)}>
                    <option value="">Chọn {isBrand ? 'danh mục' : 'sản phẩm'}</option>
                    {left.map(x => <option key={x.id} value={x.id}>
                        {x.name}
                        {x.skuCode ? ' · ' + x.skuCode : ''}
                    </option>)}
                </select>
            </label>
            <label>
                {isBrand ? 'Thương hiệu' : 'Thuộc tính'}
                <select required value={second} onChange={e => setSecond(e.target.value)}>
                    <option value="">Chọn {isBrand ? 'thương hiệu' : 'thuộc tính'}</option>
                    {right.map(x => <option key={x.id} value={x.id}>
                        {x.name}
                        {x.unit ? ' (' + x.unit + ')' : ''}
                    </option>)}
                </select>
            </label>
            {!isBrand && <label>Giá trị<input
                required
                maxLength={250}
                value={val}
                onChange={e => setVal(e.target.value)}
            /></label>}
            <button disabled={busy} className="btn primary">
                {busy ? 'Đang lưu...' : 'Thêm / cập nhật'}
            </button>
        </form>
        <input
            className="admin-search"
            placeholder="Tìm theo tên hoặc giá trị"
            value={query}
            onChange={e => setQuery(e.target.value)}
        />
        <p className="muted">{shown.length} bản ghi</p>
        <div className="panel table-scroll">
            <table>
                <thead>
                <tr>
                    <th>
                        {isBrand ? 'Danh mục' : 'Sản phẩm'}
                    </th>
                    <th>
                        {isBrand ? 'Thương hiệu' : 'Thuộc tính'}
                    </th>
                    {!isBrand && <th>Giá trị</th>}
                    <th>Thao tác</th>
                </tr>
                </thead>
                <tbody>
                {shown.map(x => <tr key={`${x[leftKey]}-${x[rightKey]}`}>
                    <td>
                        {name(left, x[leftKey])}
                    </td>
                    <td>
                        {name(right, x[rightKey])}
                    </td>
                    {!isBrand && <td>
                        {x.attributeValue}
                    </td>}
                    <td>
                        <button
                            className="btn outline small"
                            onClick={() => {
                                setFirst(String(x[leftKey]));
                                setSecond(String(x[rightKey]));
                                setVal(x.attributeValue || '');
                            }}
                        > {isBrand ? 'Chọn' : 'Sửa'}</button>
                        <button className="btn outline small" onClick={() => remove(x)}>
                            {isBrand ? 'Bỏ gán' : 'Xóa'}
                        </button>
                    </td>
                </tr>)}
                </tbody>
            </table>
        </div>
    </div>;
}
