import { apiFetch } from '../../../controllers/httpClient';
import { SIMULATOR_BASE_URL } from '../../../shared/config/env';
import { queryString } from '../../../shared/api/query';

const ROOT = '/api/v1/simulateur';
const endpoint = (suffix = '') => {
  const path = `${ROOT}${suffix}`;
  return SIMULATOR_BASE_URL ? `${SIMULATOR_BASE_URL}${path}` : path;
};

export function getSimulationStatus(options = {}) {
  return apiFetch(endpoint('/statut'), options);
}

export function startSimulation(request, options = {}) {
  return apiFetch(endpoint('/demarrer'), { ...options, method: 'POST', body: request });
}

export function stopSimulation(options = {}) {
  return apiFetch(endpoint('/arreter'), { ...options, method: 'POST' });
}

export function configureSimulationRate(request, options = {}) {
  return apiFetch(endpoint('/debit'), { ...options, method: 'PUT', body: request });
}

export function listDevices(criteria = {}, options = {}) {
  return apiFetch(`${endpoint('/appareils')}${queryString(criteria)}`, options);
}

export function setDeviceConnection(deviceId, connected, options = {}) {
  const action = connected ? 'reconnecter' : 'deconnecter';
  return apiFetch(`${endpoint(`/appareils/${encodeURIComponent(deviceId)}/${action}`)}`, {
    ...options,
    method: 'POST',
  });
}

export function sendBurst(request, options = {}) {
  return apiFetch(endpoint('/rafale'), { ...options, method: 'POST', body: request });
}
