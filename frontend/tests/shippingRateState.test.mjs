import test from 'node:test';
import assert from 'node:assert/strict';
import { normalizeShippingRate, shippingRatePayload } from '../src/components/shippingRateState.mjs';
test('shipping rate compatibility preserves explicit zero and old defaults', () => {
    const row = { region: 'HCM', regular_fee: 30, free_threshold: 200, bulky_fee: 50, min_days: 1, max_days: 2, bulky_extra_days: 1, special_fee: 0 };
    const normalized = normalizeShippingRate(row);
    assert.equal(normalized.special_fee, 0);
    assert.equal(normalized.special_extra_days, 1);
    assert.equal(normalized.large_fee, 0);
    assert.deepEqual(shippingRatePayload(normalized), { regularFee: 30, freeThreshold: 200, bulkyFee: 50, minDays: 1, maxDays: 2, bulkyExtraDays: 1, largeFee: 0, largeExtraDays: 0, specialFee: 0, specialExtraDays: 1 });
});
