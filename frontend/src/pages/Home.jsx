import { ProductSkeleton, RequestError, loadError } from '../components/LoadState.jsx';
import InstrumentQuiz from '../components/InstrumentQuiz';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, ChevronLeft, ChevronRight, ShieldCheck, Truck, Headphones, Music2, Sparkles, BookOpen, Tag } from 'lucide-react';
import { api } from '../api';
import { ProductCard } from '../components/Layout';
import { LOCAL_PHOTO, exactLocalPhoto } from '../photoRepair';
import { mediaForProduct, resolvePhotoUrl, repairPhotoError, photoAttributes } from '../productMedia';

// The same category IDs and search terms as MegaCatalogNav; no fake products.
const collection = (title, categoryId, q = '', extra = {}) => ({
  title,
  categoryId,
  q,
  ...extra
});
const groups = [
  collection('Grand Piano', 2, 'Grand Piano'),
  collection('Piano cơ', 2, 'Piano Cơ'),
  collection('Piano điện', 2, 'Piano Điện'),
  collection('Guitar Acoustic', 1, 'Acoustic'),
  collection('Guitar Classic', 1, 'Classic'),
  collection('Smart Guitar', 1, 'Smart'),
  collection('Guitar Điện', 1, 'Guitar Điện'),
  collection('Guitar Bass', 1, 'Bass'),
  collection('Đàn Organ', 3),
  collection('Violin & Cello', 5),
  collection('Ukulele', 6),
  collection('Kèn Saxophone', 7, 'Saxophone'),
  collection('Kèn & Sáo', 7),
  collection('Thiết bị âm thanh', 10),
  collection('Trống & Bộ gõ', 4),
  collection('Nhạc cụ dân tộc', 8),
  collection('Phụ kiện', 9),
  collection('Amplifier', 10, 'Ampli')
];
const shelves = [
  collection('Đàn Piano điện', 2, 'Piano Điện', {
    kicker: 'PHÍM ĐÀN & CẢM XÚC',
    copy: 'Từ những bài học đầu tiên đến sân khấu. Tìm một cây piano phù hợp với không gian và phong cách của bạn.',
    cover: 'YDP-145'
  }),
  collection('Piano cơ & Grand Piano', 2, '', {
    terms: ['Piano Cơ', 'Grand Piano'],
    kicker: 'ÂM SẮC MỘC',
    copy: 'Khám phá tiếng đàn acoustic, cảm giác phím và vẻ đẹp của những cây đàn truyền thống.',
    cover: 'U1 Upright'
  }),
  collection('Đàn Guitar', 1, '', {
    kicker: 'GIAI ĐIỆU CỦA RIÊNG BẠN',
    copy: 'Acoustic, classic, guitar điện và bass — mỗi cây đàn mở ra một phong cách âm nhạc khác nhau.',
    cover: 'FG800'
  }),
  collection('Kèn & Sáo', 7, '', {
    kicker: 'HƠI THỞ ÂM NHẠC',
    copy: 'Tìm hiểu saxophone, trumpet, harmonica và các dòng sáo dành cho luyện tập lẫn biểu diễn.',
    cover: 'YAS-280'
  }),
  collection('Trống & Bộ gõ', 4, '', {
    kicker: 'GIỮ NHỊP ĐAM MÊ',
    copy: 'Tạo nhịp điệu từ trống cơ, trống điện đến cajon và snare.',
    cover: 'TD-07KV'
  }),
  collection('Keyboard & Organ', 3, '', {
    kicker: 'SÁNG TẠO KHÔNG GIỚI HẠN',
    copy: 'Khám phá keyboard, organ và workstation cho học tập, hòa âm và biểu diễn.',
    cover: 'PSR-SX600'
  }),
  collection('Violin & Cello', 5, '', {
    kicker: 'THANH ÂM DÂY ĐÀN',
    copy: 'Lựa chọn nhạc cụ dây phù hợp với từng trình độ và cách luyện tập.',
    cover: 'V7SG'
  }),
  collection('Ukulele', 6, '', {
    kicker: 'NHỎ GỌN, ĐẦY CẢM HỨNG',
    copy: 'Những giai điệu nhẹ nhàng với ukulele soprano, concert, tenor và baritone.',
    cover: 'KA-T'
  }),
  collection('Amplifier & Âm thanh', 10, '', {
    kicker: 'HOÀN THIỆN CHẤT ÂM',
    copy: 'Ampli, microphone, tai nghe và thiết bị thu âm cho góc luyện tập hoặc phòng thu.',
    cover: 'DSL40CR'
  })
];
const heroSlides = [
  {
    eyebrow: 'MUSICSTORE · THẾ GIỚI NHẠC CỤ',
    title: 'Chạm vào âm nhạc.\nĐánh thức đam mê.',
    copy: 'Khám phá nhạc cụ dành cho mọi hành trình âm nhạc, từ người mới bắt đầu đến người chơi chuyên nghiệp.',
    group: collection('Piano', 2, 'Piano Điện'),
    preferred: 'YDP-145',
    cta: 'Khám phá nhạc cụ',
    to: '/products'
  },
  {
    eyebrow: 'BỘ SƯU TẬP GUITAR',
    title: 'Tìm chất âm\ncủa riêng bạn.',
    copy: 'Từ những hợp âm đầu tiên đến những buổi biểu diễn, hãy chọn cây đàn phù hợp với bạn.',
    group: collection('Guitar', 1, 'Acoustic'),
    preferred: 'Taylor 214ce',
    cta: 'Khám phá guitar'
  },
  {
    eyebrow: 'GÓC SÁNG TẠO',
    title: 'Từng nhịp điệu.\nMột nguồn cảm hứng.',
    copy: 'Khám phá bộ gõ, trống điện và những lựa chọn để xây dựng không gian luyện tập của bạn.',
    group: collection('Trống', 4),
    preferred: 'TD-07KV',
    cta: 'Khám phá bộ gõ'
  }
];
const priceBands = [
  ['Dưới 5 triệu', null, 4999999],
  ['5 – dưới 10 triệu', 5000000, 9999999],
  ['10 – dưới 20 triệu', 10000000, 19999999],
  ['20 – dưới 50 triệu', 20000000, 49999999],
  ['50 – dưới 100 triệu', 50000000, 99999999],
  ['Từ 100 triệu', 100000000, null]
];
const norm = text => String(text || '').toLocaleLowerCase('vi-VN').normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd');
function inGroup(p, g) {
  return Number(p.categoryId) === g.categoryId && (g.terms ? g.terms.some(t => norm(p.name).includes(norm(t))) : !g.q || norm(p.name).includes(norm(g.q)));
}
function groupUrl(g) {
  const params = new URLSearchParams({
    categoryId: String(g.categoryId)
  });
  if (g.q) params.set('q', g.q);
  return `/products?${params}`;
}
function prefer(items, hint) {
  return hint && items.find(p => norm(p.name).includes(norm(hint))) || items.find(p => Number(p.stock) > 0) || items[0];
}
function unique(items) {
  return [...new Map(items.map(p => [String(p.id), p])).values()];
}
function Photo({
  product,
  className = '',
  eager = false,
  local = false
}) {
  if (!product) return <div className={'msh-photo-placeholder ' + className} aria-hidden="true">
    <Music2 size={40} strokeWidth={1.2} />
  </div>;
  const image = local ? exactLocalPhoto(product) || mediaForProduct(product).main : mediaForProduct(product).main;
  return <img
    key={product.id + image}
    className={className}
    src={image}
    alt={product.name}
    loading={eager ? 'eager' : 'lazy'}
    decoding="async"
    {...photoAttributes(image)}
    onError={e => repairPhotoError(e, product)}
  />;
}
function SectionTitle({
  kicker,
  title,
  to,
  label = 'Xem tất cả'
}) {
  return <div className="msh-section-title">
    <div>
      <span className="msh-kicker">
        {kicker}
      </span>
      <h2>
        {title}
      </h2>
    </div>
    {to && <Link className="msh-text-link" to={to}>
      {label}
      <ArrowRight size={17} />
    </Link>}
  </div>;
}
function Shelf({
  group,
  products,
  reverse
}) {
  const items = products.filter(p => inGroup(p, group));
  if (!items.length) return null;
  const cover = prefer(items, group.cover);
  return <section
    className={'msh-shelf' + (reverse ? ' msh-reverse' : '') + (items.length < 3 ? ' msh-shelf-compact' : '')}
    aria-label={group.title}
  >
    <div className="msh-collection">
      <div className="msh-collection-photo">
        <Photo product={cover} local />
      </div>
      <div className="msh-collection-copy">
        <span className="msh-kicker">
          {group.kicker}
        </span>
        <h2>
          {group.title}
        </h2>
        <p>
          {group.copy}
        </p>
        <Link
          to={group.terms ? "/products?categoryId=2&q=Piano+C%C6%A1" : groupUrl(group)}
          className="msh-button msh-button-light"
        >{group.terms ? "Xem piano cơ" : "Xem bộ sưu tập"} <ArrowRight size={17} /></Link>
        {group.terms && <Link to="/products?categoryId=2&q=Grand+Piano" className="msh-collection-extra">Grand Piano <ArrowRight size={14} /></Link>}
      </div>
    </div>
    <div className="msh-shelf-products">
      <div className="msh-shelf-heading">
        <span>{items.length} sản phẩm</span>
        <Link to={groupUrl(group)} className="msh-text-link">Khám phá thêm <ArrowRight size={15} /></Link>
      </div>
      <div className={"msh-shelf-grid" + (items.length < 3 ? " msh-shelf-few" : "")}>
        {items.slice(0, 6).map(p => <ProductCard p={p} key={p.id} />)}
      </div>
    </div>
  </section>;
}
function ProductSection({
  title,
  kicker,
  products,
  loading,
  empty,
  error,
  onRetry,
  to = '/products'
}) {
  return <section className="msh-section">
    <SectionTitle title={title} kicker={kicker} to={to} />
    <RequestError message={error} onRetry={onRetry} stale={products.length > 0} />
    {loading && products.length > 0 && <p className="muted small" role="status">Đang cập nhật…</p>}
    {products.length ? <div className="msh-product-grid" aria-busy={loading}>
      {products.slice(0, 8).map(p => <ProductCard p={p} key={p.id} />)}
    </div> : loading ? <ProductSkeleton gridClass="msh-product-grid" count={8} /> : !error && <p className="msh-status">
      {empty}
    </p>}
  </section>;
}
export function Home() {
  const [catalog, setCatalog] = useState([]),
    [featured, setFeatured] = useState([]),
    [hot, setHot] = useState([]),
    [best, setBest] = useState([]),
    [articles, setArticles] = useState([]);
  const [loading, setLoading] = useState(true),
    [err, setErr] = useState(''),
    [retry, setRetry] = useState(0),
    [slide, setSlide] = useState(0);
  const [trendLoading, setTrendLoading] = useState(true),
    [trendErrors, setTrendErrors] = useState({});
  useEffect(() => {
    let alive = true;
    const abort = new AbortController();
    const config = {
      signal: abort.signal
    };
    setLoading(true);
    setErr('');
    setTrendLoading(true);
    setTrendErrors({});
    // The API clamps size to 100. Follow pagination so category counts stay accurate.
    async function loadCatalog() {
      try {
        const first = (await api.get('/catalog/products?size=100&page=0', config)).data;
        if (!Array.isArray(first?.content)) throw new Error('Dữ liệu catalog không hợp lệ');
        const rows = [...first.content];
        for (let page = 1; page < Number(first.totalPages || 0); page++) {
          const next = (await api.get(`/catalog/products?size=100&page=${page}`, config)).data;
          if (!Array.isArray(next?.content)) throw new Error('Dữ liệu catalog không hợp lệ');
          rows.push(...next.content);
        }
        if (alive) setCatalog(unique(rows));
      } catch (e) {
        if (alive) setErr(loadError(e));
      } finally {
        if (alive) setLoading(false);
      }
    }
    loadCatalog();
    const request = (url, setter, key) => api.get(url, config).then(r => {
      if (alive) setter(Array.isArray(r.data) ? r.data : r.data?.content || []);
    }).catch(e => {
      if (alive) setTrendErrors(previous => ({
        ...previous,
        [key]: loadError(e)
      }));
    });
    Promise.all([
      request('/catalog/products?featured=true&size=8', setFeatured, 'featured'),
      request('/trends/hot?limit=6', setHot, 'hot'),
      request('/trends/best-sellers?limit=6', setBest, 'best')
    ]).finally(() => {
      if (alive) setTrendLoading(false);
    });
    request('/articles', setArticles, 'articles');
    return () => {
      alive = false;
      abort.abort();
    };
  }, [retry]);
  const current = heroSlides[slide];
  const heroAsset = ['hero-piano', 'hero-acoustic', 'hero-drum-electric'][slide];
  const next = direction => setSlide(i => (i + direction + heroSlides.length) % heroSlides.length);
  return <div className="msh-home">
    <section className="msh-hero" aria-label="Bộ sưu tập MusicStore">
      <div className="container msh-hero-inner" key={slide}>
        <div className="msh-hero-text">
          <span className="msh-kicker">
            {current.eyebrow}
          </span>
          <h1>
            {current.title.split('\n').map((t, i) => <span key={t} className={i ? 'msh-hero-accent' : ''}>
              {t}
            </span>)}
          </h1>
          <p>
            {current.copy}
          </p>
          <div className="msh-hero-actions">
            <Link to={current.to || groupUrl(current.group)} className="msh-button msh-button-gold">
              {current.cta}
              <ArrowRight size={19} />
            </Link>
            <Link to="/ai" className="msh-button msh-button-outline"><Sparkles size={18} /> AI tư vấn</Link>
          </div>
        </div>
        <div className={"msh-hero-visual msh-hero-scene scene-" + slide}>
          <div className="msh-hero-image">
            <img
              src={LOCAL_PHOTO(heroAsset)}
              alt={current.group.title + " – ảnh minh họa bộ sưu tập"}
              fetchPriority="high"
              decoding="async"
            />
          </div>
          <Link className="msh-hero-caption" to={groupUrl(current.group)}>
            <span>
              <small>BỘ SƯU TẬP MUSICSTORE</small>
              <strong>
                {current.group.title}
              </strong>
            </span>
            <ArrowRight size={20} />
          </Link>
        </div>
      </div>
      <div className="container msh-hero-controls">
        <button aria-label="Bộ sưu tập trước" onClick={() => next(-1)}>
          <ChevronLeft size={21} />
        </button>
        <div className="msh-dots">
          {heroSlides.map((s, i) => <button
            key={s.eyebrow}
            aria-label={`Xem bộ sưu tập ${i + 1}`}
            aria-current={slide === i ? 'true' : undefined}
            className={slide === i ? 'active' : ''}
            onClick={() => setSlide(i)}
          />)}
        </div>
        <button aria-label="Bộ sưu tập tiếp theo" onClick={() => next(1)}>
          <ChevronRight size={21} />
        </button>
      </div>
    </section>
    <div className="msh-service">
      <div className="container msh-service-grid">
        {[
          [ShieldCheck, 'Thông tin minh bạch', 'Giá và thông số rõ ràng'],
          [Truck, 'Giao hàng tận nơi', 'Theo dõi đơn hàng trực tuyến'],
          [Headphones, 'Tư vấn nhạc cụ', 'Hỗ trợ chọn đàn phù hợp'],
          [Music2, 'Nghe thử âm thanh', 'Trải nghiệm âm sắc minh họa']
        ].map(([Icon, title, copy]) => <div key={title}>
          <Icon size={26} strokeWidth={1.5} />
          <span>
            <strong>
              {title}
            </strong>
            <small>
              {copy}
            </small>
          </span>
        </div>)}
      </div>
    </div>
    <div className="container msh-main">
      <section className="msh-section msh-discovery">
        <SectionTitle
          kicker="KHÁM PHÁ BỘ SƯU TẬP"
          title="Tìm đúng nhạc cụ cho bạn"
          to="/products"
          label="Tất cả nhạc cụ"
        />
        <RequestError message={err} onRetry={() => setRetry(x => x + 1)} stale={catalog.length > 0} />
        {loading && !catalog.length && <ProductSkeleton gridClass="msh-category-grid" count={6} />}
        {(catalog.length > 0 || (!loading && !err)) && <div className="msh-category-grid" aria-busy={loading}>
          {groups.map(g => {
            const items = catalog.filter(p => inGroup(p, g));
            const p = prefer(items);
            return <Link to={groupUrl(g)} className="msh-category" key={g.title}>
              <div className="msh-category-image">
                <Photo product={p} local />
              </div>
              <strong>
                {g.title}
              </strong>
              <span>{items.length} sản phẩm <ArrowRight size={14} /></span>
            </Link>;
          })}
        </div>}
        <div className="msh-budget">
          <span><Tag size={19} /> Tìm theo ngân sách</span>
          <div>
            {priceBands.map(([label, min, max]) => {
              const params = new URLSearchParams();
              if (min != null) params.set('minPrice', min);
              if (max != null) params.set('maxPrice', max);
              return <Link key={label} to={'/products?' + params}>
                {label}
              </Link>;
            })}
          </div>
        </div>
      </section>
      <InstrumentQuiz />
      <div className="msh-offer">
        <Tag size={22} />
        <div>
          <strong>Khám phá ưu đãi hiện có</strong>
          <span>Xem chương trình khuyến mãi và sản phẩm đang giảm giá.</span>
        </div>
        <Link className="msh-text-link" to="/promotions">Xem khuyến mãi <ArrowRight size={17} /></Link>
      </div>
      <ProductSection
        kicker="LỰA CHỌN CỦA MUSICSTORE"
        title="Nhạc cụ nổi bật"
        products={featured}
        error={trendErrors.featured}
        onRetry={() => setRetry(x => x + 1)}
        loading={trendLoading}
        empty={trendErrors.featured ? 'Không tải được sản phẩm nổi bật.' : 'Chưa có sản phẩm nổi bật.'}
      />
      {catalog.length > 0 && <div className="msh-collections" aria-busy={loading}>
        {shelves.map((g, i) => <Shelf
          key={g.title}
          group={g}
          products={catalog}
          reverse={i % 2 === 1}
        />)}
      </div>}
      <ProductSection
        kicker="XU HƯỚNG · 30 NGÀY"
        title="Nhạc cụ được quan tâm"
        products={hot}
        error={trendErrors.hot}
        onRetry={() => setRetry(x => x + 1)}
        loading={trendLoading}
        empty={trendErrors.hot ? 'Không tải được thống kê lượt xem.' : 'Chưa có lượt xem ghi nhận trong 30 ngày.'}
      />
      <ProductSection
        kicker="BEST SELLER · 30 NGÀY"
        title="Nhạc cụ bán chạy"
        products={best}
        error={trendErrors.best}
        onRetry={() => setRetry(x => x + 1)}
        loading={trendLoading}
        empty={trendErrors.best ? 'Không tải được thống kê bán chạy.' : 'Chưa có đơn giao thành công trong 30 ngày.'}
      />
      <section className="msh-ai">
        <div className="msh-ai-icon">
          <Sparkles size={48} strokeWidth={1.3} />
        </div>
        <div>
          <span className="msh-kicker">TRỢ LÝ MUSICSTORE</span>
          <h2>Chưa biết nên chọn nhạc cụ nào?</h2>
          <p>Chia sẻ ngân sách, trình độ và nhu cầu của bạn. Trợ lý AI giúp tìm những sản phẩm phù hợp trong cửa hàng.</p>
        </div>
        <Link className="msh-button msh-button-light" to="/ai">Trò chuyện với AI <ArrowRight size={18} /></Link>
      </section>
      <section className="msh-section">
        <SectionTitle
          kicker="GÓC KIẾN THỨC"
          title="Hiểu nhạc cụ. Yêu âm nhạc."
          to="/articles"
          label="Xem bài viết"
        />
        <div className="msh-article-grid">
          {articles.slice(0, 3).map(a => <Link key={a.id} to={`/articles/${a.id}`} className="msh-article">
            <div className="msh-article-photo">
              {a.thumbnailUrl ? <img
                src={resolvePhotoUrl(a.thumbnailUrl)}
                alt=""
                loading="lazy"
                onError={e => {
                  if (e.currentTarget.getAttribute('src') !== LOCAL_PHOTO('acoustic')) e.currentTarget.src = LOCAL_PHOTO('acoustic');
                }}
              /> : <BookOpen size={36} />}
            </div>
            <div>
              <span className="msh-kicker">KIẾN THỨC ÂM NHẠC</span>
              <h3>
                {a.title}
              </h3>
              <p>
                {a.summary}
              </p>
              <span className="msh-text-link">Đọc bài viết <ArrowRight size={15} /></span>
            </div>
          </Link>)}
        </div>
        {!articles.length && <Link className="msh-text-link" to="/articles"><BookOpen size={18} /> Khám phá góc kiến thức MusicStore <ArrowRight size={17} /></Link>}
      </section>
    </div>
  </div>;
}
