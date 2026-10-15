import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, money, errorText } from '../api';
import { useCart } from '../context/CartContext';
import { mediaForProduct, photoAttributes, repairPhotoError } from '../productMedia';
export default function FrequentlyBought({
  product,
  variant
}) {
  const [rows, R] = useState([]),
    [chosen, C] = useState(''),
    [busy, B] = useState(false),
    [msg, M] = useState(''),
    [err, E] = useState('');
  const {
    reload
  } = useCart();
  useEffect(() => {
    const ac = new AbortController();
    R([]);
    C('');
    M('');
    E('');
    if (variant?.id && Number(variant.stock) > 0) api.get(`/catalog/products/${product.id}/companions`, {
      params: {
        variantId: variant.id
      },
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) {
        R(r.data);
        C(String(r.data[0]?.variantId || ''));
      }
    }).catch(() => { });
    return () => ac.abort();
  }, [product.id, variant?.id]);
  if (!rows.length || !variant) return null;
  const accessory = rows.find(x => String(x.variantId) === chosen);
  const total = (Math.round(Number(variant.price) * 100) + (accessory ? Math.round(Number(accessory.price) * 100) : 0)) / 100;
  async function add() {
    if (!accessory || busy) return;
    B(true);
    E('');
    M('');
    try {
      await api.post('/cart/companions', {
        mainVariantId: variant.id,
        accessoryVariantId: accessory.variantId,
        expectedTotal: total
      });
      await reload();
      M('Đã thêm cả bộ vào giỏ hàng.');
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  return <section className="panel ms-frequently-bought">
    <h2>Thường mua cùng nhau</h2>
    <p className="muted">Gợi ý mua kèm theo thông số tương thích trong cửa hàng (không phải thống kê lượt mua).</p>
    {[product, ...(accessory ? [accessory] : [])].map((p, i) => {
      const image = mediaForProduct(p).main;
      return <div className="ms-companion-row" key={p.id}>
        <Link to={'/product/' + p.id}>
          <img
            src={image}
            alt={p.name}
            {...photoAttributes(image)}
            onError={e => repairPhotoError(e, p)}
          />
        </Link>
        <div>
          <Link to={'/product/' + p.id}>
            <strong>
              {p.name}
            </strong>
          </Link>
          <p>{i ? p.variantName : variant.name} · {money(i ? p.price : variant.price)}</p>
        </div>
      </div>;
    })}
    <label>Chọn sản phẩm đi kèm<select
      value={chosen}
      disabled={busy}
      onChange={e => {
        C(e.target.value);
        M('');
        E('');
      }}
    >
      <option value="">Không chọn mua kèm</option>
      {rows.map(p => <option key={p.variantId} value={p.variantId}>{p.name} – {money(p.price)}</option>)}
    </select></label>
    <div className="ms-companion-total">
      <strong>Tổng giá bộ</strong>
      <strong>
        {money(total)}
      </strong>
    </div>
    <button className="btn primary full" disabled={!accessory || busy} onClick={add}>
      {busy ? 'Đang thêm…' : 'Thêm cả bộ vào giỏ hàng'}
    </button>
    {msg && <p role="status">{msg} <Link to="/cart">Xem giỏ hàng</Link></p>}
    {err && <p role="alert" className="alert error">
      {err}
    </p>}
  </section>;
}
