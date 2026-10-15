import { downloadPdf } from '../pdfDownload.mjs';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, money, dateText, errorText } from '../api';
export function InvoiceButton({
  order
}) {
  return order?.status === 'DELIVERED' && order.finalizedAt || order?.status === 'CANCELLED' && order.completedAt && Number(order.refundedAmount) > 0 ? <Link className="btn outline small" to={`/invoice/${order.id}`}>Xem hóa đơn</Link> : null;
}
export default function Invoice() {
  const {
    id
  } = useParams(),
    [data, D] = useState(null),
    [error, E] = useState(''),
    [busy, B] = useState(false);
  useEffect(() => {
    let live = true;
    D(null);
    E('');
    api.get(`/invoices/${id}`).then(r => {
      if (live) D(r.data);
    }).catch(e => {
      if (live) E(errorText(e));
    });
    return () => {
      live = false;
    };
  }, [id]);
  async function download() {
    B(true);
    try {
      E('');
      await downloadPdf(api, `/invoices/${id}/download-data`, `MusicStore-${id}.pdf`);
    } catch (e) {
      E('Không tải được PDF: ' + errorText(e));
    } finally {
      B(false);
    }
  }
  const o = data?.order;
  return <div className="container section ms-invoice-page">
    {error && <p className="alert error">
      {error}
    </p>}
    {!o ? <p>
      {error ? 'Không thể mở phiếu.' : 'Đang tải phiếu…'}
    </p> : <>
      <div className="ms-invoice-actions">
        <button className="btn outline" onClick={() => window.history.back()}>← Quay lại</button>
        <button className="btn outline" disabled={busy} onClick={download}>
          {busy ? 'Đang tải…' : 'Tải PDF'}
        </button>
        <button className="btn primary" onClick={() => window.print()}>In đơn hàng</button>
      </div>
      <article className="panel form-panel ms-invoice">
        <div className="section-title">
          <div>
            <h2>musicstore.</h2>
            <h3>PHIẾU XÁC NHẬN ĐƠN HÀNG</h3>
          </div>
          <div>
            <strong>
              {o.order_code}
            </strong>
            <p>
              {dateText(o.finalized_at || o.completed_at)}
            </p>
            <span className="status">
              {o.status === 'CANCELLED' ? 'Đã hoàn tiền' : 'Hoàn tất'}
            </span>
          </div>
        </div>
        <p>Người nhận: {o.recipient_name} · {o.recipient_phone}</p>
        <p>Địa chỉ: {o.shipping_address}</p>
        <p>Phương thức: {o.payment_method} · {o.payment_recorded ? 'Đã ghi nhận thanh toán' : 'Cần đối soát thanh toán'}</p>
        <div className="table-scroll">
          <table>
            <thead>
              <tr>
                <th>Nhạc cụ</th>
                <th>SL</th>
                <th>Đơn giá</th>
                <th>Thành tiền</th>
              </tr>
            </thead>
            <tbody>
              {data.items.map(i => <tr key={i.sku}>
                <td>
                  {i.product_name}
                  <br />
                  <small>
                    {i.sku}
                    {Number(i.refunded_quantity) > 0 ? ` · Đã hoàn ${i.refunded_quantity} (${money(i.refunded_amount)})` : ''}
                  </small>
                </td>
                <td>
                  {i.quantity}
                </td>
                <td>
                  {money(i.unit_price)}
                </td>
                <td>
                  {money(i.line_total)}
                </td>
              </tr>)}
            </tbody>
          </table>
        </div>
        <dl>
          {[
            ['Tạm tính', o.subtotal],
            ['Voucher', -Number(o.discount_amount)],
            ['Vận chuyển', o.shipping_fee],
            ['Tổng đơn', o.total_amount],
            ['Đã hoàn tiền', o.refunded_amount],
            ['Giá trị còn lại', Number(o.total_amount) - Number(o.refunded_amount || 0)]
          ].map(([t, n]) => <div key={t}>
            <dt>
              {t}
            </dt>
            <dd>
              {money(n)}
            </dd>
          </div>)}
        </dl>
        <p className="muted">Phiếu xác nhận nội bộ, không phải hóa đơn điện tử thuế. Thanh toán online và hoàn tiền có thể là mô phỏng.</p>
      </article>
    </>}
  </div>;
}
