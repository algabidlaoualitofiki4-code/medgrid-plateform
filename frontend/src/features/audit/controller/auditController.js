import { apiFetch } from '../../../controllers/httpClient';
import { queryString } from '../../../shared/api/query';

export function searchAudit(criteria = {}, options = {}) {
  return apiFetch(`/api/v1/audit${queryString({ page: 0, size: 20, ...criteria })}`, options);
}
