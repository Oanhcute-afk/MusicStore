import { useEffect, useState } from 'react';
import { api } from '../api';
import '../customer-upgrade.css';
export const norm = s => String(s || '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/đ/g, 'd').replace(/[^a-z0-9]+/g, ' ').trim().replace(/^(thanh pho|tinh|tp) /, '');
export function canonicalProvince(p) {
  return PROVINCES.find(x => norm(x) === norm(p)) || (['hcm', 'tp hcm'].includes(norm(p)) ? 'Hồ Chí Minh' : '');
}
const PROVINCES = [
  "Hà Nội",
  "Hải Phòng",
  "Huế",
  "Đà Nẵng",
  "Cần Thơ",
  "Hồ Chí Minh",
  "Tuyên Quang",
  "Cao Bằng",
  "Lào Cai",
  "Thái Nguyên",
  "Lạng Sơn",
  "Quảng Ninh",
  "Bắc Ninh",
  "Phú Thọ",
  "Hưng Yên",
  "Ninh Bình",
  "Thanh Hóa",
  "Nghệ An",
  "Hà Tĩnh",
  "Quảng Trị",
  "Quảng Ngãi",
  "Gia Lai",
  "Khánh Hòa",
  "Lâm Đồng",
  "Đắk Lắk",
  "Đồng Nai",
  "Tây Ninh",
  "Vĩnh Long",
  "Đồng Tháp",
  "An Giang",
  "Cà Mau",
  "Lai Châu",
  "Điện Biên",
  "Sơn La"
];
export function ProvinceSelect({
  value,
  onChange,
  required = true
}) {
  return <select
    required={required}
    value={canonicalProvince(value) || ''}
    onChange={e => onChange(e.target.value)}
  >
    <option value="">Chọn tỉnh/thành</option>
    {PROVINCES.map(p => <option key={p}>
      {p}
    </option>)}
  </select>;
}
export default function ShippingAddress({
  province,
  ward,
  line,
  onChange
}) {
  const [units, U] = useState(null),
    [failed, F] = useState(false);
  useEffect(() => {
    const ac = new AbortController();
    fetch('https://provinces.open-api.vn/api/v2/?depth=2', {
      signal: ac.signal
    }).then(r => {
      if (!r.ok) throw Error();
      return r.json();
    }).then(d => {
      if (!Array.isArray(d) || !d.some(p => Array.isArray(p.wards))) throw Error();
      U(d);
    }).catch(() => {
      if (!ac.signal.aborted) F(true);
    });
    const timeout = setTimeout(() => {
      ac.abort();
      F(true);
    }, 8000);
    return () => {
      clearTimeout(timeout);
      ac.abort();
    };
  }, []);
  const matching = units?.find(p => norm(p.name) === norm(province));
  const wards = matching?.wards || [];
  const validWard = wards.find(w => norm(w.name) === norm(ward));
  return <>
    <div className="ms-upgrade-shipping">
      <label>Tỉnh / Thành phố<ProvinceSelect
        value={province}
        onChange={v => onChange({
          province: v,
          ward: '',
          line
        })}
      /></label>
      <label>Phường / Xã / Đặc khu{wards.length ? <select required value={validWard?.name || ''} onChange={e => onChange({
        province,
        ward: e.target.value,
        line
      })}><option value="">Chọn phường/xã hiện hành</option>{wards.map(w => <option key={w.code}>{w.name}</option>)}</select> : <input required maxLength={120} value={ward || ''} placeholder="Nhập phường/xã hiện hành" onChange={e => onChange({
        province,
        ward: e.target.value,
        line
      })} />}</label>
    </div>
    {!wards.length && <small className="muted">
      {failed ? 'Không tải được danh mục phường/xã. Vui lòng nhập và kiểm tra thủ công.' : units ? 'Chọn tỉnh/thành hiện hành.' : 'Đang tải danh mục hành chính…'}
    </small>}
    <label>Số nhà, đường, thôn/ấp<input
      required
      maxLength={300}
      value={line || ''}
      onChange={e => onChange({
        province,
        ward,
        line: e.target.value
      })}
    /></label>
  </>;
}
