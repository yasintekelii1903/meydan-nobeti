// Meydan Nöbeti: çevrimdışı çalışma. Oyun sayfası önce internetten alınır, internet yoksa kayıtlı sürüm açılır.
const CACHE = 'meydan-v6';
const FILES = ['./', 'index.html', 'three.min.js', 'icon-192.png', 'icon-512.png'];
self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' })))).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(k => Promise.all(k.filter(n => n.startsWith('meydan-') && n !== CACHE).map(n => caches.delete(n)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const r = e.request; if (r.method !== 'GET' || r.url.includes('manifest.json')) return; // manifest hep internetten gelsin
  const save = q => { if (q && (q.ok || q.type === 'opaque')) { const k = q.clone(); e.waitUntil(caches.open(CACHE).then(c => c.put(r, k))); } return q; };
  if (r.mode === 'navigate') { // internet 4 saniyede cevap vermezse kayıtlı sürümle aç
    const old = () => caches.match('index.html').then(m => m || caches.match('./')), net = fetch(r.url, { cache: 'no-cache', credentials: 'same-origin' }).then(save);
    e.respondWith(Promise.race([net, new Promise((_, no) => setTimeout(no, 4000))]).catch(() => old().then(m => m || net)));
  }
  else e.respondWith(caches.match(r).then(m => m || fetch(r).then(save)));
});
