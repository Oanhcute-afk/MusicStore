import { ProvinceSelect, canonicalProvince } from '../components/ShippingAddress';
import { useCart } from '../context/CartContext';
import { useSearchParams } from 'react-router-dom';
import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Bot, Send, Sparkles, Search, TrendingUp, Trophy, ShoppingCart, ShieldCheck, Settings2 } from 'lucide-react';
import { api, errorText, money, streamChat } from '../api';
import { useAuth } from '../context/AuthContext';
import { mediaForProduct, repairPhotoError, photoAttributes } from '../productMedia';
const suggestions = [
  'Gợi ý 5 nhạc cụ nhỏ gọn, dễ mang theo',
  'Tư vấn đàn guitar cho người mới dưới 4 triệu',
  'Những nhạc cụ nào phù hợp cho trẻ mới học?',
  'Tôi có 15 triệu, cần bộ guitar điện cho người mới',
  'Tư vấn bộ thu âm giọng hát dưới 15 triệu',
  'Nhạc cụ nào đang Best Seller?',
  'Đơn hàng gần nhất của tôi đang ở đâu?',
  'Nhạc cụ của tôi còn bảo hành bao lâu?',
  'Tôi còn những voucher nào?',
  'Tôi đã từng mua những nhạc cụ gì?',
  'Khiếu nại của tôi đã được xử lý chưa?'
];

/** All suggested products are rendered INSIDE the chat, never in a separate search form. */
function ProductChoices({
  products,
  onPrepare,
  busy
}) {
  if (!products?.length) return null;
  return <div className="ai-inline-products">
    {products.map(p => <article className="ai-inline-product" key={p.id}>
      <Link to={`/product/${p.id}`} title="Xem chi tiết">
        <img
          src={mediaForProduct(p).main}
          onError={e => repairPhotoError(e, p)}
          {...photoAttributes(mediaForProduct(p).main)}
          alt={p.name}
        />
      </Link>
      <div>
        <Link to={`/product/${p.id}`}>
          <strong>
            {p.name}
          </strong>
        </Link>
        <div className="muted small">Còn {p.stock} sản phẩm</div>
        <b>
          {money(p.price)}
        </b>
      </div>
      <button
        className="btn primary"
        type="button"
        disabled={busy}
        onClick={() => onPrepare(p)}
      >
        <ShoppingCart size={15} /> Chuẩn bị đơn
      </button>
    </article>)}
  </div>;
}
function BundleChoices({
  bundle,
  onReload
}) {
  const [busy, setBusy] = useState(false),
    [added, setAdded] = useState(false),
    [error, setError] = useState(''),
    [items, setItems] = useState(bundle.items),
    [options, setOptions] = useState([]),
    [valid, setValid] = useState(!bundle.kind),
    [loading, setLoading] = useState(false),
    [version, setVersion] = useState(0);
  const lock = useRef(false),
    ids = items.map(p => p.variantId).join(',');
  const total = items.reduce((sum, p) => sum + Number(p.price), 0);
  const constraints = {
    kind: bundle.kind,
    max: bundle.max,
    maxExclusive: bundle.maxExclusive,
    min: bundle.min,
    minExclusive: bundle.minExclusive,
    brand: bundle.brand
  };
  useEffect(() => {
    if (!bundle.kind) return;
    const ac = new AbortController();
    setLoading(true);
    setValid(false);
    setError('');
    api.post('/ai/bundle/options', {
      ...constraints,
      variantIds: ids.split(',').map(Number)
    }, {
      signal: ac.signal
    }).then(r => {
      if (ac.signal.aborted) return;
      setItems(r.data.items.map((p, i) => ({
        ...p,
        bundleRole: bundle.items[i].bundleRole
      })));
      setOptions(r.data.options);
      setValid(r.data.valid);
    }).catch(e => {
      if (!ac.signal.aborted) {
        setOptions([]);
        setError(errorText(e));
      }
    }).finally(() => {
      if (!ac.signal.aborted) setLoading(false);
    });
    return () => ac.abort();
  }, [ids, version, bundle.kind, bundle.max, bundle.min, bundle.brand]);
  function choose(i, id) {
    const next = options[i]?.find(p => String(p.variantId) === id);
    if (!next) return;
    setAdded(false);
    setValid(false);
    setItems(old => old.map((p, j) => j === i ? {
      ...next,
      bundleRole: p.bundleRole
    } : p));
  }
  async function addAll() {
    if (lock.current || added || loading || !valid) return;
    lock.current = true;
    setBusy(true);
    setError('');
    try {
      await api.post('/cart/bundle', {
        ...constraints,
        variantIds: items.map(p => p.variantId),
        expectedTotal: total
      });
      setAdded(true);
      await onReload();
    } catch (e) {
      setError(errorText(e));
      setValid(false);
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  return <section className="ai-bundle" aria-label={bundle.title}>
    <h3><ShoppingCart size={18} /> {bundle.title}</h3>
    {bundle.max != null && <p className="muted small">Ngân sách {bundle.maxExclusive ? 'dưới' : 'tối đa'} {money(bundle.max)}</p>}
    {items.map((p, i) => <article key={i} className="ai-bundle-item ms-custom-bundle">
      <Link to={`/product/${p.id}`}>
        <img
          src={mediaForProduct(p).main}
          onError={e => repairPhotoError(e, p)}
          {...photoAttributes(mediaForProduct(p).main)}
          alt={p.name}
        />
      </Link>
      <div>
        <small>
          {p.bundleRole}
        </small>
        {bundle.kind ? <select
          aria-label={`Thay đổi ${p.bundleRole}`}
          value={p.variantId}
          disabled={loading || busy}
          onChange={e => choose(i, e.target.value)}
        >
          {!(options[i] || []).some(x => x.variantId === p.variantId) && <option value={p.variantId}>
            {p.name}
          </option>}
          {(options[i] || []).map(x => <option key={x.variantId} value={x.variantId}>{x.name} · {x.variantName} · {money(x.price)}</option>)}
        </select> : <Link to={`/product/${p.id}`}>
          <strong>
            {p.name}
          </strong>
        </Link>}
        <small>{p.variantName} · SL 1 · Còn {p.stock}</small>
      </div>
      <b>
        {money(p.price)}
      </b>
    </article>)}
    <div className="ai-bundle-total">
      <span>Tổng giá bộ</span>
      <strong>
        {money(total)}
      </strong>
    </div>
    {bundle.max != null && valid && <p className="ms-quality-ok">✓ Còn {money(Number(bundle.max) - total)} trong ngân sách</p>}
    <p className="muted small">{bundle.note} Chưa gồm phí giao và voucher hóa đơn.</p>
    {loading && <p>Đang kiểm tra giá, tồn kho và tương thích…</p>}
    {error && <div className="alert error" role="alert">
      {error}
    </div>}
    {!valid && !loading && bundle.kind && <button
      type="button"
      className="btn outline small"
      disabled={busy}
      onClick={() => setVersion(v => v + 1)}
    >Kiểm tra lại bộ</button>}
    <div className="ai-bundle-actions">
      <button
        className="btn primary"
        type="button"
        disabled={busy || added || loading || !valid}
        onClick={addAll}
      >
        {busy ? 'Đang kiểm tra…' : added ? 'Đã thêm cả bộ' : 'Thêm cả bộ vào giỏ hàng'}
      </button>
      {added && <Link className="btn outline" to="/cart">Xem giỏ hàng</Link>}
    </div>
  </section>;
}
export default function AiAdvisor({
  compact = false,
  pageContext = null
} = {}) {
  const {
    user
  } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const {
    reload: reloadCart
  } = useCart();
  const conversation = useRef(null);
  if (!conversation.current) conversation.current = crypto.randomUUID();
  const pendingChat = useRef(null);
  useEffect(() => () => pendingChat.current?.abort(), []);
  const messageAreaRef = useRef(null);
  const draftRef = useRef(null);
  const [messages, setMessages] = useState([]);
  const [saveHistory, setSaveHistory] = useState(false),
    [savedChats, setSavedChats] = useState([]),
    [historyReady, setHistoryReady] = useState(false),
    [historyBusy, setHistoryBusy] = useState(false),
    [historyOpen, setHistoryOpen] = useState(!compact),
    [historyError, setHistoryError] = useState('');
  const historyCustomer = user?.role === 'CUSTOMER';
  const refreshHistory = async () => {
    if (!historyCustomer) return;
    const r = await api.get('/ai/history');
    setSavedChats(r.data || []);
  };
  useEffect(() => {
    let live = true;
    setSaveHistory(false);
    setSavedChats([]);
    setHistoryReady(false);
    setHistoryError('');
    if (historyCustomer) {
      Promise.all([api.get('/ai/history/settings'), api.get('/ai/history')]).then(([a, b]) => {
        if (live) {
          setSaveHistory(Boolean(a.data.enabled));
          setSavedChats(b.data || []);
          setHistoryReady(true);
        }
      }).catch(e => {
        if (live) setHistoryError(errorText(e));
      });
    }
    return () => {
      live = false;
    };
  }, [user?.id, historyCustomer]);
  async function changeHistory(on) {
    if (historyBusy || busy || draftBusy) return;
    if (!on && !confirm('Tắt lưu lịch sử sẽ xóa toàn bộ hội thoại đã lưu. Bạn có chắc không?')) return;
    setHistoryBusy(true);
    setHistoryError('');
    try {
      await api.put('/ai/history/settings', {
        enabled: on
      });
      setSaveHistory(on);
      if (!on) {
        setSavedChats([]);
        newConversation();
      } else await refreshHistory();
    } catch (e) {
      setHistoryError(errorText(e));
    } finally {
      setHistoryBusy(false);
    }
  }
  async function openSaved(id) {
    if (historyBusy || busy || draftBusy) return;
    setHistoryBusy(true);
    setHistoryError('');
    try {
      const {
        data
      } = await api.get(`/ai/history/${id}`);
      const last = data.at(-1);
      const type = last?.page_product_id ? 'product' : last?.page_article_id ? 'article' : null;
      const pageId = type ? Number(type === 'product' ? last.page_product_id : last.page_article_id) : null;
      let restored = null;
      if (type) {
        let name = type === 'product' ? `Nhạc cụ #${pageId}` : `Bài viết #${pageId}`;
        try {
          const r = await api.get(type === 'product' ? `/catalog/products/${pageId}` : `/articles/${pageId}`);
          name = r.data.name || r.data.title || name;
        } catch {/* unavailable page will be checked by backend */ }
        restored = {
          type,
          id: pageId,
          name
        };
      }
      newConversation();
      setRestoredPage(restored);
      previousContext.current = restored ? `${type}:${pageId}` : baseContextKey;
      conversation.current = id;
      setMessages(data.flatMap(t => [
        {
          role: 'user',
          text: t.question
        },
        {
          role: 'assistant',
          text: t.reply,
          mode: t.mode,
          sources: t.source_codes?.split(',').filter(Boolean) || [],
          products: [],
          historical: true
        }
      ]));
      setUseProduct(Boolean(restored));
      if (compact) setHistoryOpen(false);
    } catch (e) {
      setHistoryError(errorText(e));
    } finally {
      setHistoryBusy(false);
    }
  }
  async function removeSaved(id) {
    if (historyBusy || busy || draftBusy || !confirm('Xóa cuộc trò chuyện này?')) return;
    setHistoryBusy(true);
    try {
      await api.delete(`/ai/history/${id}`);
      if (conversation.current === id) newConversation();
      await refreshHistory();
    } catch (e) {
      setHistoryError(errorText(e));
    } finally {
      setHistoryBusy(false);
    }
  }
  async function renameSaved(chat) {
    if (historyBusy || busy || draftBusy) return;
    const title = prompt('Tên cuộc trò chuyện', chat.title);
    if (!title?.trim()) return;
    setHistoryBusy(true);
    try {
      await api.put(`/ai/history/${chat.id}/title`, {
        title: title.trim()
      });
      await refreshHistory();
    } catch (e) {
      setHistoryError(errorText(e));
    } finally {
      setHistoryBusy(false);
    }
  }
  const productParam = searchParams.get('productId'),
    articleParam = searchParams.get('articleId');
  const fullType = !compact && /^\d+$/.test(productParam || '') && !articleParam ? 'product' : !compact && /^\d+$/.test(articleParam || '') && !productParam ? 'article' : null;
  const fullId = fullType ? Number(fullType === 'product' ? productParam : articleParam) : null;
  const [fullInfo, setFullInfo] = useState(null);
  const [restoredPage, setRestoredPage] = useState(null);
  const baseContext = pageContext || (fullType ? {
    type: fullType,
    id: fullId,
    name: fullInfo?.type === fullType && fullInfo?.id === fullId ? fullInfo.name : fullType === 'product' ? 'Nhạc cụ đang mở' : 'Bài viết đang đọc'
  } : null);
  const baseContextKey = baseContext ? `${baseContext.type}:${baseContext.id}` : '';
  const context = restoredPage || baseContext;
  const contextKey = context ? `${context.type}:${context.id}` : '';
  const [useProduct, setUseProduct] = useState(Boolean(context));
  useEffect(() => {
    if (!fullType) return;
    let live = true;
    const abort = new AbortController();
    api.get(fullType === 'product' ? `/catalog/products/${fullId}` : `/articles/${fullId}`, {
      signal: abort.signal
    }).then(r => {
      if (live) setFullInfo({
        type: fullType,
        id: fullId,
        name: r.data.name || r.data.title
      });
    }).catch(() => { });
    return () => {
      live = false;
      abort.abort();
    };
  }, [fullType, fullId]);
  const [text, setText] = useState(compact ? '' : searchParams.get('q') || '');
  useEffect(() => {
    if (!compact && searchParams.has('q')) setText(searchParams.get('q').slice(0, 500));
  }, [searchParams, compact]);
  const previousContext = useRef(contextKey);
  useEffect(() => {
    if (previousContext.current !== contextKey) {
      previousContext.current = contextKey;
      newConversation();
      setUseProduct(Boolean(baseContext));
    }
  }, [contextKey]);
  useEffect(() => {
    setRestoredPage(null);
    previousContext.current = baseContextKey;
    newConversation();
    setUseProduct(Boolean(baseContext));
  }, [baseContextKey]);
  const [busy, setBusy] = useState(false);
  const [streamText, setStreamText] = useState(''),
    [streamProgress, setStreamProgress] = useState('');
  const [error, setError] = useState('');
  const [consent, setConsent] = useState(localStorage.getItem('musicstore_personalization') === 'true');
  const [draft, setDraft] = useState(null);
  const [draftBusy, setDraftBusy] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [addresses, setAddresses] = useState([]);
  const [quantity, setQuantity] = useState(1);
  const [chosenProduct, setChosenProduct] = useState(null);
  const [variantChoices, setVariantChoices] = useState([]);
  const [orderForm, setOrderForm] = useState({
    province: 'Hồ Chí Minh',
    recipientName: '',
    recipientPhone: '',
    shippingAddress: '',
    customerNote: '',
    paymentMethod: 'COD'
  });
  useEffect(() => {
    if (user?.role !== 'CUSTOMER') return;
    api.get('/auth/addresses').then(r => {
      setAddresses(r.data || []);
      const preferred = (r.data || []).find(x => x.isDefault) || (r.data || [])[0];
      if (preferred) fillAddress(preferred);
    }).catch(() => { });
    api.get('/auth/me').then(r => {
      setOrderForm(previous => ({
        ...previous,
        recipientName: previous.recipientName || r.data.fullName || '',
        recipientPhone: previous.recipientPhone || r.data.phone || ''
      }));
    }).catch(() => { });
  }, [user?.id, user?.role]);
  useEffect(() => {
    // Keep the newest answer / purchase draft visible within the single chat window.
    if (!messageAreaRef.current) return;
    const area = messageAreaRef.current;
    if (draft && draftRef.current) {
      // Show the START of a long order form (not only the confirmation button).
      area.scrollTop = Math.max(0, area.scrollHeight - draftRef.current.offsetHeight - 24);
    } else {
      area.scrollTop = area.scrollHeight;
    }
  }, [messages, busy, draft]);
  function fillAddress(address) {
    setOrderForm(previous => ({
      ...previous,
      province: canonicalProvince(address.province) || previous.province,
      recipientName: address.recipientName || previous.recipientName,
      recipientPhone: address.recipientPhone || previous.recipientPhone,
      shippingAddress: [address.addressLine, address.ward, address.district, address.province].filter(Boolean).join(', ')
    }));
    setConfirmed(false);
    const province = canonicalProvince(address.province);
    if (draft && province && province !== draft.province) prepare(chosenProduct, draft.variantId, province);
  }
  function newConversation() {
    pendingChat.current?.abort();
    pendingChat.current = null;
    setRestoredPage(null);
    previousContext.current = baseContextKey;
    setUseProduct(Boolean(baseContext));
    conversation.current = crypto.randomUUID();
    setMessages([]);
    setText('');
    setDraft(null);
    setConfirmed(false);
    setError('');
    setBusy(false);
    setChosenProduct(null);
    setVariantChoices([]);
    setQuantity(1);
  }
  useEffect(() => {
    newConversation();
    if (searchParams.has('q')) setText(searchParams.get('q').slice(0, 500));
  }, [user?.id]);
  function changeConsent(checked) {
    localStorage.setItem('musicstore_personalization', checked ? 'true' : 'false');
    setConsent(checked);
  }
  async function deleteProfile() {
    try {
      await api.delete('/behavior/me');
    } catch (err) {
      setError(errorText(err));
    }
  }

  /** ONE entry point for semantic search, ordinary AI questions and purchase requests. */
  async function send(value = text) {
    const question = value.trim();
    if (!question || busy || pendingChat.current || question.length > 500) return;
    // Page identity is a separate request field, never part of the budget parser.
    const pageFields = useProduct && context ? context.type === 'product' ? {
      pageProductId: context.id
    } : {
      pageArticleId: context.id
    } : {};
    const session = conversation.current;
    const abort = new AbortController();
    pendingChat.current = abort;
    setText('');
    setError('');
    setBusy(true);
    setStreamText('');
    setStreamProgress('Đang kết nối…');
    setMessages(previous => [...previous, {
      role: 'user',
      text: question
    }]);
    try {
      if (historyCustomer && saveHistory) {
        try {
          await api.post(`/ai/history/${session}`, {
            title: "Cuộc trò chuyện MusicStore"
          }, {
            signal: abort.signal
          });
        } catch (e) {
          if (abort.signal.aborted) return;
          setHistoryError('Không thể mở lịch sử: ' + errorText(e));
        }
      }
      // One endpoint returns concise advice and ONLY the verified matching product cards.
      const data = await streamChat({
        message: question,
        conversationId: session,
        ...pageFields
      }, abort.signal, (kind, value) => {
        if (abort.signal.aborted || session !== conversation.current) return;
        if (kind === 'progress') setStreamProgress(String(value));
        if (kind === 'delta') setStreamText(x => x + String(value));
      });
      if (abort.signal.aborted || session !== conversation.current) return;
      setMessages(previous => [
        ...previous,
        {
          role: 'assistant',
          text: data.reply,
          mode: data.mode,
          sources: data.sources || [],
          criteria: data.criteria,
          cached: data.cached === true,
          products: data.products || [],
          orderIntent: data.orderIntent,
          bundle: data.bundle,
          bundles: data.bundles
        }
      ]);
      if (historyCustomer && saveHistory) refreshHistory().catch(() => { });
    } catch (err) {
      if (abort.signal.aborted || session !== conversation.current) return;
      const description = err.code === 'ECONNABORTED' ? 'Gemini phản hồi quá lâu. Bạn có thể thử lại câu hỏi.' : errorText(err);
      setMessages(previous => [
        ...previous,
        {
          role: 'assistant',
          mode: 'error',
          text: description,
          products: []
        }
      ]);
    } finally {
      if (pendingChat.current === abort) pendingChat.current = null;
      if (!abort.signal.aborted && session === conversation.current) setBusy(false);
    }
  }
  async function prepare(product, variantId = null, province = orderForm.province) {
    if (user?.role !== 'CUSTOMER') {
      setError('Vui lòng đăng nhập tài khoản Customer để AI chuẩn bị đơn hàng.');
      return;
    }
    setDraftBusy(true);
    setError('');
    setDraft(null);
    setConfirmed(false);
    try {
      const detail = await api.get(`/catalog/products/${product.id}`);
      const options = (detail.data.variants || []).filter(v => v.stock >= quantity);
      if (!options.length) throw new Error('Sản phẩm hiện không đủ tồn kho');
      const chosen = options.find(v => v.id === variantId) || options[0];
      const {
        data
      } = await api.post('/ai/orders/drafts', {
        productId: product.id,
        variantId: chosen.id,
        quantity,
        province
      });
      setOrderForm(f => ({
        ...f,
        province: data.province
      }));
      setVariantChoices(options);
      setChosenProduct(product);
      setDraft(data);
    } catch (err) {
      setError(errorText(err));
    } finally {
      setDraftBusy(false);
    }
  }
  async function confirmOrder() {
    if (!draft || !confirmed || draftBusy || Number(quantity) !== Number(draft.quantity) || draft.province !== orderForm.province) return;
    setDraftBusy(true);
    setError('');
    try {
      const {
        data
      } = await api.post(`/ai/orders/drafts/${draft.token}/confirm`, orderForm, {
        timeout: 120000
      });
      setDraft(null);
      setConfirmed(false);
      setMessages(previous => [
        ...previous,
        {
          role: 'assistant',
          mode: 'guided-order',
          text: `Đã tạo đơn #${data.orderCode || data.orderId}. Đơn chưa thanh toán; bạn tự thanh toán theo phương thức đã chọn.`
        }
      ]);
      await reloadCart();
      navigate(`/order-confirmation/${data.orderId}`);
    } catch (err) {
      setError(errorText(err));
    } finally {
      setDraftBusy(false);
    }
  }
  return <div className={compact ? "ai-page ms-ai-compact" : "container section ai-page"}>
    <div className="page-heading">
      <h1>AI tư vấn và hỗ trợ đặt nhạc cụ</h1>
      <p>Tìm theo nhu cầu, hỏi đáp và chuẩn bị đơn hàng ngay trong một cuộc trò chuyện.</p>
    </div>
    <div className={compact ? 'ms-ai-history-layout compact' : 'ms-ai-history-layout'}>
      {historyCustomer && <aside className="ms-ai-history">
        <div className="section-title">
          <strong>Lịch sử hội thoại</strong>
          <button type="button" className="btn outline small" onClick={() => setHistoryOpen(v => !v)}>
            {historyOpen ? 'Ẩn' : 'Xem'}
          </button>
        </div>
        <label className="ms-ai-history-opt"><input
          type="checkbox"
          checked={saveHistory}
          disabled={!historyReady || historyBusy || busy || draftBusy}
          onChange={e => changeHistory(e.target.checked)}
        /> Lưu lịch sử AI</label>
        <small>Chỉ lưu nếu bật · 30 ngày kể từ lần trò chuyện cuối · tối đa 50 hội thoại, 60 lượt mỗi hội thoại. Không nhập mật khẩu hoặc thông tin thanh toán.</small>
        {historyError && <p className="alert error">
          {historyError}
        </p>}
        {historyOpen && saveHistory && <div className="ms-ai-history-list">
          <button
            type="button"
            className="btn primary small"
            disabled={busy || draftBusy || historyBusy}
            onClick={newConversation}
          >+ Cuộc trò chuyện mới</button>
          {!savedChats.length && <small>Chưa có hội thoại đã lưu.</small>}
          {savedChats.map(c => <div className="ms-ai-history-row" key={c.id}>
            <button
              type="button"
              className={'ms-ai-history-title ' + (conversation.current === c.id ? 'selected' : '')}
              disabled={busy || draftBusy || historyBusy}
              onClick={() => openSaved(c.id)}
            >
              {c.title}
              <small>
                {String(c.updated_at || '').slice(0, 10)}
              </small>
            </button>
            <button
              type="button"
              className="text-link"
              disabled={busy || draftBusy || historyBusy}
              onClick={() => renameSaved(c)}
            >Đổi tên</button>
            <button
              type="button"
              className="text-link danger"
              disabled={busy || draftBusy || historyBusy}
              onClick={() => removeSaved(c.id)}
            >Xóa</button>
          </div>)}
        </div>}
      </aside>}
      <section className="ai-chat-panel" aria-label="AI tư vấn, tìm kiếm ngữ nghĩa và hỗ trợ đặt hàng">
        <div className="ai-chat-header">
          <div className="ai-chat-title">
            <Bot size={22} aria-hidden="true" />
            <div>
              <h2>Trợ lý MusicStore</h2>
              <p>Hỏi về nhạc cụ, tìm sản phẩm phù hợp hoặc nhận tư vấn mua hàng.</p>
            </div>
          </div>
          <div className="ai-service-state">
            <button
              type="button"
              className="btn outline ai-new-conversation"
              disabled={busy || draftBusy}
              onClick={newConversation}
            >Cuộc trò chuyện mới</button>
          </div>
        </div>
        <details className="ai-chat-settings">
          <summary><Settings2 size={16} /> Gợi ý cá nhân hóa và quyền riêng tư</summary>
          <label className="ai-consent">
            <input type="checkbox" checked={consent} onChange={e => changeConsent(e.target.checked)} />
            <span>
              <b>Bật gợi ý cá nhân hóa</b>
              <small>Cho phép thống kê tìm kiếm, xem sản phẩm, thêm giỏ, đặt hàng và đánh giá.
                Có thể tắt và xóa dữ liệu bất kỳ lúc nào.</small>
              <small>Điều kiện tư vấn trong cuộc trò chuyện được giữ tạm thời tối đa 30 phút kể từ lần tìm kiếm gần nhất, độc lập với cá nhân hóa.</small>
            </span>
          </label>
          {consent && <div className="ai-personal-settings">
            <button type="button" className="btn outline" onClick={deleteProfile}>
              Xóa dữ liệu cá nhân hóa
            </button>
          </div>}
        </details>
        {context && <div className="ms-ai-context-box">
          <label className="ms-ai-product-context"><input
            type="checkbox"
            checked={useProduct}
            disabled={busy || draftBusy}
            onChange={e => setUseProduct(e.target.checked)}
          /> <span>
              {context.type === 'article' ? 'Đang đọc bài viết: ' : 'Đang xem nhạc cụ: '}
              {context.name}
            </span></label>
          {useProduct && <>
            <small className="ms-ai-context-help">AI tập trung vào trang này. Bỏ chọn để tìm nhạc cụ khác, tư vấn bộ hoặc đặt hàng bằng AI.</small>
            {messages.length === 0 && <div className="ms-ai-page-prompts">
              {(context.type === 'article' ? ['Tóm tắt bài viết này', 'Giải thích các ý chính dễ hiểu', 'Cho ví dụ thực hành từ bài viết'] : ['Tư vấn chi tiết nhạc cụ này', 'Nhạc cụ này phù hợp với ai?', 'Ưu điểm và hạn chế của mẫu này']).map(q => <button
                type="button"
                key={q}
                disabled={busy}
                onClick={() => send(q)}
              >
                {q}
              </button>)}
            </div>}
          </>}
        </div>}
        <div className="ai-examples" aria-label="Gợi ý câu hỏi">
          {(!useProduct || !context ? suggestions : []).map(suggestion => <button
            key={suggestion}
            type="button"
            disabled={busy}
            onClick={() => send(suggestion)}
          >
            <Sparkles size={15} /> {suggestion}
          </button>)}
        </div>
        <div className="ai-messages" aria-live="polite" ref={messageAreaRef}>
          {!messages.length && !draft && <div className="ai-welcome">
            <Bot size={28} />
            <strong>
              {useProduct && context ? context.type === 'article' ? 'Bạn muốn tìm hiểu gì về bài viết này?' : 'Bạn muốn biết gì về nhạc cụ đang xem?' : 'Xin chào! Bạn đang tìm nhạc cụ nào?'}
            </strong>
            <span>
              {useProduct && context ? 'Chọn câu hỏi gợi ý hoặc hỏi trực tiếp về nội dung trang.' : 'Ví dụ: “Tìm đàn dễ học dưới 3 triệu” rồi “Đặt hàng giúp tôi mẫu đầu tiên”.'}
            </span>
            <span className="muted small">Tìm kiếm ngữ nghĩa, tư vấn và đặt hàng đều dùng ô chat bên dưới.</span>
          </div>}
          {messages.map((message, index) => <div key={index} className={`ai-bubble ${message.role}`}>
            {message.role === 'assistant' && <small>
              {message.mode === 'page-gemini' ? message.cached ? 'Gemini · Kết quả vừa phân tích' : 'Gemini · Nội dung trang đang xem' : message.mode === 'page-catalog' ? 'Dữ liệu xác thực của trang' : message.mode === 'spring-ai-gemini' ? 'Spring AI · Gemini' : message.mode === 'personal-data' ? 'Tra cứu tài khoản · MariaDB' : message.mode === 'guided-order' ? 'Hỗ trợ tạo đơn' : message.mode === 'bundle-gemini' ? 'Bộ nhạc cụ · Gemini + catalog' : message.mode === 'bundle-advice' ? 'Bộ nhạc cụ · Catalog' : message.mode === 'error' ? 'Không thể xử lý' : 'MusicStore'}
            </small>}
            <p>
              {message.text}
            </p>
            {message.historical && <small>Nội dung đã lưu; hỏi lại để kiểm tra giá, tồn kho và gợi ý mới.</small>}
            {message.role === 'assistant' && (message.bundles?.length ? <div className="ms-bundle-options">
              {message.bundles.map(b => <BundleChoices key={b.title} bundle={b} onReload={reloadCart} />)}
            </div> : message.bundle ? <BundleChoices bundle={message.bundle} onReload={reloadCart} /> : <ProductChoices products={message.products} onPrepare={prepare} busy={draftBusy} />)}
            {message.role === 'assistant' && message.sources?.length > 0 && <section className="ms-ai-sources">
              <strong>Nguồn thông tin{message.historical ? ' (tại thời điểm trả lời)' : ''}</strong>
              {message.sources.map(s => <div key={s}><b>
                {{
                  MARIADB: 'MariaDB',
                  REDIS_VECTOR: 'Redis Vector Store',
                  GEMINI: 'Gemini',
                  GEMINI_CACHED: 'Gemini (kết quả đã phân tích)'
                }[s]}
              </b> · {{
                MARIADB: 'Dữ liệu hiện tại từ cửa hàng (sản phẩm, giá, tồn kho hoặc bài viết)',
                REDIS_VECTOR: 'Kết quả tìm kiếm ngữ nghĩa có tham gia xếp hạng',
                GEMINI: 'Phân tích và giải thích từ mô hình',
                GEMINI_CACHED: 'Phân tích đã lưu tạm, dữ liệu trang được kiểm tra lại'
              }[s]}</div>)}
            </section>}
          </div>)}
          {busy && <div className="ai-bubble assistant"><Bot size={15} /> {streamProgress || 'Đang xử lý…'}{streamText && <p style={{
            whiteSpace: 'pre-wrap'
          }}>
            {streamText}
          </p>}<button
            type="button"
            className="btn outline small"
            onClick={() => {
              pendingChat.current?.abort();
              pendingChat.current = null;
              setBusy(false);
              setStreamText('');
            }}
          >Dừng phản hồi</button><span hidden> {useProduct && context?.type === 'product' ? 'Đang đọc thông tin nhạc cụ và phân tích câu hỏi…' : useProduct && context?.type === 'article' ? 'Đang đọc và phân tích bài viết…' : 'Đang tư vấn và tìm sản phẩm...'}</span></div>}
          {draftBusy && !draft && <div className="ai-bubble assistant">Đang kiểm tra giá và tồn kho để chuẩn bị đơn...</div>}
          {draft && <div ref={draftRef} className="ai-draft-box" aria-label="Xem trước đơn hàng trong hội thoại">
            <h3><ShoppingCart size={19} /> Xem trước đơn: {chosenProduct?.name}</h3>
            <p>Bản nháp chưa phải đơn hàng. Chỉ tạo đơn sau khi bạn xác nhận.</p>
            {variantChoices.length > 1 ? <label className="ai-field">
              Chọn màu / biến thể
              <select
                value={draft.variantId}
                disabled={draftBusy}
                onChange={e => prepare(chosenProduct, Number(e.target.value))}
              >
                {variantChoices.map(variant => <option key={variant.id} value={variant.id}>
                  {variant.name} {variant.color ? `(${variant.color})` : ''} – {money(variant.price)}
                </option>)}
              </select>
            </label> : <p>Biến thể: <b>
              {draft.variantName}
            </b></p>}
            <div className="ai-quantity-picker">
              <label htmlFor="ai-quantity">Số lượng</label>
              <input
                id="ai-quantity"
                type="number"
                min="1"
                max="20"
                value={quantity}
                onChange={e => {
                  setQuantity(Math.max(1, Math.min(20, Number(e.target.value) || 1)));
                  setConfirmed(false);
                }}
              />
              {Number(quantity) !== Number(draft.quantity) && <button
                className="btn outline"
                type="button"
                disabled={draftBusy}
                onClick={() => prepare(chosenProduct, draft.variantId)}
              >
                Cập nhật số lượng
              </button>}
            </div>
            <p>Đơn giá: {money(draft.unitPrice)} · Phí giao: {money(draft.shippingFee)}</p>
            <p className="ai-draft-total">Tổng dự kiến: <b>
              {money(draft.total)}
            </b></p>
            <p className="muted small">Giá và tồn kho được kiểm tra lại khi xác nhận; bản nháp có hiệu lực 10 phút.</p>
            {user?.role !== 'CUSTOMER' && <p>Vui lòng <Link to="/login">đăng nhập Customer</Link> để tạo đơn.</p>}
            {addresses.length > 0 && <label className="ai-field">
              Địa chỉ đã lưu
              <select
                defaultValue=""
                onChange={e => {
                  const address = addresses.find(a => String(a.id) === e.target.value);
                  if (address) fillAddress(address);
                }}
              >
                <option value="">-- Nhập thủ công / dùng thông tin hiện có --</option>
                {addresses.map(address => <option value={address.id} key={address.id}>
                  {address.recipientName} – {address.addressLine}
                </option>)}
              </select>
            </label>}
            <label className="ai-field">
              Tên người nhận
              <input
                value={orderForm.recipientName}
                maxLength={150}
                onChange={e => setOrderForm(previous => ({
                  ...previous,
                  recipientName: e.target.value
                }))}
              />
            </label>
            <label className="ai-field">
              Số điện thoại
              <input
                value={orderForm.recipientPhone}
                maxLength={20}
                onChange={e => setOrderForm(previous => ({
                  ...previous,
                  recipientPhone: e.target.value
                }))}
              />
            </label>
            <label className="ai-field">Tỉnh/thành giao hàng (đổi tỉnh sẽ cập nhật phí)<ProvinceSelect
              value={orderForm.province}
              onChange={v => {
                if (v) {
                  setConfirmed(false);
                  prepare(chosenProduct, draft.variantId, v);
                }
              }}
            /></label>
            <p className="muted">Dự kiến {draft.deliveryMinDays}–{draft.deliveryMaxDays} ngày giao tới; địa chỉ phải kết thúc bằng tỉnh/thành đã chọn.</p>
            <label className="ai-field">
              Địa chỉ giao hàng
              <textarea
                rows={2}
                value={orderForm.shippingAddress}
                maxLength={500}
                onChange={e => setOrderForm(previous => ({
                  ...previous,
                  shippingAddress: e.target.value
                }))}
              />
            </label>
            <label className="ai-field">
              Phương thức khách tự thanh toán
              <select
                value={orderForm.paymentMethod}
                onChange={e => setOrderForm(previous => ({
                  ...previous,
                  paymentMethod: e.target.value
                }))}
              >
                <option value="COD">COD – Thanh toán khi nhận hàng</option>
                <option value="BANK_TRANSFER">Chuyển khoản – Chờ thanh toán (demo)</option>
                <option value="VNPAY">VNPay – Chờ thanh toán (demo)</option>
                <option value="MOMO">MoMo – Chờ thanh toán (demo)</option>
              </select>
            </label>
            <label className="ai-consent ai-confirm-check">
              <input type="checkbox" checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />
              <span>Tôi đã kiểm tra sản phẩm, số lượng, giá và địa chỉ; đồng ý tạo đơn chờ thanh toán.</span>
            </label>
            <div className="ai-order-actions">
              <button
                className="btn outline"
                type="button"
                onClick={() => {
                  setDraft(null);
                  setConfirmed(false);
                }}
              >Hủy bản nháp</button>
              <button
                className="btn primary"
                type="button"
                disabled={!confirmed || draftBusy || Number(quantity) !== Number(draft.quantity) || draft.province !== orderForm.province}
                onClick={confirmOrder}
              >
                {draftBusy ? 'Đang xử lý...' : 'Xác nhận tạo đơn (chưa thanh toán)'}
              </button>
            </div>
          </div>}
        </div>
        {error && <div className="alert error" role="alert">
          {error}
        </div>}
        <form
          className="ai-chat-form"
          onSubmit={e => {
            e.preventDefault();
            send();
          }}
        >
          <Search size={19} className="ai-composer-search-icon" aria-hidden="true" />
          <input
            value={text}
            onChange={e => setText(e.target.value)}
            maxLength={500}
            aria-label="Nhập câu hỏi cho AI tư vấn hoặc tìm kiếm ngữ nghĩa"
            placeholder="Hỏi AI, tìm nhạc cụ theo nhu cầu hoặc yêu cầu chuẩn bị đơn..."
          />
          <button className="btn primary" type="submit" disabled={busy || !text.trim()}>
            <Send size={17} /> {busy ? 'Đang xử lý' : 'Gửi'}
          </button>
        </form>
        <div className="ai-chat-privacy-note">
          <ShieldCheck size={14} /> AI không tự tạo đơn hay thanh toán khi chưa có xác nhận của bạn.
        </div>
      </section>
    </div>
    <div className="ai-feature-list">
      <span><TrendingUp size={16} /> Hot Trend từ lượt xem</span>
      <span><Trophy size={16} /> Best Seller từ đơn đã giao</span>
    </div>
  </div>;
}
