import test from 'node:test';
import assert from 'node:assert/strict';
import { DEFAULT_PAGE_SIZE, MANAGEMENT_PAGE_SIZES, MANAGEMENT_SEARCH_DELAY_MS, managementPageLabel } from '../src/components/managementPageState.mjs';
test('management pagination keeps defaults and empty/loading labels', () => {
    assert.deepEqual(MANAGEMENT_PAGE_SIZES, [10, 20, 50]);
    assert.equal(DEFAULT_PAGE_SIZE, 20);
    assert.equal(MANAGEMENT_SEARCH_DELAY_MS, 250);
    assert.equal(managementPageLabel({ total: 0, page: 0, pages: 0 }, false), '0 bản ghi · Trang 0/0');
    assert.equal(managementPageLabel({ total: 25, page: 1, pages: 2 }, false), '25 bản ghi · Trang 2/2');
    assert.equal(managementPageLabel({}, true), 'Đang tải…');
});
