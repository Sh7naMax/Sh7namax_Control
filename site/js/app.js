import { api as requestApi, ApiError, workerUrl } from './api.js';

const sameOriginWorker = new URL(workerUrl('/api/catalog')).origin === window.location.origin;
function api(path, options) { return sameOriginWorker ? requestApi(path, options) : Promise.reject(new ApiError('يجب أن يكون الوركر على نفس أصل الموقع.', 403, 'worker_origin')); }
let ordersRequest = null, suppressOrdersRouteRefresh = false;

const state = { route: 'home', category: '', catalog: null, offers: null, ads: null, payments: null, token: '', user: null, authMode: 'login', package: null, resetToken: '', resetEmail: '' };
const views = new Set(['home', 'catalog', 'offers', 'payments', 'orders', 'account']);
const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const statuses = { pending: 'قيد الانتظار', processing: 'قيد التنفيذ', completed: 'مكتمل', cancelled: 'ملغي', failed: 'فشل', approved: 'تمت الموافقة', rejected: 'مرفوض' };

function node(tag, className, value) { const el = document.createElement(tag); if (className) el.className = className; if (value !== undefined && value !== null) el.textContent = String(value); return el; }
function button(text, action, extra = {}) { const el = node('button', 'button button-outline button-small', text); el.type = 'button'; el.dataset.action = action; for (const [key, value] of Object.entries(extra)) el.dataset[key] = value; return el; }
function empty(title, description) { const el = node('div', 'empty'); el.append(node('strong', '', title), node('span', '', description)); return el; }
function message(key, value, type = '') { const el = $(`[data-message="${key}"]`); if (el) { el.textContent = value; el.className = `form-message ${type}`.trim(); } }
function globalMessage(value, type = '') { const el = $('#global-message'); el.textContent = value; el.className = `notice ${type}`.trim(); el.hidden = !value; }
function failure(cause) { return cause instanceof ApiError ? cause.message : 'تعذّر الاتصال بالخادم. تحقق من الاتصال وحاول يدويًا.'; }
function money(value, currency) { if (typeof value !== 'number' || !currency) return ''; try { const formatter = new Intl.NumberFormat('ar-EG', { style: 'currency', currency }); const digits = formatter.resolvedOptions().maximumFractionDigits ?? 2; return formatter.format(value / 10 ** digits); } catch { return String(value); } }
function minorUnit(currency) { try { return 10 ** (new Intl.NumberFormat('ar-EG', { style: 'currency', currency }).resolvedOptions().maximumFractionDigits ?? 2); } catch { return 100; } }
function date(value) { if (!value) return ''; const parsed = new Date(value); return Number.isNaN(parsed.getTime()) ? value : new Intl.DateTimeFormat('ar-EG', { dateStyle: 'medium', timeStyle: 'short' }).format(parsed); }
function safeLink(value) { if (typeof value !== 'string') return ''; try { const url = new URL(value, window.location.origin); return url.origin === window.location.origin ? url.href : ''; } catch { return ''; } }
function setBusy(form, busy) { for (const el of $$('button[type="submit"]', form)) el.disabled = busy; }

function route() {
  const hash = window.location.hash.slice(1) || 'home';
  if (hash === 'main') { $('#main').focus(); return; }
  state.route = views.has(hash) ? hash : 'home';
  for (const view of $$('[data-view]')) view.hidden = view.dataset.view !== state.route;
  for (const link of $$('[data-nav]')) { if (link.dataset.nav === state.route) link.setAttribute('aria-current', 'page'); else link.removeAttribute('aria-current'); }
  $('#navigation').classList.remove('open'); $('[data-action="menu"]').setAttribute('aria-expanded', 'false');
  if (state.route === 'orders' && state.token) { if (suppressOrdersRouteRefresh) suppressOrdersRouteRefresh = false; else loadUserOrders(); }
}

function renderCatalog() {
  const items = state.catalog?.items || [], packages = state.catalog?.packages || [];
  const categories = state.catalog?.categories || [];
  const filters = $('[data-categories]'); filters.replaceChildren();
  if (categories.length) {
    for (const category of ['', ...categories]) { const el = button(category || 'كل الخدمات', 'category', { category }); el.classList.toggle('active', state.category === category); filters.append(el); }
  }
  for (const container of $$('[data-catalog]')) {
    container.replaceChildren();
    if (!state.catalog) { container.append(empty('جارٍ تحميل الخدمات', 'يتم الاتصال بالخادم لقراءة الكتالوج.')); continue; }
    const visible = items.filter((item) => !state.category || item.category === state.category);
    if (!visible.length) { container.append(empty('لا توجد خدمات متاحة حاليًا', 'سيظهر المحتوى هنا عندما يضيفه الخادم.')); continue; }
    for (const item of visible) {
      const card = node('article', 'card'); card.append(node('h3', '', item.title)); if (item.category) card.append(node('span', 'badge', item.category)); if (item.description) card.append(node('p', '', item.description));
      const related = packages.filter((pkg) => pkg.item_id === item.id);
      if (!related.length) card.append(node('p', '', 'لا توجد باقات نشطة لهذه الخدمة.'));
      for (const pkg of related) { const row = node('div', 'package'); row.append(node('strong', '', pkg.title)); if (pkg.description) row.append(node('p', '', pkg.description)); row.append(node('p', 'price', money(pkg.price_minor, pkg.currency))); row.append(button('طلب الباقة', 'order', { package: pkg.id })); card.append(row); }
      container.append(card);
    }
  }
}
function renderOffers() {
  for (const container of $$('[data-offers]')) { container.replaceChildren(); const items = state.offers?.items || []; if (!items.length) { container.append(empty(state.offers ? 'لا توجد عروض نشطة' : 'جارٍ تحميل العروض', 'العروض تُقرأ مباشرة من الخادم.')); continue; } for (const item of items) { const card = node('article', 'card'); if (item.badge) card.append(node('span', 'badge', item.badge)); card.append(node('h3', '', item.title)); if (item.description) card.append(node('p', '', item.description)); container.append(card); } }
}
function renderAds() {
  const container = $('[data-ads]'); container.replaceChildren(); const items = state.ads?.items || [];
  if (!items.length) { container.append(empty(state.ads ? 'لا توجد إعلانات نشطة' : 'جارٍ تحميل الإعلانات', 'الإعلانات الحية تظهر هنا عند توفرها.')); return; }
  for (const item of items) { const card = node('article', 'ad'); const content = node('div'); content.append(node('strong', '', item.title)); if (item.description) content.append(node('p', '', item.description)); card.append(content); const href = safeLink(item.link); if (href) { const link = node('a', 'text-link', 'تفاصيل ←'); link.href = href; card.append(link); } container.append(card); }
}
function renderPayments() {
  const container = $('[data-wallets]'), select = $('[data-form="deposit"] select[name="method"]'), amount = $('[data-form="deposit"] input[name="amount"]');
  container.replaceChildren(); select.replaceChildren(); const placeholder = node('option', '', 'اختر وسيلة الدفع'); placeholder.value = ''; select.append(placeholder);
  const wallets = state.payments?.wallets || [];
  if (!wallets.length) container.append(empty(state.payments ? 'لا توجد محافظ متاحة' : 'جارٍ تحميل وسائل الدفع', 'لا تُعرض أرقام ثابتة أو افتراضية.'));
  for (const wallet of wallets) { const card = node('article', 'card'); card.append(node('h3', '', wallet.label || wallet.code), node('p', 'wallet-number', wallet.number)); const actions = node('div', 'wallet-actions'); actions.append(button('نسخ الرقم', 'copy', { value: wallet.number })); card.append(actions); container.append(card); const option = node('option', '', wallet.label || wallet.code); option.value = wallet.code; select.append(option); }
  if (state.payments?.limits) { const unit = minorUnit(state.payments.currency); amount.min = String(state.payments.limits.amount_min_minor / unit); amount.max = String(state.payments.limits.amount_max_minor / unit); amount.step = String(1 / unit); }
}
function renderUser() {
  $('[data-account-link]').textContent = state.user ? 'حسابي' : 'تسجيل الدخول';
  $('[data-account-info]').hidden = !state.user;
  $('[data-form="auth"]').hidden = Boolean(state.user);
  $('[data-user-name]').textContent = state.user ? `مرحبًا، ${state.user.name}` : '';
  $('[data-user-orders]').hidden = !state.user;
}
function renderOrderStatus(order) { const container = $('[data-order-status]'); container.replaceChildren(); if (!order) return; const card = node('div', 'card'); card.append(node('h3', '', `طلب ${order.id}`), node('span', `status ${order.status}`, statuses[order.status] || order.status)); if (order.updated_at) card.append(node('p', '', `آخر تحديث: ${date(order.updated_at)}`)); container.append(card); }
function renderOrders(items) { const container = $('[data-orders]'); container.replaceChildren(); if (!items.length) { container.append(empty('لا توجد طلبات', 'ستظهر طلباتك هنا بعد إنشائها.')); return; } for (const item of items) { const card = node('article', 'card'); card.append(node('h3', '', item.id), node('span', `status ${item.status}`, statuses[item.status] || item.status), node('p', '', date(item.created_at))); if (typeof item.total_minor === 'number') card.append(node('p', 'price', money(item.total_minor, item.currency))); container.append(card); } }
function setAuthMode(mode) {
  state.authMode = mode;
  for (const el of $$('[data-mode]')) el.classList.toggle('active', el.dataset.mode === mode);
  $('[data-auth-name]').hidden = mode !== 'register'; $('[data-auth-password]').hidden = mode === 'forgot';
  const password = $('[data-form="auth"] input[name="password"]'); password.required = mode !== 'forgot'; password.autocomplete = mode === 'register' ? 'new-password' : 'current-password';
  $('[data-auth-submit]').textContent = mode === 'register' ? 'إنشاء حساب' : mode === 'forgot' ? 'إرسال رمز استعادة' : 'دخول';
  message('auth', '');
}
function openOrder(packageId) {
  const pkg = state.catalog?.packages?.find((item) => item.id === packageId); if (!pkg) return;
  if (!state.token) { globalMessage('يلزم تسجيل الدخول قبل إنشاء طلب.', 'error'); window.location.hash = 'account'; return; }
  state.package = pkg; const dialog = $('#order-dialog'), quantity = $('input[name="quantity"]', dialog); const limits = state.catalog?.limits;
  const min = Number.isSafeInteger(limits?.quantity_min) && limits.quantity_min > 0 ? limits.quantity_min : null;
  const max = Number.isSafeInteger(limits?.quantity_max) && limits.quantity_max > 0 && (min === null || limits.quantity_max >= min) ? limits.quantity_max : null;
  quantity.removeAttribute('min'); quantity.removeAttribute('max'); quantity.value = '';
  if (min !== null) { quantity.min = String(min); quantity.value = String(min); }
  if (max !== null) quantity.max = String(max);
  quantity.placeholder = 'أدخل الكمية';
  $('[data-order-title]').textContent = pkg.title; $('[data-order-price]').textContent = money(pkg.price_minor, pkg.currency);
  message('order', min === null && max === null ? 'حدود الكمية غير متاحة حاليًا؛ أدخل كمية صحيحة وسيتم التحقق منها من الخادم.' : ''); dialog.showModal();
}

async function loadPublic() {
  renderCatalog(); renderOffers(); renderAds(); renderPayments();
  if (!sameOriginWorker) { state.catalog = { items: [], packages: [], categories: [] }; state.offers = { items: [] }; state.ads = { items: [] }; state.payments = { wallets: [] }; renderCatalog(); renderOffers(); renderAds(); renderPayments(); globalMessage('يجب أن يكون الوركر على نفس أصل الموقع؛ لا يُسمح بنطاق فرعي منفصل في هذه النسخة.', 'error'); return; }
  const results = await Promise.allSettled([api('/api/catalog'), api('/api/offers'), api('/api/ads'), api('/api/payments/public')]);
  const [catalog, offers, ads, payments] = results;
  if (catalog.status === 'fulfilled') state.catalog = catalog.value; else state.catalog = { items: [], packages: [], categories: [] };
  if (offers.status === 'fulfilled') state.offers = offers.value; else state.offers = { items: [] };
  if (ads.status === 'fulfilled') state.ads = ads.value; else state.ads = { items: [] };
  if (payments.status === 'fulfilled') state.payments = payments.value; else state.payments = { wallets: [] };
  renderCatalog(); renderOffers(); renderAds(); renderPayments();
  if (results.some((result) => result.status === 'rejected')) globalMessage('تعذّر تحميل بعض البيانات الحية. تحقق من اتصال الخادم وحاول تحديث الصفحة يدويًا.', 'error');
}
function loadUserOrders() {
  if (!state.token) return Promise.resolve();
  if (ordersRequest) return ordersRequest;
  ordersRequest = (async () => { try { const data = await api('/api/orders', { token: state.token }); renderOrders(data.items || []); } catch (cause) { message('track', failure(cause), 'error'); } })().finally(() => { ordersRequest = null; });
  return ordersRequest;
}
async function authSubmit(form) {
  const data = new FormData(form), body = { email: String(data.get('email') || '').trim() };
  if (state.authMode === 'register') { body.name = String(data.get('name') || '').trim(); body.password = String(data.get('password') || ''); }
  if (state.authMode === 'login') body.password = String(data.get('password') || '');
  const path = state.authMode === 'register' ? '/api/auth/register' : state.authMode === 'forgot' ? '/api/auth/forgot-password' : '/api/auth/login';
  setBusy(form, true); message('auth', '');
  try { const result = await api(path, { method: 'POST', body }); if (state.authMode === 'login') { state.token = result.token; state.user = result.user; renderUser(); globalMessage('تم تسجيل الدخول.', 'success'); } else { const otp = $('[data-form="otp"]'); otp.elements.email.value = body.email; otp.elements.purpose.value = state.authMode === 'forgot' ? 'reset' : 'verify'; message('auth', state.authMode === 'register' ? 'تم إنشاء الحساب. أرسل رمز التحقق لتأكيد البريد.' : 'إذا كان البريد مسجلًا فسيصل إليه رمز الاستعادة.', 'success'); } }
  catch (cause) { message('auth', failure(cause), 'error'); }
  finally { setBusy(form, false); }
}
async function sendOtp() { const form = $('[data-form="otp"]'), data = new FormData(form); message('otp', ''); try { await api('/api/auth/otp/send', { method: 'POST', body: { email: String(data.get('email') || '').trim(), purpose: String(data.get('purpose') || 'verify') } }); message('otp', 'تم إرسال الرمز إذا كانت الخدمة مهيأة.', 'success'); } catch (cause) { message('otp', failure(cause), 'error'); } }
async function otpSubmit(form) { const data = new FormData(form), email = String(data.get('email') || '').trim(), purpose = String(data.get('purpose') || 'verify'), code = String(data.get('code') || ''); setBusy(form, true); try { const result = await api('/api/auth/otp/verify', { method: 'POST', body: { email, purpose, code } }); message('otp', 'تم التحقق بنجاح.', 'success'); if (purpose === 'reset') { state.resetToken = result.reset_token; state.resetEmail = email; $('[data-form="reset"]').hidden = false; } } catch (cause) { message('otp', failure(cause), 'error'); } finally { setBusy(form, false); } }
async function resetSubmit(form) { const data = new FormData(form); setBusy(form, true); try { await api('/api/auth/reset-password', { method: 'POST', body: { email: state.resetEmail, reset_token: state.resetToken, password: String(data.get('password') || '') } }); message('reset', 'تم تغيير كلمة المرور.', 'success'); state.resetToken = ''; $('[data-form="reset"]').hidden = true; } catch (cause) { message('reset', failure(cause), 'error'); } finally { setBusy(form, false); } }
async function orderSubmit(form) { if (!state.package || !state.token) return; const data = new FormData(form), body = { package_id: state.package.id, quantity: Number(data.get('quantity')), target: String(data.get('target') || '').trim(), notes: String(data.get('notes') || '').trim() }; if (!Number.isSafeInteger(body.quantity) || body.quantity <= 0) { message('order', 'الكمية يجب أن تكون رقمًا صحيحًا موجبًا.', 'error'); return; } if (!body.target) delete body.target; if (!body.notes) delete body.notes; setBusy(form, true); try { const result = await api('/api/orders', { method: 'POST', body, token: state.token }); $('#order-dialog').close(); $('[data-form="track"] input[name="order_id"]').value = result.order.id; if (state.route !== 'orders') { suppressOrdersRouteRefresh = true; window.location.hash = 'orders'; } renderOrderStatus(result.order); globalMessage(`تم إنشاء الطلب: ${result.order.id}`, 'success'); await loadUserOrders(); } catch (cause) { message('order', failure(cause), 'error'); } finally { setBusy(form, false); } }
async function trackSubmit(form) { const data = new FormData(form), id = String(data.get('order_id') || '').trim(); setBusy(form, true); message('track', ''); try { const result = await api(`/api/orders/${encodeURIComponent(id)}/status`); renderOrderStatus(result.order); } catch (cause) { renderOrderStatus(null); message('track', failure(cause), 'error'); } finally { setBusy(form, false); } }
async function depositSubmit(form) { if (!state.token) { message('deposit', 'يلزم تسجيل الدخول أولًا.', 'error'); return; } const data = new FormData(form), unit = minorUnit(state.payments?.currency), amount = Math.round(Number(data.get('amount')) * unit), body = { method: String(data.get('method') || ''), amount_minor: amount, reference: String(data.get('reference') || '').trim() }; if (!body.reference) delete body.reference; setBusy(form, true); try { const result = await api('/api/deposits', { method: 'POST', body, token: state.token }); message('deposit', `تم إرسال الإيداع للمراجعة: ${result.deposit.id}`, 'success'); } catch (cause) { message('deposit', failure(cause), 'error'); } finally { setBusy(form, false); } }
async function logout() { try { await api('/api/auth/logout', { method: 'POST', body: {}, token: state.token }); } catch (cause) { globalMessage(failure(cause), 'error'); return; } state.token = ''; state.user = null; renderUser(); globalMessage('تم تسجيل الخروج.', 'success'); }
async function exchangeGoogle() { const url = new URL(window.location.href), code = url.searchParams.get('auth_code'); if (!code) return; url.searchParams.delete('auth_code'); history.replaceState(null, '', url.toString()); try { const result = await api('/api/auth/google/exchange', { method: 'POST', body: { code } }); state.token = result.token; state.user = result.user; renderUser(); globalMessage('تم تسجيل الدخول عبر Google.', 'success'); } catch (cause) { globalMessage(failure(cause), 'error'); } }

function click(event) {
  const target = event.target.closest('[data-action]'); if (!target) return;
  const action = target.dataset.action;
  if (action === 'menu') { const open = $('#navigation').classList.toggle('open'); target.setAttribute('aria-expanded', String(open)); }
  if (action === 'category') { state.category = target.dataset.category || ''; renderCatalog(); }
  if (action === 'auth-mode') setAuthMode(target.dataset.mode);
  if (action === 'otp-send') sendOtp();
  if (action === 'order') openOrder(target.dataset.package);
  if (action === 'close-order') $('#order-dialog').close();
  if (action === 'google') { if (!sameOriginWorker) { globalMessage('يجب أن يكون الوركر على نفس أصل الموقع.', 'error'); return; } window.location.assign(workerUrl('/api/auth/google/start')); }
  if (action === 'logout') logout();
  if (action === 'copy') navigator.clipboard?.writeText(target.dataset.value).then(() => globalMessage('تم نسخ الرقم.', 'success')).catch(() => globalMessage('تعذّر النسخ تلقائيًا.', 'error'));
}
function submit(event) { const form = event.target.closest('[data-form]'); if (!form) return; event.preventDefault(); const type = form.dataset.form; if (type === 'auth') authSubmit(form); if (type === 'otp') otpSubmit(form); if (type === 'reset') resetSubmit(form); if (type === 'order') orderSubmit(form); if (type === 'track') trackSubmit(form); if (type === 'deposit') depositSubmit(form); }
function offline() { $('#offline').hidden = navigator.onLine; }

document.addEventListener('click', click);
document.addEventListener('submit', submit);
window.addEventListener('hashchange', route);
window.addEventListener('online', offline);
window.addEventListener('offline', offline);
route(); offline(); renderUser(); setAuthMode('login'); loadPublic(); exchangeGoogle();
if ('serviceWorker' in navigator) window.addEventListener('load', () => navigator.serviceWorker.register('/service-worker.js').catch(() => {}));
