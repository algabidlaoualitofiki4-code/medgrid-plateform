import { apiFetch } from './httpClient';

export function requestPasswordReset(email) {
  return apiFetch('/api/v1/auth/password-reset/request', {
    method: 'POST',
    body: { email },
    skipAuth: true,
  });
}

export function confirmPasswordReset(token, password) {
  return apiFetch('/api/v1/auth/password-reset/confirm', {
    method: 'POST',
    body: { token, password },
    skipAuth: true,
  });
}
