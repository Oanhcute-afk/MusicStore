import test from 'node:test';
import assert from 'node:assert/strict';
import { buildRewardPayload } from '../src/components/loyaltyAdminPayload.mjs';
test('reward payload maps only blank optional values to null', () => {
    const source = { code: 'TEST', maxDiscount: '', usageLimit: '', minimumTier: 2, pointsCost: 10 };
    assert.deepEqual(buildRewardPayload(source), { ...source, maxDiscount: null, usageLimit: null });
    assert.equal(source.maxDiscount, '');
    assert.deepEqual(buildRewardPayload({ ...source, maxDiscount: 0, usageLimit: '3' }), { ...source, maxDiscount: 0, usageLimit: '3' });
});
