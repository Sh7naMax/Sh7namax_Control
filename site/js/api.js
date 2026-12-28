import { workerUrl } from './config.js';

export class ApiError extends Error {
  constructor(message, status, code) { super(message); this.name = 'ApiError'; this.status = status; this.code = code; }
}

function uuid() { return crypto.randomUUID(); }
export async function api(path, { method = 'GET', body, token, key } = {}) {
  const headers = { Accept: 'application/json', 'X-Request-ID': uuid() };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (method === 'POST' || method === 'PUT') { headers['Content-Type'] = 'application/json'; headers['Idempotency-Key'] = key || uuid(); }
  const response = await fetch(workerUrl(path), { method, headers, credentials: 'omit', cache: 'no-store', ...(body === undefined ? {} : { body: JSON.stringify(body) }) });
  let payload; try { payload = await response.json(); } catch { throw new ApiError('استجابة الخادم غير صالحة.', response.status, 'invalid_response'); }
  if (!response.ok || payload?.ok === false) throw new ApiError(payload?.error?.message || 'تعذّر تنفيذ الطلب.', response.status, payload?.error?.code || 'request_failed');
  return payload.data;
}
export { workerUrl };
