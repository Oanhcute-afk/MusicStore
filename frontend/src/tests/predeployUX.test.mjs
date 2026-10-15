import test from 'node:test';
import assert from 'node:assert/strict';
import { correction, remember, distance } from '../components/searchHistory.mjs';
import { showComparisonRow } from '../components/compareCatalog.mjs';
test('brand typo and ambiguous corrections', () => {
  assert.equal(correction('yamha', ['Yamaha', 'Roland']), 'yamaha');
  assert.equal(distance('ymaaha', 'yamaha'), 1);
  assert.equal(correction('piano dien', ['Piano điện']), '');
  assert.equal(correction('F310', ['Fender']), '');
});
test('search history deduplicates accents and limits entries', () => {
  assert.deepEqual(remember(['Piano điện', 'Guitar'], 'piano dien'), ['piano dien', 'Guitar']);
  assert.equal(remember(Array.from({
    length: 8
  }, (_, i) => 'q' + i), 'new').length, 8);
});
test('compare filters are combinable and do not treat missing data as a difference', () => {
  assert.equal(showComparisonRow(['88', '—'], {
    differentOnly: true
  }), false);
  assert.equal(showComparisonRow(['88', '61', '—'], {
    differentOnly: true
  }), true);
  assert.equal(showComparisonRow(['88', '61', '—'], {
    differentOnly: true,
    comparableOnly: true
  }), false);
  assert.equal(showComparisonRow(['Chưa có đánh giá', '—'], {
    hideEmpty: true
  }), false);
  assert.equal(showComparisonRow(['88', '61'], {
    differentOnly: true,
    comparableOnly: true
  }), true);
});
