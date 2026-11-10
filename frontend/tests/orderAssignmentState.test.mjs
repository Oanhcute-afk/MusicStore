import test from 'node:test';
import assert from 'node:assert/strict';
import { assignable, canProcess } from '../src/components/orderAssignmentState.mjs';
test('assignment UI preserves owner checks and numeric ID normalization', () => {
    const order = { processingStaffId: '4' };
    assert.equal(canProcess(order, { role: 'STAFF', id: 4 }), true);
    assert.equal(canProcess(order, { role: 'STAFF', id: 5 }), false);
    assert.equal(canProcess({ processingStaffId: null }, { role: 'STAFF', id: 5 }), true);
    assert.equal(canProcess(order, { role: 'STAFF_LEADER', id: 5 }), true);
    assert.equal(canProcess(order, { role: 'ADMIN', id: 5 }), true);
});
test('assignment status list unchanged', () => {
    assert.deepEqual([...assignable], ['PENDING', 'CONFIRMED', 'PREPARING', 'INFO_INVALID', 'CANCEL_REQUESTED', 'READY_TO_SHIP']);
    assert.equal(assignable.has('SHIPPING'), false);
});
