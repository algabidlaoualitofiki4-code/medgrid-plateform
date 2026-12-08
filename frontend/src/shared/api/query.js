export function queryString(values) {
  const query = new URLSearchParams();
  Object.entries(values).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.set(key, String(value));
    }
  });
  const serialized = query.toString();
  return serialized ? `?${serialized}` : '';
}

export function pagedContent(payload) {
  if (Array.isArray(payload)) return payload;
  return payload?.content || payload?.contenu || [];
}
