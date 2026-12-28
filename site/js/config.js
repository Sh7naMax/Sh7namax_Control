// Empty means same-origin Worker routing (/api/* and /health). A separate HTTPS origin
// also requires an explicit connect-src origin in the deployment CSP and SITE_ALLOWED_ORIGINS.
const meta = document.querySelector('meta[name="worker-url"]');
const configured = meta?.content?.trim() || '';
const origin = configured ? new URL(configured, window.location.href) : new URL(window.location.origin);
if (origin.protocol !== 'https:' && configured) throw new Error('Worker URL must use HTTPS');
if (origin.username || origin.password || origin.search || origin.hash) throw new Error('Invalid Worker URL');
export const WORKER_ORIGIN = origin.origin;
export function workerUrl(path) { return new URL(path, WORKER_ORIGIN).toString(); }
