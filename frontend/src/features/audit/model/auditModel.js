export function formatAuditDate(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : new Intl.DateTimeFormat('fr-FR', {
    dateStyle: 'medium',
    timeStyle: 'medium',
  }).format(date);
}

export function auditResourceLabel(entry) {
  return [entry?.evenement, entry?.ressource].filter(Boolean).join(' · ') || 'Événement';
}

// The current AuditEntry contract does not expose a traceId field.
export const AUDIT_TRACE_CONTRACT_NOTE = 'Le modèle AuditEntry actuel ne fournit pas de traceId.';
