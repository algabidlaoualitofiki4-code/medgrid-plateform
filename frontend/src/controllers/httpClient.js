import { normalizeProblemDetails } from '../models/problem';
import { API_BASE_URL, API_TIMEOUT_MS, USE_MOCKS } from '../shared/config/env';
import { mockApiRequest } from '../shared/api/mockApi';

const TOKEN_STORAGE_KEY = 'medgrid.auth.tokens';
const API_ERROR_EVENT = 'medgrid:api-error';
const SESSION_EXPIRED_EVENT = 'medgrid:session-expired';
const CORRELATION_EVENT = 'medgrid:correlation-id';
const NETWORK_EVENT = 'medgrid:network-status';
const CORRELATION_HEADER = 'X-Correlation-Id';

export class ApiError extends Error {
  constructor(problem) {
    super(problem.detail || problem.title || 'Erreur de communication');
    this.name = 'ApiError';
    this.problem = problem;
    this.status = problem.status;
    this.correlationId = problem.traceId || problem.correlationId;
  }
}

export function getStoredTokens() {
  let rawTokens;
  try {
    rawTokens = window.localStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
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
    try {
      window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    } catch {
      return null;
    }
  }
  return null;
}

export function storeTokens(tokens) {
  try {
    window.localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify(tokens));
  } catch {
    throw new Error('Le stockage de session est indisponible sur ce navigateur.');
  }
}

export function clearStoredTokens() {
  try {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
  } catch {
    window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
  }
}

let refreshInFlight = null;

export function resolveApiUrl(path) {
  if (/^https?:\/\//i.test(path)) return path;
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  const base = API_BASE_URL;
  if (base.endsWith('/api/v1') && normalizedPath.startsWith('/api/v1/')) {
    return `${base}${normalizedPath.slice('/api/v1'.length)}`;
  }
  return `${base}${normalizedPath}`;
}

function dispatchNetworkStatus(status) {
  window.dispatchEvent(new CustomEvent(NETWORK_EVENT, { detail: status }));
}

function dispatchApiError(problem, silent = false) {
  if (!silent) {
    window.dispatchEvent(new CustomEvent(API_ERROR_EVENT, { detail: problem }));
  }
}

function localProblem(detail, title = 'Service momentanément indisponible') {
  return normalizeProblemDetails({
    type: 'about:blank',
    title,
    status: 0,
    detail,
    local: true,
  });
}

export async function apiFetch(path, options = {}) {
  const {
    skipAuth = false,
    idempotencyKey,
    responseType,
    silent = false,
    timeoutMs = API_TIMEOUT_MS,
    ...requestOptions
  } = options;
  const correlationId = crypto.randomUUID();
  window.dispatchEvent(new CustomEvent(CORRELATION_EVENT, { detail: correlationId }));

  if (USE_MOCKS) {
    try {
      const mockResult = await mockApiRequest(path, requestOptions);
      dispatchNetworkStatus('online');
      return mockResult;
    } catch (error) {
      const problem = localProblem(
        error instanceof Error ? error.message : 'Réponse de démonstration indisponible.',
        'Mode démonstration',
      );
      dispatchApiError(problem, silent);
      throw new ApiError(problem);
    }
  }

  const execute = async (retryCount) => {
    const headers = new Headers(requestOptions.headers);
    headers.set(CORRELATION_HEADER, correlationId);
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

    const controller = new AbortController();
    const externalSignal = requestOptions.signal;
    const onExternalAbort = () => controller.abort(externalSignal.reason);
    if (externalSignal?.aborted) {
      controller.abort(externalSignal.reason);
    } else {
      externalSignal?.addEventListener('abort', onExternalAbort, { once: true });
    }
    let timedOut = false;
    const timeout = window.setTimeout(() => {
      timedOut = true;
      controller.abort();
    }, timeoutMs);

    let response;
    try {
      response = await fetch(resolveApiUrl(path), {
        ...requestOptions,
        headers,
        signal: controller.signal,
        body:
          requestOptions.body === undefined || requestOptions.body === null
            ? requestOptions.body
            : requestOptions.body instanceof FormData ||
                typeof requestOptions.body === 'string' ||
                requestOptions.body instanceof Blob
              ? requestOptions.body
              : JSON.stringify(requestOptions.body),
      });
    } catch (error) {
      if (externalSignal?.aborted) throw error;
      const isGet = !requestOptions.method || requestOptions.method.toUpperCase() === 'GET';
      if (!isGet || retryCount > 0) {
        const detail = timedOut
          ? 'La requête a dépassé le délai autorisé.'
          : 'Le service est injoignable. Vérifiez la connexion puis réessayez.';
        const problem = localProblem(detail);
        dispatchNetworkStatus('offline');
        dispatchApiError(problem, silent);
        throw new ApiError(problem);
      }
      if (retryCount === 0) {
        await new Promise((resolve) => window.setTimeout(resolve, 250));
        return execute(1);
      }
      throw error;
    } finally {
      window.clearTimeout(timeout);
      externalSignal?.removeEventListener('abort', onExternalAbort);
    }

    if (response.status === 401 && !skipAuth) {
      if (retryCount === 0 && getStoredTokens()?.refreshToken) {
        const refreshedTokens = await refreshTokens();
        if (refreshedTokens) {
          return execute(1);
        }
      } else if (retryCount > 0) {
        expireStoredSession();
      }
    }
    dispatchNetworkStatus('online');
    return response;
  };

  const response = await execute(0);
  if (!response.ok) {
    const problem = await parseProblem(response, correlationId);
    dispatchApiError(problem, silent);
    throw new ApiError(problem);
  }
  if (response.status === 204) {
    return undefined;
  }
  if (responseType === 'blob') {
    return response.blob();
  }
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('json')) {
    return response.json();
  }
  if (contentType.includes('text') || !contentType) return response.text();
  return response;
}

export async function apiStream(path, options = {}) {
  const { headers: customHeaders, signal: externalSignal, timeoutMs = API_TIMEOUT_MS } = options;
  const correlationId = crypto.randomUUID();
  window.dispatchEvent(new CustomEvent(CORRELATION_EVENT, { detail: correlationId }));

  if (USE_MOCKS) {
    throw new ApiError(localProblem('Le flux SSE est désactivé en mode démonstration.', 'Mode démonstration'));
  }

  const execute = async (retryCount) => {
    const headers = new Headers(customHeaders);
    headers.set(CORRELATION_HEADER, correlationId);
    headers.set('Accept', 'text/event-stream');
    const tokens = getStoredTokens();
    if (tokens?.accessToken) headers.set('Authorization', `Bearer ${tokens.accessToken}`);

    const controller = new AbortController();
    const onExternalAbort = () => controller.abort(externalSignal.reason);
    if (externalSignal?.aborted) controller.abort(externalSignal.reason);
    else externalSignal?.addEventListener('abort', onExternalAbort, { once: true });
    const timeout = window.setTimeout(() => controller.abort(), timeoutMs);

    let response;
    try {
      response = await fetch(resolveApiUrl(path), {
        method: 'GET',
        headers,
        signal: controller.signal,
      });
    } catch (error) {
      window.clearTimeout(timeout);
      externalSignal?.removeEventListener('abort', onExternalAbort);
      if (externalSignal?.aborted) throw error;
      if (retryCount === 0) {
        await new Promise((resolve) => window.setTimeout(resolve, 250));
        return execute(1);
      }
      const problem = localProblem('Le flux d’alertes est injoignable. Une interrogation de secours sera utilisée.');
      dispatchNetworkStatus('offline');
      dispatchApiError(problem);
      throw new ApiError(problem);
    }

    window.clearTimeout(timeout);
    externalSignal?.removeEventListener('abort', onExternalAbort);
    if (response.status === 401 && retryCount === 0 && getStoredTokens()?.refreshToken) {
      await response.body?.cancel();
      const refreshedTokens = await refreshTokens();
      if (refreshedTokens) return execute(1);
    }
    if (!response.ok) {
      const problem = await parseProblem(response, correlationId);
      dispatchApiError(problem);
      throw new ApiError(problem);
    }
    dispatchNetworkStatus('online');
    return response;
  };

  return execute(0);
}

async function refreshTokens() {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      const tokens = getStoredTokens();
      if (!tokens?.refreshToken) {
        return null;
      }
      let timeout;
      try {
        const controller = new AbortController();
        timeout = window.setTimeout(() => controller.abort(), API_TIMEOUT_MS);
        const response = await fetch(resolveApiUrl('/api/v1/auth/refresh'), {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            [CORRELATION_HEADER]: crypto.randomUUID(),
          },
          body: JSON.stringify({ refreshToken: tokens.refreshToken }),
          signal: controller.signal,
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
      } finally {
        window.clearTimeout(timeout);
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
  networkStatus: NETWORK_EVENT,
  sessionExpired: SESSION_EXPIRED_EVENT,
});