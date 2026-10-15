import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Sparkles, Scale, X } from 'lucide-react';
import { api, money, errorText } from '../api';
import { audioForProduct, mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
import { rankCompareCandidates, matchingCandidates, groupLabel, unknown, hasKnownDifference, showComparisonRow } from './compareCatalog.mjs';
import { selectionKey, matchesSelection, isCurrentComparison } from './comparisonSelection.mjs';
const text = v => unknown(v) ? 'Chưa có thông tin' : String(v);
const priceText = v => v == null ? 'Chưa có thông tin' : money(v);
export default function ProductCompare({
  product,
  initialSelection = [],
  globalMode = false,
  onSelectionChange
}) {
  const [candidates, setCandidates] = useState([]),
    [selected, setSelected] = useState(initialSelection),
    [choice, setChoice] = useState(''),
    [query, setQuery] = useState(''),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(true),
    [busy, setBusy] = useState(false),
    [answer, setAnswer] = useState(null),
    [aiBusy, setAiBusy] = useState(false);
  const [purpose, setPurpose] = useState("LEARN"),
    [differentOnly, setDifferentOnly] = useState(false),
    [comparableOnly, setComparableOnly] = useState(false),
    [hideEmpty, setHideEmpty] = useState(false);
  const container = useRef(null),
    alive = useRef(true),
    selection = useRef(initialSelection),
    request = useRef(null),
    adding = useRef(null);
  const currentIds = () => [product.id, ...selection.current.map(p => p.id)];
  function invalidateAdvice() {
    const previous = request.current;
    request.current = null;
    previous?.controller.abort();
    setAnswer(null);
    setAiBusy(false);
  }
  useEffect(() => {
    alive.current = true;
    const ac = new AbortController();
    async function load() {
      try {
        let list = [],
          page = 0,
          last = 1;
        do {
          const r = await api.get('/catalog/products', {
            params: {
              size: 100,
              page
            },
            signal: ac.signal
          });
          list.push(...(r.data.content || []));
          last = r.data.totalPages || 1;
          page++;
        } while (page < last && !ac.signal.aborted);
        if (ac.signal.aborted) return;
        setCandidates(rankCompareCandidates(product, list));
      } catch (e) {
        if (!ac.signal.aborted) setError(errorText(e));
      } finally {
        if (!ac.signal.aborted) setLoading(false);
      }
    }
    load();
    return () => {
      alive.current = false;
      ac.abort();
      request.current?.controller.abort();
      request.current = null;
      adding.current?.abort();
      adding.current = null;
    };
  }, [product.id]);
  const all = [product, ...selected];
  const ids = all.map(p => p.id),
    key = selectionKey(ids);
  const result = answer?.key === key && answer.purpose === purpose ? answer : null;
  const attrs = [...new Set(all.flatMap(p => (p.attributes || []).map(a => a.name)))].filter(Boolean);
  const visibleCandidates = matchingCandidates(candidates, all, query);
  const mixed = new Set(all.map(p => p.comparisonGroup || p.categoryId)).size > 1;
  const rows = [
    ['Danh mục', p => text(p.categoryName)],
    ['Dòng nhạc cụ', p => groupLabel(p)],
    ['Thương hiệu', p => text(p.brandName)],
    ['Giá bán', p => priceText(p.price)],
    ['Giá gốc', p => priceText(p.originalPrice)],
    ['Tồn kho', p => p.stock == null ? 'Chưa có thông tin' : `${p.stock} sản phẩm`],
    [
      'Đánh giá',
      p => p.ratingCount ? `${Number(p.ratingAverage).toFixed(1)}/5 (${p.ratingCount})` : 'Chưa có đánh giá'
    ],
    ['Trình độ', p => text(p.skillLevel)],
    ['Chất liệu', p => text(p.material)],
    ['Xuất xứ', p => text(p.origin)],
    ...attrs.map(n => [n, p => text(p.attributes?.find(a => a.name === n)?.value)])
  ];
  async function add() {
    if (!choice || selection.current.length >= 2 || adding.current) return;
    invalidateAdvice();
    setBusy(true);
    setError('');
    const ac = new AbortController();
    adding.current = ac;
    try {
      const r = await api.get('/catalog/products/' + choice, {
        signal: ac.signal
      });
      if (!alive.current || ac.signal.aborted || adding.current !== ac) return;
      if (!r.data || String(r.data.id) !== String(choice) || r.data.active === false || selection.current.some(p => String(p.id) === String(r.data.id)) || String(r.data.id) === String(product.id)) throw Error('Mẫu không hợp lệ');
      const next = [...selection.current, r.data].slice(0, 2);
      selection.current = next;
      setSelected(next);
      setChoice('');
      setQuery('');
      onSelectionChange?.([product, ...next]);
    } catch (e) {
      if (alive.current && !ac.signal.aborted) setError(errorText(e));
    } finally {
      if (adding.current === ac) {
        adding.current = null;
        if (alive.current) setBusy(false);
      }
    }
  }
  function remove(id) {
    invalidateAdvice();
    setError('');
    const next = selection.current.filter(p => String(p.id) !== String(id));
    selection.current = next;
    setSelected(next);
    setChoice('');
    setQuery('');
    onSelectionChange?.([product, ...next]);
  }
  async function advise() {
    const snapshot = currentIds();
    if (snapshot.length < 2 || snapshot.length > 3 || request.current || adding.current) return;
    setAiBusy(true);
    setAnswer(null);
    setError('');
    const job = {
      controller: new AbortController(),
      key: selectionKey(snapshot)
    };
    request.current = job;
    try {
      const r = await api.post('/ai/compare', {
        ids: snapshot,
        purpose
      }, {
        timeout: 55000,
        signal: job.controller.signal
      });
      if (!alive.current || !isCurrentComparison(job, request.current, currentIds())) return;
      if (!matchesSelection(snapshot, r.data.productIds)) throw Error('Kết quả AI không khớp các mẫu đang chọn. Vui lòng thử lại hoặc kiểm tra đã cập nhật Backend V3.');
      if (r.data.purpose !== purpose) throw Error("Kết quả không khớp mục đích đã chọn");
      setAnswer({
        key: job.key,
        purpose,
        reply: r.data.reply,
        mode: r.data.mode,
        reason: r.data.reason || '',
        sections: r.data.sections
      });
    } catch (e) {
      if (alive.current && request.current === job && !job.controller.signal.aborted) setError(errorText(e));
    } finally {
      if (request.current === job) {
        request.current = null;
        if (alive.current) setAiBusy(false);
      }
    }
  }
  return <section className="ms-compare panel" ref={container} aria-label="So sánh nhạc cụ">
    <div className="ms-compare-head">
      <div>
        <span className="eyebrow dark">CHỌN ĐÚNG NHẠC CỤ</span>
        <h2><Scale size={23} /> So sánh nhạc cụ</h2>
        <p>So sánh tối đa 3 nhạc cụ cùng hoặc khác dòng. Gợi ý ưu tiên mẫu cùng dòng, sau đó đến các lựa chọn khác.</p>
      </div>
      <span className="ms-compare-count">{all.length}/3 mẫu</span>
    </div>
    <div className="ms-compare-search">
      <input
        aria-label="Tìm nhạc cụ để so sánh"
        placeholder="Tìm theo tên, model hoặc loại nhạc cụ…"
        value={query}
        onChange={e => {
          setQuery(e.target.value);
          setChoice('');
        }}
        disabled={loading || all.length === 3 || busy}
      />
    </div>
    <div className="ms-compare-select">
      <select
        aria-label="Chọn nhạc cụ so sánh"
        value={choice}
        onChange={e => setChoice(e.target.value)}
        disabled={loading || all.length === 3 || busy}
      >
        <option value="">
          {loading ? 'Đang tải...' : visibleCandidates.length ? 'Chọn nhạc cụ bất kỳ' : 'Không tìm thấy nhạc cụ phù hợp'}
        </option>
        {visibleCandidates.map(p => <option value={p.id} key={p.id}>{p.name} · {groupLabel(p)} · {priceText(p.price)}</option>)}
      </select>
      <button
        type="button"
        className="btn primary"
        disabled={!choice || all.length === 3 || busy}
        onClick={add}
      >
        {busy ? 'Đang tải...' : 'Thêm so sánh'}
      </button>
    </div>
    {error && <p role="alert" className="alert error">
      {error}
    </p>}
    {all.length < 2 ? <p className="muted">Chọn thêm một mẫu để mở bảng so sánh chi tiết.</p> : <>
      <div className="ms-upgrade-filters" aria-label="Lọc thông số">
        <label><input type="checkbox" checked={differentOnly} onChange={e => setDifferentOnly(e.target.checked)} /> Chỉ hiện khác biệt</label>
        <label><input
          type="checkbox"
          checked={comparableOnly}
          onChange={e => setComparableOnly(e.target.checked)}
        /> Chỉ hiện thông số có thể đối chiếu</label>
        <label><input type="checkbox" checked={hideEmpty} onChange={e => setHideEmpty(e.target.checked)} /> Ẩn dòng thiếu toàn bộ dữ liệu</label>
      </div>
      <div className="ms-compare-table-wrap">
        <table className="ms-compare-table">
          <thead>
            <tr>
              <th scope="col">Thông tin</th>
              {all.map((p, i) => {
                let image = mediaForProduct(p).main;
                return <th scope="col" key={p.id}>
                  <div className="ms-compare-product">
                    {i > 0 && <button
                      className="ms-compare-remove"
                      type="button"
                      disabled={busy}
                      aria-label={'Bỏ ' + p.name}
                      onClick={() => remove(p.id)}
                    >
                      <X size={17} />
                    </button>}
                    <Link to={'/product/' + p.id}>
                      <img
                        src={image}
                        alt={p.name}
                        {...photoAttributes(image)}
                        onError={e => repairPhotoError(e, p)}
                      />
                      <strong>
                        {p.name}
                      </strong>
                    </Link>
                    {i === 0 && <small>
                      {globalMode ? 'Mẫu đối chiếu' : 'Đang xem'}
                    </small>}
                  </div>
                </th>;
              })}
            </tr>
          </thead>
          <tbody>
            {rows.map(([label, get], i) => {
              const vals = all.map(get),
                different = hasKnownDifference(vals);
              if (!showComparisonRow(vals, {
                differentOnly,
                comparableOnly,
                hideEmpty
              })) return null;
              return <tr key={label + i}>
                <th scope="row">
                  {label}
                </th>
                {vals.map((v, j) => <td key={all[j].id} className={unknown(v) ? 'ms-compare-unknown' : different ? 'different' : ''}>
                  {v}
                </td>)}
              </tr>;
            })}
            <tr>
              <th scope="row">Nghe thử</th>
              {all.map(p => <td key={p.id}>
                {audioForProduct(p) ? <audio
                  controls
                  preload="none"
                  src={audioForProduct(p)}
                  onPlay={e => container.current?.querySelectorAll('audio').forEach(a => {
                    if (a !== e.currentTarget) a.pause();
                  })}
                /> : 'Chưa có audio'}
              </td>)}
            </tr>
          </tbody>
        </table>
      </div>
      <p className="muted small">Nền vàng nhạt đánh dấu khác biệt giữa các giá trị đã biết. Ô chưa có thông tin không được coi là kém hơn. Âm thanh có thể là mẫu tổng hợp minh họa.</p>
      {mixed && <p className="ms-compare-mixed-note">Các nhạc cụ khác dòng có thông số chuyên biệt khác nhau. Hãy đối chiếu theo mục đích sử dụng, ngân sách và trải nghiệm chơi; một số thông số có thể không áp dụng hoặc chưa được cập nhật.</p>}
      <div className="ms-compare-ai">
        <div>
          <strong><Sparkles size={18} /> AI tư vấn nên chọn sản phẩm nào?</strong>
          <p>AI phân tích từng mẫu, đối chiếu thông số có thể so sánh và tư vấn theo ngân sách, trình độ, phong cách chơi.</p>
        </div>
        <fieldset className="ms-upgrade-purpose">
          <legend>Bạn muốn sử dụng nhạc cụ để làm gì?</legend>
          {[
            ['LEARN', 'Học nhạc từ đầu'],
            ['ACCOMPANY', 'Đệm hát'],
            ['HOME', 'Luyện tập tại nhà'],
            ['STAGE', 'Biểu diễn trên sân khấu'],
            ['RECORD', 'Thu âm và sáng tác']
          ].map(([v, l]) => <label key={v}>
            <input
              type="radio"
              name={'purpose-' + product.id}
              value={v}
              checked={purpose === v}
              onChange={() => {
                invalidateAdvice();
                setError('');
                setPurpose(v);
              }}
            />
            {l}
          </label>)}
        </fieldset>
        <button
          className="btn primary"
          type="button"
          onClick={advise}
          disabled={aiBusy || busy}
        >
          {aiBusy ? 'AI đang phân tích...' : result?.mode === 'catalog-fallback' && result?.reply ? 'Thử lại với AI' : 'Nhờ AI tư vấn'}
        </button>
        {aiBusy && <p className="ms-compare-progress" role="status">Đang phân tích {all.length} nhạc cụ đang chọn (tối đa khoảng 45 giây)...</p>}
        {result?.reply && <div className="ms-ai-reply" role="status">
          <div className="ms-compare-source">
            <Sparkles size={17} />
            <strong>{result.mode === 'spring-ai-gemini' ? 'Phân tích từ Gemini' : 'Tư vấn theo dữ liệu cửa hàng'} · {all.length} mẫu</strong>
          </div>
          <div className="ms-compare-reviewed">
            {all.map(p => <span key={p.id}>
              {p.name}
            </span>)}
          </div>
          {result.mode === 'catalog-fallback' && <p className="ms-compare-fallback-note">{result.reason === 'disabled' ? 'Gemini chưa được bật.' : result.reason === 'timeout' ? 'Gemini phản hồi quá thời gian chờ.' : result.reason === 'busy' ? 'Gemini đang bận xử lý yêu cầu khác.' : result.reason === 'incomplete' ? 'Gemini chưa phân tích đầy đủ các mẫu đang chọn.' : 'Gemini tạm thời không trả được kết quả.'} Dưới đây là gợi ý dựa trên thông số xác thực, không phải câu trả lời do Gemini tạo.</p>}
          {Array.isArray(result.sections) && result.sections.length > 0 ? <div className="ms-compare-sections">
            {result.sections.map((section, i) => <article
              key={i}
              className={'ms-compare-section ' + (section.kind === 'recommendation' ? 'recommendation' : '')}
            >
              <h3>
                {section.kind === 'model' ? `${i + 1}. ` : ''}
                {section.title}
              </h3>
              <div className="ms-compare-answer">
                {section.body}
              </div>
            </article>)}
          </div> : <div className="ms-compare-answer">
            {result.reply}
          </div>}
        </div>}
      </div>
    </>}
  </section>;
}
