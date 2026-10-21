import { LoadingSkeleton } from './Feedback';
import { loadError } from './LoadState.jsx';
import FinancialReport from './FinancialReport';
import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { api, money, statusLabel } from '../api';
import { Banknote, ShoppingBag, Package, MessageCircle, Download, RefreshCw } from 'lucide-react';
const colors = [
  '#356c9a',
  '#3e856b',
  '#d89d48',
  '#a95542',
  '#8775a1',
  '#7297a5',
  '#806044',
  '#a3aaa5',
  '#b27693',
  '#5d716b',
  '#bb8255'
];
function safeCell(value) {
  let s = String(value ?? '');
  if (/^[=+\-@\t\r]/.test(s)) s = "'" + s;
  return '"' + s.replaceAll('"', '""') + '"';
}
export function downloadCsv(name, rows) {
  const blob = new Blob(['\ufeff' + rows.map(r => r.map(safeCell).join(',')).join('\r\n')], {
    type: 'text/csv;charset=utf-8;'
  }),
    url = URL.createObjectURL(blob),
    a = document.createElement('a');
  a.href = url;
  a.download = name + '.csv';
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
export function useDashboard(period = 'month', enabled = true) {
  const [data, setData] = useState(null),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(enabled),
    [version, setVersion] = useState(0);
  useEffect(() => {
    if (!enabled) return;
    let active = true;
    let inFlight = false;
    const ac = new AbortController();
    async function load() {
      if (inFlight || !active) return;
      inFlight = true;
      try {
        const r = await api.get('/leader/dashboard', {
          params: {
            period
          },
          signal: ac.signal
        });
        if (active) {
          setData(r.data);
          setError('');
        }
      } catch (e) {
        if (active) setError(loadError(e));
      } finally {
        inFlight = false;
        if (active) setLoading(false);
      }
    }
    setLoading(true);
    load();
    const timer = setInterval(load, 30000);
    window.addEventListener('musicstore:dashboard-refresh', load);
    return () => {
      active = false;
      ac.abort();
      clearInterval(timer);
      window.removeEventListener('musicstore:dashboard-refresh', load);
    };
  }, [period, enabled, version]);
  return {
    data,
    error,
    loading,
    refresh: () => setVersion(v => v + 1)
  };
}
export default function LeaderDashboard({
  onTab
}) {
  const { user } = useAuth();
  const [period, setPeriod] = useState('month'),
    {
      data: d,
      error,
      loading,
      refresh
    } = useDashboard(period);
  const months = Object.entries(d?.monthly || {}),
    max = Math.max(1, ...months.map(([, v]) => Number(v))),
    states = (d?.statuses || []).filter(x => Number(x.count) > 0),
    total = states.reduce((a, x) => a + Number(x.count), 0);
  let pos = 0;
  const stops = states.map((s, i) => {
    let a = pos;
    pos += Number(s.count) / Math.max(total, 1) * 100;
    return `${colors[i % colors.length]} ${a}% ${pos}%`;
  });
  function exportReport() {
    if (!d) return;
    downloadCsv('musicstore-dashboard-' + period, [
      ['Khoảng thời gian', d.from, d.to],
      ['Chỉ số', 'Giá trị'],
      ['Doanh thu đơn hoàn tất (VND)', d.revenue],
      ['Đơn tạo trong kỳ', d.orders],
      ['SKU tồn thấp (hiện tại)', d.lowStock],
      ['Đơn cần xử lý (hiện tại)', d.pending],
      ['Hồ sơ đang mở (hiện tại)', d.complaints],
      [],
      ['Tháng', 'Doanh thu (VND)'],
      ...months,
      [],
      ['Trạng thái', 'Số đơn'],
      ...states.map(x => [statusLabel(x.status), x.count])
    ]);
  }
  const metrics = d ? [
    ['Doanh thu hoàn tất', money(d.revenue), Banknote, 'reports'],
    ['Đơn hàng trong kỳ', d.orders, ShoppingBag, 'orders'],
    ['SKU dưới/ngang ngưỡng', d.lowStock, Package, 'reorder'],
    ['Hồ sơ đang xử lý', d.complaints, MessageCircle, 'cases']
  ] : [];
  return <section className="ms-leader-dashboard">
    <div className="ms-dash-head">
      <div>
        <span className="eyebrow dark">ĐIỀU HÀNH · MUSICSTORE</span>
        <h2>Tổng quan MusicStore</h2>
        {user?.role !== 'STAFF_LEADER' && (
          <p className="muted">Dữ liệu thực từ MariaDB. Doanh thu chỉ tính đơn hoàn tất có thanh toán PAID.</p>
        )}
      </div>
      <div className="ms-case-actions">
        <select aria-label="Kỳ thống kê" value={period} onChange={e => setPeriod(e.target.value)}>
          <option value="month">Tháng này</option>
          <option value="quarter">Quý này</option>
          <option value="year">Năm nay</option>
        </select>
        <button className="btn outline small" type="button" onClick={refresh}><RefreshCw size={15} /> Làm mới</button>
        <button
          className="btn primary small"
          type="button"
          disabled={!d || loading}
          onClick={exportReport}
        ><Download size={16} /> Xuất CSV</button>
      </div>
    </div>
    {error && <p className="alert error">
      {error}{d ? " Đang hiển thị dữ liệu lần tải thành công gần nhất." : ""}
    </p>}
    {loading && !d && <LoadingSkeleton />}
    {loading && d && <p className="muted" role="status">Đang cập nhật...</p>}
    {d && <>
      <div className="ms-dashboard-grid">
        {metrics.map(([name, value, Icon, to]) => <button
          key={name}
          type="button"
          className="ms-dash-metric"
          onClick={() => onTab?.(to)}
        >
          <span>
            {name}
            <Icon size={20} />
          </span>
          <strong>
            {value}
          </strong>
          <small>Xem chi tiết →</small>
        </button>)}
      </div>
      <div className="ms-dash-alerts">
        <button onClick={() => onTab?.('orders')}><strong>
          {d.pending}
        </strong> đơn cần xử lý →</button>
        <button onClick={() => onTab?.('cases')}><strong>
          {d.newComplaints}
        </strong> hồ sơ mới →</button>
      </div>
      <div className="ms-dash-charts">
        <div className="panel ms-chart-panel">
          <h3>Doanh thu theo tháng</h3>
          <p className="muted small">6 tháng gần nhất · VND</p>
          <div
            className="ms-bar-chart"
            role="img"
            aria-label={months.map(([m, v]) => `${m}: ${money(v)}`).join(', ')}
          >
            {months.map(([m, v]) => <div key={m} className="ms-bar-col">
              <div className="ms-bar-area">
                <div
                  title={money(v)}
                  className="ms-bar"
                  style={{
                    height: Math.max(Number(v) > 0 ? 2 : 0, Number(v) / max * 100) + '%'
                  }}
                >
                  <span>
                    {Number(v) > 0 ? new Intl.NumberFormat('vi-VN', {
                      notation: 'compact',
                      maximumFractionDigits: 1
                    }).format(v) : '0'}
                  </span>
                </div>
              </div>
              <small>{m.slice(5)}/{m.slice(2, 4)}</small>
            </div>)}
          </div>
          <div className="ms-chart-note">Doanh thu theo ngày hoàn tất đơn.</div>
        </div>
        <div className="panel ms-chart-panel">
          <h3>Cơ cấu đơn hàng</h3>
          <p className="muted small">Đơn tạo trong kỳ đã chọn</p>
          <div
            className="ms-donut"
            role="img"
            aria-label={states.map(s => `${statusLabel(s.status)}: ${s.count}`).join(', ') || 'Không có đơn'}
            style={{
              background: total ? `conic-gradient(${stops.join(',')})` : '#e9e1d7'
            }}
          >
            <div>
              <strong>
                {total}
              </strong>
              <span>đơn hàng</span>
            </div>
          </div>
          <div className="ms-chart-legend">
            {states.map((s, i) => <div key={s.status}>
              <i style={{
                background: colors[i % colors.length]
              }} />
              <span>
                {statusLabel(s.status)}
              </span>
              <strong>
                {s.count}
              </strong>
            </div>)}
            {!total && <p>Không có đơn trong kỳ.</p>}
          </div>
        </div>
      </div>
      <FinancialReport />
    </>}
  </section>;
}
