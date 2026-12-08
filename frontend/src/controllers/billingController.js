import { apiFetch } from './httpClient';

const INVOICES = '/api/v1/factures';

const invoiceUrl = (id, suffix = '') => `${INVOICES}/${encodeURIComponent(id)}${suffix}`;

export function fetchInvoices({ status, page = 0, size = 10 } = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (status) {
    params.set('statut', status);
  }
  return apiFetch(`${INVOICES}?${params}`);
}

export function fetchBillingSummary() {
  return apiFetch(`${INVOICES}/synthese`);
}

/** Applies the mutuelle share (SOAP CloseClaim on the server) and issues the invoice. */
export function regulariseInvoice(id) {
  return apiFetch(invoiceUrl(id, '/regularisation'), { method: 'POST' });
}

export function payInvoice(id, amount) {
  return apiFetch(invoiceUrl(id, '/paiements'), { method: 'POST', body: { montant: amount } });
}

export async function downloadInvoicePdf(invoice) {
  const blob = await apiFetch(invoiceUrl(invoice.id, '/pdf'), {
    responseType: 'blob',
    headers: { Accept: 'application/pdf' },
  });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `${invoice.numero}.pdf`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

/** Live mutuelle check. "silent": 404/422 are normal business answers, not incidents. */
export function checkCoverage({ insuredNumber, act, date }) {
  const params = new URLSearchParams({ numeroAssure: insuredNumber, acte: act });
  if (date) {
    params.set('date', date);
  }
  return apiFetch(`/api/v1/mutuelle/couverture?${params}`, { silent: true });
}
