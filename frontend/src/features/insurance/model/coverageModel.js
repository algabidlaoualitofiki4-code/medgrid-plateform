export function coverageDecision(coverage) {
  if (coverage?.eligible === true) return { label: 'Couverture éligible', tone: 'success' };
  if (coverage?.eligible === false) return { label: 'Non éligible', tone: 'danger' };
  return { label: 'Décision non disponible', tone: 'warning' };
}

export function formatPercent(value) {
  if (value === undefined || value === null) return '—';
  const numeric = Number(value);
  return Number.isFinite(numeric)
    ? new Intl.NumberFormat('fr-FR', { style: 'percent', maximumFractionDigits: 2 }).format(numeric)
    : String(value);
}
