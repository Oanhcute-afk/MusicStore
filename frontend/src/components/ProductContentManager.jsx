import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
import { editorialForProduct } from '../productEditorial';
import { faqForProduct } from '../productFaq';
import ProductEditorial from './ProductEditorial';
import CatalogQuality from './CatalogQuality';
const sections = [
  ['1. Điểm nổi bật', 'highlights'],
  ['2. Dành cho ai?', 'audience'],
  ['3. Cảm giác chơi và chất âm', 'experience'],
  ['4. Thông số kỹ thuật', 'technicalNote'],
  ['5. Giải thích thông số', 'explain'],
  ['6. Ưu điểm và nhược điểm', 'pros', 'cons'],
  ['7. Phụ kiện đi kèm', 'extras'],
  ['8. Những câu hỏi thường gặp', 'faq']
];
const pairs = new Set(['audience', 'explain', 'faq']);
const pairLabels = {
  audience: ['Đối tượng', 'Lý do phù hợp'],
  explain: ['Thuật ngữ', 'Giải thích'],
  faq: ['Câu hỏi', 'Câu trả lời']
};
const labels = {
  highlights: 'Điểm nổi bật',
  experience: 'Nội dung trải nghiệm',
  pros: 'Ưu điểm',
  cons: 'Điểm cần cân nhắc',
  extras: 'Phụ kiện đi kèm / gợi ý'
};
function ArrayEditor({
  field,
  values,
  onChange
}) {
  const pair = pairs.has(field);
  const rows = values || [];
  return <div className="ms-content-array">
    <strong>
      {labels[field] || pairLabels[field]?.join(' / ')}
    </strong>
    {rows.map((entry, i) => <div key={i} className="ms-content-row">
      {pair ? <>
        <label>
          {pairLabels[field][0]}
          <input
            required
            maxLength={500}
            value={entry[0]}
            onChange={e => onChange(rows.map((x, j) => j === i ? [e.target.value, x[1]] : x))}
          />
        </label>
        <label>
          {pairLabels[field][1]}
          <textarea
            required
            maxLength={2000}
            rows={3}
            value={entry[1]}
            onChange={e => onChange(rows.map((x, j) => j === i ? [x[0], e.target.value] : x))}
          />
        </label>
      </> : <textarea
        required
        aria-label={`${labels[field]} ${i + 1}`}
        rows={3}
        maxLength={2000}
        value={entry}
        onChange={e => onChange(rows.map((x, j) => j === i ? e.target.value : x))}
      />}
      <button
        type="button"
        className="btn outline small"
        disabled={rows.length <= 1}
        onClick={() => onChange(rows.filter((_, j) => i !== j))}
      >Bỏ mục</button>
    </div>)}
    <button
      type="button"
      className="btn outline small"
      disabled={rows.length >= 20}
      onClick={() => onChange([...rows, pair ? ['', ''] : ''])}
    >+ Thêm nội dung</button>
  </div>;
}
export default function ProductContentManager() {
  const [products, setProducts] = useState([]),
    [keyword, setKeyword] = useState(''),
    [id, setId] = useState(''),
    [draft, setDraft] = useState(null),
    [original, setOriginal] = useState(''),
    [preview, setPreview] = useState(false),
    [error, setError] = useState(''),
    [success, setSuccess] = useState(''),
    [busy, setBusy] = useState(false),
    [loading, setLoading] = useState(false);
  const selected = products.find(p => String(p.id) === id);
  useEffect(() => {
    api.get('/admin/manage/products').then(r => setProducts(r.data || [])).catch(e => setError(errorText(e)));
  }, []);
  useEffect(() => {
    setDraft(null);
    setPreview(false);
    setSuccess('');
    setError('');
    if (!selected) return;
    const ac = new AbortController();
    setLoading(true);
    api.get(`/admin/editorials/${id}`, {
      signal: ac.signal
    }).then(r => {
      if (ac.signal.aborted) return;
      const value = r.data.configured ? r.data.content : {
        ...editorialForProduct(selected),
        technicalNote: '',
        faq: faqForProduct(selected)
      };
      setDraft(value);
      setOriginal(JSON.stringify(value));
      setSuccess(r.data.configured ? 'Đã tải nội dung từ MariaDB.' : 'Chưa có nội dung lưu; có thể chỉnh sửa bản gợi ý và lưu.');
    }).catch(e => {
      if (!ac.signal.aborted) setError(errorText(e));
    }).finally(() => {
      if (!ac.signal.aborted) setLoading(false);
    });
    return () => ac.abort();
  }, [id, selected]);
  const change = (key, value) => setDraft(old => ({
    ...old,
    [key]: value
  }));
  const dirty = Boolean(draft) && JSON.stringify(draft) !== original;
  async function save(e) {
    e.preventDefault();
    if (!draft || busy) return;
    const values = [
      draft.intro,
      draft.quick,
      ...draft.highlights,
      ...draft.audience.flat(),
      ...draft.experience,
      ...draft.explain.flat(),
      ...draft.pros,
      ...draft.cons,
      ...draft.extras,
      ...draft.faq.flat()
    ];
    if (values.some(v => !String(v || '').trim())) {
      setError('Vui lòng điền đầy đủ các nội dung đã thêm trong cả 8 phần.');
      return;
    }
    setBusy(true);
    setError('');
    setSuccess('');
    try {
      const r = await api.put(`/admin/editorials/${id}`, draft);
      setDraft(r.data.content);
      setOriginal(JSON.stringify(r.data.content));
      setSuccess('Đã lưu nội dung trong MariaDB. Redis sẽ tự đồng bộ ở chu kỳ tiếp theo.');
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  return <section className="admin-section">
    <div className="section-title">
      <div>
        <h2>Quản lý nội dung chi tiết nhạc cụ</h2>
        <p className="muted">Chỉnh sửa 8 phần giới thiệu, FAQ và ghi chú kỹ thuật trực tiếp trong database.</p>
      </div>
    </div>
    <div className="panel form-panel">
      <label>Tìm sản phẩm<input value={keyword} onChange={e => setKeyword(e.target.value)} placeholder="Tên hoặc SKU" /></label>
      <label>Nhạc cụ<select
        value={id}
        disabled={busy}
        onChange={e => {
          if (!dirty || window.confirm('Bỏ các thay đổi chưa lưu?')) setId(e.target.value);
        }}
      >
        <option value="">Chọn nhạc cụ</option>
        {products.filter(p => String(p.id) === id || `${p.name} ${p.skuCode}`.toLowerCase().includes(keyword.toLowerCase())).map(p => <option key={p.id} value={p.id}>{p.name} · {p.skuCode}</option>)}
      </select></label>
    </div>
    {error && <p className="alert error" role="alert">
      {error}
    </p>}
    {success && <p className="alert success">
      {success}
    </p>}
    {loading && <p>Đang tải nội dung…</p>}
    {draft && selected && <>
      <CatalogQuality id={id} version={original} />
      <form className="panel form-panel ms-content-form" onSubmit={save} noValidate>
        <h3>
          {selected.name}
        </h3>
        <label>Đoạn giới thiệu<textarea
          rows={4}
          required
          maxLength={2000}
          value={draft.intro}
          onChange={e => change('intro', e.target.value)}
        /></label>
        <label>Tóm tắt nhanh<textarea
          rows={3}
          required
          maxLength={2000}
          value={draft.quick}
          onChange={e => change('quick', e.target.value)}
        /></label>
        {sections.map(([title, ...fields]) => <details key={title} open={undefined}>
          <summary>
            {title}
          </summary>
          {fields.map(field => field === 'technicalNote' ? <label key={field}>Ghi chú bổ sung (bảng thông số vẫn lấy từ thuộc tính sản phẩm)<textarea
            rows={4}
            maxLength={2000}
            value={draft[field] || ''}
            onChange={e => change(field, e.target.value)}
          /></label> : <ArrayEditor
            key={field}
            field={field}
            values={draft[field]}
            onChange={v => change(field, v)}
          />)}
        </details>)}
        <div className="table-actions">
          <button type="button" className="btn outline" onClick={() => setPreview(v => !v)}>
            {preview ? 'Đóng xem trước' : 'Xem trước'}
          </button>
          <button type="submit" className="btn primary" disabled={busy}>
            {busy ? 'Đang lưu…' : 'Lưu nội dung sản phẩm'}
          </button>
        </div>
      </form>
      {preview && <div className="panel form-panel ms-content-preview">
        <h3>Xem trước nội dung chưa lưu</h3>
        <p className="muted small">Bảng thông số thực tế hiển thị từ Catalog khi khách xem sản phẩm.</p>
        <ProductEditorial
          p={{
            ...selected,
            image: selected.mainImageUrl
          }}
          override={draft}
        />
      </div>}
    </>}
  </section>;
}
