import { apiFetch, getStoredTokens } from './httpClient';

export function listAlerts(statut) {
  const q = statut ? `?statut=${encodeURIComponent(statut)}` : '';
  return apiFetch(`/api/v1/alertes${q}`);
}

export function acknowledgeAlert(id) {
  return apiFetch(`/api/v1/alertes/${id}/acquittement`, { method: 'POST' });
}

// Flux SSE via fetch (EventSource ne permet pas l'en-tête Authorization).
// Reprise automatique avec Last-Event-ID. Retourne une fonction d'arrêt.
export function openAlertStream({ onAlert, onStatus }) {
  let stopped = false;
  let lastId = null;
  let controller = null;

  const run = async () => {
    while (!stopped) {
      controller = new AbortController();
      try {
        const headers = { Accept: 'text/event-stream' };
        const token = getStoredTokens()?.accessToken;
        if (token) headers.Authorization = `Bearer ${token}`;
        if (lastId) headers['Last-Event-ID'] = lastId;

        const response = await fetch('/api/v1/alertes/stream', { headers, signal: controller.signal });
        if (!response.ok || !response.body) throw new Error(`HTTP ${response.status}`);
        onStatus('connected');

        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        for (;;) {
          const { done, value } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          const blocks = buffer.split(/\r?\n\r?\n/);
          buffer = blocks.pop();
          for (const block of blocks) {
            let id = null;
            let data = '';
            for (const line of block.split(/\r?\n/)) {
              if (line.startsWith('id:')) id = line.slice(3).trim();
              else if (line.startsWith('data:')) data += line.slice(5).trim();
            }
            if (id) lastId = id;
            if (data) {
              try { onAlert(JSON.parse(data)); } catch { /* message ignoré */ }
            }
          }
        }
      } catch {
        if (stopped) return;
      }
      if (stopped) return;
      onStatus('disconnected');
      await new Promise((resolve) => setTimeout(resolve, 3000));
    }
  };

  run();
  return () => {
    stopped = true;
    controller?.abort();
  };
}