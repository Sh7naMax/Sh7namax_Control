const VERSION = 'sh7namax-static-v1';
const STATIC = new Set(['/', '/index.html', '/privacy.html', '/terms.html', '/css/styles.css', '/js/config.js', '/js/api.js', '/js/app.js', '/assets/logo.svg', '/assets/icon-192.png', '/assets/icon-512.png', '/assets/icon-maskable.svg', '/manifest.webmanifest']);
const API = (path) => path === '/health' || path.startsWith('/api/') || path.startsWith('/bff/') || path.startsWith('/internal/');

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(VERSION).then((cache) => cache.addAll([...STATIC])).then(() => self.skipWaiting()));
});
self.addEventListener('activate', (event) => {
  event.waitUntil(caches.keys().then((keys) => Promise.all(keys.filter((key) => key.startsWith('sh7namax-static-') && key !== VERSION).map((key) => caches.delete(key)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', (event) => {
  const request = event.request, url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin || API(url.pathname) || request.headers.has('Authorization') || request.headers.has('X-Request-ID')) return;
  if (!STATIC.has(url.pathname) && request.mode !== 'navigate') return;
  event.respondWith((async () => {
    const cache = await caches.open(VERSION);
    if (request.mode === 'navigate') {
      try { const network = await fetch(request); if (network.ok) return network; } catch {}
      return (await cache.match(url.pathname)) || (await cache.match('/index.html')) || Response.error();
    }
    const saved = await cache.match(url.pathname);
    if (saved) return saved;
    const network = await fetch(request);
    if (network.ok && STATIC.has(url.pathname)) await cache.put(url.pathname, network.clone());
    return network;
  })());
});
