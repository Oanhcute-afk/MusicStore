import { validInventoryAdjustment, INVENTORY_PAGE_SIZE, INVENTORY_SEARCH_DELAY_MS } from './inventoryManagerState.mjs';
import { useEffect, useState } from 'react';
import { api, dateText, errorText } from '../api';
const names = {
  OPENING: 'Số dư đầu kỳ',
  RECEIPT: 'Nhập kho',
  HOLD_ONLINE: 'Giữ hàng thanh toán',
  ALLOCATE_COD: 'Phân bổ COD',
  ALLOCATE_ONLINE: 'Phân bổ online',
  ONLINE_PAID: 'Đã thanh toán – chuyển phân bổ',
  SHIP_OUT: 'Xuất giao hàng',
  CANCEL_RELEASE: 'Hủy đơn – trả kho',
  EXPIRED_RELEASE: 'Hết hạn giữ hàng',
  RETURN: 'Hoàn hàng',
  EXCHANGE: 'Đổi hàng',
  ADJUST_IN: 'Điều chỉnh tăng',
  ADJUST_OUT: 'Điều chỉnh giảm',
  QUARANTINE: 'Chuyển cách ly',
  RECOVER: 'Khôi phục hàng bán',
  DISPOSE: 'Loại bỏ hàng hỏng',
  DAMAGED_OPENING: 'Ghi nhận hàng hỏng cũ'
};
const fmt = n => Number(n || 0).toLocaleString('vi-VN');
export default function InventoryManager() {
  const [q, Q] = useState(''),
    [page, P] = useState(0),
    [data, D] = useState(null),
    [selected, S] = useState(null),
    [history, H] = useState(null),
    [hp, HP] = useState(0),
    [kind, K] = useState('ADJUST_IN'),
    [qty, N] = useState(''),
    [reason, R] = useState(''),
    [error, E] = useState(''),
    [busy, B] = useState(false),
    [rev, Rev] = useState(0);
  useEffect(() => {
    let live = true;
    const timer = setTimeout(() => api.get('/admin/inventory', {
      params: {
        q,
        page,
        size: INVENTORY_PAGE_SIZE
      }
    }).then(r => {
      if (live) D(r.data);
    }).catch(e => {
      if (live) E(errorText(e));
    }), INVENTORY_SEARCH_DELAY_MS);
    return () => {
      live = false;
      clearTimeout(timer);
    };
  }, [q, page, rev]);
  useEffect(() => {
    if (!selected) return;
    let live = true;
    api.get(`/admin/inventory/${selected.variantId}/history`, {
      params: {
        page: hp,
        size: INVENTORY_PAGE_SIZE
      }
    }).then(r => {
      if (live) H(r.data);
    }).catch(e => {
      if (live) E(errorText(e));
    });
    return () => {
      live = false;
    };
  }, [selected?.variantId, hp, rev]);
  async function submit(e) {
    e.preventDefault();
    if (busy || !validInventoryAdjustment(qty, reason)) return;
    B(true);
    E('');
    try {
      await api.post(`/admin/inventory/${selected.variantId}/adjust`, {
        kind,
        quantity: Number(qty),
        reason: reason.trim()
      });
      N('');
      R('');
      HP(0);
      Rev(x => x + 1);
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  const totals = data?.totals || {},
    row = data?.items?.find(x => x.variantId === selected?.variantId) || selected;
  return <section className="admin-section ms-ops">
    <div className="section-title">
      <div>
        <h2>Tổng quan kho nhạc cụ</h2>
        <p className="muted">Kho vật lý bao gồm cả biến thể ẩn; hàng cách ly được ghi nhận từ ngày triển khai.</p>
      </div>
      <button className="btn outline" onClick={() => Rev(x => x + 1)}>Làm mới</button>
    </div>
    {error && <p className="alert error">
      {error}
    </p>}
    <div className="ms-ops-grid">
      {[
        ['sellableAvailable', 'Tồn khả dụng', 'Chỉ sản phẩm đang bán'],
        ['held', 'Đang giữ thanh toán', 'Đơn online chưa trả tiền'],
        ['allocated', 'Đã phân bổ cho đơn', 'Chưa xuất khỏi kho'],
        ['damaged', 'Hàng hỏng / cách ly', 'Không bán được']
      ].map(([k, t, d]) => <article key={k} className="panel form-panel">
        <small>
          {t}
        </small>
        <h2>
          {data ? fmt(totals[k]) : '—'}
        </h2>
        <small>
          {d}
        </small>
      </article>)}
    </div>
    <p className="muted small">Tồn tự do vật lý: {fmt(totals.available)} · Trong đó hàng đang ẩn: {fmt(Number(totals.available || 0) - Number(totals.sellableAvailable || 0))}. Bảng theo biến thể hiển thị tồn vật lý tự do.</p>
    <input
      className="admin-search"
      placeholder="Tìm tên nhạc cụ hoặc SKU"
      value={q}
      onChange={e => {
        Q(e.target.value);
        P(0);
      }}
    />
    <div className="panel table-scroll">
      <table>
        <thead>
          <tr>
            <th>Nhạc cụ / SKU</th>
            <th>Khả dụng</th>
            <th>Giữ chỗ</th>
            <th>Phân bổ</th>
            <th>Cách ly</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {data?.items?.map(x => <tr key={x.variantId}>
            <td>
              <strong>
                {x.productName}
              </strong>
              <br />
              <small>{x.sku} · {x.variantName}{!x.active ? ' · Ẩn' : ''}</small>
            </td>
            <td>
              {fmt(x.available)}
            </td>
            <td>
              {fmt(x.held)}
            </td>
            <td>
              {fmt(x.allocated)}
            </td>
            <td>
              {fmt(x.damaged)}
            </td>
            <td>
              <button
                className="btn outline small"
                onClick={() => {
                  S(x);
                  H(null);
                  HP(0);
                  N('');
                  R('');
                }}
              >Lịch sử / Điều chỉnh</button>
            </td>
          </tr>)}
        </tbody>
      </table>
      {data?.items?.length === 0 && <p>Không có biến thể phù hợp.</p>}
    </div>
    <div className="table-actions">
      <button className="btn outline small" disabled={!page} onClick={() => P(x => x - 1)}>Trước</button>
      <span>Trang {page + 1}</span>
      <button
        className="btn outline small"
        disabled={(page + 1) * INVENTORY_PAGE_SIZE >= Number(totals.total || 0)}
        onClick={() => P(x => x + 1)}
      >Sau</button>
    </div>
    {selected && <div className="panel form-panel">
      <div className="section-title">
        <h3>Lịch sử tồn kho – {selected.productName}</h3>
        <button className="btn outline small" onClick={() => S(null)}>Đóng</button>
      </div>
      <p>{selected.sku} · Số dư đầu: {history ? fmt(history.opening) : '—'} · Thay đổi ròng: {history ? fmt(history.totals.net) : '—'} · Tồn hiện tại: {fmt(row?.available)}</p>
      <form className="ms-ops-adjust" onSubmit={submit}>
        <label>Loại điều chỉnh<select value={kind} onChange={e => K(e.target.value)}>
          {['ADJUST_IN', 'ADJUST_OUT', 'QUARANTINE', 'RECOVER', 'DISPOSE', 'DAMAGED_OPENING'].map(k => <option key={k} value={k}>
            {names[k]}
          </option>)}
        </select></label>
        <label>Số lượng<input
          type="number"
          min="1"
          max="100000"
          required
          value={qty}
          onChange={e => N(e.target.value)}
        /></label>
        <label>Lý do<input
          required
          minLength="5"
          maxLength="500"
          value={reason}
          onChange={e => R(e.target.value)}
          placeholder="Ít nhất 5 ký tự"
        /></label>
        <button className="btn primary" disabled={busy || !qty || reason.trim().length < 5}>Lưu điều chỉnh</button>
      </form>
      <div className="table-scroll">
        <table>
          <thead>
            <tr>
              <th>Thời gian</th>
              <th>Nghiệp vụ</th>
              <th>Thay đổi</th>
              <th>Tồn sau</th>
              <th>Cách ly ±</th>
              <th>Tham chiếu / lý do</th>
            </tr>
          </thead>
          <tbody>
            {history?.items.map(m => <tr key={m.id}>
              <td>
                {dateText(m.created_at)}
              </td>
              <td>
                {names[m.kind] || m.kind}
              </td>
              <td>
                {m.available_after - m.available_before > 0 ? '+' : ''}
                {m.available_after - m.available_before}
              </td>
              <td>
                {fmt(m.available_after)}
              </td>
              <td>
                {m.damaged_delta}
              </td>
              <td>{m.reference_id ? `#${m.reference_id} · ` : ''}{m.reason} <small>
                {m.actor_name || 'Hệ thống'}
              </small></td>
            </tr>)}
          </tbody>
        </table>
      </div>
      <div className="table-actions">
        <button className="btn outline small" disabled={!hp} onClick={() => HP(x => x - 1)}>Trước</button>
        <span>Trang {hp + 1}</span>
        <button
          className="btn outline small"
          disabled={(hp + 1) * INVENTORY_PAGE_SIZE >= Number(history?.totals?.total || 0)}
          onClick={() => HP(x => x + 1)}
        >Sau</button>
      </div>
    </div>}
  </section>;
}
