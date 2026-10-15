import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useCompare } from '../context/CompareContext';
import ProductCompare from '../components/ProductCompare';
import { api, errorText } from '../api';
export default function ComparePage() {
  const {
    items,
    replace
  } = useCompare(),
    key = items.map(p => p.id).join(','),
    [result, R] = useState(null),
    [error, E] = useState('');
  useEffect(() => {
    const ac = new AbortController();
    R(null);
    E('');
    if (items.length) Promise.all(items.map(p => api.get('/catalog/products/' + p.id, {
      signal: ac.signal
    }).then(r => r.data))).then(rows => {
      if (!ac.signal.aborted) {
        if (rows.some((p, i) => !p || String(p.id) !== String(items[i].id) || p.active === false)) throw Error('Một số nhạc cụ không còn khả dụng. Vui lòng chọn lại.');
        R({
          key,
          rows
        });
      }
    }).catch(e => {
      if (!ac.signal.aborted) E(errorText(e));
    });
    return () => ac.abort();
  }, [key]);
  return <div className="container section">
    <h1>So sánh nhạc cụ</h1>
    <p>Chọn tối đa 3 nhạc cụ, cùng hoặc khác dòng, từ trang chủ, danh mục hoặc sản phẩm tương tự.</p>
    <Link className="btn outline" to="/products">Khám phá nhạc cụ</Link>
    {error && <p role="alert" className="alert error">
      {error}
    </p>}
    {!items.length ? <p>Chưa chọn nhạc cụ nào.</p> : result?.key === key ? <ProductCompare
      key={key}
      product={result.rows[0]}
      initialSelection={result.rows.slice(1)}
      globalMode
      onSelectionChange={replace}
    /> : !error && <p>Đang tải dữ liệu so sánh…</p>}
  </div>;
}
