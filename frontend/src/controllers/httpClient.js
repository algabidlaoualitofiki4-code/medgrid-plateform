import { normalizeProblemDetails } from '../models/problem';

const TOKEN_STORAGE_KEY = 'medgrid.auth.tokens';
const API_ERROR_EVENT = 'medgrid:api-error';
const SESSION_EXPIRED_EVENT = 'medgrid:session-expired';
const CORRELATION_EVENT = 'medgrid:correlation-id';

export class ApiError extends Error {
  constructor(problem) {
    super(problem.detail || problem.title);
    this.name = 'ApiError';
    this.problem = problem;
    this.status = problem.status;
    this.correlationId = problem.correlationId;
  }
}

export function getStoredTokens() {
  const rawTokens = window.localStorage.getItem(TOKEN_STORAGE_KEY);
  if (!rawTokens) {
    return null;
  }
  try {
    const tokens = JSON.parse(rawTokens);
    if (
      typeof tokens === 'object' &&
      tokens !== null &&
      typeof tokens.accessToken === 'string' &&
      typeof tokens.refreshToken === 'string' &&
      typeof tokens.expiresIn === 'number'
    ) {
      return tokens;
    }
  } catch {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
  }
  return null;
}

export function storeTokens(tokens) {
  window.localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify(tokens));
}

export function clearStoredTokens() {
  window.localStorage.removeItem(TOKEN_STORAGE_KEY);
}

let refreshInFlight = null;

export async function apiFetch(path, options = {}) {
  const { skipAuth = false, idempotencyKey, responseType, silent = false, ...requestOptions } = options;
  const correlationId = crypto.randomUUID();
  window.dispatchEvent(new CustomEvent(CORRELATION_EVENT, { detail: correlationId }));

  const execute = async (retry) => {
    const headers = new Headers(requestOptions.headers);
    headers.set('X-Correlation-Id', correlationId);
    if (requestOptions.body !== undefined && !(requestOptions.body instanceof FormData)) {
      headers.set('Content-Type', 'application/json');
    }
    if (idempotencyKey) {
      headers.set('Idempotency-Key', idempotencyKey);
    }
    const tokens = getStoredTokens();
    if (!skipAuth && tokens?.accessToken) {
      headers.set('Authorization', `Bearer ${tokens.accessToken}`);
    } else {
      headers.delete('Authorization');
    }

    const response = await fetch(path, {
      ...requestOptions,
      headers,
      body:
        requestOptions.body === undefined || requestOptions.body === null
          ? requestOptions.body
          : requestOptions.body instanceof FormData ||
              typeof requestOptions.body === 'string' ||
              requestOptions.body instanceof Blob
            ? requestOptions.body
            : JSON.stringify(requestOptions.body),
    });

    if (response.status === 401 && !skipAuth) {
      if (!retry && getStoredTokens()?.refreshToken) {
        const refreshedTokens = await refreshTokens();
        if (refreshedTokens) {
          return execute(true);
        }
      } else if (retry) {
        expireStoredSession();
      }
    }
    return response;
  };

  const response = await execute(false);
  if (!response.ok) {
    const problem = await parseProblem(response, correlationId);
    if (!silent) {
      window.dispatchEvent(new CustomEvent(API_ERROR_EVENT, { detail: problem }));
    }
    throw new ApiError(problem);
  }
  if (response.status === 204) {
    return undefined;
  }
    if (responseType === 'blob') {
      return response.blob();
    }

  if (response.headers.get('content-type')?.includes('application/json')) {
    return response.json();
  }
  return response.text();
}

async function refreshTokens() {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      const tokens = getStoredTokens();
      if (!tokens?.refreshToken) {
        return null;
      }
      try {
        const response = await fetch('/api/v1/auth/refresh', {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-Correlation-Id': crypto.randomUUID(),
          },
          body: JSON.stringify({ refreshToken: tokens.refreshToken }),
        });
        if (!response.ok) {
          expireStoredSession();
          return null;
        }
        const result = await response.json();
        storeTokens(result);
        return result;
      } catch {
        expireStoredSession();
        return null;
      }
    })().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

function expireStoredSession() {
  if (!getStoredTokens()?.refreshToken) {
    return;
  }
  clearStoredTokens();
  window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
}

async function parseProblem(response, correlationId) {
  let payload = {};
  try {
    payload = await response.json();
  } catch {
    payload = {};
  }
  return normalizeProblemDetails(payload, {
    status: response.status,
    statusText: response.statusText,
    headers: response.headers,
    correlationId,
  });
}

export const httpClientEvents = Object.freeze({
  apiError: API_ERROR_EVENT,
  correlationId: CORRELATION_EVENT,
  sessionExpired: SESSION_EXPIRED_EVENT,
});