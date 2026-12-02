import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "SubTrack BH",
    short_name: "SubTrack",
    description:
      "Boarding-house internet subscription management: admin dashboard, subscriber portal, mobile money and card payments.",
    start_url: "/",
    display: "standalone",
    background_color: "#0f172a",
    theme_color: "#1457e1",
    orientation: "portrait",
    icons: [
      {
        src: "/icon.svg",
        sizes: "any",
        type: "image/svg+xml",
        purpose: "any",
      },
    ],
  };
}