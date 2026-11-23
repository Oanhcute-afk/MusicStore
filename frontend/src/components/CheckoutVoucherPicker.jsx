import { useEffect, useState } from 'react';
import { api, errorText, money } from '../api';
import './checkout-voucher-picker.css';
export default function CheckoutVoucherPicker({ selectedIds, province, selectedCode, onApply, fingerprint }) {
  const [open, setOpen] = useState(false), [data, setData] = useState(null), [choice, setChoice] = useState(''), [error, setError] = useState(''), [revision, setRevision] = useState(0);
  useEffect(() => { if (!open) return; const ac = new AbortController(); setData(null); setError('');
    (async () => { try { const {data: preview} = await api.get('/orders/preview', {params:{cartItemIds:selectedIds,province:province||undefined},signal:ac.signal});
      const {data: rows} = await api.get('/coupons/checkout-options', {params:{subtotal:preview.subtotal},signal:ac.signal});
      if(!ac.signal.aborted){setData({subtotal:preview.subtotal,rows});setChoice(rows.some(r => r.code === selectedCode && r.eligible) ? selectedCode : '');}
    } catch(e) {if(!ac.signal.aborted)setError(errorText(e));} })(); return()=>ac.abort();
  }, [open, selectedIds, province, fingerprint, revision]);
  const rows = data?.rows || [], best = Math.max(0,...rows.filter(r=>r.eligible).map(r=>Number(r.estimatedDiscount)));
  const valid = !choice || rows.some(r=>r.code===choice&&r.eligible);
  return <div className="ms-checkout-picker"><button type="button" className="btn outline full" aria-expanded={open} onClick={()=>setOpen(v=>!v)}>{open?'Đóng danh sách voucher':'Chọn mã giảm giá'} {open?'▴':'▾'}</button>
    {open&&<section className="ms-checkout-picker-body"><h4>Voucher của tôi</h4>{data&&<p className="muted small">Giá trị đơn sau khuyến mãi: {money(data.subtotal)}</p>}{error&&<p className="alert error">{error} <button type="button" className="text-link" onClick={()=>setRevision(r=>r+1)}>Thử lại</button></p>}{!data&&!error&&<p className="muted">Đang kiểm tra mã…</p>}
      {data&&<><label className="ms-checkout-voucher-row"><input type="radio" name="checkout-voucher" checked={!choice} onChange={()=>setChoice('')}/>Không sử dụng voucher</label>{rows.map(r=><label key={r.id} className={'ms-checkout-voucher-row'+(choice===r.code?' selected':'')+(!r.eligible?' unavailable':'')}><input type="radio" name="checkout-voucher" checked={choice===r.code} disabled={!r.eligible} onChange={()=>setChoice(r.code)}/><span><strong>{r.eligible?`Giảm ${money(r.estimatedDiscount)}`:r.discountType==='PERCENT'?`Giảm ${r.discountValue}%`:`Giảm ${money(r.discountValue)}`}</strong><small>{r.code} · Đơn từ {money(r.minOrderAmount)}</small>{r.eligible&&best>0&&Number(r.estimatedDiscount)===best&&<small className="ms-voucher-best">Tiết kiệm nhiều nhất</small>}{!r.eligible&&<small className="ms-voucher-reason">{r.reason}</small>}</span></label>)}{!rows.length&&<p className="muted">Bạn chưa có voucher trong ví.</p>}<button type="button" className="btn primary full" disabled={!valid} onClick={()=>{onApply(choice);setOpen(false);}}>Áp dụng {choice||'lựa chọn'}</button></>}
    </section>}
  </div>;
}
