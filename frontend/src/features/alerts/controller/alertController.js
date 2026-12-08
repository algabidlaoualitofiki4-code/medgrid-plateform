import { apiFetch, apiStream } from '../../../controllers/httpClient';
import { queryString } from '../../../shared/api/query';

export function getAlerts(status = '', options = {}) {
  return apiFetch(`/api/v1/alertes${queryString({ statut: status })}`, options);
}

export function acknowledgeAlert(alertId, options = {}) {
  return apiFetch(`/api/v1/alertes/${encodeURIComponent(alertId)}/acquittement`, {
    ...options,
    method: 'POST',
  });
}

export async function consumeAlertStream({ signal, lastEventId, onAlert, onConnected }) {
  const headers = lastEventId ? { 'Last-Event-ID': lastEventId } : {};
  const response = await apiStream('/api/v1/alertes/stream', { signal, headers });
  if (!response.body) throw new Error('Le navigateur ne permet pas de lire le flux SSE.');
  onConnected?.();

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';
  let event = { id: '', data: '' };
  const processLine = (line) => {
    if (!line) {
      if (event.data) {
        try {
          onAlert(JSON.parse(event.data), event.id);
        } catch (error) {
          window.dispatchEvent(new CustomEvent('medgrid:api-error', {
            detail: {
              title: 'Événement SSE invalide',
              detail: error instanceof Error ? error.message : 'Le flux a transmis un événement non lisible.',
              status: 0,
            },
          }));
        }
      }
      event = { id: '', data: '' };
      return;
    }
    if (line.startsWith(':')) return;
    const separator = line.indexOf(':');
    const field = separator < 0 ? line : line.slice(0, separator);
    const value = separator < 0 ? '' : line.slice(separator + 1).replace(/^ /, '');
    if (field === 'id') event.id = value;
    if (field === 'data') event.data = event.data ? `${event.data}\n${value}` : value;
  };

  try {
    while (!signal?.aborted) {
      const { value, done } = await reader.read();
      if (done) return;
      buffer += decoder.decode(value, { stream: true });
      const lines = buffer.split(/\r?\n/);
      buffer = lines.pop() || '';
      lines.forEach(processLine);
    }
  } finally {
    await reader.cancel().catch(() => undefined);
  }
}
