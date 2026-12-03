import { apiFetch } from './httpClient';

export function fetchUsers() {
  return apiFetch('/api/v1/auth/users');
}

export function createUser(user) {
  return apiFetch('/api/v1/auth/users', {
    method: 'POST',
    body: user,
  });
}

export function deleteUser(userId) {
  return apiFetch(`/api/v1/auth/users/${encodeURIComponent(userId)}`, {
    method: 'DELETE',
  });
}
