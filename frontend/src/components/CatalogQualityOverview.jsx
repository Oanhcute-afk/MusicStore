import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
import CatalogQuality from './CatalogQuality';
function ImageCheck({
  url
}) {
  const [status, S] = useState('');
  if (!url || !/^(https?:\/\/|\/(?!\/))/i.test(url)) return <span>Chưa có đường dẫn ảnh chính hợp lệ</span>;
  return <div>
    {!status ? <button type="button" className="btn outline small" onClick={() => S('loading')}>Kiểm tra ảnh chính</button> : <>
      <img
        referrerPolicy="no-referrer"
        src={url}
        alt=""
        width="48"
        height="48"
        style={{
          objectFit: 'contain'
        }}
        onLoad={() => S('ok')}
        onError={() => S('fail')}
      />
      <span>
        {status === 'ok' ? 'Tải được (chưa xác minh đúng mẫu)' : status === 'fail' ? 'Không tải được' : 'Đang tải…'}
      </span>
    </>}
  </div>;
}
export default function CatalogQualityOverview() {
  const [q, Q] = useState(''),
    [filter, F] = useState(''),
    [page, P] = useState(0),
    [data, D] = useState(null),
    [error, E] = useState(''),
    [rev, R] = useState(0),
    [detail, T] = useState(null);
  useEffect(() => {
    const ac = new AbortController();
    D(null);
    E('');
    const timer = setTimeout(() => api.get('/admin/manage/catalog-quality', {
      params: {
        q,
        filter,
        page,
        size: 20
      },
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) D(r.data);
    }).catch(e => {
      if (!ac.signal.aborted) E(errorText(e));
    }), 300);
    return () => {
      clearTimeout(timer);
      ac.abort();
    };
  }, [q, filter, page, rev]);
  return <section className="panel form-panel">
    <div className="section-title">
      <h2>Chất lượng dữ liệu Catalog</h2>
      <button className="btn outline" onClick={() => R(x => x + 1)}>Làm mới</button>
    </div>
    <p className="muted">Kiểm tra 8 nhóm dữ liệu. Kiểm tra ảnh thực hiện trên trình duyệt theo yêu cầu; không tự xác minh ảnh đúng model.</p>
    <div className="ms-quality-summary">
      {[
        ['FULL', 'Đầy đủ', 'full'],
        ['MISSING', 'Cần bổ sung', 'missing'],
        ['BLOCKED', 'Chưa đủ mở bán', 'blocked']
      ].map(([v, l, k]) => <button
        key={v}
        className={'panel ' + (filter === v ? 'selected' : '')}
        onClick={() => {
          F(filter === v ? '' : v);
          P(0);
        }}
      >
        {l}
        <strong>
          {data?.[k] ?? '—'}
        </strong>
      </button>)}
    </div>
    <div className="ms-upgrade-filters">
      <input
        aria-label="Tìm sản phẩm"
        placeholder="Tìm tên hoặc SKU…"
        value={q}
        maxLength={120}
        onChange={e => {
          Q(e.target.value);
          P(0);
        }}
      />
      <select value={filter} onChange={e => {
        F(e.target.value);
        P(0);
      }}>
        <option value="">Tất cả chất lượng</option>
        <option value="FULL">Đầy đủ</option>
        <option value="MISSING">Cần bổ sung</option>
        <option value="BLOCKED">Chưa đủ mở bán</option>
      </select>
    </div>
    {error ? <p className="alert error">
      {error}
    </p> : !data ? <p>Đang kiểm tra…</p> : <>
      <div className="ms-quality-table">
        <table>
          <thead>
            <tr>
              <th>Nhạc cụ</th>
              <th>Chất lượng</th>
              <th>Cần bổ sung</th>
              <th>Ảnh chính</th>
              <th>Chi tiết</th>
            </tr>
          </thead>
          <tbody>
            {data.content.map(p => <tr key={p.id}>
              <td>
                {p.name}
                <br />
                <small>
                  {p.sku_code}
                </small>
              </td>
              <td>{p.completed}/{p.total}<progress max={p.total} value={p.completed} />{p.publishable ? 'Đủ mục bắt buộc' : 'Thiếu mục bắt buộc'}</td>
              <td>
                {p.checks.filter(c => !c.complete).map(c => c.label).join(', ') || '—'}
              </td>
              <td>
                <ImageCheck key={p.main_image_url} url={p.main_image_url} />
              </td>
              <td>
                <button className="btn outline small" onClick={() => T(detail === p.id ? null : p.id)}>Chi tiết</button>
              </td>
            </tr>)}
          </tbody>
        </table>
      </div>
      <div className="ms-upgrade-filters">
        <button className="btn outline" disabled={data.number === 0} onClick={() => P(data.number - 1)}>Trước</button>
        <span>Trang {data.number + 1}/{Math.max(1, data.totalPages)} · {data.totalElements} sản phẩm</span>
        <button
          className="btn outline"
          disabled={data.number + 1 >= data.totalPages}
          onClick={() => P(data.number + 1)}
        >Sau</button>
      </div>
    </>}
    {detail && <CatalogQuality id={detail} version={rev} />}
  </section>;
}
