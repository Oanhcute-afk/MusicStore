import test from 'node:test';
import assert from 'node:assert/strict';
import {
  getCaseNextAction,
  canStaffRequestCancel,
  canLeaderReviewCancel,
  isPendingCancelRequest,
  latestCancelRequestEvent
} from '../src/components/orderCasesState.mjs';

test('STAFF can accept SUBMITTED case but cannot inspect after RECEIVED', () => {
  const submitted = { id: 1, status: 'SUBMITTED', order_item_id: 10, requested_quantity: 1 };
  const received = { id: 1, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: null };

  assert.equal(getCaseNextAction(submitted, 'STAFF'), 'ACCEPT');
  assert.equal(getCaseNextAction(received, 'STAFF'), null);
  assert.equal(canStaffRequestCancel(received, 'STAFF'), true);
  assert.equal(canLeaderReviewCancel(received, 'STAFF'), false);
});

test('STAFF with pending CANCEL_REQUEST cannot inspect or submit duplicate cancel request', () => {
  const pending = { id: 2, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: 'CANCEL_REQUEST' };

  assert.equal(isPendingCancelRequest(pending), true);
  assert.equal(getCaseNextAction(pending, 'STAFF'), null);
  assert.equal(canStaffRequestCancel(pending, 'STAFF'), false);
  assert.equal(canLeaderReviewCancel(pending, 'STAFF'), false);
});

test('STAFF_LEADER and ADMIN review pending cancel request before inspecting', () => {
  const pending = { id: 3, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: 'CANCEL_REQUEST' };
  const afterReject = { id: 3, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: 'CANCEL_REJECTED' };

  for (const role of ['STAFF_LEADER', 'ADMIN']) {
    assert.equal(getCaseNextAction(pending, role), null);
    assert.equal(canLeaderReviewCancel(pending, role), true);
    assert.equal(canStaffRequestCancel(pending, role), false);

    assert.equal(getCaseNextAction(afterReject, role), 'INSPECT');
    assert.equal(canLeaderReviewCancel(afterReject, role), false);
  }
});

test('latestCancelRequestEvent returns the newest CANCEL_REQUEST entry', () => {
  const events = [
    { status: 'SUBMITTED', note: 'Loi am thanh' },
    { status: 'CANCEL_REQUEST', note: 'Ly do lan 1' },
    { status: 'CANCEL_REJECTED', note: 'Tiep tuc xu ly' },
    { status: 'CANCEL_REQUEST', note: 'Ly do lan 2' }
  ];
  assert.equal(latestCancelRequestEvent(events)?.note, 'Ly do lan 2');
});
