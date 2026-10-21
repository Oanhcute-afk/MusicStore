import test from 'node:test';
import assert from 'node:assert/strict';
import { requestMessage } from '../components/loadState.mjs';
test('offline, timeout and 503 produce friendly messages', () => {
  assert.match(requestMessage({}, false), /Internet/);
  assert.match(requestMessage({code: 'ECONNABORTED'}), /khởi động/);
  assert.match(requestMessage({response: {status: 503}}), /khởi động/);
});
test('auth and not-found are not mistaken for empty results', () => {
  assert.match(requestMessage({response: {status: 401}}), /đăng nhập/);
  assert.match(requestMessage({response: {status: 403}}), /quyền/);
  assert.match(requestMessage({response: {status: 404}}), /Không tìm thấy/);
});

// Vite tries .mjs before .jsx. Windows filenames are usually case-insensitive,
// so extensionless imports of LoadState can accidentally select loadState.mjs.
import { readFileSync, existsSync } from 'node:fs';
test('loading UI imports explicitly select LoadState.jsx on Windows and Linux', () => {
  const consumers = [
    '../pages/Home.jsx', '../pages/Public.jsx', '../pages/ProductDetail.jsx',
    '../components/LeaderDashboard.jsx', '../components/WorkDashboard.jsx',
    '../components/WishlistPanel.jsx'
  ];
  for (const consumer of consumers) {
    const file = new URL(consumer, import.meta.url);
    // WishlistPanel is introduced by the third deployment stage.
    if (consumer.endsWith('/WishlistPanel.jsx') && !existsSync(file)) continue;
    const source = readFileSync(file, 'utf8');
    assert.match(source, /from\s+['"](?:\.\/|\.\.\/components\/)LoadState\.jsx['"]/, consumer);
    assert.doesNotMatch(source, /from\s+['"](?:\.\/|\.\.\/components\/)LoadState['"]/i, consumer);
  }
});
