import { useEffect, useState } from 'react';
import { api, errorText, money } from '../api';
import { downloadCsv } from './LeaderDashboard';
function localDay(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}
export default function FinancialReport() {
  const today = new Date(),
    [from, setFrom] = useState(localDay(new Date(today.getFullYear(), today.getMonth(), 1))),
    [to, setTo] = useState(localDay(today)),
    [d, setD] = useState(null),
    [error, setError] = useState(''),
    [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!from || !to || from > to) return;
    const ac = new AbortController();
    setBusy(true);
    setError('');
    api.get('/leader/finance', {
      params: {
        from,
        to
      },
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) setD(r.data);
    }).catch(e => {
      if (!ac.signal.aborted) setError(errorText(e));
    }).finally(() => {
      if (!ac.signal.aborted) setBusy(false);
    });
    return () => ac.abort();
  }, [from, to]);
  const value = n => n == null ? 'Chưa đủ giá vốn' : money(n);
  const rows = d?.monthly || [],
    max = Math.max(1, ...rows.flatMap(r => [Number(r.revenue), Number(r.cost || 0)]));
  return <section className="panel form-panel ms-finance">
    <div className="section-title">
      <div>
        <h2>Hiệu quả kinh doanh</h2>
        <p className="muted small">Theo ngày chốt đơn (hoặc ngày hủy sau khi hoàn tiền toàn bộ do khiếu nại nếu chưa chốt). Giá vốn theo giá nhập tại thời điểm đặt hàng; hàng hỏng không nhập lại vẫn tính giá vốn.</p>
      </div>
      <button
        type="button"
        className="btn outline"
        disabled={!d || busy || d.from !== from || d.to !== to}
        onClick={() => downloadCsv('musicstore-finance-' + from, [
          ['Từ', from, 'Đến', to],
          ['Doanh thu thuần', d.revenue],
          ['Giá vốn', d.cost ?? 'Chưa đủ'],
          ['Lợi nhuận gộp', d.profit ?? 'Chưa đủ'],
          ['Tổng hoàn trong kỳ', d.periodRefunds],
          ['Hoàn theo hồ sơ trong kỳ', d.periodCaseRefunds],
          ['Hoàn đơn hủy trong kỳ', d.periodCancellationRefunds],
          ['Tháng', 'Doanh thu', 'Giá vốn', 'Dòng thiếu giá vốn'],
          ...rows.map(r => [r.month, r.revenue, r.cost ?? 'Chưa đủ', r.unknownLines])
        ])}
      >Xuất CSV</button>
    </div>
    <div className="ms-manage-filters">
      <label>Từ ngày<input type="date" value={from} onChange={e => setFrom(e.target.value)} /></label>
      <label>Đến ngày<input type="date" value={to} onChange={e => setTo(e.target.value)} /></label>
    </div>
    {from > to && <p role="alert">Ngày kết thúc phải từ ngày bắt đầu trở đi.</p>}
    {error && <p className="alert error">
      {error}
    </p>}
    {busy && <p>Đang tải báo cáo…</p>}
    {d && d.from === from && d.to === to && <>
      <div className="ms-dashboard-grid">
        {[
          ['Doanh thu thuần', value(d.revenue)],
          ['Giá vốn', value(d.cost)],
          ['Lợi nhuận gộp', value(d.profit)],
          ['Biên lợi nhuận', d.margin == null ? '—' : `${d.margin}%`],
          ['Tổng tiền hoàn trong kỳ', value(d.periodRefunds)],
          ['Hoàn tiền hồ sơ đóng trong kỳ', value(d.periodCaseRefunds)],
          ['Hoàn tiền đơn hủy trong kỳ', value(d.periodCancellationRefunds)],
          ['Hoàn tiền của các đơn chốt trong kỳ', value(d.cohortRefunds)]
        ].map(([l, v]) => <div className="ms-dash-metric" key={l}>
          <span>
            {l}
          </span>
          <strong>
            {v}
          </strong>
        </div>)}
      </div>
      {d.unknownRefundDates > 0 && <p className="muted small">Có {d.unknownRefundDates} giao dịch hoàn đơn hủy cũ chưa có ngày hoàn, không tính vào kỳ tùy chọn.</p>}
      {d.unknownLines > 0 && <p className="alert">{d.unknownLines} dòng chưa có giá vốn tại thời điểm bán/đổi. Giá vốn đã biết: {money(d.knownCost)}; chưa thể tính lợi nhuận đầy đủ.</p>}
      <div className="ms-finance-chart" aria-label="Biểu đồ doanh thu và giá vốn theo tháng">
        {rows.map(r => <div className="ms-finance-month" key={r.month}>
          <div className="ms-finance-bars">
            <div
              className="ms-finance-revenue"
              title={`${r.month}: Doanh thu ${money(r.revenue)}`}
              style={{
                height: `${Number(r.revenue) / max * 100}%`
              }}
            />
            {r.cost != null ? <div
              className="ms-finance-cost"
              title={`Giá vốn ${money(r.cost)}`}
              style={{
                height: `${Number(r.cost) / max * 100}%`
              }}
            /> : <span title="Thiếu dữ liệu giá vốn">?</span>}
          </div>
          <small>
            {r.month}
          </small>
        </div>)}
      </div>
      <p className="muted small">● Doanh thu (xanh dương) · ● Giá vốn (xanh lá). Giá vốn chưa biết không được coi là 0. Đây là báo cáo quản trị, không bao gồm chi phí vận hành, thuế và các khoản chi phí ngoài hệ thống.</p>
    </>}
  </section>;
}
