import type { MetadataRoute } from "next";

/**
 * PWA manifest.
 *
 * The PNG icons in public/icons are generated from the brand mark by
 * `npm run make-icons` (scripts/make-icons.ts). Android's install prompt needs
 * real 192px/512px PNGs plus a maskable variant — an SVG-only manifest will not
 * reliably offer installation, which is what makes the web app installable on
 * a phone as a home-screen app.
 */
export default function manifest(): MetadataRoute.Manifest {
  return {
    id: "/",
    name: "SubTrack BH",
    short_name: "SubTrack",
    description:
      "Boarding-house internet subscription management: admin dashboard, subscriber portal, mobile money and card payments.",
    start_url: "/",
    scope: "/",
    display: "standalone",
    background_color: "#0f172a",
    theme_color: "#1457e1",
    orientation: "portrait",
    categories: ["business", "utilities"],
    icons: [
      { src: "/icons/icon-192.png", sizes: "192x192", type: "image/png", purpose: "any" },
      { src: "/icons/icon-512.png", sizes: "512x512", type: "image/png", purpose: "any" },
      {
        src: "/icons/icon-maskable-512.png",
        sizes: "512x512",
        type: "image/png",
        purpose: "maskable",
      },
    ],
    shortcuts: [
      {
        name: "My account",
        short_name: "Account",
        description: "View your subscription, invoices and payments",
        url: "/portal",
      },
      {
        name: "Pay now",
        short_name: "Pay",
        description: "Settle an outstanding invoice",
        url: "/portal/pay",
      },
      {
        name: "Business dashboard",
        short_name: "Admin",
        description: "Manage subscribers, invoices and payments",
        url: "/admin",
      },
    ],
  };
}