import { useEffect, useState } from 'react';
import { api } from '../api';
import { BadgeCheck, BookOpen, ChevronRight, CheckCircle2, ClipboardList, Info, ShieldAlert } from 'lucide-react';
import { mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
import { editorialForProduct } from '../productEditorial';
import { faqForProduct } from '../productFaq';
import { expandedProductFor } from '../expandedProductContent';

// Mã danh mục/thương hiệu này tương ứng dữ liệu seed của musicstoredb_v2.sql.
// Nếu dữ liệu ngoài 20 sản phẩm mẫu được thêm sau này, giao diện vẫn dùng fallback.
const CATEGORY_NAMES = {
  1: 'Guitar',
  2: 'Piano',
  3: 'Keyboard & Organ',
  4: 'Trống',
  5: 'Violin',
  6: 'Ukulele',
  7: 'Nhạc cụ hơi',
  8: 'Nhạc cụ dân tộc',
  9: 'Phụ kiện',
  10: 'Audio & thiết bị'
};
const BRAND_NAMES = {
  1: 'Yamaha',
  2: 'Fender',
  3: 'Casio',
  4: 'Roland',
  5: 'Pearl',
  6: 'Kala',
  7: 'Suzuki',
  8: 'Ibanez',
  9: "D'Addario",
  10: 'Cordoba'
};
function formatAttribute(name, rawValue) {
  const value = String(rawValue ?? '').trim();
  if (!value) return 'Chưa cập nhật';
  if (/^số phím$/i.test(name) && /^\d+$/.test(value)) return `${value} phím`;
  if (/^số dây$/i.test(name) && /^\d+$/.test(value)) return `${value} dây`;
  return value;
}
function technicalRows(p, variant) {
  const rows = [
    ['Tên sản phẩm', p.name],
    ['Danh mục', p.categoryName || CATEGORY_NAMES[Number(p.categoryId)] || 'Chưa cập nhật'],
    ['Thương hiệu', p.brandName || BRAND_NAMES[Number(p.brandId)] || 'Chưa cập nhật'],
    ['Mã phiên bản (SKU)', variant?.sku || 'Chưa cập nhật'],
    ['Phiên bản', variant?.name || 'Mặc định'],
    ['Chất liệu (cửa hàng)', p.material || 'Chưa cập nhật'],
    ['Xuất xứ (cửa hàng)', p.origin || 'Chưa cập nhật'],
    ['Trình độ phù hợp', p.skillLevel || 'Chưa cập nhật']
  ];
  if (variant?.color) rows.push(['Màu đang chọn', variant.color]);
  const used = new Set(rows.map(row => row[0].toLocaleLowerCase('vi')));
  for (const attribute of p.attributes || []) {
    if (!attribute?.name) continue;
    const name = String(attribute.name).trim();
    if (used.has(name.toLocaleLowerCase('vi'))) continue;
    used.add(name.toLocaleLowerCase('vi'));
    rows.push([name, formatAttribute(name, attribute.value)]);
  }
  return rows;
}
const chapterLabels = [
  'Điểm nổi bật',
  'Dành cho ai?',
  'Cảm giác chơi và chất âm',
  'Thông số kỹ thuật',
  'Giải thích thông số',
  'Ưu điểm và nhược điểm',
  'Phụ kiện đi kèm',
  'Những câu hỏi thường gặp'
];
function ArticleSection({
  id,
  number,
  title,
  children
}) {
  return <section className="ms-editorial-section" id={id} aria-labelledby={`${id}-heading`}>
    <div className="ms-editorial-heading">
      <span className="ms-editorial-heading-num">
        {String(number).padStart(2, '0')}
      </span>
      <h3 id={`${id}-heading`}>
        {title}
      </h3>
    </div>
    {children}
  </section>;
}
export default function ProductEditorial({
  p,
  chosen,
  override
}) {
  const [saved, setSaved] = useState(null),
    [loadError, setLoadError] = useState(false);
  useEffect(() => {
    setSaved(null);
    setLoadError(false);
    if (override !== undefined) return;
    const controller = new AbortController();
    api.get(`/catalog/products/${p.id}/editorial`, {
      signal: controller.signal
    }).then(r => {
      if (!controller.signal.aborted) setSaved(r.data.configured ? r.data.content : null);
    }).catch(() => {
      if (!controller.signal.aborted) setLoadError(true);
    });
    return () => controller.abort();
  }, [p.id, override]);
  const persisted = override || saved;
  const content = persisted || editorialForProduct(p);
  const expanded = expandedProductFor(p);
  const faqs = persisted?.faq || faqForProduct(p);
  const rows = technicalRows(p, chosen);
  const media = mediaForProduct(p);
  const mainImage = media.main;
  const sectionId = number => `thong-tin-san-pham-${p.id}-${number}`;
  const titles = [
    `Điểm nổi bật của ${p.name}`,
    `${p.name} dành cho ai?`,
    `Cảm giác chơi và chất âm`,
    `Thông số kỹ thuật ${p.name}`,
    'Giải thích thông số – Hiểu để chọn đúng',
    `Ưu điểm và nhược điểm của ${p.name}`,
    'Phụ kiện đi kèm & gợi ý bổ sung',
    `Những câu hỏi thường gặp về ${p.name}`
  ];
  return <article className="ms-editorial" aria-label={`Bài giới thiệu chi tiết ${p.name}`}>
    <div className="ms-editorial-grid">
      <aside className="ms-editorial-sidebar" aria-label={`Hình ảnh và thông tin nhanh của ${p.name}`}>
        <div className="ms-editorial-side-sticky">
          <div className="ms-editorial-side-photo">
            <img
              key={p.id + mainImage}
              src={mainImage}
              {...photoAttributes(mainImage)}
              onError={e => repairPhotoError(e, p)}
              alt={`${p.name} – hình ảnh sản phẩm`}
              loading="lazy"
            />
          </div>
          <div className="ms-editorial-side-copy">
            <strong>
              {p.name}
            </strong>
            <span>
              {p.categoryName || CATEGORY_NAMES[Number(p.categoryId)] || 'Nhạc cụ MusicStore'}
            </span>
            {media?.illustrative && <small>Hình minh họa. Xem bộ ảnh phía trên để chọn phiên bản.</small>}
          </div>
        </div>
      </aside>
      <div className="ms-editorial-main">
        <header className="ms-editorial-intro">
          <span className="ms-editorial-eyebrow"><BookOpen size={16} /> CẨM NANG CHỌN NHẠC CỤ</span>
          <h2>Khám phá chi tiết {p.name}</h2>
          <p>
            {content.intro}
          </p>
          {loadError && <p className="muted small">Chưa tải được nội dung cập nhật; đang hiển thị nội dung dự phòng.</p>}
          {expanded && <p className="ms-source-note">Ảnh và thông tin tham khảo: <a href={expanded.source} target="_blank" rel="noopener noreferrer">xem nguồn sản phẩm</a>. Xuất xứ theo lô, phụ kiện thực tế cần xác nhận với cửa hàng.</p>}
          <div className="ms-editorial-quick">
            <BadgeCheck size={21} aria-hidden="true" />
            <div>
              <strong>Tóm tắt nhanh</strong>
              <p>
                {content.quick}
              </p>
            </div>
          </div>
        </header>
        <nav className="ms-editorial-toc" aria-label="Nội dung bài viết">
          <strong><ClipboardList size={19} /> Nội dung bài viết</strong>
          <ol>
            {chapterLabels.map((label, i) => <li key={label}>
              <a href={`#${sectionId(i + 1)}`}>
                <span>{i + 1}.</span> {label}<ChevronRight size={15} />
              </a>
            </li>)}
          </ol>
        </nav>
        <ArticleSection id={sectionId(1)} number={1} title={titles[0]}>
          <div className="ms-editorial-highlights">
            {content.highlights.map((item, i) => <div className="ms-editorial-highlight" key={i}>
              <CheckCircle2 size={19} aria-hidden="true" />
              <p>
                {item}
              </p>
            </div>)}
          </div>
        </ArticleSection>
        <ArticleSection id={sectionId(2)} number={2} title={titles[1]}>
          <p className="ms-editorial-lead">Dưới đây là những nhóm người sử dụng có thể cân nhắc mẫu này theo công năng và thông tin cửa hàng.</p>
          <div className="ms-editorial-audience">
            {content.audience.map(([who, why], i) => <div key={i}>
              <strong>
                {who}
              </strong>
              <p>
                {why}
              </p>
            </div>)}
          </div>
        </ArticleSection>
        <ArticleSection id={sectionId(3)} number={3} title={titles[2]}>
          <div className="ms-editorial-prose">
            {content.experience.map((paragraph, i) => <p key={i}>
              {paragraph}
            </p>)}
          </div>
          <div className="ms-editorial-hint">
            <Info size={18} />
            <span>Hãy thử đàn hoặc nghe bản thu đúng model nếu có. Đoạn âm thanh minh họa phía trên không mặc nhiên là bản thu thực của sản phẩm.</span>
          </div>
        </ArticleSection>
        <ArticleSection id={sectionId(4)} number={4} title={titles[3]}>
          <p className="ms-editorial-lead">Bảng dưới đây dùng <strong>dữ liệu đang trả về từ API MusicStore</strong>, bao gồm thuộc tính và biến thể đang chọn, không dùng các con số kỹ thuật tự suy đoán.</p>
          {content.technicalNote && <p className="ms-editorial-prose" style={{
            whiteSpace: 'pre-wrap'
          }}>
            {content.technicalNote}
          </p>}
          <div className="ms-editorial-table-wrap">
            <table className="ms-editorial-table">
              <tbody>
                {rows.map(([label, value]) => <tr key={label}>
                  <th scope="row">
                    {label}
                  </th>
                  <td>
                    {value}
                  </td>
                </tr>)}
              </tbody>
            </table>
          </div>
          <div className="ms-editorial-hint">
            <Info size={18} />
            <span>Nếu thông số như kích thước, trọng lượng, công suất, polyphony hay cổng kết nối chưa có trong database, cần đối chiếu tài liệu chính thức của đúng model trước khi công bố.</span>
          </div>
        </ArticleSection>
        <ArticleSection id={sectionId(5)} number={5} title={titles[4]}>
          <p className="ms-editorial-lead">Một vài khái niệm kỹ thuật quan trọng giúp bạn hiểu ý nghĩa của thông số và chọn sản phẩm theo đúng nhu cầu.</p>
          <div className="ms-editorial-glossary">
            {content.explain.map(([term, explanation]) => <div key={term}>
              <strong>
                {term}
              </strong>
              <p>
                {explanation}
              </p>
            </div>)}
          </div>
        </ArticleSection>
        <ArticleSection id={sectionId(6)} number={6} title={titles[5]}>
          <div className="ms-editorial-comparison">
            <div className="ms-editorial-benefits">
              <h4><CheckCircle2 size={19} /> Ưu điểm</h4>
              <ul>
                {content.pros.map((item, i) => <li key={i}>
                  {item}
                </li>)}
              </ul>
            </div>
            <div className="ms-editorial-tradeoffs">
              <h4><ShieldAlert size={19} /> Điểm cần cân nhắc</h4>
              <ul>
                {content.cons.map((item, i) => <li key={i}>
                  {item}
                </li>)}
              </ul>
            </div>
          </div>
        </ArticleSection>
        <ArticleSection id={sectionId(7)} number={7} title={titles[6]}>
          <ul className="ms-editorial-extras">
            {content.extras.map((item, i) => <li key={i}>
              <CheckCircle2 size={17} />
              {item}
            </li>)}
          </ul>
          <p className="ms-editorial-conclusion">Bạn có thể chọn màu sắc/phiên bản phía trên, kiểm tra số lượng còn hàng và liên hệ nhân viên MusicStore nếu cần xác nhận thông số hoặc phụ kiện trước khi đặt mua.</p>
        </ArticleSection>
        <ArticleSection id={sectionId(8)} number={8} title={titles[7]}>
          <dl className="ms-editorial-faq" aria-label={`Câu hỏi thường gặp về ${p.name}`}>
            {faqs.map(([question, answer], index) => <div className="ms-editorial-faq-item" key={index}>
              <dt>
                {question}
              </dt>
              <dd>
                {answer}
              </dd>
            </div>)}
          </dl>
        </ArticleSection>
      </div>
    </div>
  </article>;
}
