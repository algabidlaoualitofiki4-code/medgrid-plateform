export function normalizeProblemDetails(payload = {}, response = {}) {
  return {
    type: payload.type || 'about:blank',
    title: payload.title || response.statusText || 'Request failed',
    status: payload.status || response.status || 500,
    detail: payload.detail,
    instance: payload.instance,
    traceId: payload.traceId,
    correlationId:
      payload.correlationId ||
      response.headers?.get('X-Correlation-Id') ||
      response.correlationId,
    errors: payload.errors,
  };
}
