import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Heart, Search, ShoppingCart, Trash2, RefreshCw } from 'lucide-react';
import { api, money, dateText, errorText } from '../api';
import { useCart } from '../context/CartContext';
import { CompareButton, useCompare } from '../context/CompareContext';
import { mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
import { confirmAction } from './Feedback';
import { ProductSkeleton, RequestError, loadError } from './LoadState.jsx';
import { discountPercent, filterWishlist, savedDrop } from './wishlistState.mjs';
import './wishlist-panel.css';

function WishCard({ p, selected, onSelect, busy, onRemove }) {
  const [variants, setVariants] = useState(null);
  const [variantId, setVariantId] = useState('');
  const [opening, setOpening] = useState(false);
  const [adding, setAdding] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const lock = useRef(false);
  const { add } = useCart();
  const image = mediaForProduct(p).main;
  const drop = savedDrop(p);
  const discount = discountPercent(p);
  const chosen = variants?.find(v => String(v.id) === variantId);
  async function choose() {
    if (lock.current) return;
    lock.current = true;
    setOpening(true);
    setError('');
    setSuccess('');
    try {
      const { data } = await api.get(`/catalog/products/${p.id}`);
      const rows = data.variants || [];
      setVariants(rows);
      setVariantId(String(rows.find(v => Number(v.stock) > 0)?.id || ''));
    } catch (e) {
      setError(loadError(e));
    } finally {
      lock.current = false;
      setOpening(false);
    }
  }
  async function addChosen() {
    if (lock.current || !chosen || Number(chosen.stock) < 1) return;
    lock.current = true;
    setAdding(true);
    setError('');
    setSuccess('');
    try {
      await add(chosen.id, 1);
      setSuccess('Đã thêm vào giỏ hàng.');
      setVariants(null);
      setVariantId('');
      window.dispatchEvent(new CustomEvent('musicstore:cart-added', { detail: {
        productId: p.id, name: p.name, image, price: Number(chosen.price), quantity: 1
      }}));
    } catch (e) {
      setError(errorText(e));
    } finally {
      lock.current = false;
      setAdding(false);
    }
  }
  return <article className="ms-wish-card">
    <div className="ms-wish-card-top">
      <label><input type="checkbox" checked={selected} disabled={busy} onChange={onSelect} aria-label={'Chọn ' + p.name} /> Chọn</label>
      <button className="btn outline small" type="button" disabled={busy || adding} onClick={onRemove} aria-label={'Xóa ' + p.name}><Trash2 size={15} /></button>
    </div>
    <Link className="ms-wish-photo" to={`/product/${p.id}`}>
      <img src={image} alt={p.name} loading="lazy" {...photoAttributes(image)} onError={e => repairPhotoError(e, p)} />
      {discount > 0 && <span className="ms-wish-sale">-{Math.round(discount)}%</span>}
    </Link>
    <div className="ms-wish-content">
      <Link className="ms-wish-name" to={`/product/${p.id}`}>{p.name}</Link>
      <span className={Number(p.stock) > 0 ? 'ms-wish-in-stock' : 'ms-wish-out-stock'}>{Number(p.stock) > 0 ? `Còn ${p.stock} sản phẩm` : 'Tạm hết hàng'}</span>
      <div className="ms-wish-prices"><strong className="price">{money(p.price)}</strong>{discount > 0 && <del>{money(p.originalPrice)}</del>}</div>
      {drop > 0 ? <div className="ms-wish-drop">Giảm {money(drop)} từ khi lưu <small>Giá khi lưu: {money(p.savedPrice)}</small></div> : <small className="muted">{drop === null ? 'Chưa ghi nhận giá lúc lưu' : 'Chưa giảm so với giá lúc lưu'}</small>}
      {p.savedAt && <small className="muted">Đã lưu: {dateText(p.savedAt)}</small>}
      {variants === null ? <button type="button" className="btn primary full small" disabled={opening || busy || Number(p.stock) < 1} onClick={choose}>
        <ShoppingCart size={15} /> {opening ? 'Đang tải biến thể…' : 'Chọn biến thể'}
      </button> : <div className="ms-wish-variants">
        <label htmlFor={`wish-variant-${p.id}`}>Chọn biến thể</label>
        <select id={`wish-variant-${p.id}`} value={variantId} disabled={adding || busy} onChange={e => setVariantId(e.target.value)}>
          <option value="">Chọn nhạc cụ</option>
          {variants.map(v => <option key={v.id} value={v.id} disabled={Number(v.stock) < 1}>
            {[v.name, v.color, v.sku].filter(Boolean).join(' · ')} – {money(v.price)} {Number(v.stock) < 1 ? '(Hết hàng)' : `(Còn ${v.stock})`}
          </option>)}
        </select>
        {chosen && <small>{money(chosen.price)} · Còn {chosen.stock}</small>}
        {!variants.some(v => Number(v.stock) > 0) && <small>Không còn biến thể có hàng.</small>}
        <button className="btn primary small full" type="button" disabled={adding || busy || !chosen || Number(chosen.stock) < 1} onClick={addChosen}>{adding ? 'Đang thêm…' : 'Thêm vào giỏ hàng'}</button>
        <button className="btn outline small full" type="button" disabled={adding} onClick={() => setVariants(null)}>Đóng lựa chọn</button>
      </div>}
      <CompareButton product={p} />
      {error && <p className="alert error small" role="alert">{error}</p>}
      {success && <p className="alert success small" role="status">{success}</p>}
    </div>
  </article>;
}

export default function WishlistPanel() {
  const [items, setItems] = useState(null);
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState('newest');
  const [dropsOnly, setDropsOnly] = useState(false);
  const [selected, setSelected] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [busy, setBusy] = useState(false);
  const [retry, setRetry] = useState(0);
  const mutation = useRef(false);
  const compare = useCompare();
  useEffect(() => {
    const ac = new AbortController();
    setLoading(true);
    setError('');
    api.get('/wishlist', { signal: ac.signal }).then(({ data }) => {
      if (ac.signal.aborted) return;
      if (!Array.isArray(data)) throw new Error('Invalid wishlist');
      setItems(data);
      setSelected(old => old.filter(id => data.some(p => p.id === id)));
    }).catch(e => {
      if (!ac.signal.aborted) setError(loadError(e));
    }).finally(() => {
      if (!ac.signal.aborted) setLoading(false);
    });
    return () => ac.abort();
  }, [retry]);
  const visible = useMemo(() => filterWishlist(items || [], query, sort, dropsOnly), [items, query, sort, dropsOnly]);
  const allVisible = visible.length > 0 && visible.every(p => selected.includes(p.id));
  async function remove(ids) {
    if (mutation.current || loading || !ids.length) return;
    if (ids.length > 100) { setActionError('Chỉ có thể xóa tối đa 100 sản phẩm mỗi lần.'); return; }
    mutation.current = true;
    try {
      if (!await confirmAction(`Xóa ${ids.length} sản phẩm khỏi danh sách yêu thích?`)) return;
      setBusy(true);
      setActionError('');
      if (ids.length === 1) await api.delete(`/wishlist/${ids[0]}`);
      else await api.post('/wishlist/bulk-remove', { productIds: ids });
      setItems(old => old.filter(p => !ids.includes(p.id)));
      setSelected(old => old.filter(id => !ids.includes(id)));
    } catch (e) {
      setActionError(errorText(e));
    } finally {
      mutation.current = false;
      setBusy(false);
    }
  }
  return <section className="ms-wishlist-panel">
    <header className="ms-wish-heading"><h1><Heart size={24} /> Sản phẩm yêu thích</h1>
      <button type="button" className="btn outline small" disabled={loading || busy} onClick={() => setRetry(x => x + 1)}><RefreshCw size={15} /> Làm mới</button>
    </header>
    <RequestError message={error} stale={items !== null} onRetry={busy || loading ? undefined : () => setRetry(x => x + 1)} />
    {actionError && <p className="alert error" role="alert">{actionError}</p>}
    {loading && items === null ? <ProductSkeleton count={3} gridClass="ms-wish-grid" /> : items !== null && <>
      {loading && <p className="muted small" role="status">Đang cập nhật danh sách…</p>}
      <div className="panel ms-wish-toolbar">
        <label className="ms-wish-search"><Search size={18} /><input type="search" value={query} onChange={e => setQuery(e.target.value)} placeholder="Tìm tên, model, SKU…" aria-label="Tìm sản phẩm yêu thích" /></label>
        <label>Sắp xếp <select value={sort} onChange={e => setSort(e.target.value)}>
          <option value="newest">Mới thêm</option><option value="oldest">Thêm lâu nhất</option>
          <option value="priceAsc">Giá tăng dần</option><option value="priceDesc">Giá giảm dần</option>
          <option value="discount">% giảm giá cao nhất</option><option value="drop">Giảm nhiều từ khi lưu</option>
        </select></label>
        <label className="ms-wish-check"><input type="checkbox" checked={dropsOnly} onChange={e => setDropsOnly(e.target.checked)} /> Đã giảm giá từ khi lưu</label>
      </div>
      <div className="ms-wish-bulk">
        <label><input type="checkbox" checked={allVisible} disabled={busy || loading || !visible.length} onChange={e => setSelected(old => e.target.checked ? [...new Set([...old, ...visible.map(p => p.id)])] : old.filter(id => !visible.some(p => p.id === id)))} /> Chọn tất cả kết quả</label>
        <span className="muted small">{visible.length}/{items.length} sản phẩm · Đã chọn {selected.length}</span>
        <button type="button" className="btn outline small" disabled={busy || loading || !selected.length} onClick={() => remove(selected)}><Trash2 size={15} /> Xóa đã chọn</button>
      </div>
      {compare?.error && <p className="alert error" role="alert">{compare.error}</p>}
      {compare?.items.length >= 2 && <Link to="/compare" className="btn outline small">So sánh ngay ({compare.items.length}/3)</Link>}
      <div className="ms-wish-grid" aria-busy={loading}>
        {visible.map(p => <WishCard key={p.id} p={p} selected={selected.includes(p.id)} busy={busy || loading} onSelect={() => setSelected(old => old.includes(p.id) ? old.filter(id => id !== p.id) : [...old, p.id])} onRemove={() => remove([p.id])} />)}
      </div>
      {!visible.length && !loading && !error && <div className="panel ms-wish-empty"><Heart size={32} /><h3>{items.length ? 'Không tìm thấy sản phẩm phù hợp' : 'Chưa có sản phẩm yêu thích'}</h3>{items.length ? <button className="btn outline" onClick={() => { setQuery(''); setDropsOnly(false); }}>Xóa bộ lọc</button> : <Link className="btn primary" to="/products">Khám phá nhạc cụ</Link>}</div>}
    </>}
  </section>;
}
