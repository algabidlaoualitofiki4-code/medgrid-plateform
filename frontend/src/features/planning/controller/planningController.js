import { apiFetch } from '../../../controllers/httpClient';
import { queryString } from '../../../shared/api/query';

export function getDoctors(criteria = {}, options = {}) {
  return apiFetch(`/api/v1/medecins${queryString({ page: 0, size: 50, ...criteria })}`, options);
}

export function createDoctor(request, options = {}) {
  return apiFetch('/api/v1/medecins', { ...options, method: 'POST', body: request });
}

export function getAvailableSlots(doctorId, date, options = {}) {
  return apiFetch(
    `/api/v1/medecins/${encodeURIComponent(doctorId)}/creneaux${queryString({ date })}`,
    options,
  );
}

export function createSlot(doctorId, request, options = {}) {
  return apiFetch(`/api/v1/medecins/${encodeURIComponent(doctorId)}/creneaux`, {
    ...options,
    method: 'POST',
    body: request,
  });
}

export function deleteSlot(slotId, options = {}) {
  return apiFetch(`/api/v1/creneaux/${encodeURIComponent(slotId)}`, {
    ...options,
    method: 'DELETE',
  });
}

export function createAppointment(request, options = {}) {
  return apiFetch('/api/v1/rendez-vous', { ...options, method: 'POST', body: request });
}

export function getAppointment(appointmentId, options = {}) {
  return apiFetch(`/api/v1/rendez-vous/${encodeURIComponent(appointmentId)}`, options);
}

export function cancelAppointment(appointmentId, options = {}) {
  return apiFetch(`/api/v1/rendez-vous/${encodeURIComponent(appointmentId)}/annulation`, {
    ...options,
    method: 'POST',
  });
}

export function moveAppointment(appointmentId, nouveauCreneauId, options = {}) {
  return apiFetch(`/api/v1/rendez-vous/${encodeURIComponent(appointmentId)}/deplacement`, {
    ...options,
    method: 'PUT',
    body: { nouveauCreneauId },
  });
}
