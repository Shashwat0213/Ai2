const CACHE = "nexus-shell-v10";
const SHELL = [
  "./",
  "./index.html",
  "./style.css?v=8",
  "./app.js?v=8",
  "./manifest.webmanifest",
  "./1797474570099.png",
  "./og-image-v2.png"
];

self.addEventListener("install", event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL)));
  self.skipWaiting();
});

self.addEventListener("activate", event => {
  event.waitUntil(
    caches.keys().then(keys =>
      Promise.all(keys.filter(key => key.startsWith("nexus-shell-") && key !== CACHE).map(key => caches.delete(key)))
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", event => {
  const req = event.request;
  const url = new URL(req.url);
  if (req.method !== "GET" || url.origin !== self.location.origin || url.pathname.includes("/api/")) return;

  const networkFirst = req.mode === "navigate" || /\\.(html|js|css)$/.test(url.pathname);
  if (networkFirst) {
    event.respondWith(
      fetch(req).then(response => {
        if (response.ok) caches.open(CACHE).then(cache => cache.put(req, response.clone()));
        return response;
      }).catch(() => caches.match(req).then(cached => cached || caches.match("./index.html")))
    );
  } else {
    event.respondWith(
      caches.match(req).then(cached => cached || fetch(req).then(response => {
        if (response.ok) caches.open(CACHE).then(cache => cache.put(req, response.clone()));
        return response;
      }))
    );
  }
});

self.addEventListener("notificationclick", event => {
  event.notification.close();
  event.waitUntil(self.clients.matchAll({ type: "window", includeUncontrolled: true }).then(list => {
    for (const client of list) {
      if ("focus" in client) return client.focus();
    }
    if (self.clients.openWindow) return self.clients.openWindow("./");
  }));
});
