import test from 'node:test';
import assert from 'node:assert/strict';
import { selectionKey, matchesSelection, isCurrentComparison } from '../src/components/comparisonSelection.mjs';
const jobFor = ids => ({
  key: selectionKey(ids),
  controller: new AbortController()
});
test('two -> three rejects old response and accepts exact current ids', () => {
  const two = [74, 42],
    three = [74, 42, 75],
    old = jobFor(two),
    fresh = jobFor(three);
  assert.equal(isCurrentComparison(old, fresh, three), false);
  assert.equal(matchesSelection(three, two), false);
  assert.equal(isCurrentComparison(fresh, fresh, three), true);
  assert.equal(matchesSelection(three, [74, 42, 75]), true);
});
test('remove and replace rejects old three even if counts are equal', () => {
  const old = jobFor([74, 42, 75]),
    fresh = jobFor([74, 75, 76]);
  assert.equal(isCurrentComparison(old, fresh, [74, 75, 76]), false);
  assert.equal(matchesSelection([74, 75, 76], [74, 42, 75]), false);
  assert.equal(matchesSelection([74, 75, 76], [74, 76, 75]), false);
});
test('abort and repeated identical selection cannot resurrect stale response', () => {
  const ids = [74, 42, 75],
    old = jobFor(ids),
    fresh = jobFor(ids);
  old.controller.abort();
  assert.equal(isCurrentComparison(old, old, ids), false);
  assert.equal(isCurrentComparison(old, fresh, ids), false);
  assert.equal(isCurrentComparison(fresh, fresh, ids), true);
  assert.equal(matchesSelection(ids, ['74', '42', '75']), true);
  assert.equal(matchesSelection(ids, undefined), false);
});
