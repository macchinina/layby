// Layby Web offline shell: the page itself opens without a connection; radio, TV and podcasts still need one.
// Network first, so a new version is used as soon as it is online. Only this site's own files are kept.
const CACHE = 'layby-web-1';
const SHELL = ['./', 'index.html', 'car.css', 'car.js', 'freetv.json', 'car.webmanifest', '../favicon.svg', '../icon-192.png', '../icon-512.png'];
self.addEventListener('install', e => { e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting())); });
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  e.respondWith(fetch(e.request).then(r => {
    if (r.ok && !u.pathname.includes('/cockpit/art/')) { const c = r.clone(); caches.open(CACHE).then(k => k.put(e.request, c)); }
    return r;
  }).catch(() => caches.match(e.request)));
});
