import { test } from 'node:test';
import assert from 'node:assert/strict';
import { employeeNotificationPath } from '../components/notificationRoutes.mjs';
test('employee notification routes never open customer order page', () => {
  assert.equal(employeeNotificationPath('STAFF', { order_id: 12, target_tab: 'orders' }), '/staff?tab=orders&id=12');
  assert.equal(employeeNotificationPath('ADMIN', { target_tab: 'cases', target_id: 15 }), '/admin?tab=cases&id=15');
  assert.equal(employeeNotificationPath('STAFF_LEADER', { target_tab: 'chat', target_id: 6 }), '/staff?tab=chat&id=6');
  assert.equal(employeeNotificationPath('STAFF', { target_tab: 'https://example.org' }), '/staff?tab=overview');
});
