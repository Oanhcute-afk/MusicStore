import { useState } from 'react';
import { api, dateText, errorText, money } from '../api';
const windows = { MORNING: '08:00–12:00', AFTERNOON: '12:00–17:00', EVENING: '17:00–20:00' };
export function dateRange(createdAt, min, max) {
  if (min == null || max == null || !createdAt) return '';
  const start = new Date(String(createdAt).slice(0, 10) + 'T12:00:00');
  if (Number.isNaN(start.getTime())) return '';
  const date = days => { const d = new Date(start); d.setDate(d.getDate() + Number(days)); return d.toLocaleDateString('vi-VN'); };
  return `${date(min)} – ${date(max)}`;
}
export function DeliveryTracking({ order, delivery }) {
  const range = dateRange(order.createdAt, order.deliveryMinDays, order.deliveryMaxDays);
  return <section className="ms-delivery-tracking">
    {range && <div className="alert"><div>Dự kiến giao tới</div><strong>{range}</strong></div>}
    <p>Phí vận chuyển: {money(order.shippingFee)}</p>
    {order.deliveryWindow && <p>Khung giờ mong muốn: {windows[order.deliveryWindow] || 'Linh hoạt'} (chưa phải cam kết)</p>}
    {delivery?.tracking_code && <p>Mã vận chuyển: {delivery.tracking_code}</p>}
    {delivery?.delay_reason && <p className="alert">Lý do chậm: {delivery.delay_reason}</p>}
    {delivery?.failure_reason && <p>Lần giao thất bại: {delivery.failure_reason}</p>}
    {delivery?.retry_at && <p><b>Lịch giao lại:</b> {dateText(delivery.retry_at)}</p>}
    {delivery?.delivered_at && <p><b>Nhân viên xác nhận giao thành công:</b> {dateText(delivery.delivered_at)}</p>}
    {order.finalizedAt && <p>Đơn đã hoàn tất: {dateText(order.finalizedAt)}</p>}
  </section>;
}
export function DelayEditor({ id, onChanged }) {
  const [reason, setReason] = useState(''), [busy, setBusy] = useState(false), [error, setError] = useState('');
  async function save() { if (busy || !reason.trim()) return; setBusy(true); setError(''); try { await api.put(`/staff/shipments/${id}/delay`, { reason }); setReason(''); await onChanged(); } catch(e) { setError(errorText(e)); } finally { setBusy(false); } }
  return <div><label>Lý do chậm giao<textarea rows={2} maxLength={400} value={reason} onChange={e => setReason(e.target.value)} /></label><button type="button" className="btn outline small" disabled={busy || !reason.trim()} onClick={save}>Gửi thông báo chậm giao</button>{error && <p className="alert error">{error}</p>}</div>;
}
