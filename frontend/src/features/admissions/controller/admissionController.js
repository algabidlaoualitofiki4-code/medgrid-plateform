import { apiFetch } from '../../../controllers/httpClient';
import { queryString } from '../../../shared/api/query';

export function searchPatients(criteria, options = {}) {
  return apiFetch(`/api/v1/patients/search${queryString(criteria)}`, options);
}

export function createPatient(patient, options = {}) {
  return apiFetch('/api/v1/patients', { ...options, method: 'POST', body: patient });
}

export function startAdmission(request, options = {}) {
  return apiFetch('/api/v1/admissions', { ...options, method: 'POST', body: request });
}

export function listAdmissions(patientId, options = {}) {
  return apiFetch(`/api/v1/admissions${queryString({ patientId })}`, options);
}

export function reserveAdmissionBed(admissionId, request, options = {}) {
  return apiFetch(`/api/v1/admissions/${encodeURIComponent(admissionId)}/reserve-bed`, {
    ...options,
    method: 'POST',
    body: request,
  });
}

export function confirmAdmission(admissionId, request, idempotencyKey, options = {}) {
  return apiFetch(`/api/v1/admissions/${encodeURIComponent(admissionId)}/confirm`, {
    ...options,
    method: 'POST',
    headers: { ...options.headers, 'Idempotency-Key': idempotencyKey },
    body: request,
  });
}
