import test from 'node:test';
import assert from 'node:assert/strict';
import { selectedAttributes, toggleAttribute, toggleValue, clearAdvanced, changeCategory } from '../components/catalogFilterState.mjs';
const params = s => new URLSearchParams(s);
test('attributes from multiple groups and same group are preserved', () => {
  let q = params('categoryId=2&page=3&brandId=1');
  q = toggleAttribute(q, 1, '88');
  q = toggleAttribute(q, 2, 'Phím búa');
  q = toggleAttribute(q, 1, '76');
  assert.deepEqual(selectedAttributes(q), [['1', '88'], ['2', 'Phím búa'], ['1', '76']]);
  assert.equal(q.has('page'), false);
  assert.equal(q.get('brandId'), '1');
  q = toggleAttribute(q, 1, '88');
  assert.deepEqual(selectedAttributes(q), [['2', 'Phím búa'], ['1', '76']]);
});
test('legacy single attribute links upgrade without losing selection', () => {
  let q = params('attributeId=1&attributeValue=88');
  q = toggleAttribute(q, 2, 'USB: MIDI, Audio');
  assert.equal(q.has('attributeId'), false);
  assert.deepEqual(selectedAttributes(params(q.toString())), [['1', '88'], ['2', 'USB: MIDI, Audio']]);
});
test('brand selection is multi value and toggles independently', () => {
  let q = params('brandId=1&page=2');
  q = toggleValue(q, 'brandId', 2);
  assert.deepEqual(q.getAll('brandId'), ['1', '2']);
  q = toggleValue(q, 'brandId', 1);
  assert.deepEqual(q.getAll('brandId'), ['2']);
  assert.equal(q.has('page'), false);
});
test('changing categories clears dependent filters but preserves q and price', () => {
  let q = params('categoryId=2&brandId=1&color=red&attr=1%3A88&instrumentType=piano&minPrice=10&q=yamaha&page=3');
  q = changeCategory(q, 1);
  assert.equal(q.toString(), 'minPrice=10&q=yamaha&categoryId=1');
  assert.equal(changeCategory(q, 1).toString(), q.toString());
});
test('clear advanced preserves basic filters and category', () => {
  let q = params('categoryId=2&brandId=1&attr=1%3A88&instrumentType=piano&color=red&minPrice=10&page=3');
  q = clearAdvanced(q);
  assert.equal(q.toString(), 'categoryId=2&color=red&minPrice=10');
});
