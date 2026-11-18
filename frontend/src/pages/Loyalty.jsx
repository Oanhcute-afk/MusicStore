import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, TicketPercent, ArrowRight, History, Gift, CheckCircle2, Coins, ArrowUpRight, ArrowDownRight, Info } from 'lucide-react';
import { api, errorText, money, dateText } from '../api';
import { useAuth } from '../context/AuthContext';
import { Notice, Loading } from '../components/Layout';
import '../loyalty-redesign.css';
const number = value => Number(value || 0).toLocaleString('vi-VN');
export default function Loyalty() {
  const [data, setData] = useState(null);
  const [redeemed, setRedeemed] = useState([]);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [busyId, setBusyId] = useState(null);
  const lock = useRef(false);
  const {
    refresh
  } = useAuth();
  async function load() {
    const [a, b] = await Promise.all([api.get('/account/loyalty'), api.get('/account/loyalty/redemptions')]);
    setData(a.data);
    setRedeemed(b.data);
  }
  useEffect(() => {
    load().catch(e => setError(errorText(e)));
  }, []);
  async function redeem(reward) {
    if (Number(reward.minimum_tier || 0) > Number(data?.tier?.level ?? index) || lock.current || reward.owned || reward.exhausted || Number(data?.recovery || 0) > 0 || Number(data?.points || 0) < Number(reward.points_cost)) return;
    if (!confirm(`Đổi ${number(reward.points_cost)} điểm lấy ${reward.code}?`)) return;
    lock.current = true;
    setBusyId(reward.id);
    setError('');
    setSuccess('');
    try {
      const {
        data: result
      } = await api.post('/account/loyalty/redeem', {
        couponId: reward.id
      });
      // Reflect the committed redemption immediately, even if a subsequent refresh fails.
      setData(old => old ? {
        ...old,
        points: result.points,
        rewards: old.rewards.map(r => r.id === reward.id ? {
          ...r,
          owned: true
        } : r)
      } : old);
      setSuccess(`Đã đổi mã ${reward.code} vào ví ưu đãi.`);
      try {
        await load();
        await refresh();
      } catch {
        setError('Đổi điểm thành công nhưng chưa tải lại được dữ liệu. Vui lòng tải lại trang để cập nhật lịch sử.');
      }
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusyId(null);
      lock.current = false;
    }
  }
  const points = Number(data?.points || 0);
  const earned = Number(data?.earned || 0);
  const recovery = Number(data?.recovery || 0);
  const program = data?.program || {};
  const tiers = [
    ['Bronze', 0],
    ['Silver', Number(program.silver_points ?? 500)],
    ['Gold', Number(program.gold_points ?? 2000)],
    ['Platinum', Number(program.platinum_points ?? 5000)]
  ];
  const index = tiers.findLastIndex(tier => earned >= tier[1]);
  const tier = tiers[index];
  const next = tiers[index + 1];
  const range = next ? next[1] - tier[1] : 1;
  const progress = next ? Math.min(range, Math.max(0, earned - tier[1])) : 1;
  const rewards = data?.rewards || [];
  const history = data?.history || [];
  return <section className="ms-loyalty" aria-labelledby="ms-loyalty-title">
    <header className="ms-loyalty-heading">
      <h2 id="ms-loyalty-title"><Award size={26} aria-hidden="true" /> Khách hàng thân thiết</h2>
      <p>Tích lũy điểm sau mỗi đơn hàng, đổi ưu đãi cho lần mua nhạc cụ tiếp theo.</p>
    </header>
    <Notice error={error} success={success} />
    {!data ? error ? <button
      type="button"
      className="btn outline"
      onClick={() => {
        setError('');
        load().catch(e => setError(errorText(e)));
      }}
    >Thử lại</button> : <Loading /> : <>
      <section
        className={`ms-loyalty-member ms-loyalty-tier-${tier[0].toLowerCase()}`}
        aria-label="Hạng thành viên và số điểm"
      >
        <div className="ms-loyalty-rank">
          <span className="ms-loyalty-medal">
            <Award size={30} aria-hidden="true" />
          </span>
          <div>
            <span className="ms-loyalty-label">Hạng thành viên</span>
            <h3>
              {tier[0] === 'Member' ? 'Member' : `${tier[0]} Member`}
            </h3>
          </div>
        </div>
        <div className="ms-loyalty-balances">
          <div>
            <span className="ms-loyalty-label">Điểm tích lũy khả dụng</span>
            <strong className="ms-loyalty-points">{number(points)} <small>điểm</small></strong>
          </div>
          <div className="ms-loyalty-earned">
            <span className="ms-loyalty-label">Điểm xét hạng</span>
            <strong>{number(earned)} điểm</strong>
            <small>Điều chỉnh khi hoàn tiền</small>
          </div>
        </div>
        <div className="ms-recovery">
          <span>Điểm cần thu hồi</span>
          <strong>{number(recovery)} điểm</strong>
          {recovery > 0 && <small>Điểm đơn hàng tiếp theo sẽ bù khoản điểm đã dùng trước khi hoàn tiền.</small>}
        </div>
        <progress
          className="ms-loyalty-progress"
          value={progress}
          max={range}
          aria-label="Tiến độ đến hạng thành viên tiếp theo"
        />
        <div className="ms-loyalty-progress-labels">
          <span>
            {tier[0]}
          </span>
          <span>
            {next ? `${next[0]} · ${number(next[1])} điểm` : 'Hạng cao nhất'}
          </span>
        </div>
        <p className="ms-loyalty-next">
          {next ? <>Cần thêm <b>{number(next[1] - earned)} điểm</b> để đạt hạng {next[0]}.</> : 'Bạn đã đạt hạng thành viên cao nhất!'}
        </p>
        <div className="ms-loyalty-member-footer">
          <span><Info size={16} aria-hidden="true" /> Tỷ lệ hiện hành: mỗi {money(program.spend_per_point ?? 100000)} giá trị đơn được 1 điểm (áp dụng theo lúc đặt); hoàn tiền điều chỉnh điểm. Mỗi mã chỉ đổi một lần.</span>
          <Link to="/account/coupons">Xem ví mã giảm giá <ArrowRight size={16} /></Link>
        </div>
      </section>
      <section className="ms-loyalty-section"><h3>Đặc quyền thành viên MusicStore</h3>
        <div className="ms-loyalty-benefits">{[
          ['Bronze', 'Tích điểm tiêu chuẩn; đổi voucher cơ bản'], ['Silver', 'Thưởng thêm 10% điểm; mở khóa voucher Silver'],
          ['Gold', 'Thưởng thêm 20% điểm; giảm tới 10.000đ phí giao hàng thường; mở khóa voucher Gold'],
          ['Platinum', 'Thưởng thêm 30% điểm; giảm tới 20.000đ phí giao hàng thường; mở khóa voucher Platinum']
        ].map(([name, description], i) => <article className="panel" key={name}><Award size={23}/><div><strong>{name} {i === index && '· Hạng hiện tại'}</strong><p>{description}</p></div></article>)}</div>
        <p className="muted small">Quyền lợi theo hạng tại thời điểm đặt đơn. Ưu đãi phí giao chỉ áp dụng giỏ toàn hàng nhỏ/thông thường, không vượt phí giao thực tế. Voucher theo hạng do Admin tạo và bật.</p>
      </section>
      <section className="ms-loyalty-section" aria-labelledby="ms-loyalty-rewards-title">
        <div className="ms-loyalty-section-heading">
          <h3 id="ms-loyalty-rewards-title"><Gift size={22} aria-hidden="true" /> Đổi điểm lấy voucher</h3>
          <span>{rewards.length} ưu đãi</span>
        </div>
        <p className="ms-loyalty-subtitle">Chọn voucher phù hợp. Mã đã đổi sẽ được lưu vào ví mã giảm giá của bạn.</p>
        {rewards.length ? <div className="ms-loyalty-rewards">
          {rewards.map(r => {
            const owned = Boolean(r.owned);
            const tierEligible = Number(r.minimum_tier || 0) <= Number(data?.tier?.level ?? index);
            const enough = recovery === 0 && points >= Number(r.points_cost) && tierEligible;
            const discount = r.discount_type === 'PERCENT' ? `${r.discount_value}%` : money(r.discount_value);
            return <article className={`ms-loyalty-voucher${owned ? ' is-redeemed' : ''}`} key={r.id}>
              <div className="ms-loyalty-voucher-top">
                <span className="ms-loyalty-ticket">
                  <TicketPercent size={22} aria-hidden="true" />
                </span>
                <span className="ms-loyalty-code">
                  {r.code}
                </span>
              </div>
              <h4>Giảm {discount}</h4>
              <p className="ms-loyalty-min">Đơn từ {money(r.min_order_amount)}</p>
              {r.max_discount != null && <p className="ms-loyalty-min">Giảm tối đa {money(r.max_discount)}</p>}
              <p className="ms-loyalty-expiry">Hạn sử dụng: {dateText(r.end_at)}</p>
              <div className="ms-loyalty-voucher-bottom">
                <strong className="ms-loyalty-cost"><Coins size={17} aria-hidden="true" /> {number(r.points_cost)} điểm</strong>
                {!owned && !tierEligible && <small className="ms-loyalty-missing">Yêu cầu hạng {tiers[Number(r.minimum_tier)]?.[0]}</small>}
                {!owned && !enough && tierEligible && <small className="ms-loyalty-missing">
                  {recovery > 0 ? "Cần bù điểm thu hồi trước" : `Cần thêm ${number(Math.max(0, Number(r.points_cost) - points))} điểm`}
                </small>}
                <button
                  type="button"
                  className="btn primary full"
                  disabled={busyId !== null || owned || Boolean(r.exhausted) || !enough}
                  onClick={() => redeem(r)}
                >
                  {owned ? <><CheckCircle2 size={16} /> Đã đổi</> : busyId === r.id ? 'Đang đổi…' : r.exhausted ? 'Hết lượt đổi' : enough ? 'Đổi điểm' : !tierEligible ? 'Chưa đủ hạng' : 'Chưa đủ điểm'}
                </button>
              </div>
            </article>;
          })}
        </div> : <p className="ms-loyalty-empty">Hiện chưa có voucher để đổi điểm.</p>}
      </section>
      <section className="ms-loyalty-section" aria-labelledby="ms-loyalty-history-title">
        <div className="ms-loyalty-section-heading">
          <h3 id="ms-loyalty-history-title"><History size={22} aria-hidden="true" /> Lịch sử tích lũy</h3>
        </div>
        <p className="ms-loyalty-subtitle">Các biến động cộng và trừ điểm gần đây.</p>
        {history.length ? <ul className="ms-loyalty-list">
          {history.map(h => {
            const delta = Number(h.delta);
            return <li key={h.id}>
              <span className={`ms-loyalty-event-icon ${delta > 0 ? 'positive' : 'negative'}`}>
                {delta > 0 ? <ArrowUpRight size={20} /> : <ArrowDownRight size={20} />}
              </span>
              <div className="ms-loyalty-event">
                <strong>
                  {{
                    EARN: "Hoàn tất đơn hàng",
                    REFUND: "Hoàn tiền đơn hàng",
                    REDEEM: "Đổi voucher"
                  }[h.event_kind] || (delta > 0 ? "Cộng điểm (lịch sử cũ)" : "Trừ điểm (lịch sử cũ)")}
                </strong>
                <small>{h.order_code || h.coupon_code || ""} {dateText(h.created_at)}</small>
              </div>
              <div className="ms-loyalty-event-value">
                <strong className={delta > 0 ? 'positive' : delta < 0 ? 'negative' : ''}>{delta > 0 ? '+' : ''}{number(delta)} điểm</strong>
                <small>Số dư: {number(h.balance_after)}{h.recovery_after > 0 ? ` · Cần thu hồi: ${number(h.recovery_after)}` : ""}</small>
              </div>
            </li>;
          })}
        </ul> : <p className="ms-loyalty-empty">Chưa có biến động điểm kể từ khi nâng cấp.</p>}
      </section>
      <section className="ms-loyalty-section" aria-labelledby="ms-loyalty-redemptions-title">
        <div className="ms-loyalty-section-heading">
          <h3 id="ms-loyalty-redemptions-title"><TicketPercent size={22} aria-hidden="true" /> Lịch sử đổi voucher</h3>
        </div>
        {redeemed.length ? <ul className="ms-loyalty-list">
          {redeemed.map((r, i) => <li key={`${r.code}-${r.created_at}-${i}`}>
            <span className="ms-loyalty-event-icon">
              <TicketPercent size={20} />
            </span>
            <div className="ms-loyalty-event">
              <strong>
                {r.code}
              </strong>
              <small>
                {dateText(r.created_at)}
              </small>
            </div>
            <div className="ms-loyalty-event-value">
              <strong className="negative">−{number(r.points_cost)} điểm</strong>
            </div>
          </li>)}
        </ul> : <p className="ms-loyalty-empty">Bạn chưa đổi voucher nào.</p>}
      </section>
    </>}
  </section>;
}
