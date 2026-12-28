const UUID4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const COOKIE = '__Host-sh7na_admin';
const SESSION_TTL = 28800;
const IDEMPOTENCY_TTL = 86400;
const MAX_BODY = 65536;
const WALLET_CODES = new Set(['vf_cash', 'instapay', 'or_cash', 'et_cash', 'we_pay']);
const encoder = new TextEncoder();
const certCache = new Map();
const localLocks = new Map();

const ok = (data, status = 200) => ({ status, data });
const error = (status, code, message) => ({ status, error: { code, message } });
const bad = (code, message = 'البيانات المرسلة غير صالحة.') => error(400, code, message);
const unauthorized = () => error(401, 'unauthorized', 'يلزم تسجيل دخول الإدارة.');
const forbidden = (message = 'غير مصرح بهذا الإجراء.') => error(403, 'forbidden', message);
const conflict = (code, message) => error(409, code, message);

function bytes(value) { return encoder.encode(value); }
function hex(value) { return [...new Uint8Array(value)].map((n) => n.toString(16).padStart(2, '0')).join(''); }
function base64url(value) { const data = typeof value === 'string' ? bytes(value) : new Uint8Array(value); return btoa(String.fromCharCode(...data)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, ''); }
function unbase64url(value) { const normalized = value.replace(/-/g, '+').replace(/_/g, '/'); return Uint8Array.from(atob(normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=')), (c) => c.charCodeAt(0)); }
function randomToken() { return base64url(crypto.getRandomValues(new Uint8Array(32))); }
async function digest(value) { return hex(await crypto.subtle.digest('SHA-256', bytes(value))); }
function equal(a, b) { if (typeof a !== 'string' || typeof b !== 'string') return false; const aa = bytes(a), bb = bytes(b); let diff = aa.length ^ bb.length; for (let i = 0; i < Math.max(aa.length, bb.length); i++) diff |= (aa[i] || 0) ^ (bb[i] || 0); return diff === 0; }
function uuid(value) { return typeof value === 'string' && UUID4.test(value); }
function keyOf(request) { const value = request.headers.get('Idempotency-Key'); return value && uuid(value) ? value.toLowerCase() : null; }
function requestId(request) { const value = request.headers.get('X-Request-ID'); return value && uuid(value) ? value.toLowerCase() : value ? null : crypto.randomUUID(); }
function text(value, max = 255) { if (typeof value !== 'string') return ''; const v = value.trim(); return v.length <= max && !/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/.test(v) ? v : ''; }
function cookie(request) { const header = request.headers.get('Cookie') || ''; for (const part of header.split(';')) { const [name, ...rest] = part.trim().split('='); if (name === COOKIE) return rest.join('='); } return ''; }
function clearSessionCookie() { return `${COOKIE}=; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT`; }
function originHeaders(request, env) {
  const origin = request.headers.get('Origin');
  const allowed = new Set(String(env.ADMIN_ALLOWED_ORIGINS || '').split(',').map((s) => s.trim()).filter(Boolean));
  const same = origin === new URL(request.url).origin;
  const permitted = !origin || same || allowed.has(origin);
  const h = { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff', 'Vary': 'Origin', 'X-Frame-Options': 'DENY' };
  if (origin && permitted) { h['Access-Control-Allow-Origin'] = origin; h['Access-Control-Allow-Methods'] = 'GET, POST, PUT, OPTIONS'; h['Access-Control-Allow-Headers'] = 'Content-Type, Idempotency-Key, X-Request-ID, X-CSRF-Token, CF-Access-JWT-Assertion'; h['Access-Control-Expose-Headers'] = 'X-Request-ID, Idempotency-Key'; h['Access-Control-Allow-Credentials'] = 'true'; h['Access-Control-Max-Age'] = '600'; }
  return { h, permitted };
}
function response(id, key, result, cors, extra = {}) { const h = { ...cors.h, ...extra, 'X-Request-ID': id }; if (key) h['Idempotency-Key'] = key; return new Response(JSON.stringify({ ok: !result.error, ...(result.error ? { error: result.error } : { data: result.data }), request_id: id }), { status: result.status, headers: h }); }
async function kvGet(env, key) { return env.BFF_KV.get(key, 'json'); }
async function kvPut(env, key, value, ttl) { await env.BFF_KV.put(key, JSON.stringify(value), { expirationTtl: ttl }); }

async function readJson(request) {
  const type = (request.headers.get('Content-Type') || '').split(';')[0].trim().toLowerCase();
  if (type !== 'application/json') return { failure: bad('invalid_json', 'أرسل جسمًا بصيغة JSON.') };
  if (Number(request.headers.get('Content-Length') || 0) > MAX_BODY) return { failure: error(413, 'payload_too_large', 'حجم الطلب أكبر من المسموح.') };
  const raw = await request.text(); if (bytes(raw).length > MAX_BODY) return { failure: error(413, 'payload_too_large', 'حجم الطلب أكبر من المسموح.') };
  try { const body = JSON.parse(raw); return body !== null && typeof body === 'object' && !Array.isArray(body) ? { raw, body } : { failure: bad('invalid_payload', 'جسم الطلب يجب أن يكون كائنًا.') }; }
  catch { return { failure: bad('invalid_json', 'تعذّر قراءة JSON.') }; }
}

function teamDomain(env) {
  const raw = String(env.CF_ACCESS_TEAM_DOMAIN || '').trim().replace(/^https?:\/\//i, '').replace(/\/$/, '');
  if (!raw || !/^[a-z0-9-]+\.cloudflareaccess\.com$/i.test(raw)) return '';
  return raw.toLowerCase();
}
async function accessJwt(request, env) {
  const assertion = request.headers.get('Cf-Access-Jwt-Assertion') || request.headers.get('CF-Access-JWT-Assertion');
  if (!assertion) return null;
  const team = teamDomain(env), audience = String(env.CF_ACCESS_AUD || '').split(',').map((s) => s.trim()).filter(Boolean);
  if (!team || !audience.length) return null;
  const parts = assertion.split('.'); if (parts.length !== 3) return null;
  let header, claims;
  try { header = JSON.parse(new TextDecoder().decode(unbase64url(parts[0]))); claims = JSON.parse(new TextDecoder().decode(unbase64url(parts[1]))); } catch { return null; }
  if (header.alg !== 'RS256' || !header.kid || !claims || claims.iss !== `https://${team}`) return null;
  const aud = Array.isArray(claims.aud) ? claims.aud : [claims.aud];
  const now = Math.floor(Date.now() / 1000);
  if (!aud.some((a) => audience.includes(a)) || typeof claims.exp !== 'number' || claims.exp <= now || (claims.nbf !== undefined && claims.nbf > now) || (claims.iat !== undefined && claims.iat > now + 60)) return null;
  const configuredMfa = String(env.CF_ACCESS_MFA_CLAIM || '').split(',').map((s) => s.trim()).filter(Boolean);
  const amr = Array.isArray(claims.amr) ? claims.amr : typeof claims.amr === 'string' ? [claims.amr] : [];
  if (configuredMfa.length && !configuredMfa.some((value) => amr.includes(value) || (value === 'mfa' && claims.mfa === true))) return null;
  if (!configuredMfa.length && amr.length && !amr.some((value) => /mfa|otp|totp|webauthn|u2f|sms/i.test(String(value)))) return null;
  let cached = certCache.get(team);
  if (!cached || cached.expires <= Date.now()) {
    const response = await fetch(`https://${team}/cdn-cgi/access/certs`, { headers: { Accept: 'application/json' } });
    if (!response.ok) return null;
    const data = await response.json(); if (!Array.isArray(data.keys)) return null;
    cached = { keys: data.keys, expires: Date.now() + 3600000 }; certCache.set(team, cached);
  }
  let jwk = cached.keys.find((key) => key.kid === header.kid && key.kty === 'RSA');
  if (!jwk) { certCache.delete(team); const response = await fetch(`https://${team}/cdn-cgi/access/certs`); if (!response.ok) return null; const data = await response.json(); if (!Array.isArray(data.keys)) return null; cached = { keys: data.keys, expires: Date.now() + 3600000 }; certCache.set(team, cached); jwk = cached.keys.find((key) => key.kid === header.kid && key.kty === 'RSA'); }
  if (!jwk) return null;
  try {
    const publicKey = await crypto.subtle.importKey('jwk', jwk, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['verify']);
    const valid = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', publicKey, unbase64url(parts[2]), bytes(`${parts[0]}.${parts[1]}`));
    if (!valid) return null;
  } catch { return null; }
  const emailAddress = text(claims.email, 254), subject = text(claims.sub || emailAddress, 200);
  if (!subject || !emailAddress) return null;
  return { subject, email: emailAddress };
}

async function existingSession(request, env) {
  const token = cookie(request); if (!token || token.length > 256) return null;
  const tokenHash = await digest(token), key = `session:${tokenHash}`;
  if (await kvGet(env, `revoked:${tokenHash}`)) return null;
  const saved = await kvGet(env, key);
  if (!saved || saved.expires_at <= Date.now()) return null;
  return { ...saved, key };
}
async function bootstrap(request, env) {
  if (!env.BFF_KV) return error(503, 'session_unavailable', 'تخزين جلسات الإدارة غير مهيأ.');
  const identity = await accessJwt(request, env); if (!identity) return unauthorized();
  const existing = await existingSession(request, env);
  if (existing && existing.subject === identity.subject) return { ...ok({ csrf_token: existing.csrf, expires_at: existing.expires_at }), cookie: null };
  const token = randomToken(), csrf = randomToken(), expires = Date.now() + SESSION_TTL * 1000;
  await kvPut(env, `session:${await digest(token)}`, { subject: identity.subject, email: identity.email, csrf, expires_at: expires }, SESSION_TTL);
  return { ...ok({ csrf_token: csrf, expires_at: expires }), cookie: `${COOKIE}=${token}; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=${SESSION_TTL}` };
}
function csrfValid(request, session) { return equal(request.headers.get('X-CSRF-Token') || request.headers.get('X-CSRF'), session.csrf); }
async function logout(request, env) {
  if (!env.BFF_KV) return error(503, 'session_unavailable', 'تخزين جلسات الإدارة غير مهيأ.');
  const key = keyOf(request); if (!key) return bad('invalid_idempotency_key', 'مفتاح Idempotency-Key يجب أن يكون UUIDv4.');
  const token = cookie(request); if (!token || token.length > 256) return unauthorized();
  if (Number(request.headers.get('Content-Length') || 0) > MAX_BODY) return error(413, 'payload_too_large', 'حجم الطلب أكبر من المسموح.');
  const raw = await request.text(); if (bytes(raw).length > MAX_BODY) return error(413, 'payload_too_large', 'حجم الطلب أكبر من المسموح.');
  let body = {};
  if (raw.trim()) {
    const type = (request.headers.get('Content-Type') || '').split(';')[0].trim().toLowerCase();
    if (type !== 'application/json') return bad('invalid_json', 'أرسل جسمًا بصيغة JSON.');
    try { body = JSON.parse(raw); } catch { return bad('invalid_json', 'تعذّر قراءة JSON.'); }
    if (!body || typeof body !== 'object' || Array.isArray(body)) return bad('invalid_payload', 'جسم الطلب يجب أن يكون كائنًا.');
  }
  const fingerprint = await digest(`${request.method}\n${new URL(request.url).pathname}\n${raw}`), tokenHash = await digest(token), cacheKey = `logout:${tokenHash}:${key}`, lockKey = `logout:${tokenHash}:${key}`;
  if (localLocks.has(lockKey)) return localLocks.get(lockKey) !== fingerprint ? conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.') : conflict('idempotency_pending', 'هذا المفتاح قيد التنفيذ.');
  localLocks.set(lockKey, fingerprint);
  try {
    const saved = await kvGet(env, cacheKey), csrf = request.headers.get('X-CSRF-Token') || request.headers.get('X-CSRF');
    if (saved && saved.fingerprint !== fingerprint) return conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.');
    if (saved) {
      if (!csrf || !equal(await digest(csrf), saved.csrf_hash)) return forbidden('رمز CSRF غير صالح.');
      return { ...ok({ logged_out: true }), cookie: clearSessionCookie() };
    }
    const session = await existingSession(request, env); if (!session) return unauthorized();
    if (!csrfValid(request, session)) return forbidden('رمز CSRF غير صالح.');
    if (Object.keys(body).length) return bad('invalid_payload', 'تسجيل الخروج لا يقبل حقولًا إضافية.');
    await kvPut(env, `revoked:${tokenHash}`, { expires_at: session.expires_at }, Math.max(1, Math.ceil((session.expires_at - Date.now()) / 1000)));
    await env.BFF_KV.delete(session.key);
    await kvPut(env, cacheKey, { fingerprint, csrf_hash: await digest(csrf), response: { logged_out: true } }, IDEMPOTENCY_TTL);
    return { ...ok({ logged_out: true }), cookie: clearSessionCookie() };
  } finally { localLocks.delete(lockKey); }
}
function validateMutation(path, body) {
  if (['auto_approve', 'sms', 'sms_text', 'sms_body', 'credit', 'balance', 'balance_minor'].some((key) => Object.hasOwn(body, key))) return bad('invalid_payload', 'هذه الحقول غير مسموحة.');
  if (path === '/bff/wallets') {
    const value = body.wallets ?? body;
    if (!value || (!Array.isArray(value) && typeof value !== 'object')) return bad('invalid_payload', 'المحافظ غير صالحة.');
    const codes = Array.isArray(value) ? value.map((entry) => entry?.code ?? entry?.id ?? entry?.key) : Object.keys(value);
    if (!codes.length || codes.length > 5 || new Set(codes).size !== codes.length || codes.some((code) => !WALLET_CODES.has(code))) return bad('invalid_payload', 'المحافظ المسموحة فقط: vf_cash, instapay, or_cash, et_cash, we_pay.');
  }
  if (path === '/bff/deposits/decide') {
    const decision = text(body.decision || body.action || body.status, 20), reason = text(body.reason, 500);
    if (!['approve', 'reject'].includes(decision) || (decision === 'reject' && !reason)) return bad('invalid_payload', decision === 'reject' ? 'سبب الرفض إلزامي.' : 'القرار غير صالح.');
  }
  return null;
}

const routes = {
  'GET /bff/gateway/state': '/internal/admin/gateway/state',
  'GET /bff/clients/overview': '/internal/admin/clients/overview',
  'GET /bff/incoming-payments': '/internal/admin/incoming-payments',
  'GET /bff/audit': '/internal/admin/audit',
  'PUT /bff/wallets': '/internal/admin/wallets',
  'POST /bff/deposits/decide': '/internal/admin/deposits/decide',
};
function upstreamUrl(env, path, search) {
  const base = String(env.WORKER_BASE_URL || '').trim(); if (!base) return null;
  try { const parsed = new URL(base); const local = ['localhost', '127.0.0.1', '[::1]'].includes(parsed.hostname); if (parsed.protocol !== 'https:' && !(parsed.protocol === 'http:' && local)) return null; if (parsed.username || parsed.password || parsed.search || parsed.hash || (parsed.pathname !== '/' && parsed.pathname !== '')) return null; return new URL(`${path}${search}`, parsed).toString(); } catch { return null; }
}
async function upstream(request, env, path, session, id, key, raw) {
  if (!env.BACKEND_ADMIN_KEY) return error(503, 'admin_unavailable', 'مفتاح الاتصال بالوركر غير مهيأ.');
  const url = upstreamUrl(env, path, new URL(request.url).search); if (!url) return error(503, 'upstream_unavailable', 'عنوان الوركر غير مهيأ أو غير آمن.');
  const headers = { 'X-Admin-Key': env.BACKEND_ADMIN_KEY, 'X-Admin-Subject': session.subject, 'X-Admin-Email': session.email, 'X-Request-ID': id, Accept: 'application/json' };
  if (key) headers['Idempotency-Key'] = key;
  if (raw !== undefined) headers['Content-Type'] = 'application/json';
  const controller = new AbortController(), timer = setTimeout(() => controller.abort(), 10000);
  try {
    const result = await fetch(url, { method: request.method, headers, ...(raw !== undefined ? { body: raw } : {}), signal: controller.signal, redirect: 'error' });
    let payload; try { payload = await result.json(); } catch { return error(502, 'upstream_error', 'استجابة الوركر غير صالحة.'); }
    if (payload && typeof payload === 'object' && (payload.error || Object.hasOwn(payload, 'data'))) return { status: result.status, ...(payload.error ? { error: payload.error } : { data: payload.data }) };
    return error(502, 'upstream_error', 'استجابة الوركر غير صالحة.');
  } catch { return error(502, 'upstream_unavailable', 'تعذّر الاتصال بالوركر.'); }
  finally { clearTimeout(timer); }
}

async function withIdempotency(request, env, session, id, key, raw, handler) {
  const path = new URL(request.url).pathname, fingerprint = await digest(`${request.method}\n${path}\n${raw}`), scope = await digest(`${session.subject}:${key}`), cacheKey = `idemp:${scope}`;
  if (localLocks.has(scope)) return localLocks.get(scope) !== fingerprint ? conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.') : conflict('idempotency_pending', 'هذا المفتاح قيد التنفيذ.');
  localLocks.set(scope, fingerprint);
  try {
    const saved = await kvGet(env, cacheKey);
    if (saved && saved.fingerprint !== fingerprint) return conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.');
    if (saved?.status === 'completed' && saved.response) return saved.response;
    await kvPut(env, cacheKey, { fingerprint, status: 'pending' }, IDEMPOTENCY_TTL);
    const result = await handler();
    if (result.status >= 500 || result.error?.code === 'idempotency_pending') { await env.BFF_KV.delete(cacheKey); return result; }
    await kvPut(env, cacheKey, { fingerprint, status: 'completed', response: result }, IDEMPOTENCY_TTL);
    return result;
  } finally { localLocks.delete(scope); }
}

async function route(request, env, id) {
  const url = new URL(request.url), path = url.pathname.replace(/\/$/, '') || '/', method = request.method;
  if (method === 'GET' && path === '/health') { try { if (!env.BFF_KV) throw new Error('missing KV'); await env.BFF_KV.get('health:probe'); return ok({ service: 'sh7namax-admin-bff', kv: true }); } catch { return error(503, 'not_ready', 'الخدمة غير جاهزة.'); } }
  if (method === 'GET' && path === '/bff/session') return bootstrap(request, env);
  if (!path.startsWith('/bff/')) return error(404, 'not_found', 'المسار غير موجود.');
  if (method === 'POST' && path === '/bff/logout') return logout(request, env);
  const session = await existingSession(request, env); if (!session) return unauthorized();
  const target = routes[`${method} ${path}`]; if (!target) return error(404, 'not_found', 'المسار غير موجود.');
  if (method === 'GET') return upstream(request, env, target, session, id, null);
  if (!csrfValid(request, session)) return forbidden('رمز CSRF غير صالح.');
  const key = keyOf(request); if (!key) return bad('invalid_idempotency_key', 'مفتاح Idempotency-Key يجب أن يكون UUIDv4.');
  const parsed = await readJson(request); if (parsed.failure) return parsed.failure;
  const invalid = validateMutation(path, parsed.body); if (invalid) return invalid;
  return withIdempotency(request, env, session, id, key, parsed.raw, () => upstream(request, env, target, session, id, key, parsed.raw));
}

export default {
  async fetch(request, env) {
    const cors = originHeaders(request, env), id = requestId(request), key = keyOf(request);
    if (!id) return response(crypto.randomUUID(), key, bad('invalid_request_id', 'معرّف الطلب يجب أن يكون UUIDv4.'), cors);
    if (!cors.permitted) return response(id, key, forbidden('مصدر الطلب غير مسموح.'), cors);
    if (request.method === 'OPTIONS') return new Response(null, { status: 204, headers: { ...cors.h, 'X-Request-ID': id } });
    try { const result = await route(request, env, id); const extra = result.cookie ? { 'Set-Cookie': result.cookie } : {}; return response(id, key, result, cors, extra); }
    catch (cause) { console.error('bff_request_failed', cause); return response(id, key, error(500, 'internal_error', 'تعذّر تنفيذ الطلب.'), cors); }
  },
};
