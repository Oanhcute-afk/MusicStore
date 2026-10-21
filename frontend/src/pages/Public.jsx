import { ProductSkeleton, RequestError, loadError } from '../components/LoadState.jsx';
import '../components/operations-upgrade.css';
import AdvancedCatalogFilters from '../components/AdvancedCatalogFilters';
import { toggleValue, changeCategory } from '../components/catalogFilterState.mjs';
import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ArrowRight, ShoppingCart, Heart, Star, ShieldCheck, Truck, Headphones, Filter, ChevronLeft, ChevronRight, Send, BookOpen, Clock3, CalendarDays } from 'lucide-react';
import { api, errorText, money, dateText } from '../api';
import { Empty, Loading, Notice, ProductCard } from '../components/Layout';
import { ArticleContent } from '../components/ArticleContent';
import { resolvePhotoUrl } from '../productMedia';
// Bộ lọc giá chỉ chọn một khoảng tại mỗi thời điểm.
// Mỗi khoảng [min, max) không chồng nhau tại giá biên.
const PRICE_BANDS = [
  {
    id: 'under10m',
    label: 'Dưới 10.000.000đ'
  },
  {
    id: '10to20m',
    label: '10.000.000đ – dưới 20.000.000đ'
  },
  {
    id: '20to40m',
    label: '20.000.000đ – dưới 40.000.000đ'
  },
  {
    id: '40to100m',
    label: '40.000.000đ – dưới 100.000.000đ'
  },
  {
    id: '100to300m',
    label: '100.000.000đ – dưới 300.000.000đ'
  },
  {
    id: 'over300m',
    label: 'Từ 300.000.000đ trở lên'
  }
];
export { Home } from './Home';

// Quick filters above the grid, like the user's reference store. These use the
// contextual /api/catalog/browse endpoint.
const QUICK_PRICE_BANDS = [
  {
    id: 'under5m',
    label: 'Dưới 5 triệu',
    maxPrice: 4999999
  },
  {
    id: '5to10m',
    label: '5 – dưới 10 triệu',
    minPrice: 5000000,
    maxPrice: 9999999
  },
  {
    id: '10to20m',
    label: '10 – dưới 20 triệu',
    minPrice: 10000000,
    maxPrice: 19999999
  },
  {
    id: '20to50m',
    label: '20 – dưới 50 triệu',
    minPrice: 20000000,
    maxPrice: 49999999
  },
  {
    id: '50to100m',
    label: '50 – dưới 100 triệu',
    minPrice: 50000000,
    maxPrice: 99999999
  },
  {
    id: 'over100m',
    label: 'Từ 100 triệu',
    minPrice: 100000000
  }
];
export function Catalog() {
  const [query, setQuery] = useSearchParams(),
    [categories, setCategories] = useState([]),
    [brands, setBrands] = useState([]),
    [facetData, setFacets] = useState({}),
    [facetCategory, setFacetCategory] = useState(null),
    [badges, setBadges] = useState({}),
    [lastResult, setResult] = useState(null),
    [retry, setRetry] = useState(0),
    [request, setRequest] = useState({
      key: null,
      status: 'loading',
      error: ''
    });
  const queryKey = query.toString();
  const loading = request.key !== queryKey || request.status === 'loading';
  const err = loading ? '' : request.error;
  const result = lastResult || {
    content: [],
    totalPages: 0,
    number: 0,
    totalElements: 0
  };
  const update = (k, v) => {
    const p = new URLSearchParams(query);
    if (v) p.set(k, v); else p.delete(k);
    if (k === 'categoryId') {
      setQuery(changeCategory(query, v));
      return;
    }
    p.delete('page');
    setQuery(p);
  };
  useEffect(() => {
    const ac = new AbortController();
    const config = { signal: ac.signal };
    api.get('/catalog/categories', config).then(r => { if (!ac.signal.aborted) setCategories(r.data); }).catch(() => {});
    api.get('/catalog/brands', config).then(r => { if (!ac.signal.aborted) setBrands(r.data); }).catch(() => {});
    Promise.all([api.get('/trends/hot?limit=12', config), api.get('/trends/best-sellers?limit=12', config)]).then(([hot, best]) => {
      const flags = {};
      best.data.forEach(p => {
        flags[p.id] = p;
      });
      hot.data.forEach(p => {
        flags[p.id] = {
          ...flags[p.id],
          ...p,
          bestSeller: Boolean(flags[p.id]?.bestSeller)
        };
      });
      if (!ac.signal.aborted) setBadges(flags);
    }).catch(() => {});
    return () => ac.abort();
  }, [retry]);
  const categoryKey = query.get('categoryId') || '';
  const facets = facetCategory === categoryKey ? facetData : {};
  const selectedBrands = query.getAll('brandId');
  const clearBrands = () => {
    const p = new URLSearchParams(query);
    p.delete('brandId');
    p.delete('page');
    setQuery(p);
  };
  const toggleBrand = id => setQuery(toggleValue(query, 'brandId', id));
  const facetValues = (key, selected) => [...new Set([...(facets[key] || []).map(x => x.value), ...(selected ? [selected] : [])])];
  const chosenPriceBands = (query.get('priceRanges') || '').split(',').filter(v => PRICE_BANDS.some(band => band.id === v));
  const togglePriceBand = bandId => {
    const params = new URLSearchParams(query);
    if (chosenPriceBands[0] === bandId) params.delete('priceRanges'); else params.set('priceRanges', bandId);
    params.delete('minPrice');
    params.delete('maxPrice');
    params.delete('page');
    setQuery(params);
  };
  const setQuickPrice = band => {
    const params = new URLSearchParams(query);
    const same = band && String(band.minPrice ?? '') === (params.get('minPrice') || '') && String(band.maxPrice ?? '') === (params.get('maxPrice') || '') && !params.has('priceRanges');
    params.delete('minPrice');
    params.delete('maxPrice');
    params.delete('priceRanges');
    params.delete('page');
    if (band && !same) {
      if (band.minPrice != null) params.set('minPrice', String(band.minPrice));
      if (band.maxPrice != null) params.set('maxPrice', String(band.maxPrice));
    }
    setQuery(params);
  };
  const hasFilter = [
    'categoryId',
    'brandId',
    'priceRanges',
    'minPrice',
    'maxPrice',
    'color',
    'material',
    'origin',
    'q',
    'instrumentType',
    'attributeId',
    'attr'
  ].some(name => query.has(name));
  const minValue = query.get('minPrice');
  const maxValue = query.get('maxPrice');
  const badPriceRange = minValue !== null && maxValue !== null && minValue !== '' && maxValue !== '' && Number(minValue) > Number(maxValue);
  useEffect(() => {
    if (badPriceRange) {
      setResult(null);
      setRequest({
        key: queryKey,
        status: 'error',
        error: 'Giá từ không được lớn hơn giá đến. Vui lòng sửa bộ lọc.'
      });
      return;
    }
    const ac = new AbortController();
    setRequest({
      key: queryKey,
      status: 'loading',
      error: ''
    });
    // Keep the last successful page mounted while fetching the next one.
    // Cancel superseded requests so rapid filter changes cannot overwrite newer results.
    const timer = setTimeout(() => api.get('/catalog/browse?' + queryKey, {
      signal: ac.signal
    }).then(r => {
      if (ac.signal.aborted) return;
      setResult(r.data.result);
      setFacets(r.data.facets);
      setFacetCategory(categoryKey);
      setRequest({
        key: queryKey,
        status: 'success',
        error: ''
      });
      const typed = query.get('q')?.trim();
      if (typed && localStorage.getItem('musicstore_personalization') === 'true') {
        api.post('/behavior/search', {
          keyword: typed
        }).catch(() => { });
      }
    }).catch(e => {
      if (ac.signal.aborted) return;
      // Preserve last successful data and known facet options for this category so the user can retry or change filters.
      setRequest({
        key: queryKey,
        status: 'error',
        error: loadError(e)
      });
    }), 180);
    return () => {
      clearTimeout(timer);
      ac.abort();
    };
  }, [queryKey, badPriceRange, retry]);
  return <div className="container section">
    <nav className="ms-crumb" aria-label="Đường dẫn">
      <Link to="/">Trang chủ</Link>
      <span>›</span>
      {query.has('categoryId') ? <>
        <Link to="/products">Sản phẩm</Link>
        <span>›</span>
        <span>
          {categories.find(c => String(c.id) === query.get('categoryId'))?.name || 'Danh mục'}
        </span>
      </> : <span>Sản phẩm</span>}
      {query.get('q') && <>
        <span>›</span>
        <span>
          {query.get('q')}
        </span>
      </>}
    </nav>
    <div className="page-heading">
      <span className="eyebrow dark">DANH SÁCH SẢN PHẨM</span>
      <h1>Khám phá nhạc cụ</h1>
      <p>Chọn âm sắc phù hợp với phong cách của bạn.</p>
    </div>
    <section className="ms-catalog-quick" aria-label="Bộ lọc nhanh nhạc cụ">
      <div className="ms-catalog-quick-line">
        <span className="ms-catalog-quick-label">DANH MỤC</span>
        <div className="ms-catalog-quick-scroll">
          <button
            className={!query.has('categoryId') ? 'selected' : ''}
            onClick={() => update('categoryId', '')}
          >Tất cả</button>
          {categories.map(c => <button
            key={c.id}
            className={query.get('categoryId') === String(c.id) ? 'selected' : ''}
            onClick={() => update('categoryId', String(c.id))}
          >
            {c.name}
          </button>)}
        </div>
      </div>
      <div className="ms-catalog-quick-line">
        <span className="ms-catalog-quick-label">THƯƠNG HIỆU</span>
        <div className="ms-catalog-quick-scroll">
          <button className={!selectedBrands.length ? 'selected' : ''} onClick={clearBrands}>Tất cả</button>
          {brands.map(b => <button
            key={b.id}
            className={selectedBrands.includes(String(b.id)) ? 'selected' : ''}
            aria-pressed={selectedBrands.includes(String(b.id))}
            onClick={() => toggleBrand(b.id)}
          >
            {b.name}
          </button>)}
        </div>
      </div>
      <div className="ms-catalog-quick-line">
        <span className="ms-catalog-quick-label">TẦM GIÁ</span>
        <div className="ms-catalog-quick-scroll">
          <button
            className={!query.has('priceRanges') && !query.has('minPrice') && !query.has('maxPrice') ? 'selected' : ''}
            onClick={() => setQuickPrice(null)}
          >Tất cả mức giá</button>
          {QUICK_PRICE_BANDS.map(band => <button
            key={band.label}
            className={!query.has('priceRanges') && String(band.minPrice ?? '') === (query.get('minPrice') || '') && String(band.maxPrice ?? '') === (query.get('maxPrice') || '') ? 'selected' : ''}
            onClick={() => setQuickPrice(band)}
          >
            {band.label}
          </button>)}
          {hasFilter && <button className="ms-catalog-quick-clear" onClick={() => setQuery({})}>Xóa bộ lọc ×</button>}
        </div>
      </div>
      {categoryKey && <AdvancedCatalogFilters
        key={categoryKey}
        query={query}
        setQuery={setQuery}
        facets={facets}
        brands={brands}
        categoryName={categories.find(c => String(c.id) === categoryKey)?.name}
        loading={loading}
        error={err}
      />}
    </section>
    <div className="catalog-layout">
      <aside className="filters panel">
        <h3><Filter size={18} /> Bộ lọc</h3>
        <label>Danh mục</label>
        <select value={query.get('categoryId') || ''} onChange={e => update('categoryId', e.target.value)}>
          <option value="">Tất cả</option>
          {categories.map(c => <option key={c.id} value={c.id}>
            {c.name}
          </option>)}
        </select>
        <label>Thương hiệu</label>
        <details>
          <summary className="ms-catalog-brand-summary">
            {selectedBrands.length ? 'Đã chọn thương hiệu' : 'Tất cả thương hiệu'}
          </summary>
          <div className="ms-catalog-brand-list">
            {brands.map(b => <label key={b.id} className="ms-catalog-brand-check">
              <input
                type="checkbox"
                checked={selectedBrands.includes(String(b.id))}
                onChange={() => toggleBrand(b.id)}
              />
              <span>
                {b.name}
              </span>
            </label>)}
          </div>
          {selectedBrands.length > 0 && <button type="button" className="btn outline full" onClick={clearBrands}>Bỏ chọn thương hiệu</button>}
        </details>
        <label>Màu sắc</label>
        <select value={query.get('color') || ''} onChange={e => update('color', e.target.value)}>
          <option value="">Tất cả</option>
          {facetValues("color", query.get("color")).map(v => <option key={v} value={v}>
            {v}
          </option>)}
        </select>
        <label>Chất liệu</label>
        <select value={query.get('material') || ''} onChange={e => update('material', e.target.value)}>
          <option value="">Tất cả</option>
          {facetValues("material", query.get("material")).map(v => <option key={v} value={v}>
            {v}
          </option>)}
        </select>
        <label>Xuất xứ</label>
        <select value={query.get('origin') || ''} onChange={e => update('origin', e.target.value)}>
          <option value="">Tất cả</option>
          {facetValues("origin", query.get("origin")).map(v => <option key={v} value={v}>
            {v}
          </option>)}
        </select>
        <label>Từ khóa</label>
        <input
          value={query.get('q') || ''}
          placeholder="Tên nhạc cụ..."
          onChange={e => update('q', e.target.value)}
        />
        <details className="ms-price-filter" open>
          <summary>
            <span>Lọc giá</span>
            <span aria-hidden="true">⌄</span>
          </summary>
          <div className="ms-price-options">
            {PRICE_BANDS.map(band => <label key={band.id} className="ms-price-option">
              <input
                type="radio"
                name="musicstore-price-band"
                checked={chosenPriceBands.includes(band.id)}
                onChange={() => togglePriceBand(band.id)}
              />
              <span>
                {band.label}
              </span>
            </label>)}
          </div>
        </details>
        {badPriceRange && <p className="ms-field-error">Khoảng giá cũ trong URL không hợp lệ. Hãy xóa bộ lọc hoặc chọn một khoảng giá mới.</p>}
        <button className="btn outline full" onClick={() => setQuery({})}>Xóa bộ lọc</button>
      </aside>
      <div className="catalog-results">
        <div className="results-head ms-results-head">
          <div className="ms-catalog-result-summary">
            <strong>
              {err ? "Chưa tải được kết quả" : lastResult ? `${result.totalElements || 0} sản phẩm` : "Đang tải…"}
            </strong>
            <span className="ms-catalog-update-status" role="status" aria-live="polite">
              {loading && lastResult ? 'Đang cập nhật kết quả…' : ''}
            </span>
          </div>
          <div className="ms-results-controls">
            <label htmlFor="catalog-price-sort">Sắp xếp theo giá
              <select
                id="catalog-price-sort"
                value={query.get('sortPrice') || ''}
                onChange={e => update('sortPrice', e.target.value)}
              >
                <option value="">Mặc định</option>
                <option value="asc">Giá tăng dần</option>
                <option value="desc">Giá giảm dần</option>
              </select>
            </label>
            <span className="muted">Trang {Number(result.number || 0) + 1}/{Math.max(result.totalPages || 1, 1)}</span>
          </div>
        </div>
        <RequestError message={err} onRetry={badPriceRange ? undefined : () => setRetry(x => x + 1)} stale={!!lastResult} />
        <div className="ms-catalog-result-body" aria-busy={loading}>
          {loading && !lastResult ? <ProductSkeleton count={8} /> : result.content.length ? <div className="product-grid" inert={loading || !!err}>
            {result.content.map(p => <ProductCard key={p.id} p={{
              ...p,
              ...badges[p.id]
            }} />)}
          </div> : loading ? <div className="ms-catalog-pending-empty" aria-hidden="true" /> : err ? null : <div className="ms-no-results ms-no-results-clean" role="status">
            <Filter size={39} strokeWidth={1.25} />
            <h3>Không có sản phẩm nào phù hợp với bộ lọc hiện tại</h3>
            <p>Hãy chọn danh mục, thương hiệu hoặc khoảng giá khác để tìm sản phẩm phù hợp.</p>
            <button className="btn primary" type="button" onClick={() => setQuery({})}>Xóa tất cả bộ lọc</button>
            {query.get('q') && <Link
              className="btn outline"
              to={'/ai?q=' + encodeURIComponent('Tư vấn nhạc cụ phù hợp: ' + query.get('q'))}
            >Nhờ AI tư vấn theo nhu cầu này</Link>}
          </div>}
        </div>
        <div className="pager">
          <button
            disabled={loading || !!err || !lastResult || Number(result.number || 0) === 0}
            onClick={() => {
              const p = new URLSearchParams(query);
              p.set('page', String(Number(result.number) - 1));
              setQuery(p);
            }}
          ><ChevronLeft /> Trước</button>
          <button
            disabled={loading || !!err || !lastResult || Number(result.number || 0) + 1 >= result.totalPages}
            onClick={() => {
              const p = new URLSearchParams(query);
              p.set('page', String(Number(result.number) + 1));
              setQuery(p);
            }}
          >Sau <ChevronRight /></button>
        </div>
      </div>
    </div>
  </div>;
}
// Eight additional educational posts are seeded with the SQL migration.
// The two existing demo articles are also enhanced if they still contain demo text.
const ARTICLE_FALLBACK_IMAGES = {
  'cach-chon-guitar': '/images/products/1-1.svg',
  'piano-dien-va-keyboard': '/images/products/5-1.svg'
};
function articleImage(article) {
  return resolvePhotoUrl(article.thumbnailUrl || ARTICLE_FALLBACK_IMAGES[article.slug] || '/images/products/14-1.svg');
}
function readingMinutes(text) {
  return Math.max(1, Math.ceil(String(text || '').trim().split(/\s+/).filter(Boolean).length / 180));
}
export function Articles() {
  const [topicParams] = useSearchParams();
  const [items, setItems] = useState([]);
  const [categories, setCategories] = useState([]);
  const [selectedCategory, setSelectedCategory] = useState('all');
  const [keyword, setKeyword] = useState(topicParams.get('topic') || '');
  useEffect(() => setKeyword(topicParams.get('topic') || ''), [topicParams]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const ac = new AbortController();
    const config = { signal: ac.signal };
    setLoading(true);
    setError('');
    api.get('/articles', config).then(response => {
      if (!ac.signal.aborted) setItems(response.data);
    }).catch(e => {
      if (!ac.signal.aborted) setError(loadError(e));
    }).finally(() => {
      if (!ac.signal.aborted) setLoading(false);
    });
    api.get('/articles/categories', config).then(response => {
      if (!ac.signal.aborted) setCategories(response.data);
    }).catch(() => {});
    return () => ac.abort();
  }, [retry]);
  const catName = new Map(categories.map(category => [Number(category.id), category.name]));
  const filtered = items.filter(article => {
    if (selectedCategory !== 'all' && Number(article.categoryId) !== Number(selectedCategory)) return false;
    const haystack = `${article.title || ''} ${article.summary || ''}`.toLocaleLowerCase('vi-VN');
    return haystack.includes(keyword.trim().toLocaleLowerCase('vi-VN'));
  });
  return <div className="ms-blog-list-page">
    <div className="ms-blog-hero">
      <div className="container ms-blog-hero-inner">
        <span className="ms-blog-kicker"><BookOpen size={16} /> GÓC KIẾN THỨC · MUSICSTORE</span>
        <h1>Hiểu nhạc cụ. <em>Yêu âm nhạc.</em></h1>
        <p>Chọn đúng cây đàn, luyện tập thông minh và khám phá những câu chuyện âm nhạc dành cho bạn.</p>
      </div>
    </div>
    <div className="container ms-blog-list-body">
      <nav className="ms-crumb">
        <Link to="/">Trang chủ</Link>
        <span>›</span>
        <span>Bài viết</span>
      </nav>
      <div className="ms-blog-list-heading">
        <div>
          <span className="eyebrow dark">TUYỂN TẬP MỚI NHẤT</span>
          <h2>Bài viết & cảm hứng</h2>
        </div>
        <div className="ms-blog-search">
          <input
            value={keyword}
            onChange={e => setKeyword(e.target.value)}
            placeholder="Tìm bài viết bạn quan tâm..."
            aria-label="Tìm bài viết"
          />
        </div>
      </div>
      <div className="ms-blog-categories" role="group" aria-label="Lọc theo chủ đề">
        <button
          type="button"
          className={selectedCategory === 'all' ? 'selected' : ''}
          onClick={() => setSelectedCategory('all')}
        >Tất cả</button>
        {categories.map(category => <button
          type="button"
          key={category.id}
          className={selectedCategory === String(category.id) ? 'selected' : ''}
          onClick={() => setSelectedCategory(String(category.id))}
        >
          {category.name}
        </button>)}
      </div>
      <RequestError message={error} onRetry={() => setRetry(x => x + 1)} stale={items.length > 0} />
      {loading && !items.length && <Loading />}
      {!loading && !error && !filtered.length && <div className="ms-blog-empty">Không có bài viết phù hợp. Hãy thử chủ đề hoặc từ khóa khác.</div>}
      <div className="ms-blog-grid">
        {filtered.map((article, index) => <Link className="ms-blog-card" to={`/articles/${article.id}`} key={article.id}>
          <div className="ms-blog-card-image">
            <img src={articleImage(article)} alt={article.title} loading="lazy" />
            <span className="ms-blog-category">
              {catName.get(Number(article.categoryId)) || 'Góc âm nhạc'}
            </span>
          </div>
          <div className="ms-blog-card-content">
            <div className="ms-blog-card-meta">
              <span>
                <CalendarDays size={14} />
                {dateText(article.publishedAt)}
              </span>
              <span><Clock3 size={14} />{readingMinutes(article.content)} phút đọc</span>
            </div>
            <h3>
              {article.title}
            </h3>
            <p>
              {article.summary}
            </p>
            <span className="ms-blog-card-read">Đọc bài viết <ArrowRight size={17} /></span>
          </div>
        </Link>)}
      </div>
    </div>
  </div>;
}
export function ArticleDetail() {
  const {
    id
  } = useParams();
  const [article, setArticle] = useState(null);
  const [error, setError] = useState('');
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    const ac = new AbortController();
    setArticle(null);
    setError('');
    api.get('/articles/' + id, { signal: ac.signal }).then(response => {
      if (!ac.signal.aborted) setArticle(response.data);
    }).catch(e => {
      if (!ac.signal.aborted) setError(loadError(e));
    });
    return () => ac.abort();
  }, [id, retry]);
  if (error) return <div className="container section">
    <RequestError message={error} onRetry={() => setRetry(x => x + 1)} />
  </div>;
  if (!article) return <Loading />;
  return <div className="ms-blog-detail-page">
    <div className="container ms-blog-detail-shell">
      <nav className="ms-crumb">
        <Link to="/">Trang chủ</Link>
        <span>›</span>
        <Link to="/articles">Bài viết</Link>
        <span>›</span>
        <span>
          {article.title}
        </span>
      </nav>
      <header className="ms-blog-detail-head">
        <span className="eyebrow dark">CẨM NANG MUSICSTORE</span>
        <h1>
          {article.title}
        </h1>
        <p className="ms-blog-lead">
          {article.summary}
        </p>
        <div className="ms-blog-byline"><CalendarDays size={16} />{dateText(article.publishedAt)} <span>·</span><Clock3 size={16} />{readingMinutes(article.content)} phút đọc</div>
      </header>
      <div className="ms-blog-detail-cover">
        <img src={articleImage(article)} alt={article.title} />
      </div>
      <section className="ms-blog-detail-content">
        <ArticleContent content={article.content} />
      </section>
      {article.referenceUrl?.startsWith('https://') && <div className="panel ms-article-references">
        <h3>Nguồn tham khảo thêm</h3>
        <p>Nội dung MusicStore được biên tập độc lập; đường dẫn sau là tài liệu liên quan để bạn tra cứu thêm, không phải bản sao của bài viết này.</p>
        <a href={article.referenceUrl} target="_blank" rel="noopener noreferrer">
          {article.referenceTitle || 'Mở tài liệu tham khảo'} ↗
        </a>
      </div>}
      <footer className="ms-blog-detail-footer">
        <p>Kiến thức tốt nhất là kiến thức được đem vào luyện tập. Hãy dành thời gian trải nghiệm nhạc cụ phù hợp với bạn.</p>
        <Link to="/articles" className="btn primary">Khám phá các bài viết khác <ArrowRight size={17} /></Link>
      </footer>
    </div>
  </div>;
}
export function Promotions() {
  const [items, setItems] = useState([]),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(true),
    [retry, setRetry] = useState(0);
  useEffect(() => {
    const ac = new AbortController();
    setLoading(true);
    setError('');
    api.get('/catalog/promotions', { signal: ac.signal }).then(r => {
      if (!ac.signal.aborted) setItems(r.data);
    }).catch(e => {
      if (!ac.signal.aborted) setError(loadError(e));
    }).finally(() => {
      if (!ac.signal.aborted) setLoading(false);
    });
    return () => ac.abort();
  }, [retry]);
  return <div className="container section">
    <nav className="ms-crumb">
      <Link to="/">Trang chủ</Link>
      <span>›</span>
      <span>Khuyến mãi</span>
    </nav>
    <div className="page-heading">
      <span className="eyebrow dark">ƯU ĐÃI ĐANG DIỄN RA</span>
      <h1>Chương trình khuyến mãi</h1>
      <p>Khám phá ưu đãi đang áp dụng cho các nhạc cụ yêu thích.</p>
    </div>
    <RequestError message={error} onRetry={() => setRetry(x => x + 1)} stale={items.length > 0} />
    {loading && !items.length && <ProductSkeleton count={4} />}
    {!loading && !error && items.length === 0 && <p className="muted">Hiện chưa có chương trình khuyến mãi đang áp dụng.</p>}
    <div className="ms-promotion-grid">
      {items.map(p => <section key={p.id} className="panel ms-promotion-card">
        <span className="ms-promotion-discount">
          {p.discountType === 'PERCENT' ? `GIẢM ${Number(p.discountValue)}%` : `GIẢM ${money(p.discountValue)}`}
        </span>
        <h2>
          {p.name}
        </h2>
        <p>
          {p.description}
        </p>
        <p className="muted small">Hiệu lực: {dateText(p.startAt)} – {dateText(p.endAt)}</p>
        <p className="muted small">{p.productCount} nhạc cụ/phụ kiện đang được áp dụng</p>
        <Link to={`/products?promotionId=${p.id}`} className="btn primary">Xem sản phẩm giảm giá <ArrowRight size={16} /></Link>
        <div className="ms-promotion-products" aria-label={`Sản phẩm đang giảm trong ${p.name}`}>
          {(p.sampleProducts || []).map(product => <ProductCard key={product.id} p={product} />)}
        </div>
      </section>)}
    </div>
  </div>;
}
