import { CaseDocument } from "./Operations";
import { useManagementPage, ManagementPaging } from './ManagementPaging';
import {
  isLeaderRole,
  isPendingCancelRequest,
  getCaseNextAction,
  canStaffEscalateToLeader,
  canAdminManageComplaintBlock,
  canLeaderReviewCancel,
  latestCancelRequestEvent
} from './orderCasesState.mjs';
import { useEffect, useState, useRef } from 'react';
import { api, errorText, dateText, money } from '../api';
import { useAuth } from '../context/AuthContext';
import { ChevronRight, FileImage, MessageCircle } from 'lucide-react';
const labels = {
  SUBMITTED: 'Mới gửi',
  RECEIVED: 'Đã tiếp nhận',
  INSPECTED: 'Đã kiểm tra',
  DECIDED: 'Đã quyết định',
  CLOSED: 'Hoàn tất',
  CANCEL_REQUEST: 'Đề nghị xác nhận hủy',
  CANCEL_APPROVED: 'Leader xác nhận hủy',
  CANCEL_REJECTED: 'Leader từ chối hủy',
  LEADER_REQUEST: 'Yêu cầu gửi Leader',
  BLOCK_ITEM: 'Admin cấm khiếu nại sản phẩm',
  UNBLOCK_ITEM: 'Admin gỡ cấm khiếu nại sản phẩm',
  COMPLAINT: 'Khiếu nại / đổi trả',
  WARRANTY: 'Bảo hành',
  REFUND: 'Hoàn tiền sản phẩm (mô phỏng)',
  EXCHANGE: 'Đổi hàng cùng SKU',
  REJECT: 'Từ chối có lý do',
  REPAIR: 'Sửa chữa / bảo hành',
  MESSAGE: 'Thông tin bổ sung'
};
const label = s => labels[s] || s;
const validPhoto = f => f.size <= 1048576 && ['image/jpeg', 'image/png'].includes(f.type);
function CaseImage({
  id,
  imageId
}) {
  const [src, setSrc] = useState(''),
    [error, setError] = useState('');
  useEffect(() => {
    let url = null;
    const ac = new AbortController();
    setSrc('');
    setError('');
    api.get(`/cases/${id}/image`, {
      params: imageId ? {
        imageId
      } : {},
      responseType: 'blob',
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) {
        url = URL.createObjectURL(r.data);
        setSrc(url);
      }
    }).catch(() => {
      if (!ac.signal.aborted) setError('Không tải được ảnh');
    });
    return () => {
      ac.abort();
      if (url) URL.revokeObjectURL(url);
    };
  }, [id, imageId]);
  return src ? <a href={src} target="_blank" rel="noreferrer">
    <img className="ms-case-photo" src={src} alt="Ảnh minh chứng (mở ảnh lớn)" />
  </a> : <small>
    {error || 'Đang tải ảnh…'}
  </small>;
}
function CaseDetail({
  detail,
  onUpdate
}) {
  const [note, setNote] = useState(''),
    [busy, setBusy] = useState(false),
    [error, setError] = useState('');
  const c = detail.case;
  async function send(e) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      onUpdate((await api.post(`/cases/${c.id}/messages`, {
        note: note.trim()
      })).data);
      setNote('');
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  return <div className="ms-case-detail ms-case-detail-v2">
    <CaseDocument c={c} />
    {c.serial_code && <p>Serial: {c.serial_code}</p>}
    <header>
      <h3>Hồ sơ #{c.id} · {label(c.kind)}</h3>
      <span className="status">
        {isPendingCancelRequest(c) ? 'Chờ xác nhận hủy' : label(c.status)}
      </span>
    </header>
    <p><strong>Sản phẩm:</strong> {c.product_name || 'Hồ sơ cũ chưa phân loại'}{c.requested_quantity ? ` × ${c.requested_quantity}` : ''}</p>
    <p><strong>Nội dung:</strong> {c.reason}</p>
    <div className="ms-case-photos">{c.has_image && <CaseImage id={c.id} />} {(detail.imageIds || []).map(i => <CaseImage key={i} id={c.id} imageId={i} />)}</div>
    {c.inspection && <p><strong>Kiểm tra:</strong> {c.inspection}</p>}
    {c.decision && <p><strong>Phương án:</strong> {label(c.decision)} — {c.decision_note}</p>}
    {c.completion_note && <p><strong>Kết quả:</strong> {c.completion_note}</p>}
    {Number(c.refund_amount) > 0 && <p className="alert">Hoàn tiền mô phỏng: <b>
      {money(c.refund_amount)}
    </b></p>}
    <h4>Lịch sử xử lý & trao đổi</h4>
    <ol className="ms-case-timeline">
      {detail.events.map((e, i) => <li key={i}>
        <strong>
          {label(e.status)}
        </strong>
        <small>{e.actor_name || 'Hệ thống'}{e.actor_role ? ` · ${e.actor_role}` : ''} · {dateText(e.created_at)}</small>
        <p>
          {e.note}
        </p>
      </li>)}
    </ol>
    {c.status !== 'CLOSED' && <form className="ms-case-message" onSubmit={send}>
      <label><MessageCircle size={16} /> Bổ sung thông tin<textarea
        value={note}
        onChange={e => setNote(e.target.value)}
        minLength={5}
        maxLength={480}
        rows={2}
        placeholder="Nhập thêm thông tin (ít nhất 5 ký tự)…"
        required
      /></label>
      {error && <p role="alert" className="alert error">
        {error}
      </p>}
      <button type="submit" className="btn outline small" disabled={busy || note.trim().length < 5}>
        {busy ? 'Đang gửi…' : 'Gửi thông tin'}
      </button>
    </form>}
  </div>;
}
function warrantyEnd(order, item) {
  if (!order.completedAt || !item.warrantyMonths) return null;
  const date = new Date(order.completedAt);
  const day = date.getDate();
  date.setDate(1);
  date.setMonth(date.getMonth() + Number(item.warrantyMonths));
  const last = new Date(date.getFullYear(), date.getMonth() + 1, 0).getDate();
  date.setDate(Math.min(day, last));
  return date;
}
export function CustomerCases({
  order,
  items,
  deadline,
  serverNow,
  onChanged
}) {
  const [rows, setRows] = useState([]),
    [blockedItems, setBlockedItems] = useState([]),
    [detail, setDetail] = useState(null),
    [reason, setReason] = useState(''),
    [item, setItem] = useState(''),
    [qty, setQty] = useState(1),
    [images, setImages] = useState([]),
    [busy, setBusy] = useState(false),
    [error, setError] = useState(''),
    [notice, setNotice] = useState(''),
    [loaded, setLoaded] = useState(false),
    [expanded, setExpanded] = useState(false);
  useEffect(() => {
    if (!notice) return;
    const t = setTimeout(() => setNotice(''), 10000);
    return () => clearTimeout(t);
  }, [notice]);
  const fileRef = useRef(null),
    lock = useRef(false);
  async function load() {
    try {
      const [casesRes, blockedRes] = await Promise.all([
        api.get(`/orders/${order.id}/cases`),
        api.get(`/orders/${order.id}/cases/blocked-items`).catch(() => ({ data: [] }))
      ]);
      setRows(casesRes.data || []);
      setBlockedItems(blockedRes.data || []);
      setLoaded(true);
    } catch (e) {
      setError(errorText(e));
    }
  }
  useEffect(() => {
    setRows([]);
    setBlockedItems([]);
    setDetail(null);
    setItem('');
    setQty(1);
    setImages([]);
    setReason('');
    setNotice('');
    setLoaded(false);
    load();
  }, [order.id]);
  const kind = order.finalizedAt ? 'WARRANTY' : 'COMPLAINT';
  const eligible = order.status === 'DELIVERED' && (order.finalizedAt || deadline && serverNow < deadline);
  const blockedIds = new Set(blockedItems.map(b => Number(b.order_item_id)));
  const choices = items.filter(x => Number(x.quantity) > Number(x.refundedQuantity || 0) && !blockedIds.has(Number(x.id)) && (kind !== 'WARRANTY' || !x.warrantyMonths || warrantyEnd(order, x)?.getTime() > serverNow));
  const picked = choices.find(x => String(x.id) === item);
  const [serials, setSerials] = useState([]),
    [serial, setSerial] = useState(''),
    [serialReady, setSerialReady] = useState(false);
  useEffect(() => {
    setSerials([]);
    setSerial('');
    setSerialReady(false);
    if (!item) return;
    let live = true;
    api.get(`/warranties/${item}/serials`).then(r => {
      if (live) {
        setSerials(r.data);
        setSerialReady(true);
        if (r.data.length) setQty(1);
      }
    }).catch(e => {
      if (live) setError(errorText(e));
    });
    return () => {
      live = false;
    };
  }, [item]);
  const max = picked ? picked.quantity - Number(picked.refundedQuantity || 0) : 0;
  async function send(e) {
    e.preventDefault();
    if (lock.current || !picked || !serialReady || serials.length && !serial || qty < 1 || qty > max) return;
    lock.current = true;
    setBusy(true);
    setError('');
    try {
      const form = new FormData();
      form.append('kind', kind);
      form.append('reason', reason.trim());
      form.append('itemId', item);
      form.append('quantity', qty);
      if (serial) form.append('serialId', serial);
      images.forEach(f => form.append('image', f));
      const r = await api.post(`/orders/${order.id}/cases`, form);
      setDetail(r.data);
      setNotice(r.data?.submissionNotice || 'Cảm ơn bạn đã gửi khiếu nại, chúng tôi sẽ xem xét, vui lòng không gửi nhiều lần');
      setReason('');
      setItem('');
      setQty(1);
      setImages([]);
      setExpanded(false);
      await load();
      await onChanged?.();
    } catch (e) {
      setError(errorText(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  async function show(id) {
    try {
      setError('');
      setDetail((await api.get(`/cases/${id}`)).data);
    } catch (e) {
      setError(errorText(e));
    }
  }
  return <section className="ms-cases-box ms-cases-v2">
    <div className="section-title">
      <h3>Khiếu nại, đổi trả & bảo hành</h3>
      <button
        type="button"
        className="btn outline small"
        onClick={async () => {
          await load();
          if (detail) await show(detail.case.id);
          await onChanged?.();
        }}
      >Làm mới</button>
    </div>
    <p className="muted small">Mỗi hồ sơ xử lý một sản phẩm và số lượng cụ thể. Khiếu nại trong 7 ngày kể từ giao hàng, trước khi xác nhận hoàn tất; bảo hành theo thời hạn đã lưu lúc mua.</p>
    {error && <p className="alert error" role="alert">
      {error}
    </p>}
    {notice && <p className="alert" role="status">
      {notice}
    </p>}
    {blockedItems.length > 0 && blockedItems.map(b => {
      const blockedLine = items.find(x => Number(x.id) === Number(b.order_item_id));
      return <p key={b.order_item_id} className="alert error">
        Quản trị viên đã khóa quyền gửi thêm khiếu nại cho sản phẩm <b>{blockedLine?.productName || `#${b.order_item_id}`}</b>: {b.reason}
      </p>;
    })}
    {order.finalizedAt && order.status === 'DELIVERED' && <div className="ms-warranty-list">
      {items.map(x => <div key={x.id}>
        <strong>
          {x.productName}
        </strong>
        <small>
          {x.quantity <= Number(x.refundedQuantity || 0) ? 'Đã hoàn tiền toàn bộ' : warrantyEnd(order, x) ? `Từ ${dateText(order.completedAt)} đến ${dateText(warrantyEnd(order, x))}` : 'Chưa xác nhận thời hạn; có thể gửi yêu cầu để nhân viên đối chiếu chứng từ'}
        </small>
      </div>)}
    </div>}
    {rows.map(c => <button
      type="button"
      className="ms-case-row"
      key={c.id}
      onClick={() => show(c.id)}
    >
      <span>
        <strong>#{c.id} · {label(c.kind)}</strong>
        <small>
          {c.product_name || 'Hồ sơ cũ'}
          {c.requested_quantity ? ` × ${c.requested_quantity}` : ''}
        </small>
        <small>
          {dateText(c.created_at)}
        </small>
      </span>
      <span className="status">
        {label(c.status)}
      </span>
      <ChevronRight size={16} />
    </button>)}
    {detail && <CaseDetail key={detail.case.id} detail={detail} onUpdate={setDetail} />}
    {loaded && eligible && choices.length > 0 && <>
      <button className="btn outline" type="button" onClick={() => setExpanded(x => !x)}>
        {expanded ? 'Đóng biểu mẫu' : kind === 'WARRANTY' ? '+ Yêu cầu bảo hành' : '+ Gửi khiếu nại / đổi trả'}
      </button>
      {expanded && <form className="ms-case-form ms-case-form-v2" onSubmit={send}>
        <h4>
          {kind === 'WARRANTY' ? 'Yêu cầu bảo hành' : 'Gửi khiếu nại theo sản phẩm'}
        </h4>
        <label>Chọn sản phẩm cần xử lý<select
          required
          value={item}
          onChange={e => {
            setItem(e.target.value);
            setQty(1);
          }}
        >
          <option value="">Chọn sản phẩm</option>
          {choices.map(x => <option key={x.id} value={x.id}>{x.productName} (còn {x.quantity - Number(x.refundedQuantity || 0)})</option>)}
        </select></label>
        {serials.length > 0 && <label>Serial nhạc cụ<select
          required
          value={serial}
          onChange={e => {
            setSerial(e.target.value);
            setQty(1);
          }}
        >
          <option value="">Chọn serial</option>
          {serials.map(x => <option key={x.id} value={x.id}>
            {x.serial_code}
          </option>)}
        </select></label>}
        <label>Số lượng cần xử lý<input
          type="number"
          required
          min={1}
          max={Math.max(1, max)}
          disabled={!picked || serials.length > 0}
          value={qty}
          onChange={e => setQty(Number(e.target.value))}
        /></label>
        <label>Nội dung (5–480 ký tự)<textarea
          value={reason}
          onChange={e => setReason(e.target.value)}
          minLength={5}
          maxLength={480}
          rows={4}
          required
          placeholder="Mô tả vấn đề và phương án mong muốn…"
        /></label>
        <label className="ms-case-upload"><FileImage size={20} /> Chọn ảnh minh chứng (không bắt buộc)<input
          ref={fileRef}
          type="file"
          multiple
          accept="image/jpeg,image/png"
          onChange={e => {
            const selected = Array.from(e.target.files || []);
            if (selected.length > 3 || selected.some(f => !validPhoto(f))) {
              setError('Chọn tối đa 3 ảnh JPG/PNG, mỗi ảnh tối đa 1 MB');
              e.target.value = '';
              setImages([]);
              return;
            }
            setError('');
            setImages(selected);
          }}
        /><small>Tối đa 3 ảnh, mỗi ảnh 1 MB.</small></label>
        {images.map((f, i) => <small key={i}>{f.name} <button
          type="button"
          className="text-link"
          onClick={() => {
            setImages(old => old.filter((_, j) => j !== i));
            if (fileRef.current) fileRef.current.value = '';
          }}
        >Bỏ ảnh</button></small>)}
        <button
          type="submit"
          className="btn primary"
          disabled={busy || !picked || !serialReady || serials.length > 0 && !serial || qty < 1 || qty > max || reason.trim().length < 5}
        >
          {busy ? 'Đang gửi…' : 'Gửi yêu cầu'}
        </button>
      </form>}
    </>}
    {loaded && eligible && !choices.length && <p className="muted small">Không có sản phẩm đủ điều kiện mở hồ sơ mới; bạn có thể xem hồ sơ đã gửi hoặc liên hệ hỗ trợ.</p>}
  </section>;
}
export function StaffCases({
  initialId,
  initialQuery = ""
} = {}) {
  const {
    user
  } = useAuth(),
    leader = isLeaderRole(user?.role);
  const [rows, setRows] = useState([]),
    [detail, setDetail] = useState(null),
    [filter, setFilter] = useState('OPEN'),
    [keyword, setKeyword] = useState(initialQuery),
    [note, setNote] = useState(''),
    [cancelNote, setCancelNote] = useState(''),
    [escalateNote, setEscalateNote] = useState(''),
    [blockReason, setBlockReason] = useState(''),
    [decision, setDecision] = useState(''),
    [itemId, setItemId] = useState(''),
    [qty, setQty] = useState(1),
    [verifiedMonths, setVerifiedMonths] = useState(''),
    [sellable, setSellable] = useState(false),
    [done, setDone] = useState(false),
    [busy, setBusy] = useState(false),
    [error, setError] = useState(''),
    [staffNotice, setStaffNotice] = useState('');
  useEffect(() => {
    if (!staffNotice) return;
    const t = setTimeout(() => setStaffNotice(''), 10000);
    return () => clearTimeout(t);
  }, [staffNotice]);
  const lock = useRef(false);
  const paging = useManagementPage('/staff/cases/page', {
    q: keyword,
    status: filter
  });
  const load = paging.reload;
  function reset() {
    setNote('');
    setCancelNote('');
    setEscalateNote('');
    setBlockReason('');
    setDecision('');
    setItemId('');
    setQty(1);
    setVerifiedMonths('');
    setSellable(false);
    setDone(false);
    setStaffNotice('');
  }
  async function select(id) {
    setError('');
    setDetail(null);
    reset();
    try {
      setDetail((await api.get(`/cases/${id}`)).data);
    } catch (e) {
      setError(errorText(e));
    }
  }
  useEffect(() => {
    if (initialId) select(initialId);
  }, [initialId]);
  const c = detail?.case;
  const legacy = c && (!c.order_item_id || !c.requested_quantity);
  const action = getCaseNextAction(c, user?.role);
  const pendingCancel = isPendingCancelRequest(c);
  const staffCanEscalate = canStaffEscalateToLeader(c, user?.role);
  const adminCanManageBlock = canAdminManageComplaintBlock(c, user?.role);
  const leaderCanReviewCancel = canLeaderReviewCancel(c, user?.role);
  const cancelReqEvent = pendingCancel ? latestCancelRequestEvent(detail?.events) : null;
  const selected = detail?.items?.find(x => String(x.id) === itemId || Number(x.id) === Number(c?.order_item_id));
  const max = selected ? selected.quantity - Number(selected.refundedQuantity || 0) : 0;
  async function submitCancelAction(cancelAction) {
    if (!c || lock.current || cancelNote.trim().length < 5) return;
    const promptText = cancelAction === 'APPROVE_CANCEL'
      ? 'Xác nhận hủy / từ chối yêu cầu này và đóng hồ sơ?'
      : 'Không đồng ý hủy và tiếp tục xử lý hồ sơ này?';
    if (!confirm(promptText)) return;
    lock.current = true;
    setBusy(true);
    setError('');
    try {
      const r = await api.post(`/staff/cases/${c.id}/action`, {
        action: cancelAction,
        note: cancelNote.trim(),
        decision: null,
        itemId: null,
        quantity: null,
        verifiedWarrantyMonths: null,
        sellable: false,
        physicalDone: false
      });
      setDetail(r.data);
      reset();
      await load();
      window.dispatchEvent(new Event('musicstore:dashboard-refresh'));
    } catch (e) {
      setError(errorText(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  async function submitEscalate(e) {
    e.preventDefault();
    if (!c || lock.current || escalateNote.trim().length < 5) return;
    lock.current = true;
    setBusy(true);
    setError('');
    setStaffNotice('');
    try {
      const r = await api.post(`/staff/cases/${c.id}/action`, {
        action: 'LEADER_REQUEST',
        note: escalateNote.trim(),
        decision: null,
        itemId: null,
        quantity: null,
        verifiedWarrantyMonths: null,
        sellable: false,
        physicalDone: false
      });
      setDetail(r.data);
      setEscalateNote('');
      setStaffNotice('Đã gửi yêu cầu lên Staff Leader / Admin.');
      window.dispatchEvent(new Event('musicstore:dashboard-refresh'));
    } catch (e) {
      setError(errorText(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  async function submitBlock(block) {
    if (!c || lock.current || blockReason.trim().length < 5) return;
    const msg = block
      ? 'Xác nhận cấm khách hàng gửi thêm khiếu nại cho sản phẩm này?'
      : 'Xác nhận gỡ cấm để khách hàng có thể gửi khiếu nại lại cho sản phẩm này?';
    if (!confirm(msg)) return;
    lock.current = true;
    setBusy(true);
    setError('');
    setStaffNotice('');
    try {
      const r = await api.post(`/staff/cases/${c.id}/${block ? 'block-customer' : 'unblock-customer'}`, {
        reason: blockReason.trim()
      });
      setDetail(r.data);
      setBlockReason('');
      setStaffNotice(block ? 'Đã cấm khách hàng khiếu nại sản phẩm này.' : 'Đã gỡ cấm khiếu nại sản phẩm này.');
    } catch (e) {
      setError(errorText(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  async function submit(e) {
    e.preventDefault();
    if (!action || lock.current) return;
    if (action === 'COMPLETE' && !confirm('Xác nhận thực hiện phương án đã chọn? Tồn kho và số tiền hoàn có thể thay đổi.')) return;
    lock.current = true;
    setBusy(true);
    setError('');
    try {
      const r = await api.post(`/staff/cases/${c.id}/action`, {
        action,
        note: note.trim(),
        decision: decision || null,
        itemId: itemId ? Number(itemId) : null,
        quantity: qty,
        verifiedWarrantyMonths: verifiedMonths ? Number(verifiedMonths) : null,
        sellable,
        physicalDone: done
      });
      setDetail(r.data);
      reset();
      await load();
      window.dispatchEvent(new Event('musicstore:dashboard-refresh'));
    } catch (e) {
      setError(errorText(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  const shown = paging.data.items;
  return <div className="ms-staff-cases">
    <div className="section-title">
      <h2>Khiếu nại & bảo hành</h2>
      <button className="btn outline small" onClick={load}>Làm mới</button>
    </div>
    {user?.role !== 'STAFF_LEADER' && (
      <p className="muted">Mỗi hồ sơ gắn với sản phẩm và số lượng; xử lý độc lập, không làm hủy toàn bộ đơn khi chỉ một món bị lỗi.</p>
    )}
    <div className="ms-case-actions">
      <input
        value={keyword}
        onChange={e => setKeyword(e.target.value)}
        placeholder="Tìm mã đơn, hồ sơ, nhạc cụ…"
      />
      <select value={filter} onChange={e => setFilter(e.target.value)}>
        <option value="OPEN">Đang xử lý</option>
        <option value="CANCEL_REQUEST">Chờ xác nhận hủy</option>
        <option value="ALL">Tất cả</option>
        {['SUBMITTED', 'RECEIVED', 'INSPECTED', 'DECIDED', 'CLOSED'].map(s => <option key={s} value={s}>
          {label(s)}
        </option>)}
      </select>
    </div>
    {error && <p className="alert error" role="alert">
      {error}
    </p>}
    {staffNotice && <p className="alert" role="status">
      {staffNotice}
    </p>}
    <div className="panel ms-case-list">
      {shown.length ? shown.map(x => <button
        type="button"
        className={'ms-case-row ' + (c?.id === x.id ? 'selected' : '')}
        key={x.id}
        onClick={() => select(x.id)}
      >
        <span>
          <strong>#{x.id} · {x.order_code}</strong>
          <small>{x.product_name || 'Hồ sơ cũ'} {x.requested_quantity ? `× ${x.requested_quantity}` : ''} · {label(x.kind)}</small>
          <small>
            {dateText(x.created_at)}
          </small>
        </span>
        <span className="status">
          {isPendingCancelRequest(x) ? 'Chờ xác nhận hủy' : label(x.status)}
        </span>
      </button>) : <p>Không có hồ sơ phù hợp.</p>}
    </div>
    <ManagementPaging paging={paging} />
    {detail && <div className="panel form-panel">
      <CaseDetail key={c.id} detail={detail} onUpdate={setDetail} />
      {Number(detail.itemCaseCount) > 1 && (
        <p className="alert">
          Khách hàng đã gửi tổng cộng <strong>{detail.itemCaseCount}</strong> hồ sơ khiếu nại / bảo hành cho sản phẩm này.
        </p>
      )}
      {detail.itemBlock && (
        <div className="alert error">
          <strong>Đã cấm khách khiếu nại sản phẩm này.</strong>
          <p>Lý do: {detail.itemBlock.reason}{detail.itemBlock.blocked_by_name ? ` · Bởi ${detail.itemBlock.blocked_by_name}` : ''}</p>
        </div>
      )}
      {leaderCanReviewCancel && (
        <div className="ms-case-form">
          <h4>Yêu cầu xác nhận hủy tiếp nhận từ nhân viên</h4>
          <p><strong>Người đề nghị:</strong> {cancelReqEvent?.actor_name || 'Nhân viên'}{cancelReqEvent?.created_at ? ` · ${dateText(cancelReqEvent.created_at)}` : ''}</p>
          <p><strong>Lý do yêu cầu hủy:</strong> {cancelReqEvent?.note || '—'}</p>
          <label>Ghi chú xác nhận / phản hồi của Leader (5–480 ký tự)<textarea
            minLength={5}
            maxLength={480}
            value={cancelNote}
            onChange={e => setCancelNote(e.target.value)}
            rows={3}
            placeholder="Nhập lý do xác nhận hủy hoặc lý do từ chối đề nghị hủy…"
            required
          /></label>
          <div className="ms-case-actions">
            <button
              type="button"
              className="btn primary"
              disabled={busy || cancelNote.trim().length < 5}
              onClick={() => submitCancelAction('APPROVE_CANCEL')}
            >
              {busy ? 'Đang xử lý…' : 'Xác nhận hủy yêu cầu'}
            </button>
            <button
              type="button"
              className="btn outline"
              disabled={busy || cancelNote.trim().length < 5}
              onClick={() => submitCancelAction('REJECT_CANCEL')}
            >
              Không đồng ý hủy (tiếp tục xử lý)
            </button>
          </div>
        </div>
      )}
      {!action && !leaderCanReviewCancel && c.status !== 'CLOSED' && (
        <p className="muted">Hồ sơ đã chuyển lên Staff Leader / Admin đưa ra phương án xử lý cuối cùng.</p>
      )}
      {action && <form className="ms-case-form" onSubmit={submit}>
        <h4>
          {{
            ACCEPT: 'Tiếp nhận khiếu nại / bảo hành',
            INSPECT: 'Kiểm tra sản phẩm & chuyển Staff Leader',
            DECIDE: 'Quyết định phương án xử lý cuối cùng',
            COMPLETE: 'Xác nhận hoàn tất & thông báo kết quả',
            REOPEN_DECISION: 'Bổ sung sản phẩm/số lượng cho hồ sơ cũ'
          }[action]}
        </h4>
        {action === 'DECIDE' && <>
          <label>Phương án<select value={decision} onChange={e => setDecision(e.target.value)} required>
            <option value="">Chọn phương án</option>
            {(c.kind === 'WARRANTY' ? ['REPAIR', 'REJECT'] : ['EXCHANGE', 'REFUND', 'REJECT']).map(d => <option key={d} value={d}>
              {label(d)}
            </option>)}
          </select></label>
          {legacy && decision && decision !== 'REJECT' && <>
            <label>Sản phẩm cần xử lý<select
              required
              disabled={Boolean(c.order_item_id)}
              value={c.order_item_id || itemId}
              onChange={e => {
                setItemId(e.target.value);
                setQty(1);
              }}
            >
              <option value="">Chọn sản phẩm</option>
              {detail.items.map(x => <option key={x.id} value={x.id}>
                {x.productName}
              </option>)}
            </select></label>
            <label>Số lượng<input
              type="number"
              min={1}
              max={Math.max(1, max)}
              required
              value={qty}
              onChange={e => setQty(Number(e.target.value))}
            /></label>
          </>}
          {c.kind === 'WARRANTY' && decision === 'REPAIR' && !Number(c.warranty_months) && <label>Thời hạn bảo hành đã đối chiếu chứng từ (tháng)<input
            type="number"
            min={1}
            max={120}
            value={verifiedMonths}
            onChange={e => setVerifiedMonths(e.target.value)}
            required
          /><small>Chỉ xác nhận nếu có chứng từ hợp lệ; không tự đặt thời hạn.</small></label>}
          {decision === 'REFUND' && <p className="alert">Chỉ hoàn tiền phần hàng lỗi theo giá lúc mua sau phân bổ voucher. Phí giao ban đầu chỉ hoàn nếu trả hết toàn bộ hàng. Không chuyển tiền thật.</p>}
        </>}
        {action === 'COMPLETE' && c.decision !== 'REJECT' && <>
          <label className="ms-check"><input type="checkbox" checked={done} onChange={e => setDone(e.target.checked)} /> Đã thực hiện {label(c.decision)} cho {c.product_name} × {c.requested_quantity}</label>
          {['EXCHANGE', 'REFUND'].includes(c.decision) && <label className="ms-check"><input type="checkbox" checked={sellable} onChange={e => setSellable(e.target.checked)} /> Số hàng trả còn bán được, cho phép nhập lại kho</label>}
        </>}
        <label>{action === 'INSPECT' ? 'Kết quả kiểm tra sản phẩm gửi Staff Leader (5–480 ký tự)' : 'Ghi chú (5–480 ký tự)'}<textarea
          minLength={5}
          maxLength={480}
          value={note}
          onChange={e => setNote(e.target.value)}
          rows={3}
          required
        /></label>
        <button
          className="btn primary"
          disabled={busy || note.trim().length < 5 || action === 'DECIDE' && (!decision || legacy && decision !== 'REJECT' && (!selected || qty < 1 || qty > max)) || action === 'COMPLETE' && c.decision !== 'REJECT' && !done}
        >
          {busy ? 'Đang xử lý…' : action === 'ACCEPT' ? 'Tiếp nhận & thông báo khách' : action === 'INSPECT' ? 'Gửi kết quả kiểm tra lên Leader' : 'Lưu và chuyển bước'}
        </button>
      </form>}
      {staffCanEscalate && (
        <form className="ms-case-form" onSubmit={submitEscalate}>
          <h4>Gửi yêu cầu lên Staff Leader / Admin</h4>
          <p className="muted small">Có thể gửi liên tục khi khách khiếu nại nhiều lần hoặc cần Leader / Admin xem xét xử lý, khóa quyền khiếu nại.</p>
          <label>Nội dung gửi Leader / Admin (5–480 ký tự)<textarea
            minLength={5}
            maxLength={480}
            value={escalateNote}
            onChange={e => setEscalateNote(e.target.value)}
            rows={2}
            placeholder="Nhập nội dung báo cáo hoặc yêu cầu gửi lên Leader / Admin…"
            required
          /></label>
          <button
            type="submit"
            className="btn outline"
            disabled={busy || escalateNote.trim().length < 5}
          >
            {busy ? 'Đang gửi…' : 'Gửi yêu cầu lên Leader'}
          </button>
        </form>
      )}
      {adminCanManageBlock && (
        <div className="ms-case-form">
          <h4>{detail.itemBlock ? 'Gỡ cấm khách khiếu nại sản phẩm này' : 'Cấm khách khiếu nại sản phẩm này (Admin)'}</h4>
          <p className="muted small">{detail.itemBlock ? 'Mở lại quyền gửi khiếu nại cho khách hàng đối với sản phẩm này.' : 'Nếu khách hàng gửi khiếu nại quá nhiều lần cho sản phẩm này, Admin có thể khóa quyền gửi thêm khiếu nại.'}</p>
          <label>Lý do {detail.itemBlock ? 'gỡ cấm' : 'cấm khiếu nại'} (5–480 ký tự)<textarea
            minLength={5}
            maxLength={480}
            value={blockReason}
            onChange={e => setBlockReason(e.target.value)}
            rows={2}
            placeholder={detail.itemBlock ? 'Nhập lý do gỡ cấm…' : 'Ví dụ: Khách gửi khiếu nại lặp lại quá nhiều lần cho cùng sản phẩm…'}
            required
          /></label>
          <button
            type="button"
            className={detail.itemBlock ? 'btn outline' : 'btn outline danger'}
            disabled={busy || blockReason.trim().length < 5}
            onClick={() => submitBlock(!detail.itemBlock)}
          >
            {busy ? 'Đang xử lý…' : detail.itemBlock ? 'Gỡ cấm khiếu nại sản phẩm này' : 'Cấm khách khiếu nại sản phẩm này'}
          </button>
        </div>
      )}
    </div>}
  </div>;
}
