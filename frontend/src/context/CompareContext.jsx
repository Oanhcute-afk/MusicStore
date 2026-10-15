import { createContext, useContext, useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Scale, X } from 'lucide-react';
import { api, errorText } from '../api';
const CompareContext = createContext(null);
export function CompareProvider({
  children
}) {
  const [items, I] = useState([]),
    [error, E] = useState(''),
    [busy, B] = useState(false);
  const list = useRef([]),
    lock = useRef(false);
  function replace(next) {
    list.current = next;
    I(next);
    E('');
    try {
      sessionStorage.setItem('musicstore_compare_ids', JSON.stringify(next.map(x => x.id)));
    } catch { }
  }
  useEffect(() => {
    let ids = [];
    try {
      const raw = JSON.parse(sessionStorage.getItem('musicstore_compare_ids') || '[]');
      if (Array.isArray(raw)) ids = [...new Set(raw.map(Number).filter(x => Number.isSafeInteger(x) && x > 0))].slice(0, 3);
    } catch { }
    if (!ids.length) return;
    const ac = new AbortController();
    lock.current = true;
    B(true);
    Promise.allSettled(ids.map(id => api.get('/catalog/products/' + id, {
      signal: ac.signal
    }).then(r => r.data))).then(results => {
      if (ac.signal.aborted) return;
      const rows = results.filter(r => r.status === 'fulfilled').map(r => r.value).filter(p => p?.id != null && p.active !== false);
      replace(rows);
      if (rows.length !== ids.length) E('Một số nhạc cụ đã không còn khả dụng, vui lòng chọn lại.');
    }).finally(() => {
      if (!ac.signal.aborted) {
        lock.current = false;
        B(false);
      }
    });
    return () => {
      ac.abort();
      lock.current = false;
    };
  }, []);
  async function toggle(p) {
    if (lock.current) return;
    if (list.current.some(x => String(x.id) === String(p.id))) {
      replace(list.current.filter(x => String(x.id) !== String(p.id)));
      return;
    }
    if (list.current.length >= 3) {
      E('Chỉ có thể so sánh tối đa 3 nhạc cụ. Hãy bỏ một mẫu trước.');
      return;
    }
    lock.current = true;
    B(true);
    E('');
    try {
      const {
        data
      } = await api.get('/catalog/products/' + p.id);
      if (!data || String(data.id) !== String(p.id) || data.active === false) throw Error('Nhạc cụ không còn khả dụng.');
      replace([...list.current, data]);
    } catch (e) {
      E(errorText(e));
    } finally {
      lock.current = false;
      B(false);
    }
  }
  return <CompareContext.Provider value={{
    items,
    error,
    busy,
    toggle,
    replace
  }}>
    {children}
  </CompareContext.Provider>;
}
export const useCompare = () => useContext(CompareContext);
export function CompareButton({
  product
}) {
  const c = useCompare();
  if (!c) return null;
  const selected = c.items.some(x => String(x.id) === String(product.id));
  return <button
    className={'ms-global-compare-button ' + (selected ? 'selected' : '')}
    type="button"
    aria-pressed={selected}
    disabled={c.busy}
    onClick={() => c.toggle(product)}
  ><Scale size={15} /> {selected ? 'Đã chọn so sánh' : 'So sánh'}</button>;
}
export function CompareTray() {
  const c = useCompare(),
    {
      pathname
    } = useLocation();
  if (!c || !c.items.length && !c.error || !(/^\/(products|product|compare|promotions|wishlist)(\/|$)/.test(pathname) || pathname === '/')) return null;
  return <aside className="ms-compare-tray" aria-label="Danh sách so sánh">
    <div className="ms-compare-tray-head">
      <strong><Scale size={18} /> So sánh ({c.items.length}/3)</strong>
      <button
        type="button"
        className="text-link"
        disabled={c.busy}
        onClick={() => c.replace([])}
      >Xóa tất cả</button>
    </div>
    {c.items.map(p => <div className="ms-compare-chip" key={p.id}>
      <span>
        {p.name}
      </span>
      <button
        type="button"
        disabled={c.busy}
        aria-label={'Bỏ ' + p.name}
        onClick={() => c.toggle(p)}
      >
        <X size={16} />
      </button>
    </div>)}
    {c.error && <p role="alert" className="alert error small">
      {c.error}
    </p>}
    <Link className="btn outline small" to="/products">Chọn thêm</Link>
    {c.items.length >= 2 && <Link className="btn primary small" to="/compare">So sánh ngay</Link>}
  </aside>;
}
