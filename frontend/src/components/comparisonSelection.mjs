// A response belongs only to the exact, ordered selection that requested it.
export const selectionKey = ids => JSON.stringify(ids.map(String));
export function matchesSelection(expected, responseIds) {
  return Array.isArray(responseIds) && selectionKey(expected) === selectionKey(responseIds);
}
export function isCurrentComparison(job, active, ids) {
  return job === active && !job.controller.signal.aborted && job.key === selectionKey(ids);
}
