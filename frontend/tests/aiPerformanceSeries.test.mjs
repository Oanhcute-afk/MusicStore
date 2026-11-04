import test from 'node:test';
import assert from 'node:assert/strict';
import { aiPerformanceSeries } from '../src/components/aiPerformanceSeries.mjs';
test('AI performance chart keeps empty and single-point coordinates', () => {
    assert.deepEqual(aiPerformanceSeries(null), { points: [], max: 1000, xy: [] });
    const d = { hourly: [{ hour: '2026-11-30 10:00', avgMs: 1000 }] };
    assert.deepEqual(aiPerformanceSeries(d).xy, [[316, 30]]);
});
test('AI chart preserves two hourly samples and scale', () => {
    const d = { hourly: [{ hour: '2026-11-30 10:00', avgMs: 1000 }, { hour: '2026-11-30 11:00', avgMs: 2000 }] };
    assert.equal(aiPerformanceSeries(d).max, 2000);
    assert.deepEqual(aiPerformanceSeries(d).xy, [[56, 107.5], [576, 30]]);
});
