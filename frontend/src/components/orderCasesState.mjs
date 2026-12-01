export function isLeaderRole(role) {
  return ['ADMIN', 'STAFF_LEADER'].includes(role);
}

export function isPendingCancelRequest(c) {
  return Boolean(c && ['SUBMITTED', 'RECEIVED'].includes(c.status) && c.cancel_state === 'CANCEL_REQUEST');
}

export function getCaseNextAction(c, role) {
  if (!c) return null;
  const leader = isLeaderRole(role);
  const legacy = !c.order_item_id || !c.requested_quantity;
  if (c.status === 'SUBMITTED') return !isPendingCancelRequest(c) ? 'ACCEPT' : null;
  if (c.status === 'RECEIVED') return !isPendingCancelRequest(c) ? 'INSPECT' : null;
  if (c.status === 'INSPECTED') return leader ? 'DECIDE' : null;
  if (c.status === 'DECIDED') return leader ? (legacy && c.decision !== 'REJECT' ? 'REOPEN_DECISION' : 'COMPLETE') : null;
  return null;
}

export function canStaffEscalateToLeader(c, role) {
  return Boolean(c && role === 'STAFF' && c.status !== 'CLOSED');
}

export function canAdminManageComplaintBlock(c, role) {
  return Boolean(c && role === 'ADMIN' && c.order_item_id);
}

export function canLeaderReviewCancel(c, role) {
  return Boolean(c && isLeaderRole(role) && isPendingCancelRequest(c));
}

export function latestCancelRequestEvent(events) {
  if (!Array.isArray(events)) return null;
  for (let i = events.length - 1; i >= 0; i--) {
    if (events[i]?.status === 'CANCEL_REQUEST') return events[i];
  }
  return null;
}
