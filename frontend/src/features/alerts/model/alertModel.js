export const ALERT_STATUSES = Object.freeze(['OUVERTE', 'ACQUITTEE', 'RESOLUE']);
export const ALERT_SEVERITIES = Object.freeze(['INFO', 'ALERTE', 'CRITIQUE']);

export function isOpenAlert(alert) {
  return alert?.statut === 'OUVERTE';
}

export function alertTone(severity) {
  if (severity === 'CRITIQUE') return 'danger';
  if (severity === 'ALERTE') return 'warning';
  return 'info';
}
