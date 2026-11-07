import test from 'node:test';
import assert from 'node:assert/strict';
import { duration, filterWorkTasks, workDeadlineClass } from '../src/components/workDashboardState.mjs';
test('SLA boundaries and ordering stay unchanged', () => {
    const rows = [-1, 0, 120, 121].map(remaining_minutes => ({ remaining_minutes }));
    assert.deepEqual(filterWorkTasks(rows, 'soon'), rows.slice(1, 3));
    assert.deepEqual(filterWorkTasks(rows, 'overdue'), rows.slice(0, 1));
    assert.deepEqual(filterWorkTasks(rows, 'all'), rows);
    assert.deepEqual(rows.map(r => workDeadlineClass(r.remaining_minutes)), ['overdue', 'soon', 'soon', 'on-time']);
});
test('duration keeps absolute minute formatting', () => {
    assert.equal(duration(-125), '2 giờ 5 phút');
    assert.equal(duration(0), '0 phút');
    assert.equal(duration(60), '1 giờ 0 phút');
});
