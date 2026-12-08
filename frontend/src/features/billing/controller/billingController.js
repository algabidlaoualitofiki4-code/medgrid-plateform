import { apiFetch } from '../../../controllers/httpClient';
import { queryString } from '../../../shared/api/query';

export function getInvoices(criteria = {}, options = {}) {
  return apiFetch(`/api/v1/factures${queryString({ page: 0, size: 20, ...criteria })}`, options);
}

export function getInvoiceSummary(options = {}) {
  return apiFetch('/api/v1/factures/synthese', options);
}

export function getTariffs(options = {}) {
  return apiFetch('/api/v1/factures/tarifs', options);
}

export function createInvoice(request, idempotencyKey, options = {}) {
  return apiFetch('/api/v1/factures', {
    ...options,
    method: 'POST',
    headers: { ...options.headers, 'Idempotency-Key': idempotencyKey },
    body: request,
  });
}

export function issueInvoice(invoiceId, options = {}) {
  return apiFetch(`/api/v1/factures/${encodeURIComponent(invoiceId)}/emission`, {
    ...options,
    method: 'POST',
  });
}

export function regularizeInvoice(invoiceId, options = {}) {
  return apiFetch(`/api/v1/factures/${encodeURIComponent(invoiceId)}/regularisation`, {
    ...options,
    method: 'POST',
  });
}

export function registerPayment(invoiceId, montant, options = {}) {
  return apiFetch(`/api/v1/factures/${encodeURIComponent(invoiceId)}/paiements`, {
    ...options,
    method: 'POST',
    body: { montant },
  });
}

export function getInvoicePdf(invoiceId, options = {}) {
  return apiFetch(`/api/v1/factures/${encodeURIComponent(invoiceId)}/pdf`, options);
}
