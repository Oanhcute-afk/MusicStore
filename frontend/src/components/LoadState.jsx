import { AlertCircle, RefreshCw } from 'lucide-react';
import { requestMessage } from './loadState.mjs';
import './load-state.css';

export function loadError(error) {
  return requestMessage(error, typeof navigator === 'undefined' || navigator.onLine !== false);
}

export function RequestError({ message, onRetry, stale = false }) {
  if (!message) return null;
  return <div className="ms-load-error" role="alert">
    <AlertCircle size={20} aria-hidden="true" />
    <div><strong>{message}</strong>
      {stale && <small>Đang hiển thị dữ liệu lần tải thành công gần nhất.</small>}
    </div>
    {onRetry && <button className="btn outline small" type="button" onClick={onRetry}>
      <RefreshCw size={15} /> Thử lại
    </button>}
  </div>;
}

export function ProductSkeleton({ count = 4, gridClass = 'product-grid', detail = false }) {
  return <div className="ms-product-loading" role="status" aria-label="Đang tải nhạc cụ" aria-busy="true">
    <div className={detail ? 'ms-detail-skeleton' : gridClass} aria-hidden="true">
      {Array.from({ length: detail ? 2 : count }, (_, i) => <div className="ms-skeleton-card" key={i}>
        <div className="ms-skeleton-photo" />
        <div className="ms-skeleton-line" />
        <div className="ms-skeleton-line medium" />
        <div className="ms-skeleton-line short" />
        <div className="ms-skeleton-action" />
      </div>)}
    </div>
    <p className="muted small ms-loading-caption">Đang tải nhạc cụ…</p>
  </div>;
}
