import { test } from 'node:test';
import assert from 'node:assert/strict';
import { auditView } from '../src/auditFormat.mjs';
test('new operations use Vietnamese labels and show before/after', () => {
  let r = auditView({
    action: 'ORDER_STATUS',
    target: 'orders',
    target_id: 1,
    before_json: '{"status":"PREPARING"}',
    after_json: '{"status":"READY_TO_SHIP","orderCode":"MS-1"}'
  });
  assert.match(r.title, /Cập nhật trạng thái đơn hàng/);
  assert.equal(r.changes[0].before, 'Đang chuẩn bị');
  assert.equal(r.changes[0].after, 'Chờ giao hàng');
});
test('Redis sync shows request not completed', () => {
  let r = auditView({
    action: 'AI_SYNC',
    target: 'ai',
    after_json: '{"status":"REQUESTED"}'
  });
  assert.match(r.title, /Đồng bộ/);
  assert.equal(r.changes[0].after, 'Đã gửi yêu cầu');
});
