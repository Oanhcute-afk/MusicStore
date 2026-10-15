import { useEffect, useRef, useState } from 'react';
import { api, dateText, errorText } from '../api';
import { useAuth } from '../context/AuthContext';
import { Notice } from './Layout';
import { useSupportEvents } from './useSupportEvents';
import './support-chat-workflow.css';

const stateText = {
  NEW: 'Chưa có hội thoại',
  WAITING: 'Đang chờ tiếp nhận',
  ACTIVE: 'Đang hỗ trợ',
  RESOLVED: 'Đã giải quyết'
};

function Messages({ items, customerView }) {
  const viewport = useRef(null);
  useEffect(() => {
    if (viewport.current) viewport.current.scrollTop = viewport.current.scrollHeight;
  }, [items.at(-1)?.id]);
  return <div className="chat-messages" ref={viewport} aria-live="polite">
    {!items.length && <p className="muted">Chưa có tin nhắn.</p>}
    {items.map((message, index) => {
      const fromCustomer = Number(message.senderId) === Number(message.customerId);
      const mine = customerView ? fromCustomer : !fromCustomer;
      const newRound = index > 0 && message.roundNo !== items[index - 1].roundNo;
      return <div key={message.id}>
        {newRound && <p className="ms-support-round">Hội thoại mới · Lần {message.roundNo}</p>}
        <div className={'bubble-msg ' + (mine ? 'mine' : 'theirs')}>
          <p>{message.content}</p>
          <small>{dateText(message.sentAt)}</small>
        </div>
      </div>;
    })}
  </div>;
}


export function CustomerSupportChat({ compact = false } = {}) {
  const { user } = useAuth();
  const [thread, setThread] = useState(null);
  const [text, setText] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function load(signal) {
    try {
      const { data } = await api.get('/chat/conversation', { signal });
      if (signal?.aborted) return;
      setThread(data);
      const unread = data.messages.filter(message => message.senderId !== message.customerId && !message.isRead);
      if (unread.length) {
        await api.put('/chat/customer/read', null, {
          params: { upToId: Math.max(...unread.map(message => Number(message.id))) }, signal
        });
      }
    } catch (err) {
      if (!signal?.aborted) setError(errorText(err));
    }
  }

  const { refresh } = useSupportEvents(load, user?.id);

  async function act(action) {
    if (busy || !thread || (action === 'send' && !text.trim())) return;
    if (action === 'resolve' && !window.confirm('Xác nhận vấn đề đã được giải quyết và kết thúc hỗ trợ?')) return;
    setBusy(true);
    setError('');
    try {
      if (action === 'send') {
        await api.post('/chat', { content: text.trim(), round: thread.round });
        setText('');
      } else {
        await api.post(`/chat/customer/${action}`, { round: thread.round });
      }
    } catch (err) {
      setError(errorText(err));
    } finally {
      refresh();
      setBusy(false);
    }
  }

  return <div className={compact ? 'ms-chat-compact' : 'container section'}>
    <div className="page-heading">
      <h1>Trò chuyện với MusicStore</h1>
      <p>Nhân viên luôn sẵn sàng hỗ trợ bạn</p>
    </div>
    <div className="panel chat">
      <div className="ms-support-session-header">
        <div><strong>{stateText[thread?.status] || 'Đang tải hội thoại…'}</strong>
          {thread?.staffName && <p className="muted">Nhân viên phụ trách: {thread.staffName}</p>}
          {thread?.status === 'WAITING' && <p className="muted">Nhân viên sẽ tiếp nhận sớm nhất có thể.</p>}
        </div>
      </div>
      <Messages items={thread?.messages || []} customerView />
      <Notice error={error} />
      {thread?.status === 'RESOLVED' ? <div className="ms-support-session-header">
        <p className="muted">Hội thoại đã kết thúc. Bạn có thể mở lại nếu cần hỗ trợ thêm.</p>
        <button type="button" className="btn outline" disabled={busy} onClick={() => act('reopen')}>Mở lại cuộc trò chuyện</button>
      </div> : <>
        <form className="chat-form" onSubmit={event => { event.preventDefault(); act('send'); }}>
          <input placeholder="Nhập nội dung cần tư vấn..." value={text} maxLength={3000}
            disabled={!thread || busy} onChange={event => setText(event.target.value)} />
          <button className="btn primary" disabled={busy || !thread || !text.trim()} type="submit">Gửi</button>
        </form>
        {thread?.status === 'ACTIVE' && <button type="button" className="btn outline ms-support-resolve"
          disabled={busy} onClick={() => act('resolve')}>Xác nhận đã giải quyết vấn đề</button>}
      </>}
    </div>
  </div>;
}

export function EmployeeSupportChat() {
  const { user } = useAuth();
  const [customers, setCustomers] = useState([]);
  const [thread, setThread] = useState(null);
  const [text, setText] = useState('');
  const [filter, setFilter] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const selected = customers.find(customer => customer.status === 'ACTIVE' &&
    Number(customer.assignedStaffId) === Number(user?.id));
  const selectedId = selected?.id;

  useEffect(() => { setText(''); }, [selectedId, selected?.round]);

  async function load(signal) {
    try {
      const { data } = await api.get('/chat/staff/customers', { signal });
      if (signal?.aborted) return;
      setCustomers(data);
      const mine = data.find(customer => customer.status === 'ACTIVE' &&
        Number(customer.assignedStaffId) === Number(user?.id));
      if (!mine) { setThread(null); return; }
      try {
        const { data: conversation } = await api.get('/chat/conversation', {
          params: { customerId: mine.id }, signal
        });
        if (signal?.aborted) return;
        setThread({ ...conversation, customerId: mine.id });
        const unread = conversation.messages.filter(message => message.senderId === message.customerId && !message.isRead);
        if (unread.length) {
          await api.put(`/chat/staff/customers/${mine.id}/read`, null, {
            params: { upToId: Math.max(...unread.map(message => Number(message.id))), round: conversation.round }, signal
          });
        }
      } catch (err) {
        if (signal?.aborted) return;
        setThread(null);
        if (err.response?.status !== 403) setError(errorText(err));
      }
    } catch (err) {
      if (!signal?.aborted) setError(errorText(err));
    }
  }

  const { refresh } = useSupportEvents(load, user?.id);

  async function claim(customer) {
    if (busy || selected || customer.status !== 'WAITING') return;
    setBusy(true);
    setError('');
    try {
      await api.post(`/chat/staff/customers/${customer.id}/claim`, { round: customer.round });
    } catch (err) {
      setError(errorText(err));
    } finally {
      refresh();
      setBusy(false);
    }
  }

  async function send(event) {
    event.preventDefault();
    if (busy || !selected || !thread || thread.customerId !== selected.id || !text.trim()) return;
    setBusy(true);
    setError('');
    try {
      await api.post('/chat', { customerId: selected.id, content: text.trim(), round: thread.round });
      setText('');
    } catch (err) {
      setError(errorText(err));
    } finally {
      refresh();
      setBusy(false);
    }
  }

  const visible = customers.filter(customer => `${customer.name} #${customer.id}`.toLowerCase().includes(filter.toLowerCase()));
  const currentThread = selected && thread?.customerId === selected.id && thread.round === selected.round ? thread : null;
  return <div className="ms-support-section">
    <h2>Chat hỗ trợ khách hàng</h2>
    <p className="muted">Mỗi nhân viên chỉ tiếp nhận một khách hàng. Khách xác nhận đã giải quyết để kết thúc và giải phóng hội thoại.</p>
    <Notice error={error} />
    <div className="ms-support-layout">
      <aside className="ms-support-inbox" aria-label="Danh sách khách hàng cần hỗ trợ">
        <div className="ms-support-inbox-heading">
          <strong>Hội thoại ({customers.length})</strong>
          <button type="button" className="btn outline small" onClick={refresh}>Làm mới</button>
        </div>
        <input className="ms-support-search" placeholder="Tìm tên hoặc mã khách..." value={filter}
          onChange={event => setFilter(event.target.value)} />
        <div className="ms-support-customer-list">
          {visible.map(customer => {
            const mine = customer.id === selectedId;
            return <div className={`ms-support-customer ms-support-session-row ${mine ? 'selected' : ''}`} key={customer.id}>
              <div className="ms-support-customer-meta">
                <div className="ms-support-customer-topline">
                  <span className="ms-support-customer-name">{customer.name} (#{customer.id})</span>
                  {customer.status !== 'RESOLVED' && Number(customer.unreadCount) > 0 && <span className="ms-unread-badge">{customer.unreadCount} mới</span>}
                </div>
                <small>{mine ? 'Bạn đang hỗ trợ' : customer.status === 'ACTIVE' ? `Đã khóa · ${customer.staffName || 'Nhân viên khác'}` : stateText[customer.status]}</small>
              </div>
              {customer.status === 'WAITING' && <button className="btn outline small" type="button" disabled={busy || Boolean(selected)} onClick={() => claim(customer)}>Tiếp nhận</button>}
            </div>;
          })}
          {!visible.length && <p className="muted ms-support-empty">Chưa có hội thoại phù hợp.</p>}
        </div>
      </aside>
      <div className="ms-support-conversation">
        {selected ? <>
          <h3>{selected.name} (#{selected.id})</h3>
          <div className="panel chat">
            <Messages items={currentThread?.messages || []} customerView={false} />
            <form className="chat-form" onSubmit={send}>
              <input value={text} onChange={event => setText(event.target.value)} placeholder="Nhập lời tư vấn..." maxLength={3000} disabled={!currentThread || busy} />
              <button className="btn primary" type="submit" disabled={busy || !currentThread || !text.trim()}>Gửi</button>
            </form>
            <p className="muted small">Đang chờ khách hàng xác nhận đã giải quyết để kết thúc hội thoại.</p>
          </div>
        </> : <div className="ms-support-placeholder">Chọn Tiếp nhận ở khách hàng đang chờ để bắt đầu hỗ trợ.</div>}
      </div>
    </div>
  </div>;
}
