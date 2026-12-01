import test from 'node:test';
import assert from 'node:assert/strict';
import {
  getCaseNextAction,
  canStaffEscalateToLeader,
  canAdminManageComplaintBlock,
  canLeaderReviewCancel,
  latestCancelRequestEvent
} from '../src/components/orderCasesState.mjs';

test('STAFF can ACCEPT SUBMITTED, INSPECT RECEIVED, and escalate to leader repeatedly while open', () => {
  const submitted = { id: 1, status: 'SUBMITTED', order_item_id: 10, requested_quantity: 1, cancel_state: null };
  const received = { id: 1, status: 'RECEIVED', order_item_id: 10, requested_quantity: 1, cancel_state: null };
  const inspected = { id: 1, status: 'INSPECTED', order_item_id: 10, requested_quantity: 1, cancel_state: null };
  const closed = { id: 1, status: 'CLOSED', order_item_id: 10, requested_quantity: 1, cancel_state: null };

  assert.equal(getCaseNextAction(submitted, 'STAFF'), 'ACCEPT');
  assert.equal(getCaseNextAction(received, 'STAFF'), 'INSPECT');
  assert.equal(getCaseNextAction(inspected, 'STAFF'), null);
  assert.equal(canStaffEscalateToLeader(submitted, 'STAFF'), true);
  assert.equal(canStaffEscalateToLeader(received, 'STAFF'), true);
  assert.equal(canStaffEscalateToLeader(inspected, 'STAFF'), true);
  assert.equal(canStaffEscalateToLeader(closed, 'STAFF'), false);
  assert.equal(canAdminManageComplaintBlock(received, 'STAFF'), false);
});

test('STAFF_LEADER and ADMIN can DECIDE and COMPLETE; only ADMIN can ban customer complaint per item', () => {
  const inspected = { id: 2, status: 'INSPECTED', order_item_id: 10, requested_quantity: 1, cancel_state: null };
  const decided = { id: 2, status: 'DECIDED', order_item_id: 10, requested_quantity: 1, decision: 'REFUND' };

  assert.equal(getCaseNextAction(inspected, 'STAFF_LEADER'), 'DECIDE');
  assert.equal(getCaseNextAction(decided, 'STAFF_LEADER'), 'COMPLETE');
  assert.equal(canAdminManageComplaintBlock(inspected, 'STAFF_LEADER'), false);
  assert.equal(canAdminManageComplaintBlock(inspected, 'ADMIN'), true);
  assert.equal(canLeaderReviewCancel({ ...inspected, status: 'RECEIVED', cancel_state: 'CANCEL_REQUEST' }, 'ADMIN'), true);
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
