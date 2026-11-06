import test from 'node:test';
import assert from 'node:assert/strict';
import { localDay } from '../src/components/financeDates.mjs';
test('finance dates use local calendar fields', () => {
    assert.equal(localDay(new Date(2026, 0, 2, 23, 59)), '2026-01-02');
    assert.equal(localDay(new Date(2024, 1, 29)), '2024-02-29');
});
