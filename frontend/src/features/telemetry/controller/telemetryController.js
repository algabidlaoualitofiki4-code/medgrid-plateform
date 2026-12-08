import { apiFetch } from '../../../controllers/httpClient';
import { normalizeBed } from '../model/telemetryModel';

export async function getBeds() {
  const beds = await apiFetch('/api/v1/lits');
  if (!Array.isArray(beds)) {
    throw new Error('La réponse du serveur ne contient pas une liste de lits.');
  }
  return beds.map(normalizeBed);
}

export function getBedSummary(unitId = '') {
  const query = unitId ? `?unitId=${encodeURIComponent(unitId)}` : '';
  return apiFetch(`/api/v1/lits/disponibilite${query}`);
}

export function getVitalHistory(bedId, limit = 120) {
  const query = new URLSearchParams({ bedId, limit: String(limit) });
  return apiFetch(`/api/v1/constantes/historique?${query.toString()}`);
}

export function getLatestVitals(bedId) {
  const query = new URLSearchParams({ bedId });
  return apiFetch(`/api/v1/constantes/dernieres?${query.toString()}`);
}

export function updateBedStatus(bed, status, { admissionId, patientId } = {}) {
  return apiFetch(`/api/v1/lits/${encodeURIComponent(bed.bedId)}/statut`, {
    method: 'PATCH',
    body: {
      status,
      expectedVersion: bed.version,
      admissionId: admissionId || bed.admissionId || '',
      patientId: patientId || bed.patientId || '',
    },
  });
}
