import { useEffect, useRef, useState } from 'react';
import { api } from '../api';

// Authenticated SSE (no JWT in query string). Refresh snapshots on reconnect;
// polling is a recovery path only while the stream is disconnected.
export function useSupportEvents(load, identity) {
  const loader = useRef(load);
  loader.current = load;
  const refreshRef = useRef(() => {});
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!identity) return undefined;
    const lifecycle = new AbortController();
    const token = localStorage.getItem('musicstore_jwt');
    let running = false;
    let dirty = false;
    let online = false;
    let unauthorized = false;
    let retryTimer;
    let fallbackTimer;
    let retries = 0;
    const alive = () => !lifecycle.signal.aborted && !unauthorized && token &&
      token === localStorage.getItem('musicstore_jwt');

    async function refresh() {
      if (!alive()) return;
      dirty = true;
      if (running) return;
      running = true;
      try {
        while (dirty && alive()) {
          dirty = false;
          try {
            await loader.current(lifecycle.signal);
          } catch (error) {
            // Components display request errors; allow later refreshes.
          }
        }
      } finally {
        running = false;
      }
    }

    async function connect() {
      if (!alive()) return;
      const stream = new AbortController();
      const stop = () => stream.abort();
      lifecycle.signal.addEventListener('abort', stop, { once: true });
      let lastActivity = Date.now();
      const watchdog = window.setInterval(() => {
        if (Date.now() - lastActivity > 35000) stream.abort();
      }, 5000);
      try {
        const response = await fetch(`${api.defaults.baseURL.replace(/\/$/, '')}/chat/events`, {
          headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
          signal: stream.signal,
          cache: 'no-store'
        });
        if (response.status === 401 || response.status === 403) {
          unauthorized = true;
          setConnected(false);
          return;
        }
        if (!response.ok || !response.body) throw new Error('Không thể kết nối chat realtime');
        lastActivity = Date.now();
        online = true;
        retries = 0;
        setConnected(true);
        refresh();
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        try {
          while (alive()) {
            const { done, value } = await reader.read();
            if (done) break;
            lastActivity = Date.now();
            buffer += decoder.decode(value, { stream: true });
            buffer = buffer.replace(/\r\n/g, '\n');
            let end;
            while ((end = buffer.indexOf('\n\n')) >= 0) {
              const block = buffer.slice(0, end);
              buffer = buffer.slice(end + 2);
              if (block.split('\n').some(line => line.trim() === 'event:refresh' || line.trim() === 'event: refresh')) {
                refresh();
              }
            }
          }
        } finally {
          await reader.cancel().catch(() => {});
        }
      } catch (error) {
        // A temporary disconnect must not discard the current conversation.
      } finally {
        window.clearInterval(watchdog);
        lifecycle.signal.removeEventListener('abort', stop);
        online = false;
        if (alive()) {
          setConnected(false);
          retries += 1;
          retryTimer = window.setTimeout(connect, Math.min(15000, 2000 * retries));
        }
      }
    }

    refreshRef.current = refresh;
    setConnected(false);
    refresh();
    connect();
    fallbackTimer = window.setInterval(() => {
      if (!online) refresh();
    }, 8000);
    return () => {
      lifecycle.abort();
      window.clearTimeout(retryTimer);
      window.clearInterval(fallbackTimer);
      refreshRef.current = () => {};
    };
  }, [identity]);

  return { connected, refresh: () => refreshRef.current() };
}
