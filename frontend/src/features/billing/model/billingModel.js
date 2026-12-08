export const INVOICE_STATUSES = Object.freeze([
  'BROUILLON',
  'EMISE',
  'PAYEE_PARTIELLEMENT',
  'PAYEE',
  'REJETEE',
]);

export function invoiceBalance(invoice) {
  const value = Number(invoice?.soldeRestant);
  return Number.isFinite(value) ? value : null;
}

export function formatMoney(value) {
  if (value === undefined || value === null) return '—';
  const numeric = Number(value);
  return Number.isFinite(numeric)
    ? new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(numeric)
    : String(value);
}
