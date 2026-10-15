import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
const fmt = n => Number(n || 0).toLocaleString('vi-VN');
export default function AiPerformance() {
  const [d, D] = useState(null),
    [err, E] = useState('');
  useEffect(() => {
    let live = true,
      working = false;
    async function load() {
      if (working || document.hidden) return;
      working = true;
      try {
        let r = await api.get('/admin/ai/monitor/performance');
        if (live) {
          D(r.data);
          E('');
        }
      } catch (e) {
        if (live) E(errorText(e));
      } finally {
        working = false;
      }
    }
    load();
    const timer = setInterval(load, 15000);
    return () => {
      live = false;
      clearInterval(timer);
    };
  }, []);
  const points = d?.hourly || [],
    max = Math.max(1000, ...points.map(x => Number(x.avgMs))),
    hour = p => new Date(p.hour.replace(' ', 'T')).getTime(),
    span = points.length > 1 ? Math.max(3600000, hour(points.at(-1)) - hour(points[0])) : 3600000,
    xy = points.map(p => [
      56 + (points.length === 1 ? 260 : (hour(p) - hour(points[0])) * 520 / span),
      185 - Number(p.avgMs) * 155 / max
    ]);
  return <section className="ms-ai-monitor-section ms-ops">
    <div className="section-title">
      <h3>Hiệu năng hệ thống AI</h3>
      <small>24 giờ qua</small>
    </div>
    {err && <p className="alert error">
      {err}
    </p>}
    {!d ? <p>Chưa tải được chỉ số.</p> : <>
      <div className="ms-ops-grid">
        {[
          ['Tổng lượt tư vấn', fmt(d.total)],
          [
            'Tỷ lệ thành công',
            d.total ? `${(Number(d.succeeded) * 100 / Number(d.total)).toFixed(1)}%` : '—'
          ],
          ['p95 phản hồi', d.p95Ms == null ? '—' : `${(d.p95Ms / 1000).toFixed(2)} s`],
          ['Lượt gọi Gemini', fmt(d.gemini)],
          ['Lượt dùng MariaDB', fmt(d.catalog)],
          ['Lượt dùng Redis', fmt(d.redis)],
          ['Lỗi / fallback / timeout', `${fmt(d.errors)} (timeout ${fmt(d.timeouts)})`],
          ['Dùng phân tích cache', fmt(d.cached)]
        ].map(([t, v]) => <article className="ms-ai-monitor-metric" key={t}>
          <span>
            {t}
          </span>
          <strong>
            {v}
          </strong>
        </article>)}
      </div>
      <h4>Thời gian phản hồi trung bình theo giờ</h4>
      {points.length === 0 ? <p className="muted">Chưa có lượt tư vấn kể từ khi cài đặt. Không dùng dữ liệu giả.</p> : <svg
        className="ms-ai-metric-chart"
        viewBox="0 0 610 215"
        role="img"
        aria-label="Biểu đồ thời gian phản hồi trung bình"
      >
        {[0, .25, .5, .75, 1].map(n => <g key={n}>
          <line
            x1="56"
            x2="576"
            y1={185 - 155 * n}
            y2={185 - 155 * n}
          />
          <text x="4" y={188 - 155 * n}>{(max * n / 1000).toFixed(1)}s</text>
        </g>)}
        <path d={xy.map(([x, y], i) => `${i ? 'L' : 'M'}${x},${y}`).join(' ')} />
        {xy.map(([x, y], i) => <g key={points[i].hour}>
          <circle cx={x} cy={y} r="4">
            <title>{points[i].hour} · {(points[i].avgMs / 1000).toFixed(2)}s · {points[i].total} lượt</title>
          </circle>
          {(i % Math.max(1, Math.ceil(points.length / 6)) === 0 || i === points.length - 1) && <text x={x} y="203" textAnchor="middle">
            {points[i].hour.slice(-5)}
          </text>}
        </g>)}
      </svg>}
      <p className="muted small">Tính các request /ai/chat đi vào xử lý (không gồm chặn rate limit). Fallback do lỗi/timeout Gemini không được tính thành công. Các nguồn có thể cùng xuất hiện trong một lượt. Số liệu lưu MariaDB 30 ngày, không lưu nội dung câu hỏi hay ID người dùng.</p>
    </>}
  </section>;
}
