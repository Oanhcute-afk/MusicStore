import test from 'node:test';
import assert from 'node:assert/strict';
import { auditView } from '../src/auditFormat.mjs';
import { decodePdf, downloadPdf } from '../src/pdfDownload.mjs';
const view = (action, target, before, after, extra = {}) => auditView({
  action,
  target,
  target_id: 6,
  actor_role: 'STAFF_LEADER',
  before_json: JSON.stringify(before),
  after_json: JSON.stringify(after),
  ...extra
});
test('legacy decision uses historical event note and Vietnamese labels', () => {
  const x = view('DECIDE', 'order_cases', {
    status: 'INSPECTED'
  }, {
    status: 'DECIDED',
    decision: 'REFUND'
  }, {
    event_note: 'Hàng lỗi',
    order_code: 'MS-ABC'
  });
  assert.equal(x.title, 'Đưa ra quyết định: Hoàn tiền');
  assert.equal(x.reason, 'Hàng lỗi');
  assert.match(x.target, /MS-ABC/);
  assert.equal(x.changes[0].before, 'Đã kiểm tra');
  assert.equal(x.changes[0].after, 'Đã quyết định');
});
test('new reason takes precedence, rejected and exchanged decisions remain distinct', () => {
  assert.equal(view('DECIDE', 'order_cases', {}, {
    decision: 'REJECT',
    reason: 'Ngoài điều kiện'
  }, {
    event_note: 'Cũ'
  }).reason, 'Ngoài điều kiện');
  assert.equal(view('DECIDE', 'order_cases', {}, {
    decision: 'REJECT'
  }).title, 'Đưa ra quyết định: Từ chối');
  assert.equal(view('COMPLETE', 'order_cases', {}, {
    decision: 'EXCHANGE'
  }).title, 'Hoàn tất xử lý hồ sơ: Đổi hàng');
});
test('price, hide/unhide, account and stock labels', () => {
  assert.equal(view('UPDATE', 'variants', {
    price: 20000000
  }, {
    price: 10000000
  }).title, 'Cập nhật giá sản phẩm');
  assert.equal(view('VISIBILITY', 'reviews', {
    isVisible: true
  }, {
    isVisible: false
  }).title, 'Ẩn đánh giá');
  assert.equal(view('VISIBILITY', 'reviews', {
    isVisible: 0
  }, {
    isVisible: 1
  }).title, 'Hiện đánh giá');
  assert.equal(view('UPDATE', 'users', {
    isActive: true
  }, {
    isActive: false
  }).title, 'Khóa tài khoản');
  assert.equal(view('UPDATE', 'users', {
    isActive: false
  }, {
    isActive: true
  }).title, 'Mở khóa tài khoản');
  assert.match(view('ADJUST', 'inventory', {
    stockQuantity: 15
  }, {
    stockQuantity: 13,
    kind: 'ADJUST_OUT',
    reason: 'Kiểm kê'
  }).title, /Điều chỉnh tồn kho/);
});
test('old malformed or absent snapshots do not crash or invent a reason', () => {
  const x = auditView({
    action: 'ACCEPT',
    target: 'order_cases',
    before_json: '{bad',
    after_json: null
  });
  assert.equal(x.reason, '');
  assert.equal(x.changes.length, 0);
});
// Byte transport fixture: a PDF-shaped stream with high-bit bytes (not a renderer test).
const bytes = Buffer.concat([
  Buffer.from('%PDF-1.4\n%'),
  Buffer.from([0xe2, 0xe3, 0xcf, 0xd3, 0, 255]),
  Buffer.from('\n%%EOF\n')
]);
const payload = {
  base64: bytes.toString('base64'),
  size: bytes.length
};
test('PDF transport preserves binary bytes exactly', () => assert.deepEqual(Buffer.from(decodePdf(payload)), bytes));
test('empty, truncated, wrong content and missing EOF are rejected', () => {
  for (const p of [
    null,
    {
      base64: '',
      size: 0
    },
    {
      ...payload,
      size: bytes.length + 1
    },
    {
      base64: Buffer.from('<html>Forbidden</html>').toString('base64'),
      size: 22
    },
    {
      base64: Buffer.from('%PDF-1.4\nmissing').toString('base64'),
      size: 16
    }
  ]) assert.throws(() => decodePdf(p));
});
test('invalid response never attempts browser download', async () => {
  await assert.rejects(downloadPdf({
    get: async (path, options) => {
      assert.equal(path, '/invoices/38/download-data');
      assert.equal(options.responseType, 'json');
      return {
        data: {
          size: 0,
          base64: ''
        }
      };
    }
  }, '/invoices/38/download-data', 'MusicStore-38.pdf'), /PDF/);
});
