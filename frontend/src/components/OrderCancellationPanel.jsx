import { useState } from 'react';
import { api, dateText, errorText, statusLabel } from '../api';
import { Notice } from './Layout';
import { confirmAction } from './Feedback';
import './support-chat-workflow.css';

const staffStates = ['PENDING', 'INFO_INVALID', 'CONFIRMED', 'PREPARING', 'READY_TO_SHIP'];
export function canStaffRequest(role, order) {
  return role === 'STAFF' && staffStates.includes(order.status);
}

export function canReviewCancellation(role, order) {
  if (order.status !== 'CANCEL_REQUESTED' || order.cancelDecision !== 'PENDING') return false;
  return order.cancelRequestOrigin === 'CUSTOMER'
    ? ['STAFF', 'STAFF_LEADER', 'ADMIN'].includes(role)
    : order.cancelRequestOrigin === 'STAFF' && ['STAFF_LEADER', 'ADMIN'].includes(role);
}

export default function OrderCancellationPanel({ order, role, onChanged }) {
  const [note, setNote] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const pending = order.status === 'CANCEL_REQUESTED';
  const request = canStaffRequest(role, order);
  const review = canReviewCancellation(role, order);
  const validReason = note.trim().length >= 5 && note.trim().length <= 500;
  if (!request && !pending && !order.cancelDecision && !order.cancelReason) return null;

  async function submit(action) {
    if (busy || (action !== 'approve' && !validReason)) return;
    if (!(await confirmAction(action === 'approve' ? 'Đồng ý hủy đơn? Tồn kho và thanh toán sẽ được xử lý theo nghiệp vụ hiện có.' : action === 'reject' ? 'Từ chối yêu cầu và tiếp tục xử lý đơn?' : 'Gửi đề nghị hủy cho trưởng nhóm hoặc Admin duyệt?'))) return;
    setBusy(true);
    setError('');
    try {
      if (action === 'request') {
        await api.post(`/staff/orders/${order.id}/cancel-request`, { reason: note.trim() });
      } else {
        await api.post(`/staff/orders/${order.id}/cancel-decision`, {
          approve: action === 'approve', note: note.trim(), requestedAt: order.cancelRequestedAt
        });
      }
      setNote('');
      await onChanged();
    } catch (err) {
      setError(errorText(err));
    } finally {
      setBusy(false);
    }
  }

  return <section className="ms-cancellation-summary">
    <h4>{pending ? 'Xét duyệt yêu cầu hủy' : request ? 'Đề nghị hủy đơn' : 'Kết quả hủy đơn'}</h4>
    {order.cancelRequestOrigin && <>
      <p><b>Nguồn yêu cầu:</b> {order.cancelRequestOrigin === 'CUSTOMER' ? 'Customer' : 'Nhân viên'}</p>
      <p><b>Người yêu cầu:</b> #{order.cancelRequestedBy} · {dateText(order.cancelRequestedAt)}</p>
      <p><b>Trạng thái trước khi yêu cầu:</b> {statusLabel(order.cancelPreviousStatus)}</p>
      <p><b>Lý do yêu cầu:</b> {order.cancelRequestReason}</p>
    </>}
    {order.cancelDecision && !pending && <p><b>Kết quả:</b> {({ APPROVED: 'Đồng ý', REJECTED: 'Từ chối', EXPIRED: 'Hết hạn thanh toán' })[order.cancelDecision] || order.cancelDecision} · {order.cancelDecisionNote} · #{order.cancelDecidedBy}</p>}
    {order.status === 'CANCELLED' && order.cancelReason && <p><b>Lý do hủy:</b> {order.cancelReason}</p>}
    {pending && !review && <p className="muted">{order.cancelDecision !== 'PENDING' ? 'Yêu cầu cũ thiếu dữ liệu, cần rà soát lịch sử.' : 'Chờ người có quyền xét duyệt.'}</p>}
    {(request || review) && <>
      <label>{request ? 'Lý do đề nghị hủy (bắt buộc)' : 'Ghi chú xét duyệt (bắt buộc khi từ chối)'}
        <textarea rows={3} maxLength={500} value={note} onChange={event => setNote(event.target.value)} placeholder="Nhập lý do từ 5 đến 500 ký tự" />
      </label>
      <Notice error={error} />
      <div className="ms-case-actions">
        {request && <button type="button" className="btn outline danger" disabled={busy || !validReason} onClick={() => submit('request')}>Gửi đề nghị hủy</button>}
        {review && <>
          <button type="button" className="btn primary" disabled={busy || (note.trim().length > 0 && !validReason)} onClick={() => submit('approve')}>Đồng ý hủy</button>
          <button type="button" className="btn outline" disabled={busy || !validReason} onClick={() => submit('reject')}>Không đồng ý</button>
        </>}
      </div>
    </>}
  </section>;
}
