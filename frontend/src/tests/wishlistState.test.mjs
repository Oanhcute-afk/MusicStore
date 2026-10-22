import test from 'node:test';
import assert from 'node:assert/strict';
import { filterWishlist, savedDrop, discountPercent } from '../components/wishlistState.mjs';
const items = [
  {id: 1, name: 'Guitar điện Yamaha', skuCode: 'PAC112', price: 800, originalPrice: 1000, savedPrice: 900, savedAt: '2026-11-01T10:00:00'},
  {id: 2, name: 'Piano điện', skuCode: 'P145', price: 500, originalPrice: 1000, savedPrice: null, savedAt: '2026-11-02T10:00:00'},
  {id: 3, name: 'Guitar Classic', price: 300, originalPrice: 300, savedPrice: 200, savedAt: '2026-11-03T10:00:00'}
];
test('search ignores accents and matches model/SKU', () => {
  assert.deepEqual(filterWishlist(items, 'guitar dien', 'newest').map(p => p.id), [1]);
  assert.deepEqual(filterWishlist(items, 'p145', 'newest').map(p => p.id), [2]);
});
test('unknown saved prices are never treated as actual drops', () => {
  assert.equal(savedDrop(items[1]), null);
  assert.equal(savedDrop(items[2]), 0);
  assert.deepEqual(filterWishlist(items, '', 'drop', true).map(p => p.id), [1]);
});
test('sorting by prices, saved time and sale percentage', () => {
  assert.deepEqual(filterWishlist(items, '', 'priceAsc').map(p => p.id), [3, 2, 1]);
  assert.deepEqual(filterWishlist(items, '', 'priceDesc').map(p => p.id), [1, 2, 3]);
  assert.deepEqual(filterWishlist(items, '', 'oldest').map(p => p.id), [1, 2, 3]);
  assert.deepEqual(filterWishlist(items, '', 'discount').map(p => p.id), [2, 1, 3]);
  assert.equal(discountPercent(items[1]), 50);
});
