import test from 'node:test';
import assert from 'node:assert/strict';
import { employeeNotificationPath } from '../src/components/notificationRoutes.mjs';
test('notification routing keeps role-specific tab allowlists', () => {
    assert.equal(employeeNotificationPath('ADMIN', { target_tab: 'inventory', target_id: 8 }), '/admin?tab=inventory&id=8');
    assert.equal(employeeNotificationPath('STAFF_LEADER', { target_tab: 'chat', target_id: 9 }), '/staff?tab=chat&id=9');
    assert.equal(employeeNotificationPath('ADMIN', { target_tab: 'chat' }), '/admin?tab=overview');
    assert.equal(employeeNotificationPath('STAFF', { target_tab: 'inventory' }), '/staff?tab=overview');
});
test('order id takes precedence and query is encoded', () => {
    assert.equal(employeeNotificationPath('STAFF_LEADER', { target_tab: 'unknown', order_id: 12, target_id: 99 }), '/staff?tab=orders&id=12');
    assert.equal(employeeNotificationPath('ADMIN', { target_tab: 'cases', target_id: 'a&b' }), '/admin?tab=cases&id=a%26b');
});
