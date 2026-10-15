import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorText } from '../api';
import { ProductCard, Notice, Loading } from '../components/Layout';
export default function ViewHistory() {
  const [items, setItems] = useState([]),
    [enabled, setEnabled] = useState(true),
    [busy, setBusy] = useState(true),
    [error, setError] = useState('');
  async function load() {
    setBusy(true);
    setError('');
    try {
      const [h, s] = await Promise.all([api.get('/account/view-history'), api.get('/account/view-history/settings')]);
      setItems(h.data);
      setEnabled(s.data.enabled);
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    load();
  }, []);
  async function clear() {
    if (!confirm('Xóa toàn bộ lịch sử xem của tài khoản này?')) return;
    setBusy(true);
    try {
      await api.delete('/account/view-history');
      await load();
    } catch (e) {
      setError(errorText(e));
      setBusy(false);
    }
  }
  async function toggle() {
    if (enabled && !confirm('Tắt lưu và xóa lịch sử xem hiện có?')) return;
    setBusy(true);
    try {
      await api.put('/account/view-history/settings', {
        enabled: !enabled
      });
      await load();
    } catch (e) {
      setError(errorText(e));
      setBusy(false);
    }
  }
  return <div className="container section">
    <nav className="ms-crumb">
      <Link to="/account">Thông tin cá nhân</Link>
      <span>›</span>
      <span>Lịch sử xem</span>
    </nav>
    <div className="section-title">
      <div>
        <h1>Lịch sử xem</h1>
        <p className="muted">Tối đa 12 nhạc cụ đã xem gần đây từ khi bật chức năng.</p>
      </div>
      <button className="btn outline" disabled={busy || !items.length} onClick={clear}>Xóa lịch sử</button>
    </div>
    <div className="panel ms-history-setting">
      <span>Lưu lịch sử xem (riêng với tùy chọn cá nhân hóa AI)</span>
      <button className="btn outline small" disabled={busy} onClick={toggle}>
        {enabled ? 'Tắt lưu' : 'Bật lưu'}
      </button>
    </div>
    <Notice error={error} />
    {busy ? <Loading /> : items.length ? <div className="ms-history-grid">
      {items.map(p => <ProductCard key={p.id} p={p} />)}
    </div> : <div className="panel ms-history-setting">
      {enabled ? 'Bạn chưa xem nhạc cụ nào.' : 'Lịch sử xem đang tắt.'}
      <Link to="/products" className="btn primary">Khám phá nhạc cụ</Link>
    </div>}
  </div>;
}
