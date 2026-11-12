import test from 'node:test';
import assert from 'node:assert/strict';
import { validInventoryAdjustment, INVENTORY_PAGE_SIZE } from '../src/components/inventoryManagerState.mjs';
test('stock adjustment keeps original submit validation', () => {
    assert.equal(INVENTORY_PAGE_SIZE, 20);
    for (const qty of ['', '0', '-1', '1.5', 'abc'])
        assert.equal(validInventoryAdjustment(qty, 'kiểm kê'), false);
    assert.equal(validInventoryAdjustment('1', '  ab  '), false);
    assert.equal(validInventoryAdjustment('2', '  kiểm kê  '), true);
});
