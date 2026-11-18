import { buildRewardPayload } from './loyaltyAdminPayload.mjs';
import { useEffect, useState } from 'react';
import { api, errorText, money, dateText } from '../api';
import { Notice } from './Layout';
import { Award, Gift, History, Plus } from 'lucide-react';
import './operations-upgrade.css';
const num = v => Number(v || 0).toLocaleString('vi-VN');
const emptyReward = {
  code: '',
  description: '',
  discountType: 'FIXED',
  discountValue: '',
  minOrderAmount: 0,
  maxDiscount: '',
  usageLimit: '',
  startAt: '',
  endAt: '',
  pointsCost: '',
  minimumTier: 0
};
export default function AdminLoyalty() {
  const [tab, T] = useState('summary'),
    [data, D] = useState(null),
    [program, P] = useState(null),
    [reward, R] = useState(emptyReward),
    [creating, C] = useState(false),
    [history, H] = useState(null),
    [page, Page] = useState(0),
    [error, E] = useState(''),
    [success, S] = useState(''),
    [busy, B] = useState(false);
  async function load() {
    const {
      data: d
    } = await api.get('/admin/loyalty');
    D(d);
    P(d.program);
  }
  useEffect(() => {
    load().catch(e => E(errorText(e)));
  }, []);
  useEffect(() => {
    if (tab !== 'history') return;
    let live = true;
    api.get('/admin/loyalty/redemptions', {
      params: {
        page
      }
    }).then(r => {
      if (live) H(r.data);
    }).catch(e => {
      if (live) E(errorText(e));
    });
    return () => {
      live = false;
    };
  }, [tab, page]);
  async function save(fn, msg) {
    if (busy) return;
    B(true);
    E('');
    S('');
    try {
      await fn();
      S(msg);
      try {
        await load();
      } catch {
        E('Đã lưu nhưng chưa tải lại được dữ liệu. Vui lòng tải lại trang.');
      }
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  const change = (k, v) => R(x => ({
    ...x,
    [k]: v
  }));
  const create = e => {
    e.preventDefault();
    save(async () => {
      await api.post('/admin/loyalty/rewards', buildRewardPayload(reward));
      C(false);
      R(emptyReward);
    }, 'Đã tạo phần thưởng');
  };
  const update = (id, key, v) => D(old => ({
    ...old,
    rewards: old.rewards.map(x => x.id === id ? {
      ...x,
      [key]: v
    } : x)
  }));
  return <section className="ms-ops-upgrade">
    <h2><Award size={24} /> Quản lý khách hàng thân thiết</h2>
    <p className="muted">Quản lý chương trình tích điểm, ưu đãi và ngưỡng hạng. Không thay đổi điều kiện voucher đã cấp.</p>
    <Notice error={error} success={success} />
    <div className="tabs">
      {[
        ['summary', 'Tổng quan'],
        ['rewards', 'Phần thưởng'],
        ['tiers', 'Hạng thành viên'],
        ['history', 'Lịch sử đổi điểm']
      ].map(([k, label]) => <button
        key={k}
        className={tab === k ? 'active' : ''}
        onClick={() => {
          T(k);
          E('');
          S('');
        }}
      >
        {label}
      </button>)}
    </div>
    {!data ? <p>Đang tải dữ liệu...</p> : <>
      {tab === 'summary' && <div className="ms-ops-metrics">
        {[
          ['Khách hàng', data.summary.customers],
          ['Điểm khả dụng', data.summary.available],
          ['Điểm cần thu hồi', data.summary.recovery],
          ['Phần thưởng đang bật', data.rewards.filter(x => x.is_active).length]
        ].map(([l, v]) => <div className="panel" key={l}>
          <small>
            {l}
          </small>
          <strong>
            {num(v)}
          </strong>
        </div>)}
      </div>}
      {tab === 'rewards' && <>
        {data.rewards.some(r => r.minimum_tier == null) && <p className="alert">Backend chưa cập nhật quyền lợi theo hạng; không đổi hạng tối thiểu cho đến khi deploy hoàn tất.</p>}
        <div className="ms-ops-title">
          <h3><Gift size={20} /> Phần thưởng đổi điểm</h3>
          <button className="btn primary" onClick={() => C(!creating)}><Plus size={16} /> {creating ? 'Đóng' : 'Thêm phần thưởng'}</button>
        </div>
        <p className="muted small">Tắt phần thưởng chỉ ngăn đổi mới, mã đã đổi vẫn theo điều kiện ban đầu. Mỗi khách đổi một lần/mã.</p>
        {creating && <form className="panel form-panel" onSubmit={create}>
          <div className="ms-ops-form-grid">
            <label>Mã voucher<input
              required
              maxLength={40}
              value={reward.code}
              onChange={e => change('code', e.target.value)}
            /></label>
            <label>Mô tả<input
              required
              maxLength={300}
              value={reward.description}
              onChange={e => change('description', e.target.value)}
            /></label>
            <label>Hạng tối thiểu<select value={reward.minimumTier} onChange={e => change('minimumTier', Number(e.target.value))}>{['Bronze','Silver','Gold','Platinum'].map((x,i)=><option key={x} value={i}>{x}</option>)}</select></label>
            <label>Loại giảm<select value={reward.discountType} onChange={e => change('discountType', e.target.value)}>
              <option value="FIXED">Tiền cố định</option>
              <option value="PERCENT">Phần trăm</option>
            </select></label>
            {[
              ['discountValue', 'Giá trị giảm', 1],
              ['minOrderAmount', 'Đơn tối thiểu', 0],
              ['maxDiscount', 'Giảm tối đa (không bắt buộc)', 0],
              ['usageLimit', 'Giới hạn lượt đổi (không bắt buộc)', 1],
              ['pointsCost', 'Điểm cần đổi', 1]
            ].map(([k, l, min]) => <label key={k}>
              {l}
              <input
                type="number"
                min={min}
                step="1"
                required={!['maxDiscount', 'usageLimit'].includes(k)}
                value={reward[k]}
                onChange={e => change(k, e.target.value)}
              />
            </label>)}
            {[['startAt', 'Bắt đầu'], ['endAt', 'Hết hạn']].map(([k, l]) => <label key={k}>
              {l}
              <input
                type="datetime-local"
                required
                value={reward[k]}
                onChange={e => change(k, e.target.value)}
              />
            </label>)}
          </div>
          <button className="btn primary" disabled={busy}>Tạo voucher thành viên</button>
        </form>}
        <div className="panel table-scroll">
          <table>
            <thead>
              <tr>
                <th>Voucher</th>
                <th>Giảm giá</th>
                <th>Đã đổi</th>
                <th>Điểm đổi</th><th>Hạng tối thiểu</th>
                <th>Cho đổi mới</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {data.rewards.map(r => <tr key={r.id}>
                <td>
                  <b>
                    {r.code}
                  </b>
                  <small className="muted" style={{
                    display: 'block'
                  }}>Đơn từ {money(r.min_order_amount)} · {dateText(r.end_at)}{!r.coupon_active ? ' · Coupon đã tắt' : ''}</small>
                </td>
                <td>
                  {r.discount_type === 'PERCENT' ? r.discount_value + '%' : money(r.discount_value)}
                </td>
                <td>
                  {r.redeemed}
                  {r.usage_limit != null ? ` / ${r.usage_limit}` : ''}
                </td>
                <td>
                  <input
                    aria-label={'Điểm đổi ' + r.code}
                    type="number"
                    min="1"
                    value={r.points_cost}
                    onChange={e => update(r.id, 'points_cost', e.target.value)}
                  />
                </td>
                <td><select value={r.minimum_tier ?? 0} onChange={e => update(r.id, 'minimum_tier', Number(e.target.value))}>{['Bronze','Silver','Gold','Platinum'].map((x,i)=><option key={x} value={i}>{x}</option>)}</select></td>
                <td>
                  <input
                    aria-label={'Bật đổi ' + r.code}
                    type="checkbox"
                    checked={Boolean(r.is_active)}
                    onChange={e => update(r.id, 'is_active', e.target.checked)}
                  />
                </td>
                <td>
                  <button
                    className="btn outline small"
                    disabled={busy || Number(r.points_cost) < 1}
                    onClick={() => save(() => api.put('/admin/loyalty/rewards/' + r.id, {
                      pointsCost: Number(r.points_cost),
                      active: Boolean(r.is_active),
                      minimumTier: Number(r.minimum_tier ?? 0)
                    }), 'Đã cập nhật ' + r.code)}
                  >Lưu</button>
                </td>
              </tr>)}
            </tbody>
          </table>
        </div>
      </>}
      {tab === 'tiers' && program && <form
        className="panel form-panel"
        onSubmit={e => {
          e.preventDefault();
          save(() => api.put('/admin/loyalty/program', {
            spendPerPoint: program.spend_per_point,
            silver: program.silver_points,
            gold: program.gold_points,
            platinum: program.platinum_points
          }), 'Đã lưu chương trình');
        }}
      >
        <p className="muted">Member từ 0 điểm. Ngưỡng phải tăng dần. Tỷ lệ mới chỉ áp dụng cho đơn tạo sau khi lưu.</p>
        {[
          ['spend_per_point', 'Số tiền (đ) để tích 1 điểm', 1000],
          ['silver_points', 'Silver', 1],
          ['gold_points', 'Gold', 1],
          ['platinum_points', 'Platinum', 1]
        ].map(([k, l, min]) => <label key={k}>
          {l}
          <input
            required
            type="number"
            min={min}
            step="1"
            value={program[k]}
            onChange={e => P(x => ({
              ...x,
              [k]: e.target.value
            }))}
          />
        </label>)}
        <button className="btn primary" disabled={busy}>Lưu cấu hình</button>
      </form>}
      {tab === 'history' && <>
        <h3><History size={20} /> Lịch sử đổi điểm</h3>
        <div className="panel table-scroll">
          <table>
            <thead>
              <tr>
                <th>Khách hàng</th>
                <th>Voucher</th>
                <th>Điểm</th>
                <th>Thời gian</th>
              </tr>
            </thead>
            <tbody>
              {history?.items.map(r => <tr key={r.id}>
                <td>
                  {r.full_name}
                </td>
                <td>
                  {r.code}
                </td>
                <td>
                  {num(r.points_cost)}
                </td>
                <td>
                  {dateText(r.created_at)}
                </td>
              </tr>)}
            </tbody>
          </table>
          {history?.total === 0 && <p>Chưa có giao dịch đổi điểm.</p>}
        </div>
        <div className="table-actions">
          <button className="btn outline" disabled={!page} onClick={() => Page(x => x - 1)}>Trước</button>
          <span>Trang {page + 1}</span>
          <button
            className="btn outline"
            disabled={!history || (page + 1) * 30 >= history.total}
            onClick={() => Page(x => x + 1)}
          >Sau</button>
        </div>
      </>}
    </>}
  </section>;
}
