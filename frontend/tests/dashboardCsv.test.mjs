import test from 'node:test';
import assert from 'node:assert/strict';
import { serializeDashboardCsv } from '../src/components/dashboardCsv.mjs';
test('CSV preserves BOM, quotes, commas, newlines and empty values', () => {
    assert.equal(serializeDashboardCsv([['Mã đơn', 'a,b', 'a"b', null], [], ['x\ny']]), '\ufeff"Mã đơn","a,b","a""b",""\r\n\r\n"x\ny"');
});
test('CSV neutralizes existing formula prefixes', () => {
    for (const value of ['=1+1', '+1', '-1', '@SUM', '\tfoo', '\rfoo']) {
        assert.equal(serializeDashboardCsv([[value]]), '\ufeff"\'' + value + '"');
    }
    assert.equal(serializeDashboardCsv([[0, false, 'plain']]), '\ufeff"0","false","plain"');
});
