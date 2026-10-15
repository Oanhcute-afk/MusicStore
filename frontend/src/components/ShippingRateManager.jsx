import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
import { Notice } from './Layout';
const labels = {
  HCM: 'TP. Hồ Chí Minh',
  SOUTH: 'Miền Nam (ngoài TP.HCM)',
  OTHER: 'Các tỉnh/thành khác'
};
const fields = [
  ['regular_fee', 'Phí thường'],
  ['free_threshold', 'Miễn phí hàng thường từ'],
  ['bulky_fee', 'Phụ phí mỗi nhạc cụ cồng kềnh'],
  ['min_days', 'Số ngày tối thiểu'],
  ['max_days', 'Số ngày tối đa'],
  ['bulky_extra_days', 'Ngày tăng thêm hàng cồng kềnh'],
  ['large_fee', 'Phụ phí mỗi hàng kích thước lớn'],
  ['large_extra_days', 'Ngày tăng thêm hàng kích thước lớn'],
  ['special_fee', 'Phụ phí mỗi hàng vận chuyển đặc biệt'],
  ['special_extra_days', 'Ngày tăng thêm hàng đặc biệt']
];
export default function ShippingRateManager() {
  const [rows, R] = useState([]),
    [error, E] = useState(''),
    [success, S] = useState(''),
    [busy, B] = useState(false);
  useEffect(() => {
    api.get('/admin/shipping-rates').then(r => R(r.data.map(x => ({
      ...x,
      large_fee: x.large_fee ?? 0,
      large_extra_days: x.large_extra_days ?? 0,
      special_fee: x.special_fee ?? x.bulky_fee,
      special_extra_days: x.special_extra_days ?? x.bulky_extra_days
    })))).catch(e => E(errorText(e)));
  }, []);
  async function save(e, r) {
    e.preventDefault();
    if (busy) return;
    B(true);
    E('');
    S('');
    try {
      await api.put('/admin/shipping-rates/' + r.region, {
        regularFee: r.regular_fee,
        freeThreshold: r.free_threshold,
        bulkyFee: r.bulky_fee,
        minDays: r.min_days,
        maxDays: r.max_days,
        bulkyExtraDays: r.bulky_extra_days,
        largeFee: r.large_fee,
        largeExtraDays: r.large_extra_days,
        specialFee: r.special_fee,
        specialExtraDays: r.special_extra_days
      });
      S('Đã lưu khu vực ' + labels[r.region]);
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  return <section>
    <Notice error={error} success={success} />
    <p>Mức phí do cửa hàng thiết lập, không phải báo giá từ đơn vị vận chuyển. Hàng nhỏ/thường dùng phí cơ bản; phụ phí theo từng chiếc, không miễn. Hàng lớn có thể có phụ phí. Đơn hỗn hợp lấy thời gian giao lâu nhất. Đơn hàng cũ giữ nguyên phí và dự kiến giao.</p>
    {rows.map(r => <form className="panel form-panel" key={r.region} onSubmit={e => save(e, r)}>
      <h3>
        {labels[r.region]}
      </h3>
      {fields.map(([k, label]) => <label key={k}>
        {label}
        <input
          required
          type="number"
          min="0"
          step="1"
          value={r[k]}
          onChange={e => R(old => old.map(x => x.region === r.region ? {
            ...x,
            [k]: e.target.value
          } : x))}
        />
      </label>)}
      <button className="btn primary" disabled={busy}>Lưu quy tắc</button>
    </form>)}
  </section>;
}
