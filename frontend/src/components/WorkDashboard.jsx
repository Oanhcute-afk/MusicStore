import { duration, filterWorkTasks, workDeadlineClass } from './workDashboardState.mjs';
import { LoadingSkeleton } from './Feedback';
import { loadError } from './LoadState.jsx';
import { useEffect, useState } from 'react';
import { Clock, RefreshCw, ChevronRight, ClipboardList, AlertTriangle, AlertCircle, CheckCircle2 } from 'lucide-react';
import { api } from '../api';
import './operations-upgrade.css';
const taskCategoryLabel = tab => tab === 'cases' ? 'Khiếu nại' : tab === 'shipments' || tab === 'ready' ? 'Giao hàng' : tab === 'orders' ? 'Đơn hàng' : 'Công việc';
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
        if (live) E(loadError(e));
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
  const tasks = filterWorkTasks(data?.items || [], filter);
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
    {!data ? loading ? <LoadingSkeleton /> : <p className="muted">Chưa tải được danh sách. Hãy bấm Làm mới để thử lại.</p> : <>
      <div className="ms-ops-metrics">
        {[
          ['all', 'Chờ xử lý', data.summary.pending, ClipboardList],
          ['soon', 'Sắp quá hạn', data.summary.soon, AlertTriangle],
          ['overdue', 'Đã quá hạn', data.summary.overdue, AlertCircle]
        ].map(([k, l, v, Icon]) => <button
          type="button"
          aria-pressed={filter === k}
          className={'panel ms-work-metric ' + k + (filter === k ? ' selected' : '')}
          key={k}
          onClick={() => F(k)}
        >
          <span className="ms-work-metric-head">
            <small>
              {l}
            </small>
            <Icon size={17} aria-hidden="true" />
          </span>
          <strong>
            {v}
          </strong>
        </button>)}
      </div>
      <p className="ms-work-hint">Sắp quá hạn: còn tối đa 2 giờ. Tổng chờ xử lý bao gồm cả các việc sắp/quá hạn. Các mốc tính theo giờ liên tục, không tự động đổi trạng thái đơn.</p>
      <div className="ms-work-list">
        {tasks.length ? tasks.map(t => <button
          type="button"
          key={`${t.tab}-${t.id}`}
          className="ms-work-row"
          onClick={() => onOpen(t)}
        >
          <div className="ms-work-row-main">
            <div className="ms-work-row-title">
              <span className={'ms-work-tag ' + (t.tab === 'cases' ? 'cases' : t.tab === 'shipments' || t.tab === 'ready' ? 'shipments' : 'orders')}>
                {taskCategoryLabel(t.tab)}
              </span>
              <b>
                {t.tab === 'cases' ? `Hồ sơ #${t.id} · ` : ''}
                {t.code}
              </b>
            </div>
            <small>
              {t.task}
            </small>
          </div>
          <span
            className={'ms-work-deadline ' + workDeadlineClass(t.remaining_minutes)}
          >
            {t.remaining_minutes < 0 ? 'Quá hạn ' : 'Còn '}
            {duration(t.remaining_minutes)}
          </span>
          <ChevronRight size={16} className="ms-work-chevron" aria-hidden="true" />
        </button>) : <div className="ms-work-empty">
          <CheckCircle2 size={20} aria-hidden="true" />
          <span>Không có công việc phù hợp trong danh sách.</span>
        </div>}
      </div>
      {data.summary.pending > data.limit && <p className="muted small">Đang hiển thị tối đa {data.limit} việc ưu tiên. Xem thêm ở các mục nghiệp vụ.</p>}
    </>}
  </section>;
}
