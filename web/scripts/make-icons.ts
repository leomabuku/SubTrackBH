/**
 * Generates the PWA icon set from the brand mark in public/icon.svg.
 *
 * Android's install prompt wants real PNG icons (192px and 512px) plus a
 * maskable variant; the SVG alone is not enough for a reliable install.
 * Run with: npm run make-icons
 */
import { mkdirSync, writeFileSync } from "node:fs";
import path from "node:path";
import { Resvg } from "@resvg/resvg-js";

const OUT = path.join(process.cwd(), "public", "icons");
const BRAND = "#1457e1";
const BRAND_DARK = "#0f172a";

/** The brand artwork without its rounded background plate. */
const ART = `
  <path d="M48 128c0-26 22-48 48-48s48 22 48 48" fill="none" stroke="#ffffff" stroke-width="14" stroke-linecap="round"/>
  <path d="M68 128c0-15 13-28 28-28s28 13 28 28" fill="none" stroke="#8ecdff" stroke-width="12" stroke-linecap="round"/>
  <circle cx="96" cy="132" r="10" fill="#ffffff"/>
  <path d="M96 40v18M74 46l8 14M118 46l-8 14" stroke="#ffffff" stroke-width="10" stroke-linecap="round"/>
`;

/** Standard icon: rounded plate, artwork as authored. */
const ICON_SVG = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 192 192">
  <rect width="192" height="192" rx="40" fill="${BRAND}"/>
  ${ART}
</svg>`;

/**
 * Maskable icon: full-bleed background (no transparency, no rounded corners)
 * with the artwork scaled into the central 80% safe zone, so Android's circular
 * and squircle masks never clip the mark.
 */
const MASKABLE_SVG = (() => {
  const scale = 0.68;
  const inset = (192 - 192 * scale) / 2;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 192 192">
  <rect width="192" height="192" fill="${BRAND}"/>
  <g transform="translate(${inset.toFixed(2)} ${inset.toFixed(2)}) scale(${scale})">${ART}</g>
</svg>`;
})();

/** iOS home-screen icon: opaque, no transparency. */
const APPLE_SVG = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 180 180">
  <rect width="180" height="180" fill="${BRAND_DARK}"/>
  <g transform="translate(18 18) scale(0.75)">${ART}</g>
</svg>`;

function render(svg: string, size: number): Buffer {
  const resvg = new Resvg(svg, {
    fitTo: { mode: "width", value: size },
    background: "rgba(0,0,0,0)",
    font: { loadSystemFonts: false },
  });
  return Buffer.from(resvg.render().asPng());
}

mkdirSync(OUT, { recursive: true });

const targets: { file: string; svg: string; size: number }[] = [
  { file: "icon-192.png", svg: ICON_SVG, size: 192 },
  { file: "icon-512.png", svg: ICON_SVG, size: 512 },
  { file: "icon-maskable-512.png", svg: MASKABLE_SVG, size: 512 },
  { file: "apple-touch-icon.png", svg: APPLE_SVG, size: 180 },
];

for (const t of targets) {
  const png = render(t.svg, t.size);
  writeFileSync(path.join(OUT, t.file), png);
  console.log(`wrote public/icons/${t.file} (${t.size}px, ${png.length} bytes)`);
}

writeFileSync(path.join(OUT, "icon.svg"), ICON_SVG);
console.log("wrote public/icons/icon.svg");