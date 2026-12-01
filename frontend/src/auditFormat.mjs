export const actionLabels = {
    '': 'Tất cả thao tác',
    EDITORIAL_SAVE: 'Lưu nội dung nhạc cụ',
    LINK_BRAND: 'Gán thương hiệu',
    UNLINK_BRAND: 'Bỏ gán thương hiệu',
    ATTRIBUTE_SAVE: 'Lưu giá trị thuộc tính',
    ATTRIBUTE_REMOVE: 'Xóa giá trị thuộc tính',
    REVIEW_REPLY: 'Phản hồi đánh giá',
    ORDER_STATUS: 'Cập nhật trạng thái đơn hàng',
    ORDER_RECIPIENT: 'Sửa thông tin nhận hàng',
    STOCK_COMPLETE: 'Hoàn tất phiếu nhập kho',
    SHIP_CREATE: 'Tạo chuyến / phân công',
    SHIP_RETRY: 'Hẹn hoặc hủy giao lại',
    SHIP_STATUS: 'Cập nhật giao hàng',
    SHIP_CANCEL: 'Hủy chuyến giao',
    AI_SYNC: 'Đồng bộ thay đổi Redis',
    AI_REINDEX: 'Reindex toàn bộ',
    UPDATE: 'Cập nhật thông tin',
    CREATE: 'Thêm mới',
    DELETE_OR_HIDE: 'Xóa hoặc ẩn',
    VISIBILITY: 'Hiện / ẩn đánh giá',
    ADJUST: 'Điều chỉnh tồn kho',
    ACCEPT: 'Tiếp nhận hồ sơ',
    INSPECT: 'Kiểm tra sản phẩm',
    DECIDE: 'Đưa ra quyết định',
    COMPLETE: 'Hoàn tất xử lý',
    REOPEN_DECISION: 'Mở lại quyết định',
    REQUEST_CANCEL: 'Đề nghị xác nhận hủy hồ sơ',
    APPROVE_CANCEL: 'Xác nhận hủy hồ sơ',
    REJECT_CANCEL: 'Từ chối đề nghị hủy hồ sơ',
    LEADER_REQUEST: 'Gửi yêu cầu lên Leader',
    BLOCK_COMPLAINT: 'Cấm khách khiếu nại sản phẩm',
    UNBLOCK_COMPLAINT: 'Gỡ cấm khiếu nại sản phẩm',
    PASSWORD_RESET: 'Đặt lại mật khẩu',
    FORCE_LOGOUT: 'Đăng xuất mọi thiết bị'
};
const targets = {
    'category-brands': 'danh mục / thương hiệu',
    'attribute-values': 'thuộc tính sản phẩm',
    orders: 'đơn hàng',
    stock_receipts: 'phiếu nhập kho',
    shipments: 'chuyến giao',
    ai: 'hệ thống AI',
    products: 'sản phẩm',
    variants: 'biến thể',
    categories: 'danh mục',
    brands: 'thương hiệu',
    images: 'hình ảnh',
    attributes: 'thuộc tính',
    promotions: 'khuyến mãi',
    coupons: 'voucher',
    'article-categories': 'danh mục bài viết',
    articles: 'bài viết',
    reviews: 'đánh giá',
    comments: 'bình luận',
    users: 'tài khoản',
    'loyalty-program': 'chương trình tích điểm',
    'loyalty-reward': 'phần thưởng đổi điểm',
    'variant-cost': 'giá vốn',
    inventory: 'tồn kho',
    reorder: 'ngưỡng nhập kho',
    serial: 'serial nhạc cụ',
    order_cases: 'hồ sơ khiếu nại / bảo hành'
};
const fields = {
    indexed: 'Vector đã đồng bộ',
    removed: 'Vector đã xóa',
    pending: 'Vector chờ đồng bộ',
    configured: 'Đã cấu hình nội dung',
    contentChanged: 'Nội dung thay đổi',
    retry_at: 'Lịch giao lại',
    retry_approved: 'Đã duyệt giao lại',
    linked: 'Đã liên kết',
    attributeId: 'Mã thuộc tính',
    attributeValue: 'Giá trị thuộc tính',
    hasReply: 'Có phản hồi',
    replyLength: 'Độ dài phản hồi',
    orderCode: 'Mã đơn',
    receiptCode: 'Mã phiếu',
    orderId: 'Mã đơn',
    trackingCode: 'Mã vận chuyển',
    assignedStaffId: 'Nhân viên được phân công',
    failureReason: 'Lý do giao thất bại',
    nextRetryAt: 'Lịch hẹn giao lại',
    name: 'Tên',
    sku: 'SKU',
    skuCode: 'SKU',
    price: 'Giá bán',
    basePrice: 'Giá bán',
    unitCost: 'Giá vốn',
    stockQuantity: 'Tồn khả dụng',
    isActive: 'Trạng thái hoạt động',
    role: 'Vai trò',
    isVisible: 'Hiển thị',
    visible: 'Hiển thị',
    discountValue: 'Mức giảm',
    discountType: 'Loại giảm giá',
    startAt: 'Ngày bắt đầu',
    endAt: 'Ngày kết thúc',
    status: 'Trạng thái',
    cancelState: 'Trạng thái đề nghị hủy',
    reorderMin: 'Ngưỡng nhập kho',
    reorder_min: 'Ngưỡng nhập kho',
    categoryId: 'Mã danh mục',
    brandId: 'Mã thương hiệu',
    promotionId: 'Mã khuyến mãi',
    quantity: 'Số lượng',
    reason: 'Lý do / ghi chú',
    decision: 'Phương án',
    refundAmount: 'Số tiền hoàn',
    kind: 'Loại nghiệp vụ',
    serial: 'Serial',
    action: 'Thao tác'
};
const values = {
    REQUESTED: 'Đã gửi yêu cầu',
    WAITING: 'Chờ giao',
    WAITING_REDELIVERY: 'Chờ giao lại',
    FAILED: 'Thất bại',
    ADMIN: 'Quản trị viên',
    STAFF_LEADER: 'Trưởng nhóm bán hàng',
    STAFF: 'Nhân viên bán hàng',
    CUSTOMER: 'Khách hàng',
    SUBMITTED: 'Chờ tiếp nhận',
    RECEIVED: 'Đã tiếp nhận',
    INSPECTED: 'Đã kiểm tra',
    DECIDED: 'Đã quyết định',
    CLOSED: 'Hoàn tất',
    CANCEL_REQUEST: 'Chờ xác nhận hủy',
    CANCEL_APPROVED: 'Đã xác nhận hủy',
    CANCEL_REJECTED: 'Không đồng ý hủy',
    REFUND: 'Hoàn tiền',
    EXCHANGE: 'Đổi hàng',
    REJECT: 'Từ chối',
    REPAIR: 'Sửa chữa bảo hành',
    ADJUST_IN: 'Điều chỉnh tăng',
    ADJUST_OUT: 'Điều chỉnh giảm',
    QUARANTINE: 'Đưa vào cách ly',
    RECOVER: 'Phục hồi hàng',
    DISPOSE: 'Tiêu hủy',
    DAMAGED_OPENING: 'Khai báo hàng hỏng đầu kỳ',
    DELETE_OR_HIDE: 'Xóa hoặc ẩn',
    PERCENT: 'Phần trăm',
    FIXED: 'Số tiền cố định',
    ACTIVE: 'Hoạt động',
    INACTIVE: 'Ngừng hoạt động',
    PENDING: 'Chờ xử lý',
    CONFIRMED: 'Đã xác nhận',
    PREPARING: 'Đang chuẩn bị',
    READY_TO_SHIP: 'Chờ giao hàng',
    SHIPPING: 'Đang giao',
    DELIVERED: 'Giao thành công',
    CANCELLED: 'Đã hủy',
    COMPLETED: 'Hoàn tất'
};
export const translate = v => values[v] ?? v;
export const parseSnapshot = value => {
    try {
        const obj = typeof value === 'string' ? JSON.parse(value) : value;
        return obj && typeof obj === 'object' && !Array.isArray(obj) ? obj : {};
    } catch {
        return {};
    }
};
const bool = x => x === true || x === 1 || x === '1' || x === 'true' ? true : x === false || x === 0 || x === '0' || x === 'false' ? false : null;
const moneyFields = new Set(['price', 'basePrice', 'unitCost', 'refundAmount']);
function format(k, v) {
    if (v === undefined || v === null || v === '') return '—';
    if (k === 'isActive' && bool(v) !== null) return bool(v) ? 'Hoạt động' : 'Ngừng hoạt động';
    if (['isVisible', 'visible'].includes(k) && bool(v) !== null) return bool(v) ? 'Đang hiển thị' : 'Đã ẩn';
    if (moneyFields.has(k) && Number.isFinite(Number(v))) return Number(v).toLocaleString('vi-VN') + ' đ';
    if (typeof v === 'boolean') return v ? 'Có' : 'Không';
    if (typeof v === 'object') return JSON.stringify(v);
    return String(translate(v));
}
const standaloneActions = new Set([
    'ORDER_STATUS',
    'ORDER_RECIPIENT',
    'STOCK_COMPLETE',
    'SHIP_CREATE',
    'SHIP_RETRY',
    'SHIP_STATUS',
    'SHIP_CANCEL',
    'AI_SYNC',
    'AI_REINDEX',
    'EDITORIAL_SAVE',
    'LINK_BRAND',
    'UNLINK_BRAND',
    'ATTRIBUTE_SAVE',
    'ATTRIBUTE_REMOVE',
    'REVIEW_REPLY'
  ]);
export function auditView(row) {
    const before = parseSnapshot(row.before_json),
        after = parseSnapshot(row.after_json),
        target = targets[row.target] || 'đối tượng quản trị';
    const changed = k => Object.hasOwn(after, k) && String(before[k]) !== String(after[k]);
    let title = (actionLabels[row.action] || 'Thao tác quản trị') + ' ' + target;
    if (standaloneActions.has(row.action)) title = actionLabels[row.action];
    if (row.target === 'order_cases') {
        const d = after.decision || before.decision;
        title = {
            ACCEPT: 'Tiếp nhận khiếu nại / bảo hành',
            INSPECT: 'Kiểm tra sản phẩm',
            DECIDE: 'Đưa ra quyết định',
            COMPLETE: 'Hoàn tất xử lý hồ sơ',
            REOPEN_DECISION: 'Mở lại quyết định',
            REQUEST_CANCEL: 'Đề nghị xác nhận hủy hồ sơ',
            APPROVE_CANCEL: 'Xác nhận hủy hồ sơ',
            REJECT_CANCEL: 'Từ chối đề nghị hủy hồ sơ',
            LEADER_REQUEST: 'Gửi yêu cầu lên Leader',
            BLOCK_COMPLAINT: 'Cấm khách khiếu nại sản phẩm',
            UNBLOCK_COMPLAINT: 'Gỡ cấm khiếu nại sản phẩm'
        }[row.action] || title;
        if (d && ['DECIDE', 'COMPLETE'].includes(row.action)) title += ': ' + translate(d);
    } else if (row.action === 'ADJUST') title = 'Điều chỉnh tồn kho' + (after.kind ? ' – ' + translate(after.kind) : ''); else if (row.target === 'variant-cost') title = 'Cập nhật giá vốn'; else if (row.target === 'reorder') title = 'Cập nhật ngưỡng nhập kho'; else if (row.target === 'serial' && row.action === 'CREATE') title = 'Gán serial nhạc cụ'; else if (row.action === 'VISIBILITY' || row.target === 'reviews' && row.action === 'UPDATE' && (changed('isVisible') || changed('visible'))) {
        const v = bool(after.isVisible ?? after.visible);
        title = v === null ? 'Cập nhật hiển thị đánh giá' : v ? 'Hiện đánh giá' : 'Ẩn đánh giá';
    } else if (row.action === 'DELETE_OR_HIDE') title = (['products', 'variants', 'categories', 'brands', 'reviews', 'comments'].includes(row.target) ? 'Ẩn ' : 'Xóa ') + target; else if (row.action === 'UPDATE') {
        if (row.target === 'users' && changed('isActive') && bool(after.isActive) !== null) title = bool(after.isActive) ? 'Mở khóa tài khoản' : 'Khóa tài khoản'; else if (row.target === 'users' && changed('role')) title = 'Thay đổi vai trò tài khoản'; else if (changed('price') || changed('basePrice')) title = 'Cập nhật giá sản phẩm'; else if (changed('unitCost')) title = 'Cập nhật giá vốn'; else if (changed('isActive') && bool(after.isActive) !== null) title = (bool(after.isActive) ? 'Hiện ' : 'Ẩn ') + target; else title = 'Cập nhật ' + target;
    } else if (row.action === 'CREATE') title = 'Thêm ' + target;
    // Old soft-delete records did not include the final flag; only show what the log actually contains.
    const keys = [...new Set([...Object.keys(before), ...Object.keys(after)])];
    const changes = keys.filter(k => k !== 'reason' && (row.action === 'CREATE' || changed(k))).map(k => ({
        label: fields[k] || k,
        before: format(k, before[k]),
        after: format(k, after[k])
    }));
    const name = after.name || before.name || after.sku || before.sku || after.skuCode || before.skuCode || '';
    return {
        title,
        target: target + (row.target_id != null ? ' #' + row.target_id : '') + (name ? ' · ' + name : '') + (row.order_code || after.orderCode ? ' · Đơn ' + (row.order_code || after.orderCode) : ''),
        role: translate(row.actor_role),
        reason: after.reason || row.event_note || '',
        changes
    };
}
