import AiPerformance from './AiPerformance';
import { useEffect, useRef, useState } from 'react';
import { Activity, CheckCircle2, AlertCircle, Clock, RefreshCw, Sparkles, Database, Layers, RotateCcw } from 'lucide-react';
import { api, errorText, dateText } from '../api';
import './ai-system-monitor.css';
const endpoint = '/admin/ai/monitor';
const states = {
  UP: 'Đã kiểm tra thành công',
  NOT_CHECKED: 'Chưa kiểm tra',
  DISABLED: 'Chưa cấu hình / chưa bật',
  CHECKING: 'Đang kiểm tra',
  ERROR: 'Kiểm tra thất bại',
  TIMEOUT: 'Quá thời gian phản hồi',
  SKIPPED: 'Chưa kiểm tra được',
  BUSY: 'Worker đang bận'
};
const sources = {
  AUTO: 'Tự động',
  MANUAL: 'Đồng bộ thay đổi',
  REINDEX: 'Reindex toàn bộ'
};
const time = v => v ? dateText(v) : 'Chưa có';
function ProbeCard({
  title,
  icon: Icon,
  probe,
  configured
}) {
  const state = probe?.status || 'NOT_CHECKED';
  const ResultIcon = state === 'UP' ? CheckCircle2 : ['ERROR', 'TIMEOUT'].includes(state) ? AlertCircle : Clock;
  return <article className="ms-ai-monitor-metric">
    <div className="ms-ai-monitor-label">
      <span>
        {title}
      </span>
      <Icon size={19} aria-hidden="true" />
    </div>
    <small>
      {configured ? 'Đã cấu hình' : 'Chưa cấu hình'}
    </small>
    <strong className={'ms-ai-monitor-state state-' + state.toLowerCase()}>
      <ResultIcon size={17} />
      {states[state] || state}
    </strong>
    <p>
      {probe?.detail || 'Chưa có kết quả kiểm tra.'}
    </p>
    <small>
      {time(probe?.checkedAt)}
      {probe?.durationMs != null ? ` · ${probe.durationMs.toLocaleString('vi-VN')} ms` : ''}
    </small>
  </article>;
}
export default function AiSystemMonitor() {
  const [data, setData] = useState(null),
    [error, setError] = useState(''),
    [actionError, setActionError] = useState(''),
    [notice, setNotice] = useState(''),
    [action, setAction] = useState(''),
    [refreshing, setRefreshing] = useState(false);
  const active = useRef(false),
    request = useRef(null),
    actionLock = useRef(false);
  async function refresh() {
    if (!active.current || request.current) return;
    const controller = new AbortController();
    request.current = controller;
    setRefreshing(true);
    try {
      const r = await api.get(endpoint, {
        signal: controller.signal,
        timeout: 10000
      });
      if (!controller.signal.aborted && active.current) {
        setData(r.data);
        setError('');
      }
    } catch (e) {
      if (!controller.signal.aborted && active.current) setError(errorText(e));
    } finally {
      if (request.current === controller) {
        request.current = null;
        if (active.current) setRefreshing(false);
      }
    }
  }
  useEffect(() => {
    active.current = true;
    refresh();
    const timer = setInterval(() => {
      if (document.visibilityState !== 'hidden') refresh();
    }, 5000);
    return () => {
      active.current = false;
      clearInterval(timer);
      request.current?.abort();
      request.current = null;
    };
  }, []);
  async function run(kind) {
    if (actionLock.current) return;
    if (kind === 'reindex' && !window.confirm('Reindex toàn bộ sẽ tạo lại embedding cho mọi sản phẩm đang hoạt động, tiêu tốn quota Gemini. Bạn có muốn tiếp tục?')) return;
    actionLock.current = true;
    setAction(kind);
    setNotice('');
    setActionError('');
    try {
      const r = await api.post(`${endpoint}/${kind}`, {}, {
        timeout: 10000
      });
      if (active.current) {
        setNotice(r.data.message || 'Đã gửi yêu cầu.');
        if (request.current) {
          request.current.abort();
          request.current = null;
        }
        await refresh();
      }
    } catch (e) {
      if (active.current) setActionError(errorText(e));
    } finally {
      actionLock.current = false;
      if (active.current) setAction('');
    }
  }
  const sync = data?.sync,
    counts = sync?.counts;
  const percent = counts && counts.total > 0 ? Math.round(counts.synced / counts.total * 100) : null;
  const syncReady = data?.redisConfigured && data?.vectorConfigured;
  const busy = Boolean(sync?.busy),
    checking = Boolean(data?.checking);
  const lastRun = sync?.lastRun;
  const syncError = !busy && sync?.status === 'ERROR';
  return <section className="panel form-panel ms-ai-monitor">
    <div className="ms-ai-monitor-header">
      <div>
        <span className="eyebrow dark">VẬN HÀNH · MUSICSTORE</span>
        <h2><Sparkles size={22} /> Quản lý hệ thống AI</h2>
        <p>Giám sát Gemini, Redis Vector Store và đồng bộ danh mục nhạc cụ.</p>
      </div>
      <button
        className="btn outline"
        type="button"
        disabled={refreshing}
        onClick={refresh}
      ><RefreshCw size={16} className={refreshing ? 'ms-ai-monitor-spin' : ''} /> Làm mới</button>
    </div>
    {error && <p className="alert error" role="alert">{error} — Số liệu đang hiển thị có thể không còn mới.</p>}
    {actionError && <p className="alert error" role="alert">
      {actionError}
    </p>}
    {notice && <p className="ms-ai-monitor-notice" role="status">{notice} Kết quả sẽ cập nhật trong bảng bên dưới.</p>}
    {!data ? <p role="status">
      {error ? 'Chưa tải được trạng thái hệ thống.' : 'Đang tải trạng thái AI…'}
    </p> : <>
      <div className="ms-ai-monitor-section">
        <h3>Cấu hình và trạng thái hệ thống AI</h3>
        <div className="ms-ai-monitor-grid ms-model-config">
          <article className="ms-ai-monitor-metric">
            <span>Chat Model cấu hình</span>
            <strong>
              {data.configuredModel || 'Chưa cấu hình'}
            </strong>
          </article>
          <article className="ms-ai-monitor-metric">
            <span>Model phản hồi thực tế</span>
            <strong>
              {data.responseModel || 'Chưa xác minh'}
            </strong>
            <small>
              {data.responseModel ? 'Metadata do Gemini trả về trong lần kiểm tra gần nhất' : data.gemini?.status === 'UP' ? 'Gemini phản hồi nhưng không cung cấp tên model' : 'Bấm Kiểm tra kết nối để xác minh'}
            </small>
          </article>
          <article className="ms-ai-monitor-metric">
            <span>Temperature</span>
            <strong>
              {data.temperature || 'Mặc định'}
            </strong>
          </article>
          <article className="ms-ai-monitor-metric">
            <span>Embedding Model cấu hình</span>
            <strong>
              {data.embeddingModel || 'Chưa cấu hình'}
            </strong>
          </article>
        </div>
        <p className="ms-ai-monitor-help">Model thực tế chỉ được xác minh bằng metadata của lần kiểm tra trực tiếp, không phải tên model cấu hình. {data.gemini?.checkedAt ? `Lần kiểm tra: ${time(data.gemini.checkedAt)} · ${data.gemini.durationMs ?? '—'} ms` : ''}</p>
      </div>
      <div className="ms-ai-monitor-grid health">
        <ProbeCard
          title="Google Gemini"
          icon={Sparkles}
          probe={data.gemini}
          configured={data.geminiConfigured}
        />
        <ProbeCard
          title="Redis · PING"
          icon={Database}
          probe={data.redis}
          configured={data.redisConfigured}
        />
        <ProbeCard
          title="Vector Store · Tìm kiếm"
          icon={Layers}
          probe={data.vector}
          configured={data.vectorConfigured}
        />
      </div>
      <p className="ms-ai-monitor-help">Kết quả kiểm tra kết nối là kết quả lần thử gần nhất, không phải trạng thái trực tuyến liên tục. Kiểm tra vector gọi embedding và truy vấn index thật; kiểm tra Gemini không gửi nội dung của khách hàng.</p>
      <div className="ms-ai-monitor-actions">
        <button
          type="button"
          className="btn outline"
          disabled={!!action || checking}
          onClick={() => run('probe')}
        >
          <Activity size={16} />
          {checking || action === 'probe' ? 'Đang kiểm tra…' : 'Kiểm tra kết nối'}
        </button>
      </div>
      <div className="ms-ai-monitor-section">
        <div className="ms-ai-monitor-header">
          <div>
            <h3>Đồng bộ Redis Vector Store</h3>
            <p>Tự động đồng bộ 1 lần khi khởi động hệ thống; có thể bấm đồng bộ thủ công khi cần.</p>
          </div>
          <span className={'ms-ai-monitor-chip ' + (syncError ? 'error' : busy ? 'working' : '')}>
            {!syncReady ? 'Chưa cấu hình' : busy ? 'Đang đồng bộ' : syncError ? 'Lần gần nhất thất bại' : sync?.status === 'SUCCESS' ? 'Đã kiểm tra danh mục' : 'Chưa có kết quả'}
          </span>
        </div>
        <div className="ms-ai-monitor-grid counts">
          <article className="ms-ai-monitor-metric">
            <span>Vector đã đồng bộ</span>
            <strong>
              {counts ? `${counts.synced}/${counts.total}` : '—'}
            </strong>
            <small>Sản phẩm có khóa vector và hash nội dung khớp</small>
          </article>
          <article className="ms-ai-monitor-metric">
            <span>Đang chờ đồng bộ</span>
            <strong>
              {counts ? counts.pending : '—'}
            </strong>
            <small>Thiếu vector hoặc nội dung đã thay đổi</small>
          </article>
          <article className="ms-ai-monitor-metric">
            <span>Chờ dọn vector cũ</span>
            <strong>
              {counts ? counts.obsolete : '—'}
            </strong>
            <small>Manifest của sản phẩm không còn hoạt động</small>
          </article>
        </div>
        <div className="ms-ai-monitor-progress-label">
          <strong>Tiến độ đồng bộ nội dung</strong>
          <b>
            {percent == null ? '—' : `${percent}%`}
          </b>
        </div>
        <progress
          className="ms-ai-monitor-progress"
          max={100}
          value={percent == null ? 0 : percent}
          aria-label={percent == null ? 'Chưa có dữ liệu tiến độ' : 'Tiến độ đồng bộ nội dung'}
        />
        <p className="ms-ai-monitor-help">
          {counts ? `Số liệu kiểm tra: ${time(counts.checkedAt)}. ` : 'Chưa có số liệu kiểm tra Redis và MariaDB. '}
          {syncError ? 'Số liệu có thể chưa đầy đủ do lần đồng bộ thất bại. ' : ''}
          {busy ? 'Reindex có thể vẫn đang chạy ngay cả khi nội dung hiện tại đạt 100%. ' : ''}
          {counts?.total === 0 ? 'Không có sản phẩm hoạt động cần lập chỉ mục.' : ''}
        </p>
        {lastRun && <p className="ms-ai-monitor-help">Lần chạy gần nhất: {time(lastRun.finishedAt)} · {sources[lastRun.source] || lastRun.source}{lastRun.errorCode ? ` · Lỗi: ${lastRun.errorCode}` : ''}</p>}
        <div className="ms-ai-monitor-actions">
          <button
            type="button"
            className="btn outline"
            disabled={!syncReady || busy || !!action}
            onClick={() => run('sync')}
          ><RefreshCw size={16} /> Đồng bộ thay đổi</button>
          <button
            type="button"
            className="btn primary"
            disabled={!syncReady || busy || !!action}
            onClick={() => run('reindex')}
          ><RotateCcw size={16} /> Reindex toàn bộ</button>
        </div>
      </div>
      <div className="ms-ai-monitor-section">
        <h3>Lịch sử đồng bộ gần đây</h3>
        <p className="ms-ai-monitor-help">30 lượt có thay đổi, thao tác thủ công hoặc lỗi gần nhất kể từ khi Backend khởi động. Không lưu câu hỏi, API key hoặc nội dung lỗi nhạy cảm.</p>
        <div className="ms-ai-monitor-table-wrap">
          <table className="ms-ai-monitor-table">
            <thead>
              <tr>
                <th>Thời gian</th>
                <th>Nguồn</th>
                <th>Thêm</th>
                <th>Cập nhật</th>
                <th>Xóa</th>
                <th>Kết quả</th>
              </tr>
            </thead>
            <tbody>
              {sync?.history?.length ? sync.history.map((r, i) => <tr key={`${r.startedAt}-${i}`}>
                <td>
                  {time(r.finishedAt)}
                </td>
                <td>
                  {sources[r.source] || r.source}
                </td>
                <td>
                  {r.added}
                </td>
                <td>
                  {r.updated}
                </td>
                <td>
                  {r.removed}
                </td>
                <td>
                  <span className={'ms-ai-monitor-state ' + (r.status === 'SUCCESS' ? 'state-up' : 'state-error')}>{r.status === 'SUCCESS' ? <CheckCircle2 size={15} /> : <AlertCircle size={15} />} {r.status === 'SUCCESS' ? 'Hoàn thành' : 'Thất bại'}</span>
                  {r.errorCode && <small>
                    {r.errorCode}
                  </small>}
                </td>
              </tr>) : <tr>
                <td colSpan={6}>Chưa có lịch sử đồng bộ có thay đổi.</td>
              </tr>}
            </tbody>
          </table>
        </div>
      </div>
    </>}
    <AiPerformance />
    <p className="ms-ai-monitor-help">Màn hình tự làm mới số liệu mỗi 5 giây khi đang mở. Làm mới không gọi Gemini; chỉ nút Kiểm tra kết nối và các tác vụ đồng bộ có thể sử dụng quota.</p>
  </section>;
}
