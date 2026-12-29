// CART3R AI — Progressive Web App Service Worker
// Version: 2.0.0 for GitHub Pages (/Ai-app/)
const CACHE_NAME = 'cart3r-ai-ghpages-v2';

const STATIC_ASSETS = [
  '/Ai-app/',
  '/Ai-app/index.html',
  '/Ai-app/manifest.json',
  '/Ai-app/icons/icon-192.png',
  '/Ai-app/icons/icon-512.png',
  '/Ai-app/icons/icon-maskable-512.png',
  '/Ai-app/icons/screenshot-mobile.png'
];

// Install: pre-cache static application shell
self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => {
      return cache.addAll(STATIC_ASSETS).catch((err) => {
        console.warn('[CART3R SW] Pre-cache non-fatal warning:', err);
      });
    }).then(() => self.skipWaiting())
  );
});

// Activate: clean up obsolete cache versions and take immediate control
self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) => {
      return Promise.all(
        keys.map((key) => {
          if (key !== CACHE_NAME) {
            return caches.delete(key);
          }
        })
      );
    }).then(() => self.clients.claim())
  );
});

// Fetch: Strategy routing
// - Live market APIs (Binance, Bybit, MEXC): Network-first with no cache stale overrides
// - Static assets (icons, images, fonts): Cache-first with network fallback
// - Navigation requests: Network-first with offline shell fallback
self.addEventListener('fetch', (event) => {
  const { request } = event;
  const url = new URL(request.url);

  // Skip non-GET requests
  if (request.method !== 'GET') {
    return;
  }

  // Market APIs: Always network-first to ensure live prices are never stale
  if (
    url.hostname.includes('binance.com') ||
    url.hostname.includes('bybit.com') ||
    url.hostname.includes('mexc.com') ||
    url.pathname.includes('/api/')
  ) {
    event.respondWith(
      fetch(request).catch(() => {
        return new Response(
          JSON.stringify({ error: 'Network offline. Live market data paused.' }),
          { headers: { 'Content-Type': 'application/json' } }
        );
      })
    );
    return;
  }

  // Static assets (images, icons): Cache-first
  if (
    request.destination === 'image' ||
    url.pathname.includes('/icons/') ||
    url.pathname.endsWith('.png') ||
    url.pathname.endsWith('.jpg') ||
    url.pathname.endsWith('.svg')
  ) {
    event.respondWith(
      caches.match(request).then((cached) => {
        if (cached) return cached;
        return fetch(request).then((response) => {
          if (response && response.status === 200) {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
          }
          return response;
        });
      })
    );
    return;
  }

  // Navigation requests: Network-first with cached shell fallback
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request).catch(() => {
        return caches.match('/Ai-app/') || caches.match('/Ai-app/index.html') || caches.match('/index.html');
      })
    );
    return;
  }

  // Default: Stale-while-revalidate for application assets
  event.respondWith(
    caches.match(request).then((cached) => {
      const fetchPromise = fetch(request).then((networkResponse) => {
        if (networkResponse && networkResponse.status === 200) {
          const clone = networkResponse.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(request, clone));
        }
        return networkResponse;
      }).catch(() => cached);
      return cached || fetchPromise;
    })
  );
});
