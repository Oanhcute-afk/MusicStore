import { useEffect, useState } from 'react';
import { Clock, RefreshCw, ChevronRight } from 'lucide-react';
import { api, errorText } from '../api';
import './operations-upgrade.css';
function duration(v) {
  const n = Math.abs(Number(v)),
    h = Math.floor(n / 60),
    m = n % 60;
  return `${h ? `${h} giờ ` : ''}${m} phút`.trim();
}
export default function WorkDashboard({
  onOpen
}) {
  const [data, D] = useState(null),
    [error, E] = useState(''),
    [version, V] = useState(0),
    [filter, F] = useState('all'),
    [loading, L] = useState(true);
  useEffect(() => {
    let live = true,
      inFlight = false;
    const ac = new AbortController();
    async function load() {
      if (inFlight || !live) return;
      inFlight = true;
      L(true);
      try {
        const r = await api.get('/staff/work-dashboard', {
          signal: ac.signal
        });
        if (live) {
          D(r.data);
          E('');
        }
      } catch (e) {
        if (live) E(e.response?.status >= 500 ? 'Không thể tải công việc từ máy chủ. Vui lòng làm mới hoặc kiểm tra log Backend.' : errorText(e));
      } finally {
        inFlight = false;
        if (live) L(false);
      }
    }
    load();
    const t = setInterval(load, 30000);
    window.addEventListener('musicstore:dashboard-refresh', load);
    return () => {
      live = false;
      ac.abort();
      clearInterval(t);
      window.removeEventListener('musicstore:dashboard-refresh', load);
    };
  }, [version]);
  const tasks = (data?.items || []).filter(t => filter === 'all' || (filter === 'soon' ? t.remaining_minutes >= 0 && t.remaining_minutes <= 120 : t.remaining_minutes < 0));
  return <section className="panel form-panel ms-work-dashboard">
    <div className="ms-ops-title">
      <div>
        <h2><Clock size={22} /> Công việc cần xử lý</h2>
        <p className="muted small">Ưu tiên theo thời hạn nội bộ · Làm mới mỗi 30 giây</p>
      </div>
      <button
        type="button"
        className="btn outline small"
        disabled={loading}
        onClick={() => V(x => x + 1)}
      ><RefreshCw size={15} /> {loading ? 'Đang tải...' : 'Làm mới'}</button>
    </div>
    {error && <p className="alert error" role="alert">
      {error}
      {data ? ' Đang hiển thị dữ liệu lần tải thành công gần nhất.' : ''}
    </p>}
    {!data ? loading ? <p role="status">Đang tải công việc...</p> : <p className="muted">Chưa tải được danh sách. Hãy bấm Làm mới để thử lại.</p> : <>
      <div className="ms-ops-metrics">
        {[
          ['all', 'Chờ xử lý', data.summary.pending],
          ['soon', 'Sắp quá hạn', data.summary.soon],
          ['overdue', 'Đã quá hạn', data.summary.overdue]
        ].map(([k, l, v]) => <button
          type="button"
          aria-pressed={filter === k}
          className={'panel ms-work-metric ' + k + (filter === k ? ' selected' : '')}
          key={k}
          onClick={() => F(k)}
        >
          <small>
            {l}
          </small>
          <strong>
            {v}
          </strong>
        </button>)}
      </div>
      <small className="muted">Sắp quá hạn: còn tối đa 2 giờ. Tổng chờ xử lý bao gồm cả các việc sắp/quá hạn. Các mốc tính theo giờ liên tục, không tự động đổi trạng thái đơn.</small>
      <div className="ms-work-list">
        {tasks.length ? tasks.map(t => <button
          type="button"
          key={`${t.tab}-${t.id}`}
          className="ms-work-row"
          onClick={() => onOpen(t)}
        >
          <div>
            <b>
              {t.tab === 'cases' ? `Hồ sơ #${t.id} · ` : ''}
              {t.code}
            </b>
            <small>
              {t.task}
            </small>
          </div>
          <span
            className={t.remaining_minutes < 0 ? 'overdue' : t.remaining_minutes <= 120 ? 'soon' : 'on-time'}
          >
            {t.remaining_minutes < 0 ? 'Quá hạn ' : 'Còn '}
            {duration(t.remaining_minutes)}
          </span>
          <ChevronRight size={16} />
        </button>) : <p className="muted">Không có công việc phù hợp trong danh sách.</p>}
      </div>
      {data.summary.pending > data.limit && <p className="muted small">Đang hiển thị tối đa {data.limit} việc ưu tiên. Xem thêm ở các mục nghiệp vụ.</p>}
    </>}
  </section>;
}
