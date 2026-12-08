export const CURRENCY = 'TND';

export const INVOICE_STATUS = Object.freeze({
  BROUILLON: 'BROUILLON',
  EMISE: 'EMISE',
  PAYEE_PARTIELLEMENT: 'PAYEE_PARTIELLEMENT',
  PAYEE: 'PAYEE',
  REJETEE: 'REJETEE',
});

export const statusLabels = Object.freeze({
  BROUILLON: 'Brouillon',
  EMISE: 'Émise',
  PAYEE_PARTIELLEMENT: 'Payée partiellement',
  PAYEE: 'Payée',
  REJETEE: 'Rejetée',
});

export const statusClasses = Object.freeze({
  BROUILLON: 'status-neutral',
  EMISE: 'status-pending',
  PAYEE_PARTIELLEMENT: 'status-pending',
  PAYEE: 'status-active',
  REJETEE: 'status-urgent',
});

const amountFormat = new Intl.NumberFormat('fr-FR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

export function formatAmount(value) {
  return `${amountFormat.format(Number(value ?? 0))} ${CURRENCY}`;
}

export function formatDateTime(isoDate) {
  if (!isoDate) {
    return '—';
  }
  return new Date(isoDate).toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' });
}

export function formatPercent(rate) {
  const percent = Number(rate) * 100;
  return `${percent.toLocaleString('fr-FR', { maximumFractionDigits: 2 })} %`;
}

/** Returns a positive number with at most 2 decimals, or null if the input is invalid. */
export function parseAmount(input) {
  const normalized = String(input ?? '').trim().replace(',', '.');
  if (!/^\d+(\.\d{1,2})?$/.test(normalized)) {
    return null;
  }
  const value = Number(normalized);
  return value > 0 ? value : null;
}

// insurance-service answers 404/422 with a problem whose "type" ends with the fault code
const coverageRefusals = Object.freeze({
  'invalid-policy': 'Assuré inconnu, ou police non valide à cette date.',
  'coverage-refused': 'Cet acte n’est pas couvert par la mutuelle.',
  'ceiling-exceeded': 'Le plafond annuel de la mutuelle est atteint.',
});

export function coverageRefusalMessage(problem) {
  const code = String(problem?.type || '').split('/').pop();
  return coverageRefusals[code] || null;
}
