import { apiFetch } from '../../../controllers/httpClient';
import { queryString } from '../../../shared/api/query';

export function getCoverage(criteria, options = {}) {
  return apiFetch(`/api/v1/mutuelle/couverture${queryString(criteria)}`, options);
}
