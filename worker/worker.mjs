const UUID4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const WALLET_CODES = ['vf_cash', 'instapay', 'or_cash', 'et_cash', 'we_pay'];
const WALLET_SET = new Set(WALLET_CODES);
const DAY = 86400;
const SESSION_TTL = 604800;
const OTP_TTL = 600;
const MAX_BODY = 65536;
const encoder = new TextEncoder();
const localLocks = new Map();

const ok = (data, status = 200) => ({ status, data });
const error = (status, code, message) => ({ status, error: { code, message } });
const bad = (code, message = 'البيانات المرسلة غير صالحة.') => error(400, code, message);
const unauthorized = () => error(401, 'unauthorized', 'يلزم تسجيل الدخول.');
const forbidden = (message = 'غير مصرح بهذا الإجراء.') => error(403, 'forbidden', message);
const notFound = (message = 'العنصر غير موجود.') => error(404, 'not_found', message);
const conflict = (code, message) => error(409, code, message);

function headers(request, env) {
  const origin = request.headers.get('Origin');
  const allowed = new Set(String(env.SITE_ALLOWED_ORIGINS || '').split(',').map((s) => s.trim()).filter(Boolean));
  const sameOrigin = origin && origin === new URL(request.url).origin;
  const permitted = !origin || sameOrigin || allowed.has(origin);
  const h = {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
    'Vary': 'Origin',
  };
  if (origin && permitted) {
    h['Access-Control-Allow-Origin'] = origin;
    h['Access-Control-Allow-Methods'] = 'GET, POST, PUT, OPTIONS';
    h['Access-Control-Allow-Headers'] = 'Authorization, Content-Type, Idempotency-Key, X-Request-ID';
    h['Access-Control-Expose-Headers'] = 'X-Request-ID, Idempotency-Key';
    h['Access-Control-Max-Age'] = '600';
  }
  return { h, permitted };
}

function response(requestId, key, result, cors) {
  const h = { ...cors.h, 'X-Request-ID': requestId };
  if (key) h['Idempotency-Key'] = key;
  return new Response(JSON.stringify({ ok: !result.error, ...(result.error ? { error: result.error } : { data: result.data }), request_id: requestId }), { status: result.status, headers: h });
}

function uuid(value) { return typeof value === 'string' && UUID4.test(value); }
function keyOf(request) { const value = request.headers.get('Idempotency-Key'); return value && uuid(value) ? value.toLowerCase() : null; }
function requestId(request) { const value = request.headers.get('X-Request-ID'); return value && uuid(value) ? value.toLowerCase() : value ? null : crypto.randomUUID(); }
function bytes(value) { return encoder.encode(value); }
function hex(value) { return [...new Uint8Array(value)].map((n) => n.toString(16).padStart(2, '0')).join(''); }
function base64url(value) { const data = typeof value === 'string' ? bytes(value) : new Uint8Array(value); return btoa(String.fromCharCode(...data)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, ''); }
function randomToken() { return base64url(crypto.getRandomValues(new Uint8Array(32))); }
async function digest(value) { return hex(await crypto.subtle.digest('SHA-256', bytes(value))); }
function equal(a, b) { if (typeof a !== 'string' || typeof b !== 'string') return false; const aa = bytes(a), bb = bytes(b); let diff = aa.length ^ bb.length; for (let i = 0; i < Math.max(aa.length, bb.length); i++) diff |= (aa[i] || 0) ^ (bb[i] || 0); return diff === 0; }
function text(value, max = 255) { if (typeof value !== 'string') return ''; const v = value.trim(); return v.length <= max && !/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/.test(v) ? v : ''; }
function email(value) { const v = text(value, 254).toLowerCase(); return EMAIL.test(v) ? v : ''; }
function identifier(value) { const v = text(value, 100); return /^[a-zA-Z0-9_-]+$/.test(v) ? v : ''; }
function number(value) { return typeof value === 'number' && Number.isSafeInteger(value) ? value : null; }
function ip(request) { return request.headers.get('CF-Connecting-IP') || 'unknown'; }
function now() { return new Date().toISOString(); }
function isObject(value) { return value !== null && typeof value === 'object' && !Array.isArray(value); }
function noForbiddenFields(body) { return isObject(body) && !['auto_approve', 'sms', 'sms_text', 'sms_body', 'credit', 'balance', 'balance_minor'].some((key) => Object.hasOwn(body, key)); }

async function readJson(request) {
  const type = (request.headers.get('Content-Type') || '').split(';')[0].trim().toLowerCase();
  if (type !== 'application/json') return { failure: bad('invalid_json', 'أرسل جسمًا بصيغة JSON.') };
  const length = Number(request.headers.get('Content-Length') || 0);
  if (length > MAX_BODY) return { failure: error(413, 'payload_too_large', 'حجم الطلب أكبر من المسموح.') };
  const raw = await request.text();
  if (bytes(raw).length > MAX_BODY) return { failure: error(413, 'payload_too_large', 'حجم الطلب أكبر من المسموح.') };
  try { const body = JSON.parse(raw); return isObject(body) ? { raw, body } : { failure: bad('invalid_payload', 'جسم الطلب يجب أن يكون كائنًا.') }; }
  catch { return { failure: bad('invalid_json', 'تعذّر قراءة JSON.') }; }
}

async function kvGet(env, key) { return env.KV.get(key, 'json'); }
async function kvPut(env, key, value, ttl) { await env.KV.put(key, JSON.stringify(value), { expirationTtl: ttl }); }
async function row(db, sql, ...args) { return db.prepare(sql).bind(...args).first(); }
async function rows(db, sql, ...args) { const result = await db.prepare(sql).bind(...args).all(); return result.results || []; }
async function setting(env, key) { const value = await row(env.DB, 'SELECT value FROM settings WHERE key = ?', key); if (!value?.value) throw new Error(`missing setting: ${key}`); return value.value; }
async function limits(env) { const min = Number(await setting(env, 'order_quantity_min')), max = Number(await setting(env, 'order_quantity_max')); if (!Number.isInteger(min) || !Number.isInteger(max) || min < 1 || max < min) throw new Error('invalid order limits'); return { quantity_min: min, quantity_max: max }; }
async function depositLimits(env) { const min = Number(await setting(env, 'deposit_amount_min_minor')), max = Number(await setting(env, 'deposit_amount_max_minor')); if (!Number.isInteger(min) || !Number.isInteger(max) || min < 1 || max < min) throw new Error('invalid deposit limits'); return { amount_min_minor: min, amount_max_minor: max }; }
async function currency(env) { return await setting(env, 'default_currency'); }

async function passwordHash(password) {
  const salt = hex(crypto.getRandomValues(new Uint8Array(16)));
  const material = await crypto.subtle.importKey('raw', bytes(password), 'PBKDF2', false, ['deriveBits']);
  const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', salt: bytes(salt), iterations: 120000, hash: 'SHA-256' }, material, 256);
  return `pbkdf2$120000$${salt}$${hex(bits)}`;
}
async function passwordMatches(password, stored) {
  if (!stored) return false;
  const [algorithm, iteration, salt, hash] = String(stored).split('$');
  const iterations = Number(iteration);
  if (algorithm !== 'pbkdf2' || !Number.isInteger(iterations) || iterations < 100000 || iterations > 200000 || !salt || !hash) return false;
  const material = await crypto.subtle.importKey('raw', bytes(password), 'PBKDF2', false, ['deriveBits']);
  const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', salt: bytes(salt), iterations, hash: 'SHA-256' }, material, 256);
  return equal(hex(bits), hash);
}
function validPassword(value) { return typeof value === 'string' && value.length >= 8 && value.length <= 128; }
function publicUser(user) { return { id: user.id, email: user.email, name: user.name, email_verified: Boolean(user.email_verified), balance_minor: user.balance_minor, currency: user.currency }; }

async function session(env, user) {
  const token = randomToken();
  const id = await digest(token);
  await kvPut(env, `session:${id}`, { user_id: user.id, version: user.session_version || 0, expires_at: Date.now() + SESSION_TTL * 1000 }, SESSION_TTL);
  return { token, expires_in: SESSION_TTL, user: publicUser(user) };
}
async function authenticate(request, env) {
  const header = request.headers.get('Authorization') || '';
  if (!header.startsWith('Bearer ')) return null;
  const token = header.slice(7).trim();
  if (!token || token.length > 256) return null;
  const saved = await kvGet(env, `session:${await digest(token)}`);
  if (!saved || saved.expires_at <= Date.now()) return null;
  const user = await row(env.DB, 'SELECT * FROM users WHERE id = ?', saved.user_id);
  return user && (user.session_version || 0) === saved.version ? user : null;
}

async function turnstile(request, env, body) {
  if (!env.TURNSTILE_SECRET_KEY) return null;
  const token = text(body.turnstile_token || request.headers.get('CF-Turnstile-Response'), 4096);
  if (!token) return bad('turnstile_required', 'يلزم إكمال التحقق البشري.');
  const payload = new URLSearchParams({ secret: env.TURNSTILE_SECRET_KEY, response: token });
  const remote = ip(request); if (remote !== 'unknown') payload.set('remoteip', remote);
  const result = await fetch('https://challenges.cloudflare.com/turnstile/v0/siteverify', { method: 'POST', body: payload });
  if (!result.ok) return error(502, 'turnstile_unavailable', 'تعذّر التحقق البشري.');
  const verification = await result.json();
  return verification.success === true ? null : forbidden('فشل التحقق البشري.');
}

async function bumpRate(env, key, max, ttl) {
  const current = await kvGet(env, key);
  if (current && current.count >= max && current.expires_at > Date.now()) return false;
  const count = current && current.expires_at > Date.now() ? current.count + 1 : 1;
  const expires = current && current.expires_at > Date.now() ? current.expires_at : Date.now() + ttl * 1000;
  await kvPut(env, key, { count, expires_at: expires }, Math.max(1, Math.ceil((expires - Date.now()) / 1000)));
  return true;
}
function randomCode() { let value; do { value = crypto.getRandomValues(new Uint32Array(1))[0]; } while (value >= 4294000000); return String(value % 1000000).padStart(6, '0'); }
async function otpHash(code, salt, address, purpose) { return digest(`${salt}:${address}:${purpose}:${code}`); }
async function sendOtp(env, request, address, purpose) {
  if (!env.RESEND_API_KEY || !env.RESEND_FROM_EMAIL) return error(503, 'otp_unavailable', 'خدمة التحقق غير مهيأة.');
  const emailKey = `otp:rate:${purpose}:${await digest(address)}`;
  const ipKey = `otp:rate:ip:${await digest(ip(request))}`;
  if (!await bumpRate(env, emailKey, 5, 900) || !await bumpRate(env, ipKey, 30, 900)) return error(429, 'rate_limited', 'طلبات كثيرة؛ حاول لاحقًا.');
  const code = randomCode();
  const salt = randomToken();
  const subject = purpose === 'reset' ? 'استعادة حساب Sh7naMax' : 'رمز التحقق — Sh7naMax';
  const delivery = await fetch('https://api.resend.com/emails', { method: 'POST', headers: { Authorization: `Bearer ${env.RESEND_API_KEY}`, 'Content-Type': 'application/json' }, body: JSON.stringify({ from: env.RESEND_FROM_EMAIL, to: [address], subject, text: `رمز التحقق الخاص بك هو ${code}. ينتهي خلال 10 دقائق.` }) });
  if (!delivery.ok) return error(502, 'otp_delivery_failed', 'تعذّر إرسال رمز التحقق.');
  await kvPut(env, `otp:${purpose}:${await digest(address)}`, { hash: await otpHash(code, salt, address, purpose), salt, attempts: 0, expires_at: Date.now() + OTP_TTL * 1000 }, OTP_TTL);
  return ok({ sent: true, expires_in: OTP_TTL }, 202);
}
async function verifyOtp(env, address, purpose, code) {
  const key = `otp:${purpose}:${await digest(address)}`;
  const saved = await kvGet(env, key);
  if (!saved || saved.expires_at <= Date.now()) return bad('otp_expired', 'رمز التحقق غير صالح أو منتهي.');
  if (saved.attempts >= 5) { await env.KV.delete(key); return error(429, 'otp_attempts_exceeded', 'تجاوزت عدد محاولات الرمز.'); }
  if (!equal(await otpHash(code, saved.salt, address, purpose), saved.hash)) {
    saved.attempts++;
    await kvPut(env, key, saved, Math.max(1, Math.ceil((saved.expires_at - Date.now()) / 1000)));
    return bad('otp_invalid', 'رمز التحقق غير صحيح.');
  }
  await env.KV.delete(key);
  if (purpose === 'reset') {
    const token = randomToken();
    await kvPut(env, `reset:${await digest(token)}`, { email: address, expires_at: Date.now() + OTP_TTL * 1000 }, OTP_TTL);
    return ok({ verified: true, reset_token: token });
  }
  await env.DB.prepare('UPDATE users SET email_verified = 1, updated_at = CURRENT_TIMESTAMP WHERE email = ?').bind(address).run();
  return ok({ verified: true });
}

function walletEntries(body) {
  if (!noForbiddenFields(body)) return null;
  const value = body.wallets ?? (isObject(body) ? body : null);
  if (!value || (!isObject(value) && !Array.isArray(value))) return null;
  const entries = Array.isArray(value) ? value.map((entry) => [entry?.code ?? entry?.id ?? entry?.key, entry]) : Object.entries(value);
  if (!entries.length || entries.length > 5) return null;
  const seen = new Set(), normalized = [];
  for (const [code, entry] of entries) {
    if (!WALLET_SET.has(code) || seen.has(code)) return null;
    seen.add(code);
    if (typeof entry === 'string') { const number = text(entry, 128); if (!number) return null; normalized.push({ code, number, enabled: true }); continue; }
    if (!isObject(entry)) return null;
    if (Object.keys(entry).some((k) => !['code', 'id', 'key', 'number', 'account', 'address', 'value', 'recipient', 'label', 'enabled'].includes(k))) return null;
    const raw = entry.number ?? entry.account ?? entry.address ?? entry.value ?? entry.recipient ?? '';
    if (typeof raw !== 'string' || raw.length > 128 || /[\u0000-\u001F]/.test(raw)) return null;
    const number = raw.trim();
    const enabled = entry.enabled === undefined ? Boolean(number) : entry.enabled;
    if (typeof enabled !== 'boolean' || (enabled && !number)) return null;
    const label = entry.label === undefined ? null : text(entry.label, 80);
    if (entry.label !== undefined && !label) return null;
    normalized.push({ code, number, enabled, label });
  }
  return normalized;
}

async function idempotent(env, request, scope, raw, key, handler, sensitive = false) {
  const path = new URL(request.url).pathname;
  const fingerprint = await digest(`${request.method}\n${path}\n${raw}`);
  const cacheKey = `idemp:${await digest(`${scope}:${key}`)}`;
  const lockKey = `${scope}:${key}`;
  const ttl = DAY;
  const expires = Date.now() + ttl * 1000;
  if (localLocks.has(lockKey)) return localLocks.get(lockKey) !== fingerprint ? conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.') : conflict('idempotency_pending', 'هذا المفتاح قيد التنفيذ.');
  localLocks.set(lockKey, fingerprint);
  let reserved = false;
  try {
    await env.DB.prepare('DELETE FROM idempotency WHERE scope = ? AND key = ? AND expires_at <= ?').bind(scope, key, Date.now()).run();
    const insert = await env.DB.prepare('INSERT INTO idempotency (scope, key, fingerprint, method, path, status, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT(scope, key) DO NOTHING').bind(scope, key, fingerprint, request.method, path, 'pending', expires).run();
    reserved = Number(insert.meta?.changes || 0) > 0;
    if (!reserved) {
      const existing = await row(env.DB, 'SELECT * FROM idempotency WHERE scope = ? AND key = ?', scope, key);
      if (existing && existing.fingerprint !== fingerprint) return conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.');
      if (existing?.status === 'completed' && existing.response_json) return { status: existing.response_status, ...JSON.parse(existing.response_json) };
      if (existing?.status === 'completed' && sensitive) { const cached = await kvGet(env, cacheKey); if (cached?.fingerprint === fingerprint && cached.response) return cached.response; }
      return conflict('idempotency_pending', 'هذا المفتاح قيد التنفيذ.');
    }
    const cached = await kvGet(env, cacheKey);
    if (cached && cached.fingerprint !== fingerprint) { await env.DB.prepare('DELETE FROM idempotency WHERE scope = ? AND key = ?').bind(scope, key).run(); return conflict('payload_mismatch', 'هذا المفتاح استُخدم مع جسم مختلف.'); }
    await kvPut(env, cacheKey, { fingerprint, status: 'pending' }, ttl);
    const result = await handler();
    if (result.status >= 500) { await env.DB.prepare('DELETE FROM idempotency WHERE scope = ? AND key = ?').bind(scope, key).run(); await env.KV.delete(cacheKey); return result; }
    const stored = result.error ? { error: result.error } : { data: result.data };
    await env.DB.prepare("UPDATE idempotency SET status = 'completed', response_status = ?, response_json = ?, updated_at = CURRENT_TIMESTAMP WHERE scope = ? AND key = ?").bind(result.status, sensitive ? null : JSON.stringify(stored), scope, key).run();
    await kvPut(env, cacheKey, { fingerprint, status: 'completed', response: result }, ttl);
    return result;
  } catch (cause) {
    if (reserved) { await env.DB.prepare('DELETE FROM idempotency WHERE scope = ? AND key = ?').bind(scope, key).run().catch(() => {}); await env.KV.delete(cacheKey).catch(() => {}); }
    console.error('worker_operation_failed', cause);
    return error(500, 'internal_error', 'تعذّر تنفيذ الطلب.');
  } finally { localLocks.delete(lockKey); }
}

async function register(env, body) {
  const address = email(body.email), name = text(body.name, 80);
  if (!address || !name || !validPassword(body.password)) return bad('invalid_payload', 'الاسم والبريد وكلمة مرور من 8 أحرف مطلوبة.');
  if (await row(env.DB, 'SELECT id FROM users WHERE email = ?', address)) return conflict('email_exists', 'البريد مستخدم بالفعل.');
  const id = crypto.randomUUID(), hash = await passwordHash(body.password);
  const inserted = await env.DB.prepare('INSERT INTO users (id, email, name, password_hash) VALUES (?, ?, ?, ?) ON CONFLICT(email) DO NOTHING').bind(id, address, name, hash).run();
  if (!Number(inserted.meta?.changes || 0)) return conflict('email_exists', 'البريد مستخدم بالفعل.');
  const user = await row(env.DB, 'SELECT * FROM users WHERE id = ?', id);
  return ok({ user: publicUser(user), verification_required: true }, 201);
}
async function login(env, body) {
  const address = email(body.email);
  if (!address || !validPassword(body.password)) return bad('invalid_payload', 'البريد وكلمة المرور مطلوبان.');
  const user = await row(env.DB, 'SELECT * FROM users WHERE email = ?', address);
  if (!user || !await passwordMatches(body.password, user.password_hash)) return unauthorized();
  if (!user.email_verified) return forbidden('يلزم تأكيد البريد أولًا.');
  return ok(await session(env, user));
}
async function resetPassword(env, body) {
  const address = email(body.email);
  if (!address || !validPassword(body.password)) return bad('invalid_payload', 'البريد وكلمة المرور الجديدة مطلوبان.');
  if (body.reset_token || body.token) {
    const token = text(body.reset_token || body.token, 256);
    const key = `reset:${await digest(token)}`;
    const saved = await kvGet(env, key);
    if (!saved || saved.email !== address || saved.expires_at <= Date.now()) return bad('reset_token_invalid', 'رمز الاستعادة غير صالح أو منتهي.');
    await env.KV.delete(key);
  } else if (typeof body.code === 'string' && /^\d{6}$/.test(body.code)) {
    const verified = await verifyOtp(env, address, 'reset', body.code);
    if (verified.error) return verified;
    await env.KV.delete(`reset:${await digest(verified.data.reset_token)}`);
  } else return bad('reset_token_invalid', 'رمز الاستعادة مطلوب.');
  const hash = await passwordHash(body.password);
  const result = await env.DB.prepare('UPDATE users SET password_hash = ?, session_version = session_version + 1, updated_at = CURRENT_TIMESTAMP WHERE email = ?').bind(hash, address).run();
  if (!Number(result.meta?.changes || 0)) return notFound('الحساب غير موجود.');
  return ok({ reset: true });
}

async function googleStart(request, env) {
  if (!env.GOOGLE_CLIENT_ID || !env.GOOGLE_CLIENT_SECRET) return error(503, 'google_unavailable', 'تسجيل Google غير مهيأ.');
  const site = env.SITE_URL || String(env.SITE_ALLOWED_ORIGINS || '').split(',')[0]?.trim();
  if (!site) return error(503, 'google_unavailable', 'عنوان الموقع غير مهيأ.');
  let siteUrl, redirectUrl;
  try { siteUrl = new URL(site); redirectUrl = new URL(env.GOOGLE_REDIRECT_URI || new URL('/api/auth/google/callback', request.url).toString()); } catch { return error(503, 'google_unavailable', 'عناوين Google غير صالحة.'); }
  if (siteUrl.protocol !== 'https:' || siteUrl.username || siteUrl.password || redirectUrl.protocol !== 'https:' || redirectUrl.username || redirectUrl.password) return error(503, 'google_unavailable', 'عناوين Google يجب أن تستخدم HTTPS.');
  const state = randomToken(), verifier = randomToken();
  const redirect = redirectUrl.toString();
  await kvPut(env, `oauth:${state}`, { verifier, redirect, site, expires_at: Date.now() + 600000 }, 600);
  const url = new URL('https://accounts.google.com/o/oauth2/v2/auth');
  url.search = new URLSearchParams({ client_id: env.GOOGLE_CLIENT_ID, redirect_uri: redirect, response_type: 'code', scope: 'openid email profile', state, code_challenge: base64url(await crypto.subtle.digest('SHA-256', bytes(verifier))), code_challenge_method: 'S256', prompt: 'select_account' }).toString();
  return new Response(null, { status: 302, headers: { Location: url.toString(), 'Cache-Control': 'no-store' } });
}
async function googleCallback(request, env) {
  const url = new URL(request.url), state = text(url.searchParams.get('state'), 256), code = text(url.searchParams.get('code'), 4096);
  const saved = state ? await kvGet(env, `oauth:${state}`) : null;
  if (!saved || saved.expires_at <= Date.now() || !code) return bad('google_state_invalid', 'حالة تسجيل Google غير صالحة.');
  await env.KV.delete(`oauth:${state}`);
  const tokenResponse = await fetch('https://oauth2.googleapis.com/token', { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams({ code, client_id: env.GOOGLE_CLIENT_ID, client_secret: env.GOOGLE_CLIENT_SECRET, redirect_uri: saved.redirect, grant_type: 'authorization_code', code_verifier: saved.verifier }) });
  if (!tokenResponse.ok) return error(502, 'google_unavailable', 'تعذّر تسجيل Google.');
  let token; try { token = await tokenResponse.json(); } catch { return error(502, 'google_unavailable', 'استجابة Google غير صالحة.'); }
  const accessToken = text(token?.access_token, 4096);
  if (!accessToken) return error(502, 'google_unavailable', 'رمز وصول Google غير متاح.');
  const profileResponse = await fetch('https://openidconnect.googleapis.com/v1/userinfo', { headers: { Authorization: `Bearer ${accessToken}` } });
  if (!profileResponse.ok) return error(502, 'google_unavailable', 'تعذّر التحقق من حساب Google.');
  const profile = await profileResponse.json();
  const address = email(profile.email);
  if (!address || profile.email_verified !== true || !profile.sub) return forbidden('حساب Google غير مؤكد.');
  let user = await row(env.DB, 'SELECT * FROM users WHERE google_sub = ? OR email = ?', profile.sub, address);
  if (!user) {
    const id = crypto.randomUUID();
    await env.DB.prepare('INSERT INTO users (id, email, name, google_sub, email_verified) VALUES (?, ?, ?, ?, 1)').bind(id, address, text(profile.name, 80) || address.split('@')[0], profile.sub).run();
    user = await row(env.DB, 'SELECT * FROM users WHERE id = ?', id);
  } else if (user.google_sub && user.google_sub !== profile.sub) return forbidden('الحساب مرتبط بهوية Google مختلفة.');
  else if (!user.google_sub) await env.DB.prepare('UPDATE users SET google_sub = ?, email_verified = 1 WHERE id = ?').bind(profile.sub, user.id).run();
  const exchange = randomToken();
  await kvPut(env, `oauth-code:${await digest(exchange)}`, { user_id: user.id, expires_at: Date.now() + 120000 }, 120);
  const site = new URL(saved.site); site.searchParams.set('auth_code', exchange); site.hash = 'account';
  return new Response(null, { status: 302, headers: { Location: site.toString(), 'Cache-Control': 'no-store', 'Referrer-Policy': 'no-referrer' } });
}

async function catalog(env) {
  const [items, packages, bounds] = await Promise.all([
    rows(env.DB, 'SELECT id,title,description,category FROM catalog_items WHERE active = 1 ORDER BY sort_order,id'),
    rows(env.DB, 'SELECT p.id,p.item_id,p.title,p.description,p.price_minor,p.currency FROM catalog_packages p JOIN catalog_items i ON i.id = p.item_id WHERE p.active = 1 AND i.active = 1 ORDER BY p.sort_order,p.id'),
    limits(env),
  ]);
  return ok({ items, products: items, packages, categories: [...new Set(items.map((i) => i.category).filter(Boolean))], limits: bounds });
}
async function offers(env) { const items = await rows(env.DB, "SELECT id,title,description,badge FROM offers WHERE active = 1 AND (starts_at IS NULL OR starts_at <= datetime('now')) AND (ends_at IS NULL OR ends_at >= datetime('now')) ORDER BY sort_order,id"); return ok({ items, offers: items }); }
async function ads(env) { const items = await rows(env.DB, "SELECT id,title,description,link FROM ads WHERE active = 1 AND (starts_at IS NULL OR starts_at <= datetime('now')) AND (ends_at IS NULL OR ends_at >= datetime('now')) ORDER BY sort_order,id"); return ok({ items, ads: items }); }
async function payments(env) { const wallets = await rows(env.DB, "SELECT code,label,number FROM wallets WHERE enabled = 1 AND number <> '' ORDER BY CASE code WHEN 'vf_cash' THEN 1 WHEN 'instapay' THEN 2 WHEN 'or_cash' THEN 3 WHEN 'et_cash' THEN 4 WHEN 'we_pay' THEN 5 END"); return ok({ wallets, methods: wallets, currency: await currency(env), limits: await depositLimits(env) }); }

async function createOrder(env, user, body) {
  const packageId = identifier(body.package_id || body.packageId);
  const quantity = number(body.quantity), bounds = await limits(env);
  const target = body.target === undefined ? '' : text(body.target, 255), notes = body.notes === undefined ? '' : text(body.notes, 500);
  if (!packageId || quantity === null || quantity < bounds.quantity_min || quantity > bounds.quantity_max || (body.target !== undefined && !target) || (body.notes !== undefined && !notes)) return bad('invalid_payload', 'بيانات الطلب أو الكمية غير صالحة.');
  const item = await row(env.DB, 'SELECT p.id,p.price_minor,p.currency FROM catalog_packages p JOIN catalog_items i ON i.id = p.item_id WHERE p.id = ? AND p.active = 1 AND i.active = 1', packageId);
  if (!item) return notFound('الباقة غير متاحة.');
  const total = item.price_minor * quantity;
  if (!Number.isSafeInteger(total)) return bad('invalid_payload', 'قيمة الطلب غير صالحة.');
  const id = crypto.randomUUID();
  await env.DB.batch([
    env.DB.prepare('INSERT INTO orders (id,user_id,package_id,quantity,unit_price_minor,total_minor,currency,target,notes) VALUES (?,?,?,?,?,?,?,?,?)').bind(id, user.id, packageId, quantity, item.price_minor, total, item.currency, target, notes),
    env.DB.prepare('INSERT INTO audit_log (id,actor,action,entity_type,entity_id,details) VALUES (?,?,?,?,?,?)').bind(crypto.randomUUID(), user.id, 'order.created', 'order', id, JSON.stringify({ package_id: packageId, quantity })),
  ]);
  const order = await row(env.DB, 'SELECT * FROM orders WHERE id = ?', id);
  return ok({ order }, 201);
}
async function orderStatus(env, id) { const order = await row(env.DB, 'SELECT id,status,created_at,updated_at FROM orders WHERE id = ?', id); return order ? ok({ order, id: order.id, status: order.status }) : notFound('الطلب غير موجود.'); }
async function userOrders(env, user, url) { const { limit, offset } = pagination(url); return ok({ items: await rows(env.DB, 'SELECT id,package_id,quantity,total_minor,currency,status,created_at,updated_at FROM orders WHERE user_id = ? ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?', user.id, limit, offset) }); }
async function createDeposit(env, user, body) {
  if (!noForbiddenFields(body)) return bad('invalid_payload', 'هذه الحقول غير مسموحة.');
  const method = text(body.method || body.wallet, 30), amount = number(body.amount_minor), reference = body.reference === undefined ? '' : text(body.reference, 128);
  const bounds = await depositLimits(env);
  if (!WALLET_SET.has(method) || amount === null || amount < bounds.amount_min_minor || amount > bounds.amount_max_minor || (body.reference !== undefined && !reference)) return bad('invalid_payload', 'بيانات الإيداع غير صالحة.');
  const selected = await row(env.DB, 'SELECT code FROM wallets WHERE code = ? AND enabled = 1 AND number <> ?', method, '');
  if (!selected) return bad('invalid_payload', 'وسيلة الدفع غير متاحة.');
  const defaultCurrency = await currency(env);
  if (body.currency && body.currency !== defaultCurrency) return bad('invalid_payload', 'العملة غير مدعومة.');
  const id = crypto.randomUUID();
  await env.DB.batch([
    env.DB.prepare('INSERT INTO deposits (id,user_id,method,amount_minor,currency,reference) VALUES (?,?,?,?,?,?)').bind(id, user.id, method, amount, defaultCurrency, reference),
    env.DB.prepare('INSERT INTO audit_log (id,actor,action,entity_type,entity_id,details) VALUES (?,?,?,?,?,?)').bind(crypto.randomUUID(), user.id, 'deposit.submitted', 'deposit', id, JSON.stringify({ method, amount_minor: amount })),
  ]);
  return ok({ deposit: await row(env.DB, 'SELECT * FROM deposits WHERE id = ?', id) }, 201);
}

function pagination(url) { const rawLimit = url.searchParams.get('limit'), rawOffset = url.searchParams.get('offset'); const limit = rawLimit === null ? 50 : Number(rawLimit), offset = rawOffset === null ? 0 : Number(rawOffset); return { limit: Number.isInteger(limit) && limit >= 1 && limit <= 100 ? limit : 50, offset: Number.isInteger(offset) && offset >= 0 ? offset : 0 }; }
function adminActor(request) { return text(request.headers.get('X-Admin-Subject'), 200) || 'admin'; }
function adminEmail(request) { return text(request.headers.get('X-Admin-Email'), 254); }
function adminAuthorization(request, env) {
  if (!env.ADMIN_KEY) return error(503, 'admin_unavailable', 'المفتاح الإداري غير مهيأ.');
  const supplied = request.headers.get('X-Admin-Key');
  if (!supplied) return unauthorized();
  if (!equal(supplied, env.ADMIN_KEY)) return forbidden();
  return null;
}
async function gateway(env) {
  const [gateways, pending, wallets, orders] = await Promise.all([
    rows(env.DB, 'SELECT key,label,status,updated_at FROM gateways ORDER BY key'),
    row(env.DB, "SELECT COUNT(*) AS count FROM deposits WHERE status = 'pending'"),
    rows(env.DB, 'SELECT code,label,enabled,updated_at FROM wallets ORDER BY code'),
    row(env.DB, "SELECT COUNT(*) AS count FROM orders WHERE status IN ('pending','processing')"),
  ]);
  return ok({ gateways, pending_deposits: pending?.count || 0, pending_orders: orders?.count || 0, wallets });
}
async function clients(env) { const [users, verified, orders, deposits] = await Promise.all([row(env.DB, 'SELECT COUNT(*) AS count FROM users'), row(env.DB, 'SELECT COUNT(*) AS count FROM users WHERE email_verified = 1'), row(env.DB, 'SELECT COUNT(*) AS count FROM orders'), row(env.DB, 'SELECT COUNT(*) AS count FROM deposits')]); return ok({ users: users?.count || 0, verified_users: verified?.count || 0, orders: orders?.count || 0, deposits: deposits?.count || 0 }); }
async function incoming(env, url) { const { limit, offset } = pagination(url); const status = text(url.searchParams.get('status'), 50); const where = status ? ' WHERE status = ?' : ''; const args = status ? [status, limit, offset] : [limit, offset]; return ok({ items: await rows(env.DB, `SELECT id,provider,external_id,amount_minor,currency,reference,status,received_at FROM payment_events${where} ORDER BY received_at DESC,id DESC LIMIT ? OFFSET ?`, ...args), read_only: true }); }
function auditDetails(value) {
  try { const parsed = JSON.parse(value || '{}'); return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {}; }
  catch { return {}; }
}
async function audit(env, url) { const { limit, offset } = pagination(url); const items = await rows(env.DB, 'SELECT id,actor,action,entity_type,entity_id,details,created_at FROM audit_log ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?', limit, offset); return ok({ items: items.map((i) => ({ ...i, details: auditDetails(i.details) })), read_only: true }); }
async function updateWallets(env, request, body) {
  const entries = walletEntries(body);
  if (!entries) return bad('invalid_payload', 'المحافظ المسموحة فقط: vf_cash, instapay, or_cash, et_cash, we_pay.');
  const actor = adminActor(request), emailAddress = adminEmail(request);
  const statements = entries.map((entry) => env.DB.prepare('UPDATE wallets SET number = ?, enabled = ?, label = COALESCE(?, label), updated_at = CURRENT_TIMESTAMP, updated_by = ? WHERE code = ?').bind(entry.number, entry.enabled ? 1 : 0, entry.label || null, actor, entry.code));
  statements.push(env.DB.prepare('INSERT INTO audit_log (id,actor,action,entity_type,entity_id,details) VALUES (?,?,?,?,?,?)').bind(crypto.randomUUID(), actor, 'wallets.updated', 'wallets', null, JSON.stringify({ codes: entries.map((e) => e.code), email: emailAddress || null })));
  await env.DB.batch(statements);
  return ok({ updated: entries.map((e) => e.code) });
}
async function decideDeposit(env, request, body, key) {
  if (!noForbiddenFields(body)) return bad('invalid_payload', 'هذه الحقول غير مسموحة.');
  const id = identifier(body.deposit_id || body.id), decision = text(body.decision || body.action || body.status, 20), reason = body.reason === undefined ? '' : text(body.reason, 500), note = body.review_note === undefined ? text(body.note, 500) : text(body.review_note, 500);
  if (!id || !['approve', 'reject'].includes(decision) || (decision === 'reject' && !reason) || (body.reason !== undefined && !reason) || (body.review_note !== undefined && !note) || (body.note !== undefined && !note)) return bad('invalid_payload', decision === 'reject' ? 'سبب الرفض إلزامي.' : 'بيانات القرار غير صالحة.');
  const deposit = await row(env.DB, 'SELECT * FROM deposits WHERE id = ?', id);
  if (!deposit) return notFound('الإيداع غير موجود.');
  if (deposit.status !== 'pending') return conflict('deposit_already_decided', 'تمت مراجعة الإيداع بالفعل.');
  const actor = adminActor(request), status = decision === 'approve' ? 'approved' : 'rejected';
  // Manual approval changes review status only; it never credits users.balance_minor.
  const balancePolicy = 'unchanged_manual_review_only';
  const result = await env.DB.batch([
    env.DB.prepare("UPDATE deposits SET status = ?, reason = ?, review_note = ?, reviewed_by = ?, reviewed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP, decision_key = ? WHERE id = ? AND status = 'pending'").bind(status, reason || null, note || null, actor, key, id),
    env.DB.prepare('INSERT INTO audit_log (id,actor,action,entity_type,entity_id,details) SELECT ?,?,?,?,?,? WHERE EXISTS (SELECT 1 FROM deposits WHERE id = ? AND decision_key = ?)').bind(crypto.randomUUID(), actor, `deposit.${status}`, 'deposit', id, JSON.stringify({ decision, reason: reason || null, review_note: note || null, balance_policy: balancePolicy, balance_minor_changed: false }), id, key),
  ]);
  if (!Number(result[0]?.meta?.changes || 0)) return conflict('deposit_already_decided', 'تمت مراجعة الإيداع بالفعل.');
  return ok({ deposit: await row(env.DB, 'SELECT id,status,reason,review_note,reviewed_by,reviewed_at FROM deposits WHERE id = ?', id), balance_policy: balancePolicy, balance_minor_changed: false });
}

async function internal(request, env, path, url, raw, body, key) {
  const suffix = path.replace(/^\/(?:internal|api)\/admin/, '');
  if (request.method === 'GET') {
    if (suffix === '/gateway/state') return gateway(env);
    if (suffix === '/clients/overview') return clients(env);
    if (suffix === '/incoming-payments') return incoming(env, url);
    if (suffix === '/audit') return audit(env, url);
  }
  if (request.method === 'PUT' && suffix === '/wallets') return idempotent(env, request, `admin:${adminActor(request)}`, raw, key, () => updateWallets(env, request, body));
  if (request.method === 'POST' && suffix === '/deposits/decide') return idempotent(env, request, `admin:${adminActor(request)}`, raw, key, () => decideDeposit(env, request, body, key));
  return notFound();
}

async function route(request, env) {
  const url = new URL(request.url), path = url.pathname.replace(/\/$/, '') || '/', method = request.method;
  if (method === 'GET' && path === '/health') {
    try { if (!env.DB || !env.KV) throw new Error('missing bindings'); const db = await row(env.DB, 'SELECT 1 AS ready'); await env.KV.get('health:probe'); return db?.ready === 1 ? ok({ service: 'sh7namax-worker', db: true, kv: true }) : error(503, 'not_ready', 'الخدمة غير جاهزة.'); }
    catch { return error(503, 'not_ready', 'الخدمة غير جاهزة.'); }
  }
  if (method === 'GET' && path === '/api/catalog') return catalog(env);
  if (method === 'GET' && path === '/api/offers') return offers(env);
  if (method === 'GET' && path === '/api/ads') return ads(env);
  if (method === 'GET' && path === '/api/payments/public') return payments(env);
  if (method === 'GET' && (path === '/api/auth/google' || path === '/api/auth/google/start')) return googleStart(request, env);
  if (method === 'GET' && path === '/api/auth/google/callback') return googleCallback(request, env);
  if (method === 'GET' && path === '/api/auth/me') { const user = await authenticate(request, env); return user ? ok({ user: publicUser(user) }) : unauthorized(); }
  if (method === 'GET' && path === '/api/orders') { const user = await authenticate(request, env); return user ? userOrders(env, user, url) : unauthorized(); }
  const statusMatch = path.match(/^\/api\/orders\/([A-Za-z0-9_-]{1,100})\/status$/);
  if (method === 'GET' && statusMatch) return orderStatus(env, statusMatch[1]);
  if (method === 'GET' && path === '/api/deposits') { const user = await authenticate(request, env); if (!user) return unauthorized(); const { limit, offset } = pagination(url); return ok({ items: await rows(env.DB, 'SELECT * FROM deposits WHERE user_id = ? ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?', user.id, limit, offset) }); }
  if (path.startsWith('/internal/admin') || path.startsWith('/api/admin')) {
    if (method !== 'GET' && method !== 'POST' && method !== 'PUT') return error(405, 'method_not_allowed', 'الطريقة غير مدعومة.');
    const authorization = adminAuthorization(request, env); if (authorization) return authorization;
    if (method === 'GET') return internal(request, env, path, url, '', null, null);
    const key = keyOf(request); if (!key) return bad('invalid_idempotency_key', 'مفتاح Idempotency-Key يجب أن يكون UUIDv4.');
    const parsed = await readJson(request); if (parsed.failure) return parsed.failure;
    return internal(request, env, path, url, parsed.raw, parsed.body, key);
  }
  if (method !== 'POST' && method !== 'PUT') return path.startsWith('/api/') ? notFound() : notFound();
  const key = keyOf(request); if (!key) return bad('invalid_idempotency_key', 'مفتاح Idempotency-Key يجب أن يكون UUIDv4.');
  const parsed = await readJson(request); if (parsed.failure) return parsed.failure;
  const { body, raw } = parsed;
  const authScope = `auth:${await digest(ip(request))}`;
  if (method === 'POST' && ['/api/auth/register', '/api/auth/signup'].includes(path)) return idempotent(env, request, authScope, raw, key, async () => { const challenge = await turnstile(request, env, body); return challenge || register(env, body); }, true);
  if (method === 'POST' && ['/api/auth/login', '/api/auth/signin'].includes(path)) return idempotent(env, request, authScope, raw, key, async () => { const challenge = await turnstile(request, env, body); return challenge || login(env, body); }, true);
  if (method === 'POST' && ['/api/auth/forgot-password', '/api/auth/forgot', '/api/auth/recover'].includes(path)) return idempotent(env, request, authScope, raw, key, async () => { const address = email(body.email); if (!address) return bad('invalid_payload', 'البريد مطلوب.'); const challenge = await turnstile(request, env, body); if (challenge) return challenge; if (await row(env.DB, 'SELECT id FROM users WHERE email = ?', address)) { const sent = await sendOtp(env, request, address, 'reset'); if (sent.error) return sent; } return ok({ sent: true }, 202); }, true);
  if (method === 'POST' && ['/api/auth/reset-password', '/api/auth/reset'].includes(path)) return idempotent(env, request, authScope, raw, key, () => resetPassword(env, body), true);
  if (method === 'POST' && ['/api/auth/otp/send', '/api/auth/send-otp', '/api/otp/send'].includes(path)) return idempotent(env, request, authScope, raw, key, async () => { const address = email(body.email), purpose = body.purpose || 'verify'; if (!address || !['verify', 'reset'].includes(purpose)) return bad('invalid_payload', 'البريد والغرض مطلوبان.'); const challenge = await turnstile(request, env, body); return challenge || sendOtp(env, request, address, purpose); }, true);
  if (method === 'POST' && ['/api/auth/otp/verify', '/api/auth/verify-otp', '/api/otp/verify'].includes(path)) return idempotent(env, request, authScope, raw, key, () => { const address = email(body.email), purpose = body.purpose || 'verify', code = text(body.code, 6); return !address || !['verify', 'reset'].includes(purpose) || !/^\d{6}$/.test(code) ? bad('invalid_payload', 'البريد والغرض والرمز مطلوبون.') : verifyOtp(env, address, purpose, code); }, true);
  if (method === 'POST' && path === '/api/auth/google/exchange') return idempotent(env, request, authScope, raw, key, async () => { const code = text(body.code, 256); if (!code) return bad('invalid_payload', 'رمز Google مطلوب.'); const cacheKey = `oauth-code:${await digest(code)}`, saved = await kvGet(env, cacheKey); if (!saved || saved.expires_at <= Date.now()) return bad('google_code_invalid', 'رمز Google غير صالح أو منتهي.'); await env.KV.delete(cacheKey); const user = await row(env.DB, 'SELECT * FROM users WHERE id = ?', saved.user_id); return user ? ok(await session(env, user)) : unauthorized(); }, true);
  if (method === 'POST' && path === '/api/auth/logout') return idempotent(env, request, authScope, raw, key, async () => { const token = (request.headers.get('Authorization') || '').replace(/^Bearer /, ''); if (token) await env.KV.delete(`session:${await digest(token)}`); return ok({ logged_out: true }); }, true);
  if (method === 'POST' && path === '/api/orders') { const user = await authenticate(request, env); if (!user) return unauthorized(); return idempotent(env, request, `user:${user.id}`, raw, key, () => createOrder(env, user, body)); }
  if (method === 'POST' && path === '/api/deposits') { const user = await authenticate(request, env); if (!user) return unauthorized(); return idempotent(env, request, `user:${user.id}`, raw, key, () => createDeposit(env, user, body)); }
  return notFound();
}

export default {
  async fetch(request, env) {
    const cors = headers(request, env);
    const id = requestId(request), key = keyOf(request);
    if (!id) return response(crypto.randomUUID(), key, bad('invalid_request_id', 'معرّف الطلب يجب أن يكون UUIDv4.'), cors);
    if (!cors.permitted) return response(id, key, forbidden('مصدر الطلب غير مسموح.'), cors);
    if (request.method === 'OPTIONS') return new Response(null, { status: 204, headers: { ...cors.h, 'X-Request-ID': id } });
    try {
      const result = await route(request, env);
      if (result instanceof Response) return result;
      return response(id, key, result, cors);
    } catch (cause) { console.error('worker_request_failed', cause); return response(id, key, error(500, 'internal_error', 'تعذّر تنفيذ الطلب.'), cors); }
  },
};
