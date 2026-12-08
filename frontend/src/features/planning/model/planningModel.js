export const APPOINTMENT_STATUSES = Object.freeze(['PLANIFIE', 'HONORE', 'ANNULE']);

export function appointmentStatusLabel(status) {
  return status || 'Statut non communiqué';
}

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : new Intl.DateTimeFormat('fr-FR', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}
