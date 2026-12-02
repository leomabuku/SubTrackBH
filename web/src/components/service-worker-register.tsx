"use client";

import { useEffect } from "react";

/**
 * Registers the offline/static-asset service worker.
 *
 * Only registered in a production build: caching during `next dev` would
 * serve stale chunks and make development confusing.
 */
export function ServiceWorkerRegister() {
  useEffect(() => {
    if (process.env.NODE_ENV !== "production") return;
    if (typeof navigator === "undefined" || !("serviceWorker" in navigator)) return;
    // Let the browser decide; a failed registration must never break the app.
    navigator.serviceWorker.register("/sw.js", { scope: "/" }).catch(() => {
      /* offline support is best-effort */
    });
  }, []);

  return null;
}