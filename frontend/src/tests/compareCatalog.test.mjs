import test from 'node:test';
import assert from 'node:assert/strict';
import { rankCompareCandidates, matchingCandidates, groupLabel, hasKnownDifference } from '../components/compareCatalog.mjs';
import { selectionKey, matchesSelection, isCurrentComparison } from '../components/comparisonSelection.mjs';
const p = {
  id: 1,
  name: 'Piano điện Korg B2',
  price: 10,
  stock: 2,
  comparisonGroup: '2:piano dien'
};
const guitar = {
  id: 2,
  name: 'Guitar Yamaha F310',
  price: 3,
  stock: 2,
  comparisonGroup: '1:guitar acoustic'
};
const organ = {
  id: 3,
  name: 'Organ Yamaha PSR',
  price: 5,
  stock: 2,
  comparisonGroup: '3:keyboard'
};
const piano = {
  id: 4,
  name: 'Piano Yamaha',
  price: 15,
  stock: 2,
  comparisonGroup: '2:piano dien'
};
test('same type first, other categories remain selectable', () => assert.deepEqual(rankCompareCandidates(p, [p, guitar, organ, piano, guitar, {
  id: 5,
  active: false
}]).map(x => x.id), [4, 3, 2]));
test('search across categories and excludes existing selection', () => {
  assert.deepEqual(matchingCandidates([guitar, organ, piano], [p, guitar], 'organ yamaha'), [organ]);
  assert.deepEqual(matchingCandidates([guitar, organ, piano], [p], 'piano dien'), [piano]);
});
test('missing technical specifications are not differences', () => {
  assert.equal(hasKnownDifference(['88', 'Chưa có thông tin', '—']), false);
  assert.equal(hasKnownDifference(['88', '61', 'Chưa có thông tin']), true);
});
test('category labels are localized', () => assert.equal(groupLabel(guitar), 'Guitar Acoustic'));
test('three mixed IDs require complete response and stale result is ignored', () => {
  const ids = [p.id, guitar.id, organ.id];
  assert.equal(matchesSelection(ids, [1, 2]), false);
  assert.equal(matchesSelection(ids, [1, 2, 3]), true);
  const job = {
    controller: new AbortController(),
    key: selectionKey(ids)
  };
  assert.equal(isCurrentComparison(job, job, [1, 3]), false);
  job.controller.abort();
  assert.equal(isCurrentComparison(job, job, ids), false);
});
