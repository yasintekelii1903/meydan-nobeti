// Meydan Nöbeti: çevrimdışı çalışma. Oyun sayfası önce internetten alınır, internet yoksa kayıtlı sürüm açılır.
const CACHE = 'meydan-v1';
const FILES = ['./', 'index.html', 'three.min.js', 'manifest.json', 'icon-192.png', 'icon-512.png'];
self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(k => Promise.all(k.filter(n => n.startsWith('meydan-') && n !== CACHE).map(n => caches.delete(n)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const r = e.request; if (r.method !== 'GET') return;
  const save = q => { if (q && (q.ok || q.type === 'opaque')) { const k = q.clone(); e.waitUntil(caches.open(CACHE).then(c => c.put(r, k))); } return q; };
  if (r.mode === 'navigate') e.respondWith(fetch(r, { cache: 'no-cache' }).then(save).catch(() => caches.match(r, { ignoreSearch: true }).then(m => m || caches.match('index.html'))));
  else e.respondWith(caches.match(r).then(m => m || fetch(r).then(save)));
});
