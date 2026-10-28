import test from 'node:test';
import assert from 'node:assert/strict';
import { dashboardSeries } from '../src/components/dashboardSeries.mjs';
test('empty dashboard preserves chart defaults', () => assert.deepEqual(dashboardSeries(null, ['red']), { months: [], max: 1, states: [], total: 0, stops: [] }));
test('dashboard keeps month order and excludes zero-count states', () => {
    const x = dashboardSeries({ monthly: { '2026-10': 0, '2026-11': '20' }, statuses: [{ status: 'PENDING', count: '1' }, { status: 'CANCELLED', count: 0 }, { status: 'COMPLETED', count: 3 }] }, ['red', 'blue']);
    assert.equal(x.max, 20);
    assert.equal(x.total, 4);
    assert.deepEqual(x.stops, ['red 0% 25%', 'blue 25% 100%']);
    assert.deepEqual(x.months, [['2026-10', 0], ['2026-11', '20']]);
});
