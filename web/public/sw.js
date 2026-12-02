/*
 * SubTrack BH service worker.
 *
 * Deliberately conservative. This is a billing application with authenticated
 * sessions, so the worker must never serve stale authenticated HTML.
 *
 *  - Static assets (JS/CSS/images/fonts/icons) are cache-first with a network
 *    refresh, which is what makes the installed app fast and usable on a weak
 *    mobile connection.
 *  - Page navigations are network-first. The cached offline page is served
 *    ONLY when the network is genuinely unavailable.
 *  - API routes and anything else are never intercepted, so payment and
 *    session responses are always live.
 */
const VERSION = "stb-v1";
const STATIC_CACHE = `${VERSION}-static`;
const FALLBACK_CACHE = `${VERSION}-fallback`;
const PRECACHE = ["/offline.html", "/icons/icon-192.png", "/icons/icon-512.png"];

const STATIC_PATHS = ["/_next/static/", "/icons/"];
const STATIC_EXT = /\.(?:png|svg|jpg|jpeg|webp|gif|ico|woff2?|ttf|otf|css|js)$/i;

self.addEventListener("install", (event) => {
  event.waitUntil(
    (async () => {
      const staticCache = await caches.open(STATIC_CACHE);
      await staticCache.addAll(PRECACHE.filter((p) => p !== "/offline.html"));
      // The offline page lives in its own cache so the fallback lookup below
      // never accidentally serves a stale build asset.
      const fallback = await caches.open(FALLBACK_CACHE);
      await fallback.add("/offline.html");
      await self.skipWaiting();
    })()
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    (async () => {
      const keys = await caches.keys();
      await Promise.all(
        keys.filter((k) => k !== STATIC_CACHE && k !== FALLBACK_CACHE).map((k) => caches.delete(k))
      );
      await self.clients.claim();
    })()
  );
});

async function cacheFirst(request) {
  const cache = await caches.open(STATIC_CACHE);
  const hit = await cache.match(request, { ignoreSearch: false });
  if (hit) {
    // Refresh in the background so the next load gets the new build.
    fetch(request)
      .then((res) => {
        if (res && res.ok) cache.put(request, res.clone());
      })
      .catch(() => {});
    return hit;
  }
  const res = await fetch(request);
  if (res && res.ok) cache.put(request, res.clone());
  return res;
}

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET") return;

  let url;
  try {
    url = new URL(request.url);
  } catch {
    return;
  }
  if (url.origin !== self.location.origin) return;

  const isStatic =
    STATIC_PATHS.some((p) => url.pathname.startsWith(p)) || STATIC_EXT.test(url.pathname);

  if (isStatic) {
    event.respondWith(cacheFirst(request).catch(() => Response.error()));
    return;
  }

  if (request.mode === "navigate") {
    event.respondWith(
      (async () => {
        try {
          return await fetch(request);
        } catch {
          const cache = await caches.open(FALLBACK_CACHE);
          const offline = await cache.match("/offline.html");
          if (offline) return offline;
          return new Response("Offline", { status: 503, headers: { "Content-Type": "text/plain" } });
        }
      })()
    );
  }
  // Everything else (API calls, authenticated pages while online) passes through.
});