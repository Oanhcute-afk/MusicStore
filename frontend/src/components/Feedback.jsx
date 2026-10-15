import { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
let pending = null;
export function confirmAction(message) {
  if (pending) return Promise.resolve(false);
  return new Promise(resolve => {
    pending = resolve;
    window.dispatchEvent(new CustomEvent('ms:confirm', {
      detail: message
    }));
  });
}
export function ConfirmHost() {
  const [message, M] = useState(null),
    cancel = useRef(null);
  function close(value) {
    const done = pending;
    pending = null;
    M(null);
    done?.(value);
  }
  useEffect(() => {
    const handler = e => M(e.detail);
    window.addEventListener('ms:confirm', handler);
    return () => {
      window.removeEventListener('ms:confirm', handler);
      pending?.(false);
      pending = null;
    };
  }, []);
  useEffect(() => {
    if (!message) return;
    const old = document.activeElement;
    cancel.current?.focus();
    const key = e => {
      if (e.key === 'Escape') close(false);
      if (e.key === 'Tab') {
        e.preventDefault();
        const a = document.querySelectorAll('.ms-confirm button');
        (document.activeElement === a[0] ? a[1] : a[0])?.focus();
      }
    };
    document.addEventListener('keydown', key);
    return () => {
      document.removeEventListener('keydown', key);
      old?.focus();
    };
  }, [message]);
  return message && createPortal(<div
    className="ms-confirm-backdrop"
    onMouseDown={e => {
      if (e.target === e.currentTarget) close(false);
    }}
  >
    <section
      className="ms-confirm"
      role="alertdialog"
      aria-modal="true"
      aria-labelledby="ms-confirm-title"
    >
      <h3 id="ms-confirm-title">Xác nhận thao tác</h3>
      <p>
        {message}
      </p>
      <div className="table-actions">
        <button ref={cancel} className="btn outline" onClick={() => close(false)}>Hủy</button>
        <button className="btn primary" onClick={() => close(true)}>Xác nhận</button>
      </div>
    </section>
  </div>, document.body);
}
export function LoadingSkeleton() {
  return <div className="ms-skeleton" role="status" aria-label="Đang tải dữ liệu">
    {[1, 2, 3].map(i => <div key={i}>
      <span />
      <span />
    </div>)}
  </div>;
}
