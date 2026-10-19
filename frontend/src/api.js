import axios from 'axios';
export const api = axios.create({
    baseURL: import.meta.env.VITE_API_URL || '/api',
    timeout: 15000
});
export function guestToken() {
    let token = localStorage.getItem('musicstore_guest');
    if (!token) {
        token = crypto.randomUUID();
        localStorage.setItem('musicstore_guest', token);
    }
    return token;
}
api.interceptors.request.use(config => {
    const token = localStorage.getItem('musicstore_jwt');
    if (token) config.headers.Authorization = `Bearer ${token}`;
    config.jwtSent = token || null;
    config.headers['X-Guest-Token'] = guestToken();
    config.headers['X-Analytics-Consent'] = localStorage.getItem('musicstore_personalization') === 'true' ? 'true' : 'false';
    return config;
});
// Session expired / revoked (8h expiry, force-logout, password reset): drop the dead token and tell AuthContext.
api.interceptors.response.use(response => response, error => {
    const sent = error.config?.jwtSent;
    const url = String(error.config?.url || '');
    if (error.response?.status === 401 && sent && sent === localStorage.getItem('musicstore_jwt') && !url.includes('/auth/login')) {
        localStorage.removeItem('musicstore_jwt');
        window.dispatchEvent(new Event('musicstore:session-expired'));
    }
    return Promise.reject(error);
});
export function errorText(err) {
    return err.response?.data?.error || err.response?.data?.message || err.message || 'Có lỗi xảy ra';
}
export const money = n => new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 0
}).format(Number(n || 0));
export const dateText = n => n ? new Date(n).toLocaleString('vi-VN') : '—';
export const statusLabel = s => ({
    PENDING: 'Chờ xử lý',
    CONFIRMED: 'Đã xác nhận',
    PREPARING: 'Đang chuẩn bị',
    READY_TO_SHIP: 'Chờ giao hàng',
    SHIPPING: 'Đang giao',
    DELIVERED: 'Đã giao',
    DELIVERY_FAILED: 'Giao thất bại',
    WAITING_REDELIVERY: 'Chờ giao lại',
    CANCELLED: 'Đã hủy',
    INFO_INVALID: 'Thông tin không hợp lệ',
    CANCEL_REQUESTED: 'Chờ xử lý yêu cầu hủy',
    REFUND_PENDING: 'Chờ hoàn tiền (mô phỏng)',
    REFUNDED: 'Đã hoàn tiền (mô phỏng)',
    REFUNDED_ALL: 'Đã hoàn tiền',
    REFUNDED_PART: 'Hoàn tiền một phần',
    EXPIRED: 'Hết hạn thanh toán',
    PAID: 'Đã thanh toán',
    DRAFT: 'Bản nháp',
    COMPLETED: 'Hoàn tất'
})[s] || s;
export function orderDisplay(o) {
    if (!o) return '';
    const refund = Number(o.refundedAmount || 0);
    if (o.status === 'CANCELLED') {
        if (o.completedAt && refund > 0) return 'Đã hoàn tiền';
        if (/quá 10 phút/i.test(o.cancelReason || '')) return 'Hết hạn thanh toán';
        if (/hủy do giao thất bại/i.test(o.cancelReason || '')) return 'Đã hủy do giao thất bại';
        return 'Đã hủy';
    }
    if (refund > 0) return 'Hoàn tiền một phần';
    return o.status === 'DELIVERED' ? o.finalizedAt ? 'Hoàn tất' : 'Giao thành công – chờ xác nhận' : statusLabel(o.status);
}
export async function streamChat(body, signal, onEvent) {
    const headers = {
        'Content-Type': 'application/json',
        'Accept': 'text/event-stream',
        'X-Guest-Token': guestToken(),
        'X-Analytics-Consent': localStorage.getItem('musicstore_personalization') === 'true' ? 'true' : 'false'
    };
    const token = localStorage.getItem('musicstore_jwt');
    if (token) headers.Authorization = `Bearer ${token}`;
    const response = await fetch(`${api.defaults.baseURL.replace(/\/$/, '')}/ai/chat/stream`, {
        method: 'POST',
        headers,
        body: JSON.stringify(body),
        signal
    });
    if (!response.ok) throw new Error(`Không thể kết nối AI (${response.status})`);
    if (!response.body) throw new Error('Không có luồng phản hồi');
    const reader = response.body.getReader(),
        decoder = new TextDecoder();
    let buffer = '',
        result = null;
    try {
        while (true) {
            const {
                done,
                value
            } = await reader.read();
            buffer += decoder.decode(value || new Uint8Array(), {
                stream: !done
            });
            buffer = buffer.replace(/\r\n/g, '\n');
            let i;
            while ((i = buffer.indexOf('\n\n')) >= 0) {
                const block = buffer.slice(0, i);
                buffer = buffer.slice(i + 2);
                const type = block.split('\n').find(x => x.startsWith('event:'))?.slice(6).trim();
                const raw = block.split('\n').filter(x => x.startsWith('data:')).map(x => x.slice(5).trimStart()).join('\n');
                if (!raw) continue;
                let data;
                try {
                    data = JSON.parse(raw);
                } catch {
                    data = raw;
                }
                if (type === 'failure') throw new Error(data.message || 'AI gặp lỗi');
                if (type === 'result') result = data; else onEvent(type, data);
            }
            if (done) break;
        }
        if (!result) throw new Error('Luồng phản hồi bị gián đoạn');
        return result;
    } finally {
        reader.cancel().catch(() => { });
        reader.releaseLock();
    }
}
