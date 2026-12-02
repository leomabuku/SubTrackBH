import type { Metadata, Viewport } from "next";
import { Analytics } from "@vercel/analytics/next";
import { ServiceWorkerRegister } from "@/components/service-worker-register";
import "./globals.css";

export const metadata: Metadata = {
  title: {
    default: "SubTrack BH",
    template: "%s · SubTrack BH",
  },
  description:
    "SubTrack BH — boarding-house internet subscription management with mobile money and card payments (MTN MoMo, Airtel Money, Zamtel, cards).",
  applicationName: "SubTrack BH",
  manifest: "/manifest.webmanifest",
  icons: {
    icon: [
      { url: "/icons/icon-192.png", sizes: "192x192", type: "image/png" },
      { url: "/icons/icon-512.png", sizes: "512x512", type: "image/png" },
    ],
    apple: [{ url: "/icons/apple-touch-icon.png", sizes: "180x180", type: "image/png" }],
  },
  appleWebApp: {
    capable: true,
    title: "SubTrack",
    statusBarStyle: "default",
  },
};

export const viewport: Viewport = {
  themeColor: "#1457e1",
  width: "device-width",
  initialScale: 1,
};

export default function RootLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en">
      <body>
        {children}
        <Analytics />
        <ServiceWorkerRegister />
      </body>
    </html>
  );
}