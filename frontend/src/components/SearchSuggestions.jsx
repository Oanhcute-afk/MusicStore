import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Search, Sparkles, X, ArrowUpLeft } from 'lucide-react';
import { correction, remember, normalize } from './searchHistory.mjs';
import { api, money } from '../api';
import { mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
export default function SearchSuggestions({
  onNavigate
}) {
  const storageKey = 'musicstore_search_history_session';
  const [history, H] = useState(() => {
    try {
      const h = JSON.parse(sessionStorage.getItem(storageKey) || '[]');
      return Array.isArray(h) ? h.filter(x => typeof x === 'string').slice(0, 8) : [];
    } catch {
      return [];
    }
  }),
    [taxonomy, T] = useState({
      brands: [],
      categories: []
    }),
    [popular, setPopular] = useState([]);
  function save(q) {
    H(old => {
      const next = remember(old, q);
      try {
        sessionStorage.setItem(storageKey, JSON.stringify(next));
      } catch { }
      return next;
    });
  }
  function clearHistory() {
    H([]);
    try {
      sessionStorage.removeItem(storageKey);
    } catch { }
  }
  useEffect(() => {
    const ac = new AbortController();
    Promise.all([
      api.get('/catalog/brands', {
        signal: ac.signal
      }),
      api.get('/catalog/categories', {
        signal: ac.signal
      })
    ]).then(([b, c]) => {
      if (!ac.signal.aborted) T({
        brands: b.data || [],
        categories: c.data || []
      });
    }).catch(() => { });
    return () => ac.abort();
  }, []);
  useEffect(() => {
    const ac = new AbortController();
    api.get('/catalog/popular-searches', {
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) setPopular(r.data || []);
    }).catch(() => { });
    return () => ac.abort();
  }, []);
  const [q, setQ] = useState(''),
    [open, setOpen] = useState(false),
    [items, setItems] = useState([]),
    [status, setStatus] = useState('idle'),
    [cursor, setCursor] = useState(-1);
  const root = useRef(null),
    nav = useNavigate(),
    location = useLocation();
  useEffect(() => {
    setOpen(false);
    setCursor(-1);
  }, [location.pathname, location.search]);
  useEffect(() => {
    const close = e => {
      if (!root.current?.contains(e.target)) setOpen(false);
    };
    document.addEventListener('pointerdown', close);
    return () => document.removeEventListener('pointerdown', close);
  }, []);
  const corrected = correction(q, [...taxonomy.brands, ...taxonomy.categories].map(x => x.name));
  const effective = corrected || q.trim();
  useEffect(() => {
    setItems([]);
    setCursor(-1);
    if (!open || q.trim().length < 2) {
      setStatus('idle');
      return;
    }
    const ac = new AbortController();
    setStatus('loading');
    const timer = setTimeout(() => api.get('/catalog/products', {
      params: {
        q: effective,
        page: 0,
        size: 6
      },
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) {
        setItems(r.data.content || []);
        setStatus('ready');
      }
    }).catch(() => {
      if (!ac.signal.aborted) setStatus('error');
    }), 300);
    return () => {
      clearTimeout(timer);
      ac.abort();
    };
  }, [q, open, effective]);
  const all = '/products?q=' + encodeURIComponent(effective),
    ai = '/ai?q=' + encodeURIComponent('Tư vấn nhạc cụ phù hợp với nhu cầu: ' + effective);
  function go(to) {
    save(q);
    setOpen(false);
    onNavigate?.();
    nav(to);
  }
  function key(e) {
    if (e.key === 'Escape') {
      setOpen(false);
      return;
    }
    if (!open || q.trim().length < 2 || e.target.tagName !== 'INPUT') return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setCursor(c => Math.min(c + 1, items.length + 1));
    }
    if (e.key === 'ArrowUp') {
      e.preventDefault();
      setCursor(c => Math.max(c - 1, -1));
    }
  }
  function submit(e) {
    e.preventDefault();
    go(cursor >= 0 && cursor < items.length ? `/product/${items[cursor].id}` : cursor === items.length ? ai : all);
  }
  return <form
    ref={root}
    className="nav-search ms-search-suggest"
    onSubmit={submit}
    onKeyDown={key}
  >
    <Search size={18} />
    <input
      value={q}
      onFocus={() => setOpen(true)}
      onChange={e => {
        setQ(e.target.value);
        setItems([]);
        setOpen(true);
      }}
      maxLength={120}
      placeholder="Tìm guitar, piano, nhạc cụ..."
      aria-label="Tìm nhạc cụ"
      role="combobox"
      aria-autocomplete="list"
      aria-expanded={open}
      aria-controls="ms-suggest-list"
      aria-activedescendant={cursor >= 0 ? `ms-suggest-${cursor}` : undefined}
    />
    {q && <button
      type="button"
      className="ms-search-clear"
      aria-label="Xóa từ khóa"
      onClick={() => {
        setQ('');
        setOpen(false);
      }}
    >
      <X size={15} />
    </button>}
    {open && q.trim().length < 2 && (history.length > 0 || popular.length > 0) && <div className="ms-suggest-panel">
      <div className="ms-history-head">
        <strong>Tìm kiếm gần đây</strong>
        <button type="button" onClick={clearHistory}>Xóa lịch sử</button>
      </div>
      {history.map(h => <button
        className="ms-history-term"
        key={h}
        type="button"
        onClick={() => {
          setQ(h);
          setOpen(true);
        }}
      >
        {h}
      </button>)}
      {popular.length > 0 && <>
        <div className="ms-suggest-kicker">NHẠC CỤ ĐƯỢC TÌM KIẾM NHIỀU</div>
        {popular.map(x => <button
          className="ms-history-term"
          type="button"
          key={x.id}
          onClick={() => setQ(x.name)}
        >
          {x.name}
        </button>)}
      </>}
    </div>}
    {open && q.trim().length >= 2 && <div className="ms-suggest-panel" id="ms-suggest-list" role="listbox">
      {corrected && <button type="button" className="ms-history-term" onClick={() => setQ(corrected)}>Có phải bạn muốn tìm: <strong>
        {corrected}
      </strong>?</button>}
      <div className="ms-suggest-kicker">SẢN PHẨM GỢI Ý</div>
      {status === 'loading' && <p>Đang tìm...</p>}
      {status === 'error' && <p>Chưa tải được gợi ý. Bạn vẫn có thể tìm kiếm.</p>}
      {status === 'ready' && !items.length && <p>Không tìm thấy sản phẩm phù hợp.</p>}
      {items.map((p, i) => {
        const img = mediaForProduct(p).main;
        return <Link
          id={`ms-suggest-${i}`}
          role="option"
          aria-selected={cursor === i}
          className={'ms-suggest-row ' + (cursor === i ? 'selected' : '')}
          key={p.id}
          to={`/product/${p.id}`}
          onClick={() => {
            save(q);
            setOpen(false);
            onNavigate?.();
          }}
        >
          <img
            src={img}
            alt=""
            {...photoAttributes(img)}
            onError={e => repairPhotoError(e, p)}
          />
          <span>
            <strong>
              {p.name}
            </strong>
            <small>
              {money(p.price)}
            </small>
          </span>
          <ArrowUpLeft size={15} />
        </Link>;
      })}
      {items.length > 0 && <div className="ms-search-categories">
        <div className="ms-suggest-kicker">DANH MỤC LIÊN QUAN</div>
        {[...new Map(items.filter(p => p.categoryId).map(p => {
          const brand = taxonomy.brands.find(b => String(b.id) === String(p.brandId));
          const category = taxonomy.categories.find(c => String(c.id) === String(p.categoryId));
          const byBrand = brand && normalize(effective).includes(normalize(brand.name));
          return [
            p.categoryId + ':' + (byBrand ? p.brandId : ''),
            {
              id: p.categoryId,
              brandId: byBrand ? p.brandId : null,
              label: (category?.name || p.categoryName || 'Nhạc cụ') + (byBrand ? ' ' + brand.name : '')
            }
          ];
        })).values()].slice(0, 5).map(c => <Link
          key={c.id + ':' + c.brandId}
          to={'/products?categoryId=' + c.id + (c.brandId ? '&brandId=' + c.brandId : '')}
          onClick={() => {
            save(q);
            setOpen(false);
          }}
        >
          {c.label}
        </Link>)}
      </div>}
      <Link
        id={`ms-suggest-${items.length}`}
        role="option"
        aria-selected={cursor === items.length}
        className={'ms-suggest-action ' + (cursor === items.length ? 'selected' : '')}
        to={ai}
        onClick={() => {
          save(q);
          setOpen(false);
        }}
      ><Sparkles size={17} /> {items.length === 0 && status === 'ready' ? 'Không tìm thấy? Nhờ AI tư vấn: ' : 'Nhờ AI tư vấn theo nhu cầu: '}{q.trim()}</Link>
      <Link
        id={`ms-suggest-${items.length + 1}`}
        role="option"
        aria-selected={cursor === items.length + 1}
        className={'ms-suggest-action ' + (cursor === items.length + 1 ? 'selected' : '')}
        to={all}
        onClick={() => {
          save(q);
          setOpen(false);
        }}
      >Xem tất cả kết quả →</Link>
    </div>}
  </form>;
}
