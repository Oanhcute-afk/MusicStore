import { DEFAULT_PAGE_SIZE, MANAGEMENT_PAGE_SIZES, MANAGEMENT_SEARCH_DELAY_MS, managementPageLabel } from './managementPageState.mjs';
import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
export function useManagementPage(path, params = {}) {
  const key = JSON.stringify(params),
    [page, setPage] = useState(0),
    [size, setSize] = useState(DEFAULT_PAGE_SIZE),
    [version, setVersion] = useState(0),
    [data, setData] = useState({
      items: [],
      total: 0,
      page: 0,
      pages: 0
    }),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(false);
  const [previous, setPrevious] = useState(key + '|' + path);
  const filterKey = key + '|' + path;
  useEffect(() => {
    if (previous !== filterKey) {
      setPrevious(filterKey);
      setPage(0);
    }
  }, [filterKey, previous]);
  useEffect(() => {
    if (!path || previous !== filterKey) return;
    const controller = new AbortController();
    setLoading(true);
    setError('');
    const timer = setTimeout(async () => {
      try {
        const r = await api.get(path, {
          params: {
            ...JSON.parse(key),
            page,
            size
          },
          signal: controller.signal
        });
        if (!controller.signal.aborted) setData(r.data);
      } catch (e) {
        if (!controller.signal.aborted) setError(errorText(e));
      } finally {
        if (!controller.signal.aborted) setLoading(false);
      }
    }, MANAGEMENT_SEARCH_DELAY_MS);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [path, key, page, size, version, previous, filterKey]);
  return {
    data,
    loading,
    error,
    setPage,
    setSize,
    size,
    reload: () => setVersion(v => v + 1)
  };
}
export function ManagementPaging({
  paging
}) {
  const {
    data: d,
    loading,
    error,
    size,
    setPage,
    setSize
  } = paging;
  return <div className="ms-manage-paging">
    {error && <span role="alert" className="alert error">
      {error}
    </span>}
    <span aria-live="polite">
      {managementPageLabel(d, loading)}
    </span>
    <label> Mỗi trang <select
      value={size}
      onChange={e => {
        setSize(Number(e.target.value));
        setPage(0);
      }}
    >
      {MANAGEMENT_PAGE_SIZES.map(n => <option key={n}>
        {n}
      </option>)}
    </select></label>
    <button
      className="btn outline small"
      disabled={loading || d.page <= 0}
      onClick={() => setPage(d.page - 1)}
    >‹ Trước</button>
    <button
      className="btn outline small"
      disabled={loading || d.page + 1 >= d.pages}
      onClick={() => setPage(d.page + 1)}
    >Sau ›</button>
  </div>;
}
export function StateFilter({
  value,
  onChange,
  options,
  label = 'Tất cả trạng thái'
}) {
  return <select aria-label={label} value={value} onChange={e => onChange(e.target.value)}>
    <option value="">
      {label}
    </option>
    {options.map(([k, v]) => <option key={k} value={k}>
      {v}
    </option>)}
  </select>;
}
