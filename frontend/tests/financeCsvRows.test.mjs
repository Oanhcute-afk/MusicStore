import test from 'node:test';
import assert from 'node:assert/strict';
import { financeCsvRows } from '../src/components/financeCsvRows.mjs';
test('finance export distinguishes missing cost from zero', () => {
    const rows = financeCsvRows({ revenue: 100, cost: 0, profit: null, periodRefunds: 0, periodCaseRefunds: 0, periodCancellationRefunds: 0 }, '2026-11-01', '2026-11-30', [{ month: '2026-11', revenue: 100, cost: null, unknownLines: 1 }]);
    assert.deepEqual(rows[2], ['Giá vốn', 0]);
    assert.deepEqual(rows[3], ['Lợi nhuận gộp', 'Chưa đủ']);
    assert.deepEqual(rows.at(-1), ['2026-11', 100, 'Chưa đủ', 1]);
});
