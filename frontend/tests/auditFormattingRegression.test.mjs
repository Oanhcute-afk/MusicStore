import test from 'node:test';
import assert from 'node:assert/strict';
import { auditView, parseSnapshot } from '../src/auditFormat.mjs';
test('audit rejects arrays, primitives and malformed snapshots', () => {
    for (const value of [null, 'null', '[]', '42', '{bad', [], false])
        assert.deepEqual(parseSnapshot(value), {});
    assert.deepEqual(parseSnapshot('{"price":0}'), { price: 0 });
});
test('standalone action titles and unknown action fallback remain unchanged', () => {
    assert.equal(auditView({ action: 'SHIP_CREATE', target: 'shipments' }).title, 'Tạo chuyến / phân công');
    assert.equal(auditView({ action: 'AI_REINDEX', target: 'ai' }).title, 'Reindex toàn bộ');
    assert.equal(auditView({ action: 'UNKNOWN', target: 'unknown' }).title, 'Thao tác quản trị đối tượng quản trị');
});
