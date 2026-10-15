import AuditRows from './AuditRows';
import { actionLabels } from '../auditFormat.mjs';
import { downloadPdf } from '../pdfDownload.mjs';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorText, money, dateText } from '../api';
import { useAuth } from '../context/AuthContext';
export function DocumentButton({
  type,
  id,
  label = 'Tải chứng từ PDF'
}) {
  const [busy, B] = useState(false),
    [error, E] = useState('');
  return <>
    <button
      type="button"
      className="btn outline small"
      disabled={busy}
      onClick={async () => {
        B(true);
        E('');
        try {
          await downloadPdf(api, `/documents/${type}/${id}/download-data`, `MusicStore-${type}-${id}.pdf`);
        } catch (e) {
          E('Không tải được chứng từ: ' + errorText(e));
        } finally {
          B(false);
        }
      }}
    >
      {busy ? 'Đang tải…' : label}
    </button>
    {error && <small role="alert">
      {error}
    </small>}
  </>;
}
export function CaseDocument({
  c
}) {
  return c.status === 'CLOSED' && <>
    {c.decision === 'REFUND' && <DocumentButton type="refund" id={c.id} />}
    {c.decision === 'EXCHANGE' && <DocumentButton type="exchange" id={c.id} />}
    {c.kind === 'WARRANTY' && <DocumentButton type="warranty" id={c.id} />}
  </>;
}
export function Warranty() {
  const [rows, R] = useState(null),
    [error, E] = useState('');
  useEffect(() => {
    let live = true;
    api.get('/warranties').then(r => {
      if (live) R(r.data);
    }).catch(e => {
      if (live) E(errorText(e));
    });
    return () => {
      live = false;
    };
  }, []);
  return <main className="container section">
    <h1>Bảo hành của tôi</h1>
    <p>Thời hạn tính từ ngày giao thành công, theo điều kiện được lưu khi mua.</p>
    {error && <p role="alert">
      {error}
    </p>}
    {rows === null && !error && <p>Đang tải…</p>}
    {rows?.length === 0 && <p>Chưa có nhạc cụ đủ điều kiện.</p>}
    <div className="ms-ops-grid">
      {rows?.map(x => {
        const now = Date.now(),
          end = x.end_at ? new Date(x.end_at).getTime() : 0,
          start = new Date(x.start_at).getTime(),
          remain = Math.max(0, end - now),
          pct = end > start ? Math.min(100, Math.max(0, remain / (end - start) * 100)) : 0;
        return <article className="panel form-panel" key={x.item_id}>
          <h3>
            {x.product_name}
          </h3>
          <p>{x.sku} · SL {x.quantity}</p>
          <p>Serial: {x.serials || 'Chưa ghi nhận'}</p>
          <strong>
            {!end ? 'Chưa xác nhận thời hạn' : remain > 0 ? `Còn ${Math.ceil(remain / 86400000)} ngày` : 'Đã hết hạn'}
          </strong>
          {end > 0 && <progress className="ms-warranty-progress" value={pct} max="100" />}
          <small>{dateText(x.start_at)} – {x.end_at ? dateText(x.end_at) : 'Chưa xác nhận'}</small>
          <p>Hồ sơ bảo hành đã đóng: {x.repairs}</p>
          <Link className="btn outline" to={`/orders/${x.order_id}`}>Xem lịch sử / gửi yêu cầu bảo hành</Link>
        </article>;
      })}
    </div>
  </main>;
}
export function SerialEditor({
  item
}) {
  const [rows, R] = useState(null),
    [serial, S] = useState(''),
    [error, E] = useState(''),
    [busy, B] = useState(false);
  const load = () => api.get(`/leader/serials/${item.id}`).then(r => R(r.data)).catch(e => E(errorText(e)));
  return <div className="ms-serial-editor">
    {rows === null ? <button type="button" className="btn outline small" onClick={load}>Quản lý serial</button> : <>
      <small>
        {rows.map(x => x.serial_code + (x.retired_at ? ' (đã đổi/trả)' : '')).join(', ') || 'Chưa có serial'}
      </small>
      <input
        value={serial}
        onChange={e => S(e.target.value)}
        placeholder="Serial thực tế trên nhạc cụ"
        maxLength={120}
      />
      <button
        type="button"
        className="btn outline small"
        disabled={busy || !serial.trim()}
        onClick={async () => {
          B(true);
          E('');
          try {
            await api.post(`/leader/serials/${item.id}`, {
              serial
            });
            S('');
            await load();
          } catch (e) {
            E(errorText(e));
          } finally {
            B(false);
          }
        }}
      >Gán serial</button>
    </>}
    {error && <p role="alert">
      {error}
    </p>}
  </div>;
}
export function RetryEditor({
  id,
  detail,
  onChanged
}) {
  const [at, A] = useState(''),
    [reason, R] = useState(''),
    [returned, V] = useState(false),
    [error, E] = useState(''),
    [busy, B] = useState(false);
  async function submit(cancel) {
    B(true);
    E('');
    try {
      await api.post(`/staff/shipments/${id}/retry`, {
        at: at || null,
        reason,
        cancel,
        returned
      });
      await onChanged();
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  return <div className="panel form-panel">
    <h4>Quyết định giao lại · {detail.failures} lần thất bại</h4>
    {detail.failures >= 3 && <p className="alert">Đã đạt 3 lần. Leader cần quyết định tiếp tục hoặc hủy.</p>}
    <p>Lịch hiện tại: {dateText(detail.retry?.retry_at)}</p>
    <label>Lịch hẹn giao lại<input type="datetime-local" value={at} onChange={e => A(e.target.value)} /></label>
    <label>Lý do<textarea maxLength={400} value={reason} onChange={e => R(e.target.value)} /></label>
    <button
      className="btn primary"
      disabled={busy || !at || reason.trim().length < 5}
      onClick={() => submit(false)}
    >Duyệt giao lại</button>
    <label><input type="checkbox" checked={returned} onChange={e => V(e.target.checked)} /> Xác nhận toàn bộ hàng đã quay về kho, còn bán được</label>
    <button
      className="btn outline danger"
      disabled={busy || !returned || reason.trim().length < 5}
      onClick={() => submit(true)}
    >Hủy đơn do giao thất bại</button>
    {error && <p role="alert">
      {error}
    </p>}
  </div>;
}
export function OpsList({
  kind
}) {
  const {
    user
  } = useAuth();
  const [rows, R] = useState([]),
    [q, Q] = useState(''),
    [action, A] = useState(''),
    [from, From] = useState(''),
    [to, To] = useState(''),
    [page, P] = useState(0),
    [error, E] = useState(''),
    [loading, L] = useState(false),
    [version, V] = useState(0);
  useEffect(() => {
    let live = true;
    L(true);
    const t = setTimeout(() => api.get(`/leader/${kind}`, {
      params: {
        q,
        action,
        page,
        from,
        to
      }
    }).then(r => {
      if (live) {
        R(r.data);
        E('');
      }
    }).catch(e => {
      if (live) E(errorText(e));
    }).finally(() => {
      if (live) L(false);
    }), 250);
    return () => {
      live = false;
      clearTimeout(t);
    };
  }, [kind, q, action, page, version, from, to]);
  return <section className="panel form-panel">
    <h2>
      {kind === 'audit' ? 'Nhật ký hoạt động' : 'Dự báo nhập kho'}
    </h2>
    <div className="ms-audit-filters">
      <input
        aria-label="Tìm kiếm"
        value={q}
        placeholder={kind === 'audit' ? 'Tìm người thực hiện, tên hoặc mã đối tượng…' : 'Tìm SKU hoặc nhạc cụ…'}
        onChange={e => {
          Q(e.target.value);
          P(0);
        }}
      />
      {kind === 'audit' && <select
        aria-label="Loại thao tác"
        value={action}
        onChange={e => {
          A(e.target.value);
          P(0);
        }}
      >
        {Object.entries(actionLabels).map(([x, label]) => <option key={x} value={x}>
          {label}
        </option>)}
      </select>}
      {kind === 'audit' && <>
        <label>Từ ngày<input
          type="date"
          value={from}
          onChange={e => {
            From(e.target.value);
            P(0);
          }}
        /></label>
        <label>Đến ngày<input
          type="date"
          min={from || undefined}
          value={to}
          onChange={e => {
            To(e.target.value);
            P(0);
          }}
        /></label>
      </>}
    </div>
    {error && <p role="alert">
      {error}
    </p>}
    {loading ? <p>Đang tải…</p> : kind === 'audit' ? <AuditRows rows={rows} /> : <div className="table-scroll">
      <p>Gợi ý = max(ngưỡng tối thiểu, nhu cầu 14 ngày theo tốc độ bán 30 ngày) − tồn khả dụng, không nhỏ hơn 0.</p>
      <table>
        <thead>
          <tr>
            <th>Nhạc cụ / SKU</th>
            <th>Tồn khả dụng</th>
            <th>Ngưỡng</th>
            <th>Bán 30 ngày</th>
            <th>Gợi ý nhập</th>
          </tr>
        </thead>
        <tbody>
          {rows.map(x => <tr key={x.id}>
            <td>
              {x.name}
              <br />
              <small>
                {x.sku}
              </small>
            </td>
            <td>
              {x.available}
            </td>
            <td>
              {user.role === 'ADMIN' ? <Minimum row={x} onSaved={() => V(v => v + 1)} /> : x.reorder_min}
            </td>
            <td>
              {x.sold30}
            </td>
            <td>
              {x.suggested > 0 ? <b>+{x.suggested}</b> : 'Bình thường'}
            </td>
          </tr>)}
        </tbody>
      </table>
    </div>}
    {!loading && !rows.length && <p>Không có dữ liệu phù hợp.</p>}
    <div className="table-actions"><button disabled={!page || loading} className="btn outline small" onClick={() => P(p => p - 1)}>Trước</button>Trang {page + 1}<button
      disabled={rows.length < 30 || loading}
      className="btn outline small"
      onClick={() => P(p => p + 1)}
    >Sau</button></div>
  </section>;
}
function Minimum({
  row,
  onSaved
}) {
  const [value, V] = useState(row.reorder_min),
    [error, E] = useState(''),
    [busy, B] = useState(false);
  return <>
    <input
      type="number"
      min="0"
      max="100000"
      value={value}
      onChange={e => V(e.target.value)}
      style={{
        width: 90
      }}
    />
    <button
      className="btn outline small"
      disabled={busy || value === '' || Number(value) === Number(row.reorder_min)}
      onClick={async () => {
        B(true);
        E('');
        try {
          await api.put(`/admin/reorder/${row.id}`, {
            minimum: Number(value)
          });
          onSaved();
        } catch (e) {
          E(errorText(e));
        } finally {
          B(false);
        }
      }}
    >Lưu</button>
    {error && <small role="alert">
      {error}
    </small>}
  </>;
}
