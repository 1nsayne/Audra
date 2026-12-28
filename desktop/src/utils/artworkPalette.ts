export interface ExtractedPalette {
  accentHex: string;
  secondaryHex: string;
  deepBgHex: string;
  glowRgba: string;
}

const DEFAULT_PALETTE: ExtractedPalette = {
  accentHex: "#1ED760",
  secondaryHex: "#0EA5E9",
  deepBgHex: "#0B1612",
  glowRgba: "rgba(30, 215, 96, 0.24)",
};

const paletteCache = new Map<string, ExtractedPalette>();

function clamp(v: number, lo: number, hi: number): number {
  return Math.max(lo, Math.min(hi, v));
}

function rgbToHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const l = (max + min) / 2;
  if (max === min) return [0, 0, l];
  const d = max - min;
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
  let h = 0;
  if (max === rn) h = ((gn - bn) / d + (gn < bn ? 6 : 0)) / 6;
  else if (max === gn) h = ((bn - rn) / d + 2) / 6;
  else h = ((rn - gn) / d + 4) / 6;
  return [h * 360, s, l];
}

function hslToRgb(h: number, s: number, l: number): [number, number, number] {
  const hn = ((h % 360) + 360) % 360 / 360;
  if (s === 0) {
    const v = Math.round(l * 255);
    return [v, v, v];
  }
  const q = l < 0.5 ? l * (1 + s) : l + s - l * s;
  const p = 2 * l - q;
  const hue2rgb = (t: number) => {
    let tt = t;
    if (tt < 0) tt += 1;
    if (tt > 1) tt -= 1;
    if (tt < 1 / 6) return p + (q - p) * 6 * tt;
    if (tt < 1 / 2) return q;
    if (tt < 2 / 3) return p + (q - p) * (2 / 3 - tt) * 6;
    return p;
  };
  return [
    Math.round(hue2rgb(hn + 1 / 3) * 255),
    Math.round(hue2rgb(hn) * 255),
    Math.round(hue2rgb(hn - 1 / 3) * 255),
  ];
}

export function rgbToHex(r: number, g: number, b: number): string {
  const to2 = (n: number) => clamp(Math.round(n), 0, 255).toString(16).padStart(2, "0");
  return `#${to2(r)}${to2(g)}${to2(b)}`.toUpperCase();
}

export function hexToRgba(hex: string, alpha: number): string {
  const clean = hex.replace("#", "").trim();
  if (clean.length !== 6) return `rgba(30, 215, 96, ${alpha})`;
  const r = Number.parseInt(clean.slice(0, 2), 16);
  const g = Number.parseInt(clean.slice(2, 4), 16);
  const b = Number.parseInt(clean.slice(4, 6), 16);
  if ([r, g, b].some((n) => Number.isNaN(n))) return `rgba(30, 215, 96, ${alpha})`;
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

/** Ensures a color pops crisply as a primary accent on dark surfaces and readable UI buttons. */
function harmonizeAccent(h: number, s: number, l: number): [string, string] {
  const adjS = s < 0.14 ? 0.18 : clamp(s * 1.15, 0.52, 0.88);
  const adjL = clamp(l, 0.52, 0.66);
  const [r, g, b] = hslToRgb(h, adjS, adjL);
  const hex = rgbToHex(r, g, b);
  return [hex, `rgba(${r}, ${g}, ${b}, 0.25)`];
}

function loadCanvasImage(url: string): Promise<HTMLImageElement | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = "anonymous";
    const timer = window.setTimeout(() => resolve(null), 5000);
    img.onload = () => {
      window.clearTimeout(timer);
      resolve(img);
    };
    img.onerror = () => {
      window.clearTimeout(timer);
      resolve(null);
    };
    img.src = url;
  });
}

/**
 * Extracts a vibrant 3-tone studio palette (primary accent, secondary gradient companion, and deep tint)
 * from any local or remote album artwork via a lightweight 32x32 canvas hue-histogram.
 */
export async function extractArtworkPalette(
  artworkUrl: string | null | undefined,
  proxyBase: string
): Promise<ExtractedPalette> {
  if (!artworkUrl) return DEFAULT_PALETTE;
  const cached = paletteCache.get(artworkUrl);
  if (cached) return cached;

  const isLocalProxy = /^http:\/\/127\.0\.0\.1:\d+\//i.test(artworkUrl) || artworkUrl.startsWith("./");
  const fetchUrl =
    !isLocalProxy && proxyBase && /^https?:\/\//i.test(artworkUrl)
      ? `${proxyBase}/img-proxy?url=${encodeURIComponent(artworkUrl)}`
      : artworkUrl;

  let img = await loadCanvasImage(fetchUrl);
  if (!img && fetchUrl !== artworkUrl) {
    img = await loadCanvasImage(artworkUrl);
  }
  if (!img) return DEFAULT_PALETTE;

  try {
    const size = 32;
    const canvas = document.createElement("canvas");
    canvas.width = size;
    canvas.height = size;
    const ctx = canvas.getContext("2d", { willReadFrequently: true });
    if (!ctx) return DEFAULT_PALETTE;
    ctx.drawImage(img, 0, 0, size, size);
    const pixels = ctx.getImageData(0, 0, size, size).data;

    // 18 hue buckets (20 deg each) weighted by saturation & mid-luminance vibrancy
    const buckets = Array.from({ length: 18 }, () => ({
      weight: 0,
      rSum: 0,
      gSum: 0,
      bSum: 0,
    }));

    let avgR = 0;
    let avgG = 0;
    let avgB = 0;
    let avgCount = 0;

    for (let i = 0; i < pixels.length; i += 4) {
      const a = pixels[i + 3];
      if (a < 180) continue;
      const r = pixels[i];
      const g = pixels[i + 1];
      const b = pixels[i + 2];
      avgR += r;
      avgG += g;
      avgB += b;
      avgCount++;

      const [h, s, l] = rgbToHsl(r, g, b);
      if (l < 0.08 || l > 0.94) continue;
      // Favor rich saturated midtones over washed-out grays
      const lWeight = 1 - Math.abs(l - 0.52) * 1.4;
      const w = (0.15 + s * s * 4.5) * Math.max(0.15, lWeight);
      const bIdx = Math.floor(((h % 360) + 360) % 360 / 20) % 18;
      buckets[bIdx].weight += w;
      buckets[bIdx].rSum += r * w;
      buckets[bIdx].gSum += g * w;
      buckets[bIdx].bSum += b * w;
    }

    const ranked = buckets
      .map((b, idx) => ({ ...b, idx }))
      .filter((b) => b.weight > 0.01)
      .sort((a, b) => b.weight - a.weight);

    let primaryHsl: [number, number, number];
    let secondaryHsl: [number, number, number];

    if (ranked.length > 0) {
      const top = ranked[0];
      primaryHsl = rgbToHsl(top.rSum / top.weight, top.gSum / top.weight, top.bSum / top.weight);
      // Pick a visually distinct secondary hue bucket (>= 40 deg away) for rich 2-tone gradients
      const distinct = ranked.find((b) => {
        const diff = Math.abs(b.idx - top.idx);
        const circ = Math.min(diff, 18 - diff);
        return circ >= 2 && b.weight >= top.weight * 0.16;
      });
      if (distinct) {
        secondaryHsl = rgbToHsl(
          distinct.rSum / distinct.weight,
          distinct.gSum / distinct.weight,
          distinct.bSum / distinct.weight
        );
      } else {
        secondaryHsl = [(primaryHsl[0] + 42) % 360, clamp(primaryHsl[1] * 0.9, 0.35, 0.8), 0.45];
      }
    } else if (avgCount > 0) {
      primaryHsl = rgbToHsl(avgR / avgCount, avgG / avgCount, avgB / avgCount);
      secondaryHsl = [(primaryHsl[0] + 35) % 360, clamp(primaryHsl[1], 0.2, 0.7), 0.42];
    } else {
      return DEFAULT_PALETTE;
    }

    const [accentHex, glowRgba] = harmonizeAccent(primaryHsl[0], primaryHsl[1], primaryHsl[2]);
    const [secR, secG, secB] = hslToRgb(
      secondaryHsl[0],
      clamp(secondaryHsl[1] * 1.05, 0.35, 0.82),
      clamp(secondaryHsl[2], 0.36, 0.56)
    );
    const [bgR, bgG, bgB] = hslToRgb(
      primaryHsl[0],
      clamp(primaryHsl[1] * 0.65, 0.22, 0.58),
      0.11
    );

    const result: ExtractedPalette = {
      accentHex,
      secondaryHex: rgbToHex(secR, secG, secB),
      deepBgHex: rgbToHex(bgR, bgG, bgB),
      glowRgba,
    };
    if (paletteCache.size > 160) {
      const firstKey = paletteCache.keys().next().value;
      if (firstKey) paletteCache.delete(firstKey);
    }
    paletteCache.set(artworkUrl, result);
    return result;
  } catch {
    return DEFAULT_PALETTE;
  }
}
