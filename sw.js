// Órbita · service worker
// Guarda una copia de la app para que abra sin internet.
// Siempre intenta primero la versión nueva (así los cambios llegan solos).

const CACHE = 'orbita-v11';
const BASE = ['./', './index.html', './config.js', './manifest.json', './iconos/icono-192.png', './iconos/icono-512.png'];
const EXTERNOS = ['cdn.jsdelivr.net', 'fonts.googleapis.com', 'fonts.gstatic.com'];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(BASE)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', e => {
  e.waitUntil(
    caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET') return;
  if (url.origin !== location.origin && !EXTERNOS.includes(url.hostname)) return;
  e.respondWith(
    fetch(e.request)
      .then(r => {
        if (r.ok || r.type === 'opaque') { const copia = r.clone(); caches.open(CACHE).then(c => c.put(e.request, copia)); }
        return r;
      })
      .catch(() => caches.match(e.request).then(r => r || caches.match('./index.html')))
  );
});

/* ---------- notificaciones ---------- */
self.addEventListener('push', e => {
  let a = {}; try { a = e.data.json(); } catch {}
  e.waitUntil((async () => {
    await self.registration.showNotification(a.titulo || 'Órbita', {
      body: a.texto || '', tag: a.tag, renotify: !!a.tag, lang: 'es',
      icon: './iconos/icono-192.png', badge: './iconos/insignia-96.png'
    });
    if (a.tipo === 'notita') (await self.clients.matchAll({ type: 'window' })).forEach(c => c.postMessage('notita'));
  })());
});
self.addEventListener('notificationclick', e => {
  e.notification.close();
  e.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true })
    .then(cs => { const c = cs.find(x => x.url.startsWith(self.registration.scope)); return c ? c.focus() : self.clients.openWindow('./'); }));
});
