/* Service worker de Kai: cache del shell para que la app funcione offline. */

const CACHE_NAME = "kai-shell-v1";

// Inyectado en build por vite-plugin-pwa (estrategia injectManifest).
const PRECACHE_URLS = self.__WB_MANIFEST || [];

self.addEventListener("install", (event) => {
  const urls = PRECACHE_URLS.map((entry) => (typeof entry === "string" ? entry : entry.url));
  event.waitUntil(
    caches
      .open(CACHE_NAME)
      .then((cache) => cache.addAll(urls))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((key) => key !== CACHE_NAME).map((key) => caches.delete(key))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const { request } = event;
  if (request.method !== "GET") return;

  const url = new URL(request.url);
  const sameOrigin = url.origin === self.location.origin;

  // Navegaciones: red primero, si no hay red se sirve el shell cacheado.
  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put("/index.html", copy));
          return response;
        })
        .catch(async () => (await caches.match("/index.html")) || (await caches.match("/")))
    );
    return;
  }

  // Mismos origen: cache primero con revalidación en segundo plano.
  if (sameOrigin) {
    event.respondWith(
      caches.match(request).then((cached) => {
        const network = fetch(request)
          .then((response) => {
            if (response && response.status === 200) {
              const copy = response.clone();
              caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
            }
            return response;
          })
          .catch(() => cached);
        return cached || network;
      })
    );
    return;
  }

  // Recursos externos (fuentes de Google): cache primero, sin revalidar.
  event.respondWith(
    caches.match(request).then((cached) => cached || fetch(request))
  );
});
