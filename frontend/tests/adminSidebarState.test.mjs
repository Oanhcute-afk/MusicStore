import test from 'node:test';
import assert from 'node:assert/strict';
import { adminAlertCount } from '../src/components/adminSidebarState.mjs';
test('admin sidebar counts only orders and cases', () => {
    assert.equal(adminAlertCount('orders', { pending: '4' }), 4);
    assert.equal(adminAlertCount('cases', { newComplaints: 2 }), 2);
    assert.equal(adminAlertCount('users', { pending: 5 }), 0);
    assert.equal(adminAlertCount('orders', null), 0);
});
