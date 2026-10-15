import { CompareButton } from '../context/CompareContext';
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { api, money } from '../api';
import { mediaForProduct, photoAttributes, repairPhotoError } from '../productMedia';
import './related-products.css';
const norm = s => String(s || '').toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd');
// Match the catalog's existing Vietnamese product names (not hard-coded product IDs).
const kinds = [
  ['smart guitar', 'guitar bass', 'guitar dien', 'guitar classic', 'guitar acoustic'],
  ['grand piano', 'piano co', 'piano dien'],
  ['trong snare', 'cajon', 'trong dien', 'trong co'],
  ['violin dien', 'cello', 'violin'],
  ['ukulele baritone', 'ukulele tenor', 'ukulele concert', 'ukulele soprano', 'ukulele'],
  ['saxophone', 'harmonica', 'trumpet', 'trombone', 'flute', 'recorder', 'sao'],
  [
    'ampli bass',
    'ampli acoustic',
    'ampli keyboard',
    'ampli guitar',
    'ampli',
    'microphone',
    'tai nghe',
    'audio interface',
    'loa kiem am',
    'mixer',
    'midi controller'
  ],
  ['synthesizer', 'workstation', 'keyboard', 'organ']
].flat();
const kind = p => kinds.find(k => norm(p.name).includes(k)) || '';
export function rankRelated(product, candidates) {
  const category = String(product.categoryId);
  const sameKind = kind(product);
  const unique = new Map();
  for (const p of candidates) {
    if (p?.id == null || String(p.id) === String(product.id) || p.active === false || String(p.categoryId) !== category) continue;
    unique.set(String(p.id), p);
  }
  const price = Number(product.price ?? product.basePrice);
  const distance = p => Number.isFinite(price) && Number.isFinite(Number(p.price)) ? Math.abs(Number(p.price) - price) : Infinity;
  const rank = p => [
    sameKind && kind(p) === sameKind ? 0 : 1,
    Number(p.stock) > 0 ? 0 : 1,
    product.brandId != null && String(p.brandId) === String(product.brandId) ? 0 : 1,
    distance(p)
  ];
  return [...unique.values()].sort((a, b) => {
    const ra = rank(a),
      rb = rank(b);
    for (let i = 0; i < ra.length; i++) if (ra[i] !== rb[i]) return ra[i] < rb[i] ? -1 : 1;
    return Number(b.id) - Number(a.id);
  });
}
function RelatedCard({
  product,
  brand
}) {
  const media = mediaForProduct(product);
  const current = Number(product.price),
    original = Number(product.originalPrice);
  const onSale = Number.isFinite(current) && current >= 0 && original > current;
  return <div className="ms-related-card">
    <Link className="ms-related-card-content" to={`/product/${product.id}`}>
      <div className="ms-related-photo">
        <img
          key={product.id + media.main}
          src={media.main}
          alt={product.name}
          loading="lazy"
          decoding="async"
          {...photoAttributes(media.main)}
          onError={e => repairPhotoError(e, product)}
        />
        <span className="ms-related-reference">Ảnh tham khảo</span>
        {onSale && <span className="ms-related-sale">-{Math.round((1 - current / original) * 100)}%</span>}
      </div>
      <div className="ms-related-info">
        <span className="ms-related-brand">
          {brand || product.brandName || 'MusicStore'}
        </span>
        <h3>
          {product.name}
        </h3>
        <span className="ms-related-stock">
          {Number(product.stock) > 0 ? 'Còn hàng' : 'Tạm hết hàng'}
        </span>
        <div className="ms-related-price">
          <strong className={onSale ? 'is-sale' : ''}>
            {money(product.price)}
          </strong>
          {onSale && <del>
            {money(product.originalPrice)}
          </del>}
        </div>
      </div>
    </Link>
    <CompareButton product={product} />
  </div>;
}
export default function RelatedProducts({
  product
}) {
  const [items, setItems] = useState([]);
  const [brands, setBrands] = useState({});
  const [status, setStatus] = useState('loading');
  const [retry, setRetry] = useState(0);
  // Only update React when an arrow's enabled state changes. The moving thumb is
  // painted directly from the actual scroll position, in the same frame.
  const [edges, setEdges] = useState({
    canScroll: false,
    atStart: true,
    atEnd: true
  });
  const track = useRef(null);
  const thumb = useRef(null);
  const animation = useRef(null);
  const lastEdges = useRef({
    canScroll: false,
    atStart: true,
    atEnd: true
  });
  const cancelMotion = useCallback(() => {
    if (animation.current) cancelAnimationFrame(animation.current.frame);
    animation.current = null;
  }, []);
  useEffect(() => {
    const abort = new AbortController();
    let active = true;
    cancelMotion();
    setStatus('loading');
    setItems([]);
    setBrands({});
    if (track.current) track.current.scrollLeft = 0;
    if (product.categoryId == null) {
      setStatus('ready');
      return () => abort.abort();
    }
    async function load() {
      try {
        const config = {
          signal: abort.signal
        };
        const category = encodeURIComponent(product.categoryId);
        const first = (await api.get(`/catalog/products?categoryId=${category}&size=100&page=0`, config)).data;
        if (!Array.isArray(first?.content)) throw new Error('Invalid catalog response');
        const all = [...first.content];
        // Follow the server's pagination rather than assuming every category fits one page.
        for (let page = 1; page < Number(first.totalPages || 0); page++) {
          const next = (await api.get(`/catalog/products?categoryId=${category}&size=100&page=${page}`, config)).data;
          if (!Array.isArray(next?.content)) throw new Error('Invalid catalog response');
          all.push(...next.content);
        }
        if (active) {
          setItems(rankRelated(product, all));
          setStatus('ready');
        }
        // Brand labels are optional; a brand request failure must not hide products.
        api.get('/catalog/brands', config).then(({
          data
        }) => {
          if (active && Array.isArray(data)) setBrands(Object.fromEntries(data.map(b => [String(b.id), b.name])));
        }).catch(() => { });
      } catch {
        if (active) setStatus('error');
      }
    }
    load();
    return () => {
      active = false;
      abort.abort();
    };
  }, [product, retry, cancelMotion]);
  const measure = useCallback(() => {
    const el = track.current;
    if (!el) return;
    const width = el.clientWidth;
    const total = el.scrollWidth;
    const max = Math.max(0, total - width);
    const left = Math.max(0, Math.min(max, el.scrollLeft));
    if (thumb.current && width && total) {
      const size = `${Math.min(1, width / total) * 100}%`;
      if (thumb.current.style.width !== size) thumb.current.style.width = size;
      // Percentage translation is relative to the thumb's own width.
      // left / width therefore gives exactly the proportional track position.
      thumb.current.style.transform = `translate3d(${left / width * 100}%, 0, 0)`;
    }
    const next = {
      canScroll: max > 2,
      atStart: left <= 1,
      atEnd: left >= max - 1
    };
    const old = lastEdges.current;
    if (old.canScroll !== next.canScroll || old.atStart !== next.atStart || old.atEnd !== next.atEnd) {
      lastEdges.current = next;
      setEdges(next);
    }
  }, []);
  useLayoutEffect(() => {
    measure();
  }, [items, edges.canScroll, measure]);
  useEffect(() => {
    const el = track.current;
    if (!el) return;
    const resize = () => {
      cancelMotion();
      measure();
    };
    const ro = typeof ResizeObserver === 'function' ? new ResizeObserver(resize) : null;
    ro?.observe(el);
    window.addEventListener('resize', resize);
    return () => {
      cancelMotion();
      ro?.disconnect();
      window.removeEventListener('resize', resize);
    };
  }, [items, measure, cancelMotion]);
  function move(direction) {
    const el = track.current;
    if (!el || !el.firstElementChild) return;
    const max = Math.max(0, el.scrollWidth - el.clientWidth);
    if (max <= 2) return;
    // Measure real card positions, including responsive width and gaps.
    const cards = [...el.children];
    const origin = cards[0].offsetLeft;
    const stops = [...new Set([0, ...cards.map(card => Math.min(max, Math.max(0, card.offsetLeft - origin))), max])].sort((a, b) => a - b);
    const from = Math.max(0, Math.min(max, el.scrollLeft));
    const previous = animation.current;
    // Rapid clicks accumulate from the pending destination, not a half-moved card.
    // Reversing direction also starts from the currently visible position.
    const base = previous?.direction === direction ? previous.target : from;
    const target = direction > 0 ? stops.find(x => x > base + 1) ?? max : [...stops].reverse().find(x => x < base - 1) ?? 0;
    if (previous?.target === target) return;
    cancelMotion();
    const distance = target - from;
    if (Math.abs(distance) <= 1) {
      el.scrollLeft = target;
      measure();
      return;
    }
    const step = cards.length > 1 ? cards[1].offsetLeft - origin : el.clientWidth;
    const duration = Math.min(780, Math.max(280, 560 * Math.sqrt(Math.abs(distance) / Math.max(1, step))));
    // Cubic Hermite: gentle acceleration and a zero-velocity landing. Preserve
    // forward velocity on successive clicks, but bound it to avoid overshoot.
    const velocity = previous && Math.sign(previous.velocity) === Math.sign(distance) ? Math.min(Math.abs(previous.velocity), 2.5 * Math.abs(distance) / duration) * Math.sign(distance) : 0;
    const motion = {
      frame: 0,
      target,
      direction,
      velocity
    };
    animation.current = motion;
    let started = null;
    function tick(now) {
      if (animation.current !== motion || track.current !== el) return;
      if (started === null) started = now;
      const t = Math.min(1, (now - started) / duration);
      const t2 = t * t,
        t3 = t2 * t;
      const position = from + distance * (3 * t2 - 2 * t3) + velocity * duration * (t3 - 2 * t2 + t);
      motion.velocity = distance * (6 * t - 6 * t2) / duration + velocity * (3 * t2 - 4 * t + 1);
      el.scrollLeft = t === 1 ? target : Math.min(max, Math.max(0, position));
      measure();
      if (t < 1) motion.frame = requestAnimationFrame(tick); else animation.current = null;
    }
    motion.frame = requestAnimationFrame(tick);
  }
  if (status === 'ready' && !items.length) return null;
  return <section className="ms-related" aria-labelledby="ms-related-title">
    <header className="ms-related-heading">
      <h2 id="ms-related-title">Sản phẩm tương tự</h2>
      {status === 'ready' && <Link
        className="ms-related-all"
        to={`/products?categoryId=${encodeURIComponent(product.categoryId)}`}
      >Xem tất cả cùng danh mục <ChevronRight size={16} /></Link>}
    </header>
    {status === 'loading' && <p className="ms-related-message" role="status">Đang tìm sản phẩm tương tự…</p>}
    {status === 'error' && <p className="ms-related-message" role="status">Chưa tải được sản phẩm tương tự. <button type="button" onClick={() => setRetry(v => v + 1)}>Thử lại</button></p>}
    {status === 'ready' && <>
      <div
        className="ms-related-track"
        id="ms-related-track"
        ref={track}
        onScroll={measure}
        onPointerDown={cancelMotion}
        onWheel={cancelMotion}
        tabIndex={0}
        aria-label="Danh sách sản phẩm tương tự, cuộn ngang"
        onKeyDown={e => {
          if (e.target !== e.currentTarget) return;
          if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
            e.preventDefault();
            move(e.key === 'ArrowLeft' ? -1 : 1);
          }
        }}
      >
        {items.map(p => <RelatedCard key={p.id} product={p} brand={brands[String(p.brandId)]} />)}
      </div>
      {edges.canScroll && <div className="ms-related-controls">
        <div className="ms-related-progress" aria-hidden="true">
          <span ref={thumb} />
        </div>
        <div className="ms-related-arrows">
          <button
            type="button"
            className="ms-related-arrow"
            aria-label="Sản phẩm trước"
            aria-controls="ms-related-track"
            disabled={edges.atStart}
            onClick={() => move(-1)}
          >
            <ChevronLeft size={23} />
          </button>
          <button
            type="button"
            className="ms-related-arrow"
            aria-label="Sản phẩm tiếp theo"
            aria-controls="ms-related-track"
            disabled={edges.atEnd}
            onClick={() => move(1)}
          >
            <ChevronRight size={23} />
          </button>
        </div>
      </div>}
    </>}
  </section>;
}
