import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { api, dateText, errorText } from '../api';
import { useAuth } from '../context/AuthContext';
import { Notice } from './Layout';
import { useSupportEvents } from './useSupportEvents';
import './support-chat-workflow.css';
import './support-chat-enhanced.css';

const stateText = { NEW: 'Chưa có hội thoại', WAITING: 'Đang chờ tiếp nhận', ACTIVE: 'Đang hỗ trợ', RESOLVED: 'Đã giải quyết' };
const PAGE = 40;
const merge = (a, b) => [...new Map([...a, ...b].map(m => [m.id, m])).values()].sort((x, y) => Number(x.id) - Number(y.id));
function updateThread(old, next, key) {
  if (!old || old.key !== key || old.round !== next.round) return { ...next, key };
  // A long disconnect may leave a gap. Reset to the newest contiguous page in that case.
  if (old.messages.length && next.messages.length && Number(next.messages[0].id) > Number(old.messages.at(-1).id)) return { ...next, key };
  return { ...next, key, messages: merge(old.messages, next.messages), hasMore: old.hasMore };
}
function ChatImage({ id }) {
  const [url, setUrl] = useState(''), [failed, setFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController(); let objectUrl;
    api.get(`/chat/messages/${id}/image`, { responseType: 'blob', signal: controller.signal }).then(r => {
      if (!controller.signal.aborted) { objectUrl = URL.createObjectURL(r.data); setUrl(objectUrl); }
    }).catch(() => { if (!controller.signal.aborted) setFailed(true); });
    return () => { controller.abort(); if (objectUrl) URL.revokeObjectURL(objectUrl); };
  }, [id]);
  return url ? <a href={url} target="_blank" rel="noreferrer"><img className="ms-chat-image" src={url} alt="Ảnh đính kèm trong hội thoại" /></a> : <small>{failed ? 'Không tải được ảnh' : 'Đang tải ảnh…'}</small>;
}
function Messages({ items, userId, hasMore, onOlder, typing }) {
  const viewport = useRef(null), pinned = useRef(true), previous = useRef(null), loading = useRef(false);
  const [olderBusy, setOlderBusy] = useState(false), [error, setError] = useState(''), [newMessage, setNewMessage] = useState(false);
  useLayoutEffect(() => {
    const el = viewport.current;
    if (!el) return;
    const old = previous.current;
    if (old && items.length && old.first !== items[0].id && Number(items[0].id) < Number(old.first)) {
      el.scrollTop += el.scrollHeight - old.height;
    } else if (pinned.current) {
      el.scrollTop = el.scrollHeight; setNewMessage(false);
    } else if (old && old.last !== items.at(-1)?.id) setNewMessage(true);
    previous.current = { first: items[0]?.id, last: items.at(-1)?.id, height: el.scrollHeight };
  }, [items, typing]);
  async function older() {
    if (loading.current || !hasMore || !items.length) return;
    loading.current = true; setOlderBusy(true); setError('');
    try { await onOlder(items[0].id); } catch(e) { setError(errorText(e)); } finally { loading.current = false; setOlderBusy(false); }
  }
  return <div className="ms-chat-message-wrap">
    <div className="chat-messages ms-enhanced-messages" ref={viewport} onScroll={e => {
      const el = e.currentTarget; pinned.current = el.scrollHeight - el.scrollTop - el.clientHeight < 64;
      if (pinned.current) setNewMessage(false);
      if (el.scrollTop < 30 && !pinned.current) older();
    }} aria-live="polite">
      {hasMore && <button className="btn outline small" type="button" disabled={olderBusy} onClick={older}>{olderBusy ? 'Đang tải…' : 'Tải tin nhắn trước'}</button>}
      {error && <p className="alert error">{error}</p>}
      {!items.length && <p className="muted">Chưa có tin nhắn.</p>}
      {items.map((message, index) => {
        const mine = Number(message.senderId) === Number(userId);
        const date = String(message.sentAt || '').slice(0, 10);
        const previousDate = String(items[index - 1]?.sentAt || '').slice(0, 10);
        const newRound = index > 0 && message.roundNo !== items[index - 1].roundNo;
        return <div key={message.id}>
          {date !== previousDate && <p className="ms-support-round">{date ? new Date(date + 'T12:00:00').toLocaleDateString('vi-VN') : 'Tin nhắn'}</p>}
          {newRound && <p className="ms-support-round">Hội thoại mới · Lần {message.roundNo}</p>}
          <div className={'bubble-msg ' + (mine ? 'mine' : 'theirs')}>
            {message.content && <p>{message.content}</p>}
            {message.hasImage && <ChatImage id={message.id} />}
            <small>{dateText(message.sentAt)} {mine && (message.isRead ? ' · ✓✓ Đã đọc' : ' · ✓ Đã gửi')}</small>
          </div>
        </div>;
      })}
      {typing && <p className="ms-chat-typing">● ● ● Đang nhập tin nhắn…</p>}
    </div>
    {newMessage && <button className="btn outline small ms-chat-new" onClick={() => { const el = viewport.current; if (el) el.scrollTop = el.scrollHeight; pinned.current = true; setNewMessage(false); }}>Tin nhắn mới ↓</button>}
  </div>;
}
function Composer({ disabled, onSend, onTyping }) {
  const [text, setText] = useState(''), [file, setFile] = useState(null), [error, setError] = useState(''), [busy, setBusy] = useState(false);
  const lastTyping = useRef(0), fileInput = useRef(null), lock = useRef(false);
  async function submit(event) {
    event.preventDefault(); if (lock.current || disabled || (!text.trim() && !file)) return;
    lock.current = true; setBusy(true); setError('');
    try {
      let imageBase64 = null;
      if (file) imageBase64 = await new Promise((resolve, reject) => { const reader = new FileReader(); reader.onerror = reject; reader.onload = () => resolve(String(reader.result).split(',')[1]); reader.readAsDataURL(file); });
      await onSend(text.trim(), imageBase64); setText(''); setFile(null); if (fileInput.current) fileInput.current.value = '';
    } catch(e) { setError(errorText(e)); } finally { lock.current = false; setBusy(false); }
  }
  return <form className="ms-chat-composer" onSubmit={submit}>
    {error && <p className="alert error">{error}</p>}
    {file && <p className="muted">Ảnh: {file.name} <button type="button" className="text-link" onClick={() => { setFile(null); if(fileInput.current) fileInput.current.value = ''; }}>Bỏ ảnh</button></p>}
    <div className="chat-form">
      <label className="ms-chat-attach" title="Gửi ảnh JPG/PNG tối đa 512 KB">Ảnh<input type="file" ref={fileInput} accept="image/jpeg,image/png" disabled={disabled || busy} onChange={e => {
        const f = e.target.files?.[0]; setError(''); if (!f) return;
        if (!['image/jpeg','image/png'].includes(f.type) || f.size > 512*1024) { setError('Chọn JPG/PNG tối đa 512 KB.'); e.target.value=''; return; } setFile(f);
      }} /></label>
      <input placeholder="Nhập tin nhắn…" value={text} maxLength={3000} disabled={disabled || busy} onChange={e => {
        setText(e.target.value); if (e.target.value.trim() && Date.now()-lastTyping.current > 2500) { lastTyping.current=Date.now(); onTyping(); }
      }} />
      <button className="btn primary" type="submit" disabled={disabled || busy || (!text.trim() && !file)}>Gửi</button>
    </div>
  </form>;
}
function useTyping(thread) {
  const [typing, setTyping] = useState(false);
  useEffect(() => { setTyping(Boolean(thread?.typing)); const timer=setTimeout(() => setTyping(false), 6500); return () => clearTimeout(timer); }, [thread]);
  return typing;
}
function RatingForm({ round }) {
  const [info, setInfo] = useState(null), [stars, setStars] = useState(0), [comment, setComment] = useState(''), [error, setError] = useState(''), [busy, setBusy] = useState(false), [skip, setSkip] = useState(false);
  useEffect(() => { let live=true; api.get('/chat/customer/rating', { params: { round } }).then(r=>{if(live)setInfo(r.data);}).catch(e=>{if(live)setError(errorText(e));}); return()=>{live=false;}; }, [round]);
  async function rate() { if (busy || !stars) return; setBusy(true); setError(''); try { await api.post('/chat/customer/rating', { round, stars, comment }); setInfo({eligible:false,result:{stars}}); } catch(e) {setError(errorText(e));} finally {setBusy(false);} }
  if(skip) return null;
  if (!info?.eligible) return <>{info?.result?.stars && <p className="ms-chat-rating">Cảm ơn bạn đã đánh giá {info.result.stars}/5 sao.</p>}{error && <Notice error={error}/>}</>;
  return <section className="ms-chat-rating"><h3>Vấn đề đã được giải quyết</h3><p>Bạn cảm thấy thế nào về chất lượng hỗ trợ?</p><div className="ms-chat-stars" role="group" aria-label="Đánh giá sao">{[1,2,3,4,5].map(n=><button type="button" key={n} aria-label={`${n} sao`} aria-pressed={stars===n} onClick={()=>setStars(n)}>{n<=stars?'★':'☆'}</button>)}</div><textarea rows={2} maxLength={1000} placeholder="Góp ý thêm (không bắt buộc)" value={comment} onChange={e=>setComment(e.target.value)}/><Notice error={error}/><button type="button" className="btn primary" disabled={!stars||busy} onClick={rate}>Gửi đánh giá</button> <button type="button" className="btn outline" onClick={()=>setSkip(true)}>Bỏ qua</button></section>;
}
export function CustomerSupportChat({ compact = false } = {}) {
  const { user }=useAuth(); const [thread,setThread]=useState(null), [error,setError]=useState(''), [busy,setBusy]=useState(false);
  const typing = useTyping(thread);
  async function load(signal) {
    try {
      const {data}=await api.get('/chat/conversation/page',{signal,params:{size:PAGE}}); if(signal?.aborted)return;
      setThread(old=>updateThread(old,data,user.id)); setError('');
      const unread=data.messages.filter(m=>Number(m.senderId)!==Number(m.customerId)&&!m.isRead);
      if(unread.length)await api.put('/chat/customer/read',null,{params:{upToId:Math.max(...unread.map(m=>Number(m.id)))},signal});
    }catch(e){if(!signal?.aborted)setError(errorText(e));}
  }
  const {refresh}=useSupportEvents(load,user?.id);
  async function older(beforeId){const {data}=await api.get('/chat/conversation/page',{params:{beforeId,size:PAGE}});setThread(old=>old&&old.round===data.round?{...old,messages:merge(data.messages,old.messages),hasMore:data.hasMore}:old);}
  async function act(action){if(busy||!thread)return;if(action==='resolve'&&!window.confirm('Xác nhận đã giải quyết vấn đề?'))return;setBusy(true);try{await api.post(`/chat/customer/${action}`,{round:thread.round});refresh();}catch(e){setError(errorText(e));}finally{setBusy(false);}}
  return <div className={compact?'ms-chat-compact':'container section'}><div className="page-heading"><h1>Trò chuyện với MusicStore</h1><p>Nhân viên luôn sẵn sàng hỗ trợ bạn</p></div><div className="panel chat"><div className="ms-support-session-header"><div><strong>{stateText[thread?.status]||'Đang tải hội thoại…'}</strong>{thread?.staffName&&<p className="muted">Nhân viên phụ trách: {thread.staffName}</p>}</div></div><Messages key={`${user?.id}-${thread?.round}`} items={thread?.messages||[]} userId={user?.id} hasMore={thread?.hasMore} onOlder={older} typing={typing}/><Notice error={error}/>{thread?.status==='RESOLVED'?<><RatingForm key={thread.round} round={thread.round}/><button type="button" className="btn outline ms-support-resolve" disabled={busy} onClick={()=>act('reopen')}>Mở lại cuộc trò chuyện</button></>:<><Composer key={thread?.round} disabled={!thread||busy} onTyping={()=>{if(thread?.status==='ACTIVE')api.post('/chat/typing',{round:thread.round}).catch(()=>{});}} onSend={async(content,imageBase64)=>{await api.post('/chat',{content,imageBase64,round:thread.round});refresh();}}/>{thread?.status==='ACTIVE'&&<button type="button" className="btn outline ms-support-resolve" disabled={busy} onClick={()=>act('resolve')}>Xác nhận đã giải quyết vấn đề</button>}</>}</div></div>;
}
function TransferEditor({ customer, onChanged, onClose }) {
  const [options,setOptions]=useState([]),[target,setTarget]=useState(''),[reason,setReason]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState('');
  useEffect(()=>{let live=true;api.get('/chat/staff/transfer-options').then(r=>{if(live)setOptions(r.data);}).catch(e=>{if(live)setError(errorText(e));});return()=>{live=false;};},[]);
  async function transfer(){if(busy||!reason.trim())return;setBusy(true);try{await api.post(`/chat/staff/customers/${customer.id}/transfer`,{round:customer.round,expectedStaffId:customer.assignedStaffId,staffId:target?Number(target):null,reason});onChanged();onClose();}catch(e){setError(errorText(e));}finally{setBusy(false);}}
  return <section className="panel form-panel ms-chat-transfer"><h3>Chuyển giao hội thoại</h3><p>{customer.name} · {customer.staffName}</p><label>Chuyển giao đến<select value={target} onChange={e=>setTarget(e.target.value)}><option value="">Trả về danh sách chờ tiếp nhận</option>{options.map(o=><option key={o.id} value={o.id}>{o.name} · {o.role}</option>)}</select></label><label>Lý do<textarea rows={2} maxLength={400} value={reason} onChange={e=>setReason(e.target.value)}/></label><Notice error={error}/><button type="button" className="btn primary" disabled={busy||!reason.trim()} onClick={transfer}>Xác nhận chuyển giao</button> <button type="button" className="btn outline" onClick={onClose}>Đóng</button></section>;
}
export function SupportRatings() {
  const [rows,setRows]=useState(null),[error,setError]=useState('');
  useEffect(()=>{let live=true;api.get('/chat/staff/ratings').then(r=>{if(live)setRows(r.data);}).catch(e=>{if(live)setError(errorText(e));});return()=>{live=false;};},[]);
  return <section className="panel form-panel"><h3>Chất lượng hỗ trợ</h3><Notice error={error}/>{rows?.length?<div className="table-scroll"><table><thead><tr><th>Nhân viên</th><th>Hoàn tất</th><th>Đã đánh giá</th><th>Điểm trung bình</th></tr></thead><tbody>{rows.map(r=><tr key={r.staff_id}><td>{r.name}</td><td>{r.resolved_count}</td><td>{r.rated_count}</td><td>{r.average_stars==null?'—':Number(r.average_stars).toFixed(1)+'/5'}</td></tr>)}</tbody></table></div>:<p className="muted">{rows?'Chưa có lượt hỗ trợ được ghi nhận.':'Đang tải…'}</p>}</section>;
}
const INACTIVITY_TIMEOUT_MS = 5 * 60 * 1000;
function InactivityCountdown({ messages, customerId, onExpired }) {
  const last = messages?.length ? messages[messages.length - 1] : null;
  const waitingCustomer = Boolean(last && Number(last.senderId) !== Number(customerId) && last.sentAt);
  const sentAtMs = waitingCustomer ? new Date(last.sentAt).getTime() : NaN;
  const [now, setNow] = useState(() => Date.now());
  const triggered = useRef(false);
  useEffect(() => {
    triggered.current = false;
    if (!waitingCustomer || Number.isNaN(sentAtMs)) return undefined;
    setNow(Date.now());
    const id = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(id);
  }, [waitingCustomer, sentAtMs, last?.id]);
  const remaining = waitingCustomer && !Number.isNaN(sentAtMs) ? Math.max(0, sentAtMs + INACTIVITY_TIMEOUT_MS - now) : null;
  useEffect(() => {
    if (remaining === 0 && !triggered.current) {
      triggered.current = true;
      const timer = window.setTimeout(() => onExpired?.(), 2000);
      return () => window.clearTimeout(timer);
    }
    return undefined;
  }, [remaining, onExpired]);
  if (remaining === null) return null;
  const mins = String(Math.floor(remaining / 60000)).padStart(2, '0');
  const secs = String(Math.floor((remaining % 60000) / 1000)).padStart(2, '0');
  return <p className="ms-support-timeout-notice">
    {remaining > 0
      ? `Chờ khách phản hồi · Tự động kết thúc và lưu lịch sử sau ${mins}:${secs}`
      : 'Khách không phản hồi quá 5 phút · Đang tự động kết thúc phiên và lưu lịch sử…'}
  </p>;
}
export function EmployeeSupportChat() {
  const {user}=useAuth(); const [customers,setCustomers]=useState([]),[history,setHistory]=useState([]),[tab,setTab]=useState('active'),[thread,setThread]=useState(null),[historyDetail,setHistoryDetail]=useState(null),[historyBusy,setHistoryBusy]=useState(false),[filter,setFilter]=useState(''),[error,setError]=useState(''),[busy,setBusy]=useState(false),[transfer,setTransfer]=useState(null);
  const selected=customers.find(c=>c.status==='ACTIVE'&&Number(c.assignedStaffId)===Number(user?.id));
  const selectedId=selected?.id; const active=selected&&thread?.key===selected.id&&thread.round===selected.round?thread:null; const typing=useTyping(active);
  async function load(signal){try{const [{data},{data:hist}]=await Promise.all([api.get('/chat/staff/customers',{signal}),api.get('/chat/staff/history',{signal}).catch(()=>({data:[]}))]);if(signal?.aborted)return;setCustomers(data);setHistory(Array.isArray(hist)?hist:[]);const mine=data.find(c=>c.status==='ACTIVE'&&Number(c.assignedStaffId)===Number(user?.id));if(!mine){setThread(null);return;}
    try{const {data:next}=await api.get('/chat/conversation/page',{params:{customerId:mine.id,size:PAGE},signal});if(signal?.aborted)return;setThread(old=>updateThread(old,next,mine.id));const unread=next.messages.filter(m=>Number(m.senderId)===Number(m.customerId)&&!m.isRead);if(unread.length)await api.put(`/chat/staff/customers/${mine.id}/read`,null,{params:{upToId:Math.max(...unread.map(m=>Number(m.id))),round:next.round},signal});}catch(e){if(!signal?.aborted){setThread(null);if(e.response?.status!==403)setError(errorText(e));}}
  }catch(e){if(!signal?.aborted)setError(errorText(e));}}
  const {refresh}=useSupportEvents(load,user?.id);
  async function claim(c){if(busy||selected||c.status!=='WAITING')return;setBusy(true);try{await api.post(`/chat/staff/customers/${c.id}/claim`,{round:c.round});setTab('active');setHistoryDetail(null);refresh();}catch(e){setError(errorText(e));}finally{setBusy(false);}}
  async function older(beforeId){const id=selectedId;const {data}=await api.get('/chat/conversation/page',{params:{customerId:id,beforeId,size:PAGE}});setThread(old=>old?.key===id&&old.round===data.round?{...old,messages:merge(data.messages,old.messages),hasMore:data.hasMore}:old);}
  async function openHistory(item){setHistoryBusy(true);setError('');try{const {data}=await api.get(`/chat/staff/history/${item.customerId}/${item.round}`);setHistoryDetail(data);}catch(e){setError(errorText(e));}finally{setHistoryBusy(false);}}
  const visible=customers.filter(c=>`${c.name} #${c.id}`.toLowerCase().includes(filter.toLowerCase()));
  const visibleHistory=history.filter(h=>`${h.customerName} #${h.customerId} ${h.staffName||''}`.toLowerCase().includes(filter.toLowerCase()));
  return <div className="ms-support-section"><h2>Chat hỗ trợ khách hàng</h2><Notice error={error}/><div className="ms-support-layout"><aside className="ms-support-inbox"><div className="ms-support-inbox-heading"><strong>{tab==='active'?`Hội thoại (${customers.length})`:`Lịch sử (${history.length})`}</strong><button type="button" className="btn outline small" onClick={refresh}>Làm mới</button></div><div className="ms-support-tabs" role="tablist"><button type="button" role="tab" aria-selected={tab==='active'} className={`btn small ${tab==='active'?'primary':'outline'}`} onClick={()=>{setTab('active');setHistoryDetail(null);}}>Đang hoạt động</button><button type="button" role="tab" aria-selected={tab==='history'} className={`btn small ${tab==='history'?'primary':'outline'}`} onClick={()=>setTab('history')}>Lịch sử ({history.length})</button></div><input className="ms-support-search" placeholder="Tìm tên hoặc mã khách…" value={filter} onChange={e=>setFilter(e.target.value)}/>{tab==='active'?<div className="ms-support-customer-list">{visible.map(c=>{const mine=c.id===selectedId;return <div className={`ms-support-customer ms-support-session-row ${mine?'selected':''}`} key={c.id}><div className="ms-support-customer-meta"><div className="ms-support-customer-topline"><span className="ms-support-customer-name">{c.name} (#{c.id})</span>{c.status!=='RESOLVED'&&Number(c.unreadCount)>0&&<span className="ms-unread-badge">{c.unreadCount} mới</span>}</div><small>{mine?'Bạn đang hỗ trợ':c.status==='ACTIVE'?`Đã khóa · ${c.staffName||'Nhân viên khác'}`:stateText[c.status]}</small>{c.lastMessage&&<small className="ms-chat-preview">{c.lastMessage}</small>}{c.lastMessageAt&&<small>{dateText(c.lastMessageAt)}</small>}</div>{c.status==='WAITING'&&<button className="btn outline small" disabled={busy||Boolean(selected)} onClick={()=>claim(c)}>Tiếp nhận</button>}{c.status==='ACTIVE'&&(mine||user.role==='STAFF_LEADER')&&<button className="btn outline small" onClick={()=>setTransfer(c)}>Chuyển giao</button>}</div>;})}{!visible.length&&<p className="muted">Chưa có hội thoại phù hợp.</p>}</div>:<div className="ms-support-customer-list">{visibleHistory.map(h=>{const isOpen=historyDetail&&Number(historyDetail.customerId)===Number(h.customerId)&&Number(historyDetail.round)===Number(h.round);return <div className={`ms-support-customer ms-support-session-row ${isOpen?'selected':''}`} key={`${h.customerId}-${h.round}`}><div className="ms-support-customer-meta"><div className="ms-support-customer-topline"><span className="ms-support-customer-name">{h.customerName} (#{h.customerId})</span><small>Lần {h.round}</small></div><small>Kết thúc: {dateText(h.resolvedAt)}{h.staffName?` · ${h.staffName}`:''}</small>{h.lastMessage&&<small className="ms-chat-preview">{h.lastMessage}</small>}</div><button type="button" className="btn outline small" disabled={historyBusy} onClick={()=>openHistory(h)}>Xem</button></div>;})}{!visibleHistory.length&&<p className="muted">Chưa có lịch sử phiên trò chuyện.</p>}</div>}</aside><div className="ms-support-conversation">{transfer&&<TransferEditor key={`${transfer.id}-${transfer.assignedStaffId}`} customer={transfer} onChanged={refresh} onClose={()=>setTransfer(null)}/>} {tab==='history'?(historyDetail?<><h3>{historyDetail.customerName} (#{historyDetail.customerId}) · Lần {historyDetail.round}</h3><div className="panel chat"><div className="ms-support-session-header"><div><strong>Phiên đã kết thúc · Đã lưu lịch sử</strong><p className="muted">Nhân viên: {historyDetail.staffName} · Kết thúc lúc {dateText(historyDetail.resolvedAt)}</p></div></div><Messages key={`hist-${historyDetail.customerId}-${historyDetail.round}`} items={historyDetail.messages||[]} userId={historyDetail.staffId} hasMore={false} onOlder={()=>{}} typing={false}/></div></>:<div className="ms-support-placeholder">Chọn một phiên trong Lịch sử để xem lại nội dung trò chuyện.</div>):(selected?<><h3>{selected.name} (#{selected.id})</h3><div className="panel chat"><InactivityCountdown messages={active?.messages} customerId={selected.id} onExpired={refresh}/><Messages key={`${selected.id}-${selected.round}`} items={active?.messages||[]} userId={user.id} hasMore={active?.hasMore} onOlder={older} typing={typing}/><Composer key={`${selected.id}-${selected.round}`} disabled={!active} onTyping={()=>{if(active)api.post('/chat/typing',{customerId:selected.id,round:active.round}).catch(()=>{});}} onSend={async(content,imageBase64)=>{await api.post('/chat',{customerId:selected.id,round:active.round,content,imageBase64});refresh();}}/></div></>:<div className="ms-support-placeholder">Chọn Tiếp nhận để bắt đầu hỗ trợ.</div>)}</div></div></div>;
}
