import test from 'node:test';
import assert from 'node:assert/strict';
import {
  getCaseNextAction,
  canStaffRequestCancel,
  canLeaderReviewCancel,
  isPendingCancelRequest,
  latestCancelRequestEvent
} from '../src/components/orderCasesState.mjs';

test('STAFF on SUBMITTED case can either ACCEPT (forward to leader) or REQUEST_CANCEL', () => {
  const submitted = { id: 1, status: 'SUBMITTED', order_item_id: 10, requested_quantity: 1, cancel_state: null };

  assert.equal(getCaseNextAction(submitted, 'STAFF'), 'ACCEPT');
  assert.equal(canStaffRequestCancel(submitted, 'STAFF'), true);
  assert.equal(canLeaderReviewCancel(submitted, 'STAFF'), false);
});

test('STAFF after RECEIVED can only view or supplement info (no INSPECT, no REQUEST_CANCEL)', () => {
  const received = { id: 1, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: null };

  assert.equal(getCaseNextAction(received, 'STAFF'), null);
  assert.equal(canStaffRequestCancel(received, 'STAFF'), false);
  assert.equal(canLeaderReviewCancel(received, 'STAFF'), false);
});

test('STAFF with pending CANCEL_REQUEST on SUBMITTED cannot accept or submit duplicate cancel request', () => {
  const pending = { id: 2, status: 'SUBMITTED', order_item_id: 10, requested_quantity: 1, cancel_state: 'CANCEL_REQUEST' };

  assert.equal(isPendingCancelRequest(pending), true);
  assert.equal(getCaseNextAction(pending, 'STAFF'), null);
  assert.equal(canStaffRequestCancel(pending, 'STAFF'), false);
  assert.equal(canLeaderReviewCancel(pending, 'STAFF'), false);
});

test('STAFF_LEADER and ADMIN review pending cancel request on SUBMITTED or RECEIVED', () => {
  const pendingSubmitted = { id: 3, status: 'SUBMITTED', order_item_id: 10, requested_quantity: 1, cancel_state: 'CANCEL_REQUEST' };
  const afterRejectSubmitted = { id: 3, status: 'SUBMITTED', order_item_id: 10, requested_quantity: 1, cancel_state: 'CANCEL_REJECTED' };
  const received = { id: 4, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: null };

  for (const role of ['STAFF_LEADER', 'ADMIN']) {
    assert.equal(getCaseNextAction(pendingSubmitted, role), null);
    assert.equal(canLeaderReviewCancel(pendingSubmitted, role), true);
    assert.equal(canStaffRequestCancel(pendingSubmitted, role), false);

    assert.equal(getCaseNextAction(afterRejectSubmitted, role), 'ACCEPT');
    assert.equal(canLeaderReviewCancel(afterRejectSubmitted, role), false);

    assert.equal(getCaseNextAction(received, role), 'INSPECT');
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
