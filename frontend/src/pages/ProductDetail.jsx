import { ProductSkeleton, RequestError, loadError } from '../components/LoadState.jsx';
import { CompareButton } from '../context/CompareContext';
import { confirmAction } from '../components/Feedback';
import FrequentlyBought from '../components/FrequentlyBought';
import ProductCompare from '../components/ProductCompare';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ArrowLeft, ArrowRight, ChevronLeft, ChevronRight, Check, Heart, Headphones, Image as ImageIcon, Maximize2, Minus, Plus, Pause, Play, Send, ShieldCheck, ShoppingCart, Star, Truck, Volume2, VolumeX, X } from 'lucide-react';
import { api, dateText, errorText, money, guestToken } from '../api';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { Loading, Notice } from '../components/Layout';
import ProductEditorial from '../components/ProductEditorial';
import RelatedProducts from '../components/RelatedProducts';
import { audioForProduct, mediaForProduct, variantColor, repairPhotoError, photoAttributes } from '../productMedia';
import { PRODUCT_VARIANT_PHOTOS } from '../productPhotoSources';
function Photo({
  url,
  product,
  frame = 1,
  className = '',
  ...props
}) {
  const image = url || mediaForProduct(product).main;
  return <img
    key={product.id + image}
    {...props}
    className={className}
    src={image}
    {...photoAttributes(image)}
    onError={e => repairPhotoError(e, product)}
  />;
}
function Gallery({
  p,
  chosen
}) {
  const media = useMemo(() => mediaForProduct(p), [p]);
  const isRedDemo = Number(p.id) === 3 && /đỏ|red/i.test(chosen?.color || chosen?.name || '');
  const exact = p.verifiedVariants?.find(v => String(v.id) === String(chosen?.id))?.image_url;
  const images = exact ? [exact, ...media.images.filter(x => x !== exact)] : isRedDemo ? [PRODUCT_VARIANT_PHOTOS['3-red']] : media.images;
  const illustrative = media.illustrative;
  const [selected, setSelected] = useState(0),
    [zoom, setZoom] = useState(false);
  const current = Math.max(0, Math.min(selected, images.length - 1));
  const move = useCallback(delta => setSelected(i => (i + delta + images.length) % images.length), [images.length]);
  useEffect(() => {
    setSelected(0);
    setZoom(false);
  }, [p.id, isRedDemo, exact]);
  useEffect(() => {
    if (!zoom) return;
    const key = e => {
      if (e.key === 'Escape') setZoom(false);
      if (e.key === 'ArrowLeft') move(-1);
      if (e.key === 'ArrowRight') move(1);
    };
    window.addEventListener('keydown', key);
    return () => window.removeEventListener('keydown', key);
  }, [zoom, move]);
  return <div className="ms-gallery">
    <div className="ms-photo-stage">
      <Photo
        url={images[current]}
        frame={current % 3 + 1}
        product={p}
        alt={`${p.name} - ảnh ${current + 1}`}
        className="ms-main-photo"
      />
      <span className="ms-photo-badge"><ImageIcon size={14} /> {current + 1} / {images.length}</span>
      <button
        className="ms-expand"
        type="button"
        aria-label="Xem ảnh lớn"
        title="Xem ảnh lớn"
        onClick={() => setZoom(true)}
      >
        <Maximize2 size={19} />
      </button>
      {images.length > 1 && <>
        <button
          className="ms-gallery-arrow prev"
          type="button"
          aria-label="Ảnh trước"
          onClick={() => move(-1)}
        >
          <ChevronLeft />
        </button>
        <button
          className="ms-gallery-arrow next"
          type="button"
          aria-label="Ảnh tiếp"
          onClick={() => move(1)}
        >
          <ChevronRight />
        </button>
      </>}
    </div>
    <div className="ms-thumbnail-list" aria-label="Danh sách ảnh sản phẩm">
      {images.map((url, i) => <button
        key={url}
        type="button"
        className={'ms-thumbnail ' + (i === current ? 'selected' : '')}
        onClick={() => setSelected(i)}
        aria-label={`Xem ảnh ${i + 1}`}
        aria-pressed={i === current}
      >
        <Photo
          url={url}
          frame={i % 3 + 1}
          product={p}
          alt={`Ảnh nhỏ ${i + 1}`}
        />
      </button>)}
    </div>
    {illustrative && <p className="ms-source-note">Ảnh tham khảo cùng nhóm, có thể khác model.</p>}
    {zoom && <div
      role="dialog"
      aria-modal="true"
      aria-label="Phóng to ảnh sản phẩm"
      className="ms-lightbox"
      onClick={() => setZoom(false)}
    >
      <button className="ms-lightbox-close" onClick={() => setZoom(false)} aria-label="Đóng ảnh">
        <X />
      </button>
      <button
        className="ms-lightbox-control"
        onClick={e => {
          e.stopPropagation();
          move(-1);
        }}
        aria-label="Ảnh trước"
      >
        <ChevronLeft />
      </button>
      <Photo
        url={images[current]}
        frame={current % 3 + 1}
        product={p}
        alt={`${p.name} ảnh phóng to`}
        onClick={e => e.stopPropagation()}
      />
      <button
        className="ms-lightbox-control"
        onClick={e => {
          e.stopPropagation();
          move(1);
        }}
        aria-label="Ảnh tiếp"
      >
        <ChevronRight />
      </button>
      <span className="ms-lightbox-count">{current + 1}/{images.length}</span>
    </div>}
  </div>;
}
function SoundPreview({
  product
}) {
  const audioRef = useRef(null);
  const defaultSrc = useMemo(() => audioForProduct({
    ...product,
    audioDemoUrl: null
  }), [product]);
  const originalSrc = useMemo(() => product.verifiedFacts?.recording_url || audioForProduct(product), [product]);
  const [src, setSrc] = useState(originalSrc),
    [playing, setPlaying] = useState(false);
  const [muted, setMuted] = useState(false),
    [volume, setVolume] = useState(.8);
  const [current, setCurrent] = useState(0),
    [duration, setDuration] = useState(0),
    [error, setError] = useState('');
  useEffect(() => {
    setSrc(originalSrc);
    setPlaying(false);
    setCurrent(0);
    setDuration(0);
    setError('');
    return () => {
      audioRef.current?.pause();
    };
  }, [originalSrc]);
  async function toggle() {
    const audio = audioRef.current;
    if (!audio) return;
    if (!audio.paused) {
      audio.pause();
      setPlaying(false);
      return;
    }
    try {
      await audio.play();
      setPlaying(true);
      setError('');
    } catch {
      setPlaying(false);
      setError('Không phát được audio. Vui lòng kiểm tra tệp âm thanh.');
    }
  }
  function handleError() {
    if (src !== defaultSrc) {
      setSrc(defaultSrc);
      setPlaying(false);
      setError('Tệp audio ngoài không tải được; đã chuyển sang đoạn nghe thử minh họa.');
    } else {
      setPlaying(false);
      setError('Không tìm thấy file nghe thử. Kiểm tra thư mục frontend/public/audio.');
    }
  }
  return <section className="ms-sound-card" aria-label="Nghe thử âm thanh nhạc cụ">
    <div className="ms-sound-title">
      <span className="ms-sound-icon">
        <Headphones size={21} />
      </span>
      <div>
        <strong>Nghe thử âm thanh</strong>
        <span>
          {/^\/audio\/audio-reference\.wav$/.test(src) ? 'Tín hiệu mẫu minh họa cho thiết bị thu/phát âm thanh' : /^\/audio\/[a-z-]+\.wav$/.test(src) ? 'Giai điệu tổng hợp minh họa loại nhạc cụ' : 'Mẫu âm thanh do cửa hàng cung cấp'}
        </span>
      </div>
    </div>
    <audio
      ref={audioRef}
      src={src}
      preload="metadata"
      onEnded={() => setPlaying(false)}
      onPause={() => setPlaying(false)}
      onPlay={() => setPlaying(true)}
      onError={handleError}
      onLoadedMetadata={e => setDuration(Number.isFinite(e.currentTarget.duration) ? e.currentTarget.duration : 0)}
      onTimeUpdate={e => setCurrent(e.currentTarget.currentTime)}
      muted={muted}
      volume={undefined}
    />
    <div className="ms-audio-controls">
      <button type="button" className="ms-play" onClick={toggle}>
        {playing ? <Pause size={17} fill="currentColor" /> : <Play size={17} fill="currentColor" />}
        {playing ? 'Tạm dừng' : 'Nghe thử'}
      </button>
      <input
        aria-label="Tua đoạn nghe thử"
        type="range"
        min="0"
        max={duration || 1}
        step="0.1"
        value={Math.min(current, duration || 1)}
        onChange={e => {
          if (audioRef.current) audioRef.current.currentTime = Number(e.target.value);
          setCurrent(Number(e.target.value));
        }}
      />
      <time>{Math.floor(current / 60)}:{String(Math.floor(current % 60)).padStart(2, '0')}</time>
      <button
        type="button"
        className="ms-sound-mute"
        title={muted ? 'Bật tiếng' : 'Tắt tiếng'}
        aria-label={muted ? 'Bật tiếng' : 'Tắt tiếng'}
        onClick={() => setMuted(v => !v)}
      >
        {muted ? <VolumeX size={19} /> : <Volume2 size={19} />}
      </button>
    </div>
    <div className="ms-sound-volume">
      <span>Âm lượng</span>
      <input
        aria-label="Âm lượng"
        type="range"
        min="0"
        max="1"
        step="0.05"
        value={volume}
        onChange={e => {
          const next = Number(e.target.value);
          setVolume(next);
          if (audioRef.current) audioRef.current.volume = next;
        }}
      />
    </div>
    <p className="ms-source-note">
      {product.verifiedFacts?.recording_url === src ? <>Bản ghi theo model do cửa hàng kiểm chứng. <a href={product.verifiedFacts.source_url} target="_blank" rel="noopener noreferrer">Xem nguồn</a></> : 'Âm thanh minh họa không phải bản ghi thực tế của đúng model.'}
    </p>
    {error && <p className="ms-inline-error" role="alert">
      {error}
    </p>}
  </section>;
}
function ReviewStars({
  rating = 0,
  size = 17
}) {
  return <span className="ms-stars" aria-label={`${rating} trên 5 sao`}>
    {Array.from({
      length: 5
    }, (_, i) => <Star key={i} size={size} fill={i < Math.round(rating) ? 'currentColor' : 'none'} />)}
  </span>;
}
function ReviewDialog({
  p,
  onClose,
  onCreated
}) {
  const {
    user
  } = useAuth(),
    nav = useNavigate();
  const [eligible, setEligible] = useState([]),
    [selected, setSelected] = useState('');
  const [rating, setRating] = useState(5),
    [content, setContent] = useState(''),
    [image, setImage] = useState(null);
  const [loading, setLoading] = useState(true),
    [busy, setBusy] = useState(false),
    [error, setError] = useState('');
  useEffect(() => {
    let active = true;
    if (user?.role !== 'CUSTOMER') {
      setLoading(false);
      return;
    }
    ;
    (async () => {
      try {
        const {
          data: orders
        } = await api.get('/orders');
        const delivered = orders.filter(o => o.status === 'DELIVERED');
        const details = await Promise.all(delivered.map(o => api.get(`/orders/${o.id}`).then(r => r.data)));
        const matching = details.flatMap(d => (d.items || []).filter(item => Number(item.refundedQuantity || 0) < Number(item.quantity) && (p.variants || []).some(v => Number(v.id) === Number(item.variantId))).map(item => ({
          id: item.id,
          orderCode: d.order.orderCode,
          productName: item.productName
        })));
        if (active) {
          setEligible(matching);
          setSelected(String(matching[0]?.id || ''));
        }
      } catch (e) {
        if (active) setError(errorText(e));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [p.id, user?.id]);
  useEffect(() => {
    const handler = e => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handler);
    return () => window.removeEventListener('keydown', handler);
  }, [onClose]);
  async function submit(e) {
    e.preventDefault();
    if (!selected) return;
    setBusy(true);
    setError('');
    try {
      const form = new FormData();
      form.append('orderItemId', selected);
      form.append('rating', rating);
      form.append('content', content.trim());
      if (image) form.append('image', image);
      await api.post('/reviews', form);
      onCreated();
      onClose();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  return <div className="ms-modal-backdrop" role="presentation" onMouseDown={onClose}>
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="ms-review-heading"
      className="ms-review-modal"
      onMouseDown={e => e.stopPropagation()}
    >
      <button className="ms-modal-close" onClick={onClose} aria-label="Đóng">
        <X />
      </button>
      <div className="ms-review-heading">
        <span className="eyebrow dark">CHIA SẺ TRẢI NGHIỆM</span>
        <h2 id="ms-review-heading">Viết đánh giá sản phẩm</h2>
        <p>
          {p.name}
        </p>
      </div>
      {user?.role !== 'CUSTOMER' ? <div className="ms-review-empty">
        <ShieldCheck size={27} />
        <p>Đăng nhập bằng tài khoản khách hàng và mua sản phẩm trước khi đánh giá.</p>
        <button className="btn primary" onClick={() => nav('/login')}>Đăng nhập</button>
      </div> : loading ? <Loading /> : eligible.length === 0 ? <div className="ms-review-empty">
        <ShoppingCart size={25} />
        <p>Bạn chưa có đơn hàng <strong>đã giao thành công</strong> chứa sản phẩm này. Theo UC010, chỉ khách đã mua và nhận hàng mới gửi đánh giá.</p>
        <Link className="btn outline" to="/orders">Xem đơn hàng của tôi</Link>
      </div> : <form onSubmit={submit} className="ms-review-form">
        <label>Chọn đơn mua đã nhận<select value={selected} onChange={e => setSelected(e.target.value)}>
          {eligible.map(x => <option value={x.id} key={x.id}>{x.orderCode} · {x.productName}</option>)}
        </select></label>
        <label>Chấm điểm của bạn</label>
        <div className="ms-star-picker" role="group" aria-label="Chọn số sao">
          {[1, 2, 3, 4, 5].map(n => <button
            key={n}
            type="button"
            aria-label={`${n} sao`}
            aria-pressed={rating === n}
            onClick={() => setRating(n)}
          >
            <Star size={31} fill={n <= rating ? 'currentColor' : 'none'} />
          </button>)}
          <strong>{rating}/5</strong>
        </div>
        <label>Nhận xét<textarea
          rows="4"
          maxLength="1500"
          value={content}
          onChange={e => setContent(e.target.value)}
          placeholder="Chia sẻ trải nghiệm sử dụng nhạc cụ..."
        /></label>
        <label>Chọn ảnh đánh giá (Không bắt buộc)<input
          type="file"
          accept="image/jpeg,image/png"
          onChange={e => {
            const file = e.target.files?.[0];
            if (file && file.size > 1048576) {
              setError('Ảnh tối đa 1 MB');
              e.target.value = '';
              setImage(null);
              return;
            }
            setImage(file || null);
            setError('');
          }}
        /></label>
        <p className="ms-source-note">Ảnh JPG hoặc PNG, tối đa 1 MB.</p>
        <Notice error={error} />
        <button className="btn primary full" disabled={busy}>
          {busy ? 'Đang gửi...' : 'Gửi đánh giá'}
        </button>
      </form>}
      {error && eligible.length === 0 && <Notice error={error} />}
    </div>
  </div>;
}
function Feedback({
  p,
  reviews,
  comments,
  onComment,
  onReview,
  onReviewReply
}) {
  const {
    user
  } = useAuth();
  const nav = useNavigate();
  const [tab, setTab] = useState('reviews'),
    [comment, setComment] = useState(''),
    [commentBusy, setCommentBusy] = useState(false),
    [error, setError] = useState('');
  const [reviewFilter, setReviewFilter] = useState('all'),
    [photoOnly, setPhotoOnly] = useState(false),
    [reviewSort, setReviewSort] = useState('newest'),
    [zoomPhoto, setZoomPhoto] = useState(null);
  const shownReviews = reviews.filter(r => (reviewFilter === 'all' || Number(r.rating) === Number(reviewFilter)) && (!photoOnly || r.imageUrl)).sort((a, b) => reviewSort === 'highest' ? b.rating - a.rating : reviewSort === 'lowest' ? a.rating - b.rating : reviewSort === 'oldest' ? new Date(a.createdAt) - new Date(b.createdAt) : new Date(b.createdAt) - new Date(a.createdAt));
  useEffect(() => {
    if (!zoomPhoto) return;
    const close = e => {
      if (e.key === 'Escape') setZoomPhoto(null);
    };
    document.addEventListener('keydown', close);
    return () => document.removeEventListener('keydown', close);
  }, [zoomPhoto]);
  const imageUrl = r => r.imageUrl?.startsWith('/api/') ? (api.defaults.baseURL || '/api').replace(/\/$/, '') + r.imageUrl.slice(4) : r.imageUrl;
  const [replyingId, setReplyingId] = useState(null);
  const [replyContent, setReplyContent] = useState('');
  const [replyBusy, setReplyBusy] = useState(false);
  const [deletingReview, setDeletingReview] = useState(null);
  async function deleteReview(r) {
    if (!r.mine || deletingReview !== null || !(await confirmAction("Xóa đánh giá này? Ảnh và phản hồi của cửa hàng (nếu có) cũng sẽ bị xóa. Bạn có thể viết lại đánh giá nếu đơn đủ điều kiện."))) return;
    setDeletingReview(r.id);
    setError('');
    try {
      await api.delete(`/reviews/${r.id}`);
      await onReviewReply();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setDeletingReview(null);
    }
  }
  const canReplyReview = ['STAFF', 'STAFF_LEADER', 'ADMIN'].includes(user?.role);
  const canModerateReview = ['ADMIN', 'STAFF_LEADER'].includes(user?.role);
  async function hideReview(r) {
    if (!canModerateReview || !(await confirmAction('Ẩn đánh giá này? Nội dung gốc được giữ để kiểm duyệt.'))) return;
    try {
      await api.put(`/staff/reviews/${r.id}/visibility`, {
        visible: false
      });
      await onReviewReply();
    } catch (e) {
      setError(errorText(e));
    }
  }
  const total = reviews.length;
  const avg = total ? reviews.reduce((s, r) => s + Number(r.rating || 0), 0) / total : 0;
  async function sendQuestion(e) {
    e.preventDefault();
    if (!user) {
      nav('/login');
      return;
    }
    ;
    if (!comment.trim()) return;
    setCommentBusy(true);
    setError('');
    try {
      await api.post('/comments', {
        productId: Number(p.id),
        content: comment.trim()
      });
      setComment('');
      await onComment();
    } catch (e) {
      setError(errorText(e));
    } finally {
      setCommentBusy(false);
    }
  }
  async function submitStaffReviewReply(e, review) {
    e.preventDefault();
    const content = replyContent.trim();
    if (!content || replyBusy) return;
    setReplyBusy(true);
    setError('');
    try {
      await api.put(`/staff/reviews/${review.id}/reply`, {
        content
      });
      await onReviewReply();
      setReplyingId(null);
      setReplyContent('');
    } catch (err) {
      setError(errorText(err));
    } finally {
      setReplyBusy(false);
    }
  }
  return <section className="ms-feedback" id="danh-gia">
    <div className="ms-section-heading">
      <div>
        <span className="eyebrow dark">CỘNG ĐỒNG MUA SẮM</span>
        <h2>Đánh giá & hỏi đáp</h2>
      </div>
      <span className="ms-feedback-count">{total} đánh giá</span>
    </div>
    <div className="ms-rating-panel">
      <div className="ms-rating-summary">
        <strong>
          {avg.toFixed(1)}
          <span> / 5</span>
        </strong>
        <ReviewStars rating={avg} size={22} />
        <small>Dựa trên {total} đánh giá đã duyệt</small>
      </div>
      <div className="ms-rating-bars">
        {[5, 4, 3, 2, 1].map(n => {
          const count = reviews.filter(r => Number(r.rating) === n).length;
          return <div key={n} className="ms-rating-row">
            <span>{n} <Star size={13} fill="currentColor" /></span>
            <div>
              <span style={{
                width: `${total ? count / total * 100 : 0}%`
              }} />
            </div>
            <small>
              {count}
            </small>
          </div>;
        })}
      </div>
      <div className="ms-rating-actions">
        <p>Đã sử dụng sản phẩm? Hãy chia sẻ cảm nhận với mọi người.</p>
        <button className="btn primary" type="button" onClick={onReview}>★ Viết đánh giá</button>
        <button
          className="btn outline"
          type="button"
          onClick={() => {
            setTab('questions');
            document.getElementById('feedback-tabs')?.scrollIntoView({
              behavior: 'smooth',
              block: 'center'
            });
          }}
        >Đặt câu hỏi</button>
      </div>
    </div>
    <div className="ms-feedback-tabs" id="feedback-tabs">
      <button
        type="button"
        className={tab === 'reviews' ? 'active' : ''}
        onClick={() => setTab('reviews')}
      >Đánh giá <span>
          {total}
        </span></button>
      <button
        type="button"
        className={tab === 'questions' ? 'active' : ''}
        onClick={() => setTab('questions')}
      >Hỏi đáp <span>
          {comments.length}
        </span></button>
    </div>
    {error && tab === 'reviews' && <Notice error={error} />}
    {tab === 'reviews' ? <div className="ms-feedback-list">
      <div className="ms-review-filters">
        <div className="ms-review-filter-buttons">
          {['all', '5', '4', '3', '2', '1'].map(v => <button
            type="button"
            key={v}
            className={reviewFilter === v ? 'active' : ''}
            aria-pressed={reviewFilter === v}
            onClick={() => setReviewFilter(v)}
          >
            {v === 'all' ? 'Tất cả' : v + ' sao'}
          </button>)}
          <button
            type="button"
            className={photoOnly ? 'active' : ''}
            aria-pressed={photoOnly}
            onClick={() => setPhotoOnly(x => !x)}
          >Có hình ảnh</button>
        </div>
        <label>Sắp xếp<select value={reviewSort} onChange={e => setReviewSort(e.target.value)}>
          <option value="newest">Mới nhất</option>
          <option value="oldest">Cũ nhất</option>
          <option value="highest">Điểm cao nhất</option>
          <option value="lowest">Điểm thấp nhất</option>
        </select></label>
        <small className="muted">{shownReviews.length}/{reviews.length} đánh giá</small>
      </div>
      {zoomPhoto && <div
        className="ms-review-lightbox"
        role="dialog"
        aria-modal="true"
        aria-label="Ảnh đánh giá"
        onClick={() => setZoomPhoto(null)}
      >
        <button
          type="button"
          autoFocus
          className="ms-lightbox-close"
          aria-label="Đóng ảnh"
          onClick={() => setZoomPhoto(null)}
        >
          <X />
        </button>
        <img src={zoomPhoto} alt="Ảnh đánh giá phóng to" onClick={e => e.stopPropagation()} />
      </div>}
      {shownReviews.length ? shownReviews.map(r => <article className="ms-feedback-item" key={r.id}>
        <div className="ms-review-avatar">
          {(r.customerName || 'Khách hàng').trim().split(/\s+/).at(-1)?.charAt(0).toUpperCase() || 'K'}
        </div>
        <div>
          <div className="ms-review-author">
            <b>
              {r.customerName || 'Khách hàng MusicStore'}
            </b>
            <span><Check size={13} /> Đã mua hàng</span>
            {r.mine && user?.role === 'CUSTOMER' && <button
              type="button"
              className="btn outline small ms-review-delete"
              disabled={deletingReview !== null}
              onClick={() => deleteReview(r)}
            >
              {deletingReview === r.id ? 'Đang xóa…' : 'Xóa đánh giá'}
            </button>}
          </div>
          <ReviewStars rating={r.rating} />
          <p>
            {r.content || 'Khách hàng đã chấm điểm sản phẩm.'}
          </p>
          {r.imageUrl && <button
            type="button"
            className="ms-review-photo-button"
            onClick={() => setZoomPhoto(imageUrl(r))}
            aria-label="Phóng to ảnh đánh giá"
          >
            <img
              className="ms-review-photo"
              src={imageUrl(r)}
              alt="Ảnh khách hàng đánh giá"
              loading="lazy"
            />
          </button>}
          {r.staffReply && <div className="ms-staff-review-reply">
            <strong><ShieldCheck size={15} aria-hidden="true" /> Phản hồi từ MusicStore</strong>
            <p>
              {r.staffReply}
            </p>
            {r.repliedAt && <small className="muted">
              {dateText(r.repliedAt)}
            </small>}
          </div>}
          {canReplyReview && <div className="ms-inline-review-reply">
            {canModerateReview && <button type="button" className="btn outline small" onClick={() => hideReview(r)}>Ẩn đánh giá</button>}
            <button
              type="button"
              className="btn outline small"
              onClick={() => {
                if (replyingId === r.id) {
                  setReplyingId(null);
                } else {
                  setReplyingId(r.id);
                  setReplyContent(r.staffReply || '');
                  setError('');
                }
              }}
            >
              {r.staffReply ? 'Sửa trả lời' : 'Trả lời'}
            </button>
            {replyingId === r.id && <form onSubmit={e => submitStaffReviewReply(e, r)}>
              <textarea
                rows={3}
                maxLength={2000}
                aria-label="Nội dung phản hồi đánh giá"
                placeholder="Viết phản hồi từ cửa hàng..."
                value={replyContent}
                onChange={e => setReplyContent(e.target.value)}
              />
              <button type="submit" className="btn primary small" disabled={replyBusy || !replyContent.trim()}>
                {replyBusy ? 'Đang gửi...' : 'Gửi phản hồi'}
              </button>
            </form>}
          </div>}
          <small className="muted">
            {dateText(r.createdAt)}
          </small>
        </div>
      </article>) : <div className="ms-feedback-empty">
        <Star size={32} />
        <b>
          {reviews.length ? "Không có đánh giá phù hợp" : "Chưa có đánh giá nào"}
        </b>
        <p>
          {reviews.length ? "Hãy thử bộ lọc khác." : "Hãy là người đầu tiên đánh giá sau khi nhận hàng."}
        </p>
      </div>}
    </div> : <div className="ms-feedback-list">
      <form className="ms-ask-form" onSubmit={sendQuestion}>
        <label htmlFor="ms-comment-box">Câu hỏi của bạn</label>
        <textarea
          id="ms-comment-box"
          rows="3"
          value={comment}
          onChange={e => setComment(e.target.value)}
          placeholder="Hãy hỏi về kích thước, chất liệu, âm thanh hoặc bảo hành..."
        />
        <button className="btn primary" disabled={commentBusy || !comment.trim()} type="submit"><Send size={16} /> Gửi câu hỏi</button>
        <Notice error={error} />
      </form>
      {comments.map(c => <div className="ms-feedback-item" key={c.id}>
        <div className="ms-review-avatar">?</div>
        <div>
          <strong>{c.parentId ? '↳ Phản hồi của cửa hàng / khách hàng' : 'Khách hàng / nhân viên'} #{c.authorId}</strong>
          <p>
            {c.content}
          </p>
          <small className="muted">
            {dateText(c.createdAt)}
          </small>
        </div>
      </div>)}
      {!comments.length && <p className="muted">Chưa có câu hỏi nào.</p>}
    </div>}
  </section>;
}
export default function ProductDetail() {
  const [queryParams] = useSearchParams();
  const requestedTab = ['reviews', 'compare'].includes(queryParams.get('tab')) ? queryParams.get('tab') : 'details';
  const {
    id
  } = useParams(),
    nav = useNavigate(),
    {
      add,
      items: cartItems
    } = useCart(),
    {
      user
    } = useAuth();
  const [p, setP] = useState(null),
    [variantId, setVariantId] = useState(''),
    [qty, setQty] = useState(1);
  const [trendStats, setTrendStats] = useState(null);
  const buyArea = useRef(null),
    [sticky, setSticky] = useState(false),
    purchaseLock = useRef(false),
    [stickyMessage, setStickyMessage] = useState('');
  useEffect(() => {
    if (!p || !buyArea.current) return;
    const update = () => {
      const box = buyArea.current?.getBoundingClientRect();
      const header = document.querySelector('.topbar')?.getBoundingClientRect().bottom || 0;
      setSticky(Boolean(box && box.bottom <= Math.max(0, header)));
    };
    update();
    window.addEventListener('scroll', update, {
      passive: true
    });
    window.addEventListener('resize', update);
    return () => {
      window.removeEventListener('scroll', update);
      window.removeEventListener('resize', update);
      setSticky(false);
    };
  }, [p?.id]);
  useEffect(() => {
    document.body.classList.toggle('ms-has-sticky-buy', sticky);
    return () => document.body.classList.remove('ms-has-sticky-buy');
  }, [sticky]);
  const [reviews, setReviews] = useState([]),
    [comments, setComments] = useState([]);
  const [error, setError] = useState(''),
    [success, setSuccess] = useState(''),
    [busy, setBusy] = useState(false),
    [reviewOpen, setReviewOpen] = useState(false),
    [activeInfoTab, setActiveInfoTab] = useState('details');
  const [compareVisited, setCompareVisited] = useState(false);
  const [productRetry, setProductRetry] = useState(0);
  useEffect(() => {
    setCompareVisited(false);
  }, [id]);
  useEffect(() => {
    if (activeInfoTab === 'compare') setCompareVisited(true);
  }, [activeInfoTab, id]);
  const showReviews = () => {
    setActiveInfoTab('reviews');
    window.requestAnimationFrame(() => document.getElementById('ms-product-info-tabs')?.scrollIntoView({
      behavior: 'smooth',
      block: 'start'
    }));
  };
  const reviewGeneration = useRef(0);
  const loadReviews = useCallback(() => {
    const request = ++reviewGeneration.current;
    return api.get(`/reviews/product/${id}`).then(r => {
      if (request === reviewGeneration.current) setReviews(r.data || []);
    });
  }, [id, user?.id]);
  const loadComments = useCallback(() => api.get(`/comments/product/${id}`).then(r => setComments(r.data || [])), [id]);
  useEffect(() => {
    let active = true;
    setP(null);
    setReviews([]);
    setError('');
    setSuccess('');
    setQty(1);
    setActiveInfoTab(requestedTab);
    api.get(`/catalog/products/${id}`).then(r => {
      if (active) {
        setP(r.data);
        setVariantId(String(r.data.variants?.[0]?.id || ''));
        api.get(`/catalog/products/${id}/facts`).then(f => {
          if (active) setP(old => old && String(old.id) === String(id) ? {
            ...old,
            verifiedFacts: f.data.facts,
            verifiedVariants: f.data.variants
          } : old);
        }).catch(() => { });
      }
    }).catch(e => {
      if (active) setError(loadError(e));
    });
    loadReviews().catch(() => { });
    loadComments().catch(() => { });
    // StrictMode may call effects twice; MariaDB unique index guarantees 1 view/browser/day.
    api.post(`/trends/products/${id}/view`, {
      visitorId: guestToken()
    }).then(r => {
      if (active) setTrendStats(r.data);
    }).catch(console.error);
    return () => {
      active = false;
    };
  }, [id, loadReviews, loadComments, requestedTab, productRetry]);
  useEffect(() => {
    if (p && requestedTab !== 'details') {
      const timer = setTimeout(() => document.getElementById('ms-product-info-tabs')?.scrollIntoView({
        block: 'start',
        behavior: 'smooth'
      }), 100);
      return () => clearTimeout(timer);
    }
  }, [p, requestedTab]);
  useEffect(() => {
    if (p && user?.role === 'CUSTOMER' && String(p.id) === String(id)) api.post(`/account/view-history/${p.id}`).catch(() => { });
  }, [p?.id, id, user?.id, user?.role]);
  if (!p || String(p.id) !== String(id)) return <div className="container section">
    <RequestError message={error} onRetry={() => setProductRetry(x => x + 1)} />
    {!error && <ProductSkeleton detail />}
  </div>;
  const chosen = (p.variants || []).find(v => String(v.id) === variantId);
  const available = Number(chosen?.stock || 0);
  const colorVariants = (p.variants || []).filter(v => variantColor(v));
  const selectedColor = chosen?.color || chosen?.name || 'Màu tiêu chuẩn';
  async function addCart(buyNow = false) {
    if (purchaseLock.current) return;
    if (!chosen || qty < 1 || qty > available) {
      setError(`Vui lòng chọn số lượng trong khoảng 1–${available}.`);
      setStickyMessage(`Vui lòng chọn số lượng trong khoảng 1–${available}.`);
      return;
    }
    if (buyNow && cartItems.some(x => Number(x.variantId) === Number(chosen.id)) && !(await confirmAction('Biến thể này đã có trong giỏ. Mua ngay sẽ gộp số lượng hiện có và số lượng vừa chọn. Tiếp tục?'))) return;
    purchaseLock.current = true;
    setBusy(true);
    setError('');
    setSuccess('');
    setStickyMessage('');
    try {
      await add(Number(chosen.id), qty);
      setSuccess('Đã thêm nhạc cụ vào giỏ hàng!');
      setStickyMessage('Đã thêm vào giỏ hàng.');
      if (buyNow) {
        if (!user) {
          nav('/cart');
          return;
        }
        const r = await api.get('/cart');
        const line = r.data.find(x => Number(x.variantId) === Number(chosen.id));
        if (!line) throw new Error('Đã thêm hàng; hãy kiểm tra giỏ hàng.');
        sessionStorage.setItem('musicstore_cart_checkout_ids', JSON.stringify([line.id]));
        nav('/checkout');
      }
    } catch (e) {
      setError(errorText(e));
      setStickyMessage(errorText(e));
    } finally {
      purchaseLock.current = false;
      setBusy(false);
    }
  }
  async function like() {
    if (!user) {
      nav('/login');
      return;
    }
    ;
    setError('');
    try {
      await api.post(`/wishlist/${id}`);
      setSuccess('Đã thêm vào danh sách yêu thích');
      setStickyMessage('Đã thêm vào danh sách yêu thích.');
    } catch (e) {
      setError(errorText(e));
    }
  }
  return <div className="container ms-detail-page">
    <nav className="ms-breadcrumb" aria-label="Điều hướng">
      <Link to="/">Trang chủ</Link>
      <ChevronRight size={14} />
      <Link to="/products">Nhạc cụ</Link>
      <ChevronRight size={14} />
      {p.categoryName && <>
        <Link to={`/products?categoryId=${p.categoryId}`}>
          {p.categoryName}
        </Link>
        <ChevronRight size={14} />
      </>}
      <span>
        {p.name}
      </span>
    </nav>
    <div className="ms-purchase-layout">
      <Gallery p={p} chosen={chosen} />
      <div className="ms-purchase-details">
        <span className="ms-product-type">NHẠC CỤ CHÍNH HÃNG · MUSICSTORE</span>
        <h1>
          {p.name}
        </h1>
        <div className="ms-top-rating">
          <ReviewStars
            rating={reviews.length ? reviews.reduce((sum, r) => sum + Number(r.rating), 0) / reviews.length : 0}
          />
          <strong>
            {(reviews.length ? reviews.reduce((sum, r) => sum + Number(r.rating), 0) / reviews.length : 0).toFixed(1)}
          </strong>
          <a
            href="#danh-gia"
            onClick={e => {
              e.preventDefault();
              showReviews();
            }}
          >{reviews.length} đánh giá</a>
          <span>·</span>
          <span>Mã: {chosen?.sku || p.slug}</span>
        </div>
        {trendStats && <div className="metric-badges" aria-label="Độ phổ biến sản phẩm">
          <span className="metric-badge">👁 {trendStats.views30d} lượt xem / {trendStats.windowDays} ngày</span>
          <span className="metric-badge best">🛍 {trendStats.sold30d} đã bán / {trendStats.windowDays} ngày</span>
          {trendStats.hotTrend && <span className="metric-badge">🔥 HOT TREND</span>}
          {trendStats.bestSeller && <span className="metric-badge best">🏆 BEST SELLER</span>}
        </div>}
        <div className="ms-price-line">
          <strong>
            {money(chosen?.price || p.price)}
          </strong>
          {Number(chosen?.originalPrice) > Number(chosen?.price) && <del>
            {money(chosen.originalPrice)}
          </del>}
        </div>
        <p className="ms-short-description">
          {p.description || 'Sản phẩm nhạc cụ chất lượng, phù hợp cho luyện tập và biểu diễn.'}
        </p>
        <div className="ms-selected-variant">
          <span>Phiên bản: <strong>
            {chosen?.name || 'Mặc định'}
          </strong></span>
          {available > 0 ? <span className="ms-instock"><Check size={14} /> Còn {available} sản phẩm</span> : <span className="ms-outstock">Tạm hết hàng</span>}
        </div>
        {colorVariants.length > 0 && <div className="ms-colors">
          <label>Màu sắc: <strong>
            {selectedColor}
          </strong></label>
          <div className="ms-color-options">
            {colorVariants.map(v => <button
              key={v.id}
              type="button"
              className={'ms-swatch ' + (variantId === String(v.id) ? 'active' : '')}
              title={v.color || v.name}
              aria-label={`Chọn ${v.color || v.name}`}
              aria-pressed={variantId === String(v.id)}
              onClick={() => {
                setVariantId(String(v.id));
                setQty(1);
              }}
            >
              <span style={{
                background: variantColor(v)
              }} />
            </button>)}
          </div>
        </div>}
        {(p.variants || []).length > 1 && <div className="ms-variant-picker">
          <label htmlFor="ms-variant">Chọn phiên bản / cấu hình</label>
          <select
            id="ms-variant"
            value={variantId}
            onChange={e => {
              setVariantId(e.target.value);
              setQty(1);
            }}
          >
            {p.variants.map(v => <option key={v.id} value={v.id}>{v.name} – {money(v.price)} ({v.stock} còn)</option>)}
          </select>
        </div>}
        <SoundPreview product={p} />
        <p className="muted small">Bảo hành: {p.warrantyMonths > 0 ? `${p.warrantyMonths} tháng` : `Chưa xác nhận thời hạn — liên hệ cửa hàng`}</p>
        <div className="ms-quantity-label">Số lượng</div>
        <div className="ms-buy-actions" ref={buyArea}>
          <div className="ms-quantity">
            <button
              type="button"
              onClick={() => setQty(q => Math.max(1, q - 1))}
              disabled={qty <= 1}
              aria-label="Giảm số lượng"
            >
              <Minus size={17} />
            </button>
            <output>
              {qty}
            </output>
            <button
              type="button"
              disabled={qty >= available}
              onClick={() => setQty(q => Math.min(available, q + 1))}
              aria-label="Tăng số lượng"
            >
              <Plus size={17} />
            </button>
          </div>
          <button
            type="button"
            className="btn primary ms-cart-btn"
            disabled={!available || busy}
            onClick={() => addCart(false)}
          >
            <ShoppingCart size={19} />
            {busy ? 'Đang thêm...' : 'Thêm vào giỏ hàng'}
          </button>
          <button
            type="button"
            className="ms-heart-btn"
            aria-label="Thêm vào yêu thích"
            onClick={like}
          >
            <Heart size={21} />
          </button>
        </div>
        <Notice error={error} success={success} />
        <div className="ms-service-promises">
          <div>
            <Truck size={19} />
            <span>Giao hàng toàn quốc</span>
          </div>
          <div>
            <ShieldCheck size={19} />
            <span>Hỗ trợ sau mua</span>
          </div>
          <div>
            <Headphones size={19} />
            <span>Tư vấn chọn nhạc cụ</span>
          </div>
        </div>
      </div>
    </div>
    <div className="ms-below-detail">
      <nav
        id="ms-product-info-tabs"
        className="ms-product-info-tabs"
        role="tablist"
        aria-label="Nội dung thông tin sản phẩm"
      >
        <button
          type="button"
          role="tab"
          id="ms-info-details-tab"
          aria-selected={activeInfoTab === 'details'}
          aria-controls="ms-info-details-panel"
          className={activeInfoTab === 'details' ? 'active' : ''}
          onClick={() => setActiveInfoTab('details')}
        >Chi tiết</button>
        <button
          type="button"
          role="tab"
          id="ms-info-reviews-tab"
          aria-selected={activeInfoTab === 'reviews'}
          aria-controls="ms-info-reviews-panel"
          className={activeInfoTab === 'reviews' ? 'active' : ''}
          onClick={showReviews}
        >Đánh giá {reviews.length > 0 && `(${reviews.length})`}</button>
        <button
          type="button"
          role="tab"
          id="ms-info-compare-tab"
          aria-selected={activeInfoTab === 'compare'}
          aria-controls="ms-info-compare-panel"
          className={activeInfoTab === 'compare' ? 'active' : ''}
          onClick={() => setActiveInfoTab('compare')}
        >So sánh</button>
      </nav>
      {activeInfoTab === 'details' ? <div id="ms-info-details-panel" role="tabpanel" aria-labelledby="ms-info-details-tab">
        <ProductEditorial p={p} chosen={chosen} />
      </div> : activeInfoTab === 'reviews' ? <div id="ms-info-reviews-panel" role="tabpanel" aria-labelledby="ms-info-reviews-tab">
        <Feedback
          p={p}
          reviews={reviews}
          comments={comments}
          onReview={() => setReviewOpen(true)}
          onComment={loadComments}
          onReviewReply={loadReviews}
        />
      </div> : null}
      {(compareVisited || activeInfoTab === 'compare') && <div
        id="ms-info-compare-panel"
        role="tabpanel"
        aria-labelledby="ms-info-compare-tab"
        hidden={activeInfoTab !== 'compare'}
      >
        <div className="ms-detail-global-compare">
          <CompareButton product={p} />
        </div>
        <ProductCompare key={`compare-${p.id}`} product={p} />
      </div>}
    </div>
    {sticky && <div className="ms-sticky-buy" role="region" aria-label="Mua nhạc cụ nhanh">
      <div className="ms-sticky-inner">
        <Photo product={p} className="ms-sticky-photo" alt={p.name} />
        <div className="ms-sticky-name">
          <strong>
            {p.name}
          </strong>
          <span>{chosen?.name || 'Mặc định'} · SL {qty} · {available > 0 ? `Còn ${available}` : 'Hết hàng'}</span>
          <b className="price">
            {money(chosen?.price ?? p.price)}
          </b>
        </div>
        <button
          type="button"
          className="btn outline small"
          onClick={like}
          aria-label="Yêu thích"
        >
          <Heart size={20} />
        </button>
        <button
          type="button"
          className="btn outline"
          disabled={busy || !available || qty > available}
          onClick={() => addCart(false)}
        >Thêm vào giỏ</button>
        <button
          type="button"
          className="btn primary"
          disabled={busy || !available || qty > available}
          onClick={() => addCart(true)}
        >Mua ngay</button>
        {stickyMessage && <small role="status" className="ms-sticky-message">
          {stickyMessage}
        </small>}
      </div>
    </div>}
    <FrequentlyBought key={p.id} product={p} variant={chosen} />
    <RelatedProducts key={p.id} product={p} />
    <Link className="ms-back-products" to="/products"><ArrowLeft size={16} /> Tiếp tục mua sắm</Link>
    {reviewOpen && <ReviewDialog
      p={p}
      onClose={() => setReviewOpen(false)}
      onCreated={() => {
        loadReviews();
        setSuccess('Đã gửi đánh giá thành công');
      }}
    />}
  </div>;
}
