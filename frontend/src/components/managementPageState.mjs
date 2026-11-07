export const DEFAULT_PAGE_SIZE = 20;
export const MANAGEMENT_PAGE_SIZES = [10, 20, 50];
export const MANAGEMENT_SEARCH_DELAY_MS = 250;
export function managementPageLabel(d, loading) {
    return loading ? 'Đang tải…' : `${d.total || 0} bản ghi · Trang ${d.pages ? d.page + 1 : 0}/${d.pages || 0}`;
}
