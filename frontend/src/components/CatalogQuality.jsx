import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
export default function CatalogQuality({
  id,
  version = 0
}) {
  const [data, D] = useState(null),
    [error, E] = useState(''),
    [refresh, R] = useState(0);
  useEffect(() => {
    const ac = new AbortController();
    D(null);
    E('');
    api.get(`/admin/manage/products/${id}/quality`, {
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) D(r.data);
    }).catch(e => {
      if (!ac.signal.aborted) E(errorText(e));
    });
    return () => ac.abort();
  }, [id, version, refresh]);
  return <section className="panel form-panel ms-catalog-quality">
    <div className="section-title">
      <h3>Chất lượng nội dung sản phẩm</h3>
      <button type="button" className="btn outline small" onClick={() => R(x => x + 1)}>Làm mới</button>
    </div>
    {error ? <p className="alert error">
      {error}
    </p> : !data ? <p>Đang kiểm tra…</p> : <>
      <strong>{data.completed}/{data.total} mục đầy đủ</strong>
      <progress max={data.total} value={data.completed} />
      {data.checks.map(x => <div className="ms-quality-row" key={x.key}>
        <span>{x.complete ? '✓' : '○'} {x.label}{x.required ? ' *' : ''}</span>
        <strong className={x.complete ? 'ms-quality-ok' : 'ms-quality-missing'}>
          {x.complete ? 'Đầy đủ' : 'Cần bổ sung'}
        </strong>
      </div>)}
      <p className="muted small">{data.publishable ? 'Đủ dữ liệu bắt buộc để mở bán.' : 'Chưa đủ mục bắt buộc (*).'} Kiểm tra sự hiện diện dữ liệu; chưa xác minh URL ảnh/audio hay thông số thực tế. Bảo hành 0 tháng là chưa xác nhận.</p>
    </>}
  </section>;
}
