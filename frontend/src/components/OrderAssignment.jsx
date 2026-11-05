import { useEffect, useState } from 'react';
import { api, dateText, errorText } from '../api';
const assignable = new Set(['PENDING', 'CONFIRMED', 'PREPARING', 'INFO_INVALID', 'CANCEL_REQUESTED', 'READY_TO_SHIP']);
export function canProcess(order, user) {
  return user?.role !== 'STAFF' || !order.processingStaffId || Number(order.processingStaffId) === Number(user.id);
}
export function OrderAssignment({ order, user, staff, onChanged }) {
  const [target, setTarget] = useState('');
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const supervisor = ['ADMIN', 'STAFF_LEADER'].includes(user?.role);
  const owner = staff.find(s => Number(s.id) === Number(order.processingStaffId));
  useEffect(() => { setTarget(String(order.processingStaffId || '')); }, [order.processingStaffId]);
  async function assign(id, note) {
    if (busy) return;
    setBusy(true); setError('');
    try {
      await api.put(`/staff/orders/${order.id}/assignment`, { staffId: id, expectedStaffId: order.processingStaffId ?? null, reason: note });
      setReason(''); await onChanged();
    } catch (e) { setError(errorText(e)); } finally { setBusy(false); }
  }
  return <div className="ms-assignment">
    <strong>{order.processingStaffId ? owner?.fullName || `Nhân viên #${order.processingStaffId}` : 'Chưa phân công'}</strong>
    {assignable.has(order.status) && !supervisor && !order.processingStaffId && <button type="button" className="btn outline small" disabled={busy} onClick={() => assign(user.id, 'Nhân viên tiếp nhận')}>Tiếp nhận</button>}
    {assignable.has(order.status) && supervisor && <><select aria-label="Nhân viên phụ trách" value={target} onChange={e => setTarget(e.target.value)}><option value="">Chưa phân công</option>{staff.map(s => <option key={s.id} value={s.id}>{s.fullName}</option>)}</select><input value={reason} maxLength={400} placeholder="Lý do phân công" onChange={e => setReason(e.target.value)} /><button type="button" className="btn outline small" disabled={busy || !reason.trim() || String(order.processingStaffId || '') === target} onClick={() => assign(target ? Number(target) : null, reason)}>Lưu phân công</button></>}
    {error && <p role="alert" className="alert error">{error}</p>}
  </div>;
}
export function AssignmentHistory({ id, owner }) {
  const [rows, setRows] = useState(null), [error, setError] = useState('');
  useEffect(() => { let live = true; api.get(`/staff/orders/${id}/assignments`).then(r => { if(live) setRows(r.data); }).catch(e => { if(live) setError(errorText(e)); }); return () => { live = false; }; }, [id, owner]);
  return <section><h4>Lịch sử phân công</h4>{error && <p className="alert error">{error}</p>}{rows?.length ? rows.map(r => <p key={r.id}>{dateText(r.created_at)} · {r.previous_name || 'Chưa phân công'} → {r.staff_name || 'Chưa phân công'} · {r.actor_name}: {r.reason}</p>) : <p className="muted">{rows ? 'Chưa có lịch sử phân công.' : 'Đang tải…'}</p>}</section>;
}
