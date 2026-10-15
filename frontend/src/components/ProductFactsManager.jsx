import { useEffect, useState } from 'react';
import { api, errorText } from '../api';
import { Notice } from './Layout';
import '../customer-upgrade.css';
const fields = [
  ['dimensions', 'Kích thước (ghi rõ đơn vị)'],
  ['weight_kg', 'Trọng lượng (kg)'],
  ['box_contents', 'Phụ kiện thực tế đi kèm'],
  ['manual_url', 'URL hướng dẫn sử dụng (HTTPS)'],
  ['video_url', 'URL video trình diễn (HTTPS)'],
  ['recording_url', 'URL bản ghi đúng model (HTTPS)'],
  ['source_url', 'URL nguồn kiểm chứng (HTTPS)'],
  ['shipping_note', 'Lưu ý vận chuyển']
];
export default function ProductFactsManager({
  id
}) {
  const [data, D] = useState(null),
    [error, E] = useState(''),
    [success, S] = useState(''),
    [busy, B] = useState(false);
  useEffect(() => {
    const ac = new AbortController();
    D(null);
    E('');
    S('');
    api.get(`/admin/product-facts/${id}`, {
      signal: ac.signal
    }).then(r => {
      if (!ac.signal.aborted) D(r.data);
    }).catch(e => {
      if (!ac.signal.aborted) E(errorText(e));
    });
    return () => ac.abort();
  }, [id]);
  async function save(e) {
    e.preventDefault();
    if (busy) return;
    B(true);
    E('');
    S('');
    try {
      const f = data.facts;
      await api.put(`/admin/product-facts/${id}`, {
        dimensions: f.dimensions,
        weightKg: f.weight_kg === '' ? null : f.weight_kg,
        boxContents: f.box_contents,
        manualUrl: f.manual_url,
        videoUrl: f.video_url,
        recordingUrl: f.recording_url,
        sourceUrl: f.source_url,
        shippingNote: f.shipping_note
      });
      S('Đã lưu thông tin kiểm chứng.');
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  async function photo(v) {
    if (busy) return;
    B(true);
    E('');
    S('');
    try {
      await api.put(`/admin/variant-photos/${v.id}`, {
        imageUrl: v.image_url,
        sourceUrl: v.source_url
      });
      S('Đã lưu ảnh biến thể.');
    } catch (e) {
      E(errorText(e));
    } finally {
      B(false);
    }
  }
  return <section className="panel form-panel">
    <h3>Thông số và media theo đúng model</h3>
    <p className="muted">Chỉ nhập thông tin có tài liệu đối chiếu và quyền sử dụng. Để trống nếu chưa có dữ liệu; không dùng bản ghi minh họa làm bản ghi thật.</p>
    <Notice error={error} success={success} />
    {data && <>
      <form onSubmit={save}>
        {fields.map(([k, label]) => <label key={k}>
          {label}
          <input
            type={k === 'weight_kg' ? 'number' : k.endsWith('_url') ? 'url' : 'text'}
            min={k === 'weight_kg' ? '0.01' : undefined}
            step={k === 'weight_kg' ? '0.01' : undefined}
            value={data.facts[k] ?? ''}
            onChange={e => D(d => ({
              ...d,
              facts: {
                ...d.facts,
                [k]: e.target.value
              }
            }))}
          />
        </label>)}
        <button className="btn primary" disabled={busy}>Lưu dữ liệu model</button>
      </form>
      <h4>Ảnh theo biến thể</h4>
      {data.variants.map(v => <div key={v.id} className="ms-upgrade-card">
        <b>{v.variant_name} · {v.color || 'Mặc định'}</b>
        {[['image_url', 'URL ảnh chính xác'], ['source_url', 'URL nguồn']].map(([key, label]) => <label key={key}>
          {label}
          <input
            value={v[key] || ''}
            onChange={e => D(d => ({
              ...d,
              variants: d.variants.map(x => x.id === v.id ? {
                ...x,
                [key]: e.target.value
              } : x)
            }))}
          />
        </label>)}
        <button
          type="button"
          className="btn outline"
          disabled={busy}
          onClick={() => photo(v)}
        >Lưu ảnh biến thể</button>
      </div>)}
    </>}
  </section>;
}
