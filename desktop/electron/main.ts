import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import https from "node:https";
import path from "node:path";
import { app, BrowserWindow, dialog, globalShortcut, ipcMain, nativeTheme, session, shell } from "electron";

// Allow seamless remote Audra Connect handoff (Phone -> PC) without Chromium blocking audio.play()
app.commandLine.appendSwitch("autoplay-policy", "no-user-gesture-required");
import { AudraAuthStore } from "./authStore";
import { AudraSupabaseCloud } from "./supabaseCloud";
import {
  detectImageMime,
  extractEmbeddedArtwork,
  findSidecarOrFolderArtwork,
  scanLocalAudioFolder,
  type ExtractedArtwork,
  type LocalScanOptions,
} from "./localMusic";
import {
  authenticateJellyfin,
  buildRadioParadiseFlacTrack,
  findJellyfinMatch,
  findSubsonicMatch,
  PcLosslessLanServer,
  searchInternetArchiveFlac,
  searchJellyfinLossless,
  searchSubsonicLossless,
  signInTidalOAuthLoopback,
  testSubsonicConnection,
  type JellyfinConfig,
  type SubsonicConfig,
} from "./lossless";
import {
  fetchSpotifyAccessToken,
  fetchSpotifyPlaylistTracks,
  fetchSpotifyProfile,
  fetchSpotifyUserPlaylists,
  importSpotifyLink,
} from "./spotify";
import {
  clearStreamCache,
  fetchArtistSpotlight,
  fetchCollectionTracks,
  fetchNewReleases,
  fetchPersonalizedYouTubeData,
  fetchSongRadio,
  fetchTopCharts,
  fetchYouTubeAccountProfile,
  findVerifiedYouTubeTrackMatch,
  isValidYouTubeAuthCookie,
  resolveAudioStream,
  searchYouTubeMusic,
  setYouTubeAuthCookie,
  VISIONOS_UA,
  type DesktopPersonalizedHome,
  type DesktopReleaseCard,
  type DesktopTrack,
} from "./ytmusic";
import {
  enrichArtistSpotlight,
  fetchCoverArtArchiveUrl,
  fetchDeezerAlbumTracks,
  fetchDeezerArtistEnrichment,
  fetchDeezerDiscovery,
  fetchDeezerGenreTracks,
  fetchDeezerTrackCover,
  fetchLastFmSimilarTracks,
  fetchMultiSourceLyrics,
} from "./metadataHub";
import { DesktopAppUpdater } from "./appUpdater";

// Cache for taste-seeded Local PC Profile mixes so clicking any card loads instantaneously
const localProfileMixCache = new Map<string, DesktopTrack[]>();

// Bounded LRU Disk Song Cache (respects Settings -> Storage -> Song cache limit)
let songCacheLimitMb = 512;
function getSongCacheDir(): string {
  const dir = path.join(app.getPath("userData"), "audra-song-cache");
  if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
  return dir;
}
function getDownloadsRootDir(): string {
  const dir = path.join(app.getPath("music"), "Audra");
  if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
  return dir;
}
function getLocalArtCacheDir(): string {
  const dir = path.join(app.getPath("userData"), "audra-local-art-cache");
  if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
  return dir;
}
function getDownloadCoversDir(): string {
  const dir = path.join(app.getPath("userData"), "audra-download-covers");
  if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
  return dir;
}

const localArtMissCache = new Set<string>();
const inFlightLocalArt = new Map<string, Promise<ExtractedArtwork | null>>();
const GENERIC_ART_ARTISTS = new Set([
  "",
  "local artist",
  "unknown artist",
  "unknown",
  "local library",
  "audra",
  "downloads",
  "download",
  "music",
  "songs",
  "singles",
]);

function hashKey(input: string): string {
  return crypto.createHash("sha1").update(input).digest("hex");
}

function readCachedArtwork(dir: string, key: string): ExtractedArtwork | null {
  try {
    const binPath = path.join(dir, `${key}.bin`);
    const mimePath = path.join(dir, `${key}.mime`);
    if (!fs.existsSync(binPath)) return null;
    const data = fs.readFileSync(binPath);
    if (data.length < 32) return null;
    const mime =
      (fs.existsSync(mimePath) ? fs.readFileSync(mimePath, "utf8").trim() : "") ||
      detectImageMime(data) ||
      "image/jpeg";
    return { data, mime };
  } catch {
    return null;
  }
}

function writeCachedArtwork(dir: string, key: string, art: ExtractedArtwork): void {
  try {
    fs.writeFileSync(path.join(dir, `${key}.bin`), art.data);
    fs.writeFileSync(path.join(dir, `${key}.mime`), art.mime, "utf8");
  } catch {
    // ignore disk cache write errors
  }
}

async function fetchImageBuffer(url: string, timeoutMs = 5000): Promise<ExtractedArtwork | null> {
  if (!url || !/^https?:\/\//i.test(url)) return null;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, {
      signal: controller.signal,
      headers: { "User-Agent": "AudraDesktop/1.3" },
    });
    if (!res.ok) return null;
    const buf = Buffer.from(await res.arrayBuffer());
    if (buf.length < 64 || buf.length > 10 * 1024 * 1024) return null;
    const mime = detectImageMime(buf);
    if (!mime) return null;
    return { data: buf, mime };
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

function normalizeArtToken(raw: string): string {
  return String(raw || "")
    .toLowerCase()
    .replace(/\([^)]*\)|\[[^\]]*\]/g, " ")
    .replace(/[^a-z0-9\s]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function isStrictTrackMatch(
  wantTitle: string,
  wantArtist: string,
  gotTitle: string,
  gotArtist: string
): boolean {
  const wt = normalizeArtToken(wantTitle);
  const wa = normalizeArtToken(wantArtist);
  const gt = normalizeArtToken(gotTitle);
  const ga = normalizeArtToken(gotArtist);
  if (wt.length < 2 || gt.length < 2 || wa.length < 2 || ga.length < 2) return false;
  const titleOk = gt === wt || gt.includes(wt) || wt.includes(gt);
  const artistOk = ga === wa || ga.includes(wa) || wa.includes(ga);
  return titleOk && artistOk;
}

async function lookupOnlineCoverArtwork(title: string, artist: string): Promise<ExtractedArtwork | null> {
  const cleanTitle = normalizeArtToken(title);
  const cleanArtist = normalizeArtToken(artist);
  if (cleanTitle.length < 2 || cleanArtist.length < 2) return null;
  if (GENERIC_ART_ARTISTS.has(cleanArtist)) return null;
  const query = `${cleanArtist} ${cleanTitle}`;

  // 1) Try Deezer high-res album art (fast, zero-key, accurate)
  try {
    const dzUrl = await fetchDeezerTrackCover(title, artist);
    if (dzUrl) {
      const img = await fetchImageBuffer(dzUrl, 4500);
      if (img) return img;
    }
  } catch {
    // ignore
  }

  // 2) Try MusicBrainz + Cover Art Archive (front-500 release cover)
  try {
    const caaUrl = await fetchCoverArtArchiveUrl(title, artist);
    if (caaUrl) {
      const img = await fetchImageBuffer(caaUrl, 4500);
      if (img) return img;
    }
  } catch {
    // ignore
  }

  // 3) Try iTunes Search API for crisp square 600x600 album art (strict title+artist match only)
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 4500);
    try {
      const res = await fetch(
        `https://itunes.apple.com/search?term=${encodeURIComponent(query)}&media=music&entity=song&limit=5`,
        { signal: controller.signal }
      );
      if (res.ok) {
        const json: any = await res.json();
        const items: any[] = json?.results || [];
        const best = items.find(
          (it) =>
            Boolean(it?.artworkUrl100) &&
            isStrictTrackMatch(title, artist, String(it?.trackName || ""), String(it?.artistName || ""))
        );
        if (best?.artworkUrl100) {
          const hiResUrl = String(best.artworkUrl100).replace(/100x100bb/i, "600x600bb");
          const img = await fetchImageBuffer(hiResUrl, 5000);
          if (img) return img;
        }
      }
    } finally {
      clearTimeout(timer);
    }
  } catch {
    // ignore and fall through
  }

  // 2) Fallback: YouTube Music track artwork lookup (strict title+artist match only)
  try {
    const ytFound = await searchYouTubeMusic(query, "PH", 4, true);
    const matched = ytFound.find(
      (t) => Boolean(t.artworkUrl) && isStrictTrackMatch(title, artist, t.title, t.artist)
    );
    if (matched?.artworkUrl) {
      const img = await fetchImageBuffer(matched.artworkUrl, 5000);
      if (img) return img;
    }
  } catch {
    // ignore
  }

  return null;
}

async function resolveLocalTrackArtwork(
  filePath: string,
  title: string,
  artist: string
): Promise<ExtractedArtwork | null> {
  if (!filePath || !fs.existsSync(filePath)) return null;
  let stat: fs.Stats;
  try {
    stat = fs.statSync(filePath);
    if (!stat.isFile()) return null;
  } catch {
    return null;
  }

  const cacheKey = hashKey(`${filePath.toLowerCase()}|${stat.size}|${Math.round(stat.mtimeMs)}`);
  if (localArtMissCache.has(cacheKey)) return null;

  const existingPromise = inFlightLocalArt.get(cacheKey);
  if (existingPromise) return existingPromise;

  const task = (async (): Promise<ExtractedArtwork | null> => {
    const cacheDir = getLocalArtCacheDir();

    // 1) Disk cache hit (0ms)
    const cached = readCachedArtwork(cacheDir, cacheKey);
    if (cached) return cached;

    // 2) Authentic embedded artwork inside the audio file (MP3 ID3v2, FLAC, M4A/MP4, OGG/Opus, WAV)
    const embedded = extractEmbeddedArtwork(filePath);
    if (embedded) {
      writeCachedArtwork(cacheDir, cacheKey, embedded);
      return embedded;
    }

    // 3) Saved cover from Audra Desktop downloads (offline-ready!)
    const dlCover = readCachedArtwork(getDownloadCoversDir(), hashKey(filePath.toLowerCase()));
    if (dlCover) return dlCover;

    // 4) Sidecar `<track>.jpg/png/webp` or album folder `cover.jpg` / `folder.jpg`
    const sidecar = findSidecarOrFolderArtwork(filePath);
    if (sidecar) {
      writeCachedArtwork(cacheDir, cacheKey, sidecar);
      return sidecar;
    }

    // 5) Optional cached online cover art fallback for untagged local/downloaded tracks
    const normTitle = title.trim();
    const normArtist = artist.trim();
    if (normTitle.length >= 2) {
      const qKey = `q_${hashKey(`${normArtist.toLowerCase()}|${normTitle.toLowerCase()}`)}`;
      const qCached = readCachedArtwork(cacheDir, qKey);
      if (qCached) {
        writeCachedArtwork(cacheDir, cacheKey, qCached);
        return qCached;
      }
      const online = await lookupOnlineCoverArtwork(normTitle, normArtist);
      if (online) {
        writeCachedArtwork(cacheDir, qKey, online);
        writeCachedArtwork(cacheDir, cacheKey, online);
        return online;
      }
    }

    localArtMissCache.add(cacheKey);
    return null;
  })();

  inFlightLocalArt.set(cacheKey, task);
  try {
    return await task;
  } finally {
    inFlightLocalArt.delete(cacheKey);
  }
}
function sanitizeFilePart(raw: string, fallback: string): string {
  const cleaned = String(raw || "")
    .replace(/[<>:"/\\|?*\x00-\x1F]/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 72);
  return cleaned || fallback;
}
function evictSongCacheLru(): void {
  try {
    const dir = getSongCacheDir();
    const maxBytes = Math.max(32, songCacheLimitMb) * 1024 * 1024;
    const files = fs
      .readdirSync(dir)
      .filter((f) => /\.(webm|m4a|mp3|opus)$/i.test(f))
      .map((f) => {
        const full = path.join(dir, f);
        const st = fs.statSync(full);
        return { full, name: f, size: st.size, mtimeMs: st.mtimeMs };
      })
      .sort((a, b) => a.mtimeMs - b.mtimeMs);
    let total = files.reduce((s, f) => s + f.size, 0);
    for (const f of files) {
      if (total <= maxBytes) break;
      try {
        fs.unlinkSync(f.full);
        const metaPath = f.full.replace(/\.[^.]+$/, ".json");
        if (fs.existsSync(metaPath)) fs.unlinkSync(metaPath);
        total -= f.size;
      } catch {
        // ignore
      }
    }
  } catch {
    // ignore
  }
}
function findCachedAudioFile(videoId: string): { filePath: string; mime: string } | null {
  try {
    const dir = getSongCacheDir();
    for (const ext of ["webm", "m4a", "mp3", "opus"]) {
      const p = path.join(dir, `${videoId}.${ext}`);
      if (fs.existsSync(p) && fs.statSync(p).size >= 16384) {
        const now = new Date();
        try {
          fs.utimesSync(p, now, now);
        } catch {
          // ignore
        }
        const mime = ext === "webm" || ext === "opus" ? "audio/webm" : ext === "m4a" ? "audio/mp4" : "audio/mpeg";
        return { filePath: p, mime };
      }
    }
  } catch {
    // ignore
  }
  return null;
}

async function buildLocalProfilePersonalizedHome(
  profileName: string,
  favoriteArtists: string[]
): Promise<DesktopPersonalizedHome> {
  localProfileMixCache.clear();
  const artists = favoriteArtists.map((a) => a.trim()).filter(Boolean).slice(0, 6);
  if (artists.length === 0) {
    return { quickPicks: [], mixes: [], playlists: [], likedSongs: [] };
  }

  // Search top songs for each chosen artist in parallel
  const artistBuckets = await Promise.all(
    artists.map(async (artist) => {
      const found = await searchYouTubeMusic(artist, "PH", 8);
      const seed = found.find((t) => t.youtubeVideoId) || null;
      const radio = seed?.youtubeVideoId ? await fetchSongRadio(seed.youtubeVideoId) : [];
      const seen = new Set<string>();
      const merged: DesktopTrack[] = [];
      for (const t of [...found.slice(0, 4), ...radio]) {
        const k = t.youtubeVideoId || t.id;
        if (!k || seen.has(k)) continue;
        seen.add(k);
        merged.push(t);
      }
      return { artist, seed, tracks: merged.slice(0, 24) };
    })
  );

  // Interleave into personalized Quick Picks unique to this profile's taste
  const quickPicks: DesktopTrack[] = [];
  const seenQp = new Set<string>();
  for (let i = 0; i < 6; i++) {
    for (const b of artistBuckets) {
      const t = b.tracks[i];
      if (!t) continue;
      const k = t.youtubeVideoId || t.id;
      if (seenQp.has(k)) continue;
      seenQp.add(k);
      quickPicks.push(t);
    }
  }

  const mixes: DesktopReleaseCard[] = [];
  const firstName = profileName.split(/\s+/)[0] || profileName;

  // 1) Supermix combining all chosen favorite artists
  if (quickPicks.length >= 3) {
    const bid = "lmix:supermix";
    localProfileMixCache.set(bid, quickPicks.slice(0, 30));
    mixes.push({
      id: "lmix_supermix",
      title: `${firstName}'s Supermix`,
      subtitle: `${artists.slice(0, 3).join(", ")} & more`,
      artworkUrl: quickPicks[0]?.artworkUrl || null,
      browseId: bid,
    });
  }

  // 2) Individual Daily Mixes for each favorite artist
  artistBuckets.forEach((b, idx) => {
    if (b.tracks.length < 3) return;
    const bid = `lmix:daily_${idx + 1}`;
    localProfileMixCache.set(bid, b.tracks);
    const subArtists = [...new Set(b.tracks.map((t) => t.artist))].slice(0, 3).join(", ");
    mixes.push({
      id: `lmix_daily_${idx + 1}`,
      title: `Daily Mix 0${idx + 1}`,
      subtitle: subArtists || `${b.artist} & similar`,
      artworkUrl: b.seed?.artworkUrl || b.tracks[0]?.artworkUrl || null,
      browseId: bid,
    });
  });

  return {
    quickPicks: quickPicks.slice(0, 24),
    mixes,
    playlists: [],
    likedSongs: [],
  };
}

let mainWindow: BrowserWindow | null = null;
let cloudClient: AudraSupabaseCloud | null = null;
let authStore: AudraAuthStore | null = null;
let appUpdater: DesktopAppUpdater | null = null;
const pcLosslessServer = new PcLosslessLanServer();
let cachedSpotifyToken: { token: string; fetchedAt: number } | null = null;
let proxyServer: http.Server | null = null;
let proxyPort = 0;

function getFullAccountsState() {
  const base = authStore?.getPublicState() || {
    youtube: null,
    spotify: null,
    localProfiles: [],
    activeLocalProfile: null,
  };
  return {
    audra: cloudClient?.getAccount() || null,
    ...base,
  };
}

function mimeForExt(filePath: string): string {
  const ext = path.extname(filePath).toLowerCase();
  switch (ext) {
    case ".flac":
      return "audio/flac";
    case ".wav":
      return "audio/wav";
    case ".mp3":
      return "audio/mpeg";
    case ".m4a":
    case ".aac":
      return "audio/mp4";
    case ".opus":
    case ".ogg":
      return "audio/ogg";
    case ".webm":
      return "audio/webm";
    default:
      return "application/octet-stream";
  }
}

/**
 * Localhost-only HTTP audio proxy so both YouTube Music streams and local FLAC/WAV/MP3 files
 * stream with full HTTP 206 Range seeking AND `Access-Control-Allow-Origin: *` for clean
 * untainted Web Audio 512-pt FFT visualization & 10-band Biquad EQ.
 */
function startAudioProxy(): Promise<number> {
  return new Promise((resolve) => {
    const server = http.createServer(async (req, res) => {
      res.setHeader("Access-Control-Allow-Origin", "*");
      res.setHeader("Access-Control-Allow-Headers", "Range, Content-Type");
      res.setHeader("Access-Control-Expose-Headers", "Content-Length, Content-Range, Accept-Ranges");

      if (req.method === "OPTIONS") {
        res.writeHead(204);
        res.end();
        return;
      }

      res.on("error", () => {
        // Ignore client-aborted socket errors during audio seeks / track skips
      });

      const pipeFileSafe = (
        filePath: string,
        opts?: { start?: number; end?: number }
      ) => {
        const rs = opts ? fs.createReadStream(filePath, opts) : fs.createReadStream(filePath);
        const cleanup = () => {
          if (!rs.destroyed) rs.destroy();
        };
        rs.on("error", () => {
          if (!res.headersSent) res.writeHead(500);
          if (!res.writableEnded) res.end();
        });
        req.on("close", cleanup);
        res.on("close", cleanup);
        rs.pipe(res);
      };

      const urlObj = new URL(req.url || "/", "http://127.0.0.1");

      // 1) Local audio file endpoint (supports instant 206 seeking)
      if (urlObj.pathname === "/local") {
        const filePath = urlObj.searchParams.get("path") || "";
        if (!filePath || !fs.existsSync(filePath)) {
          res.writeHead(404);
          res.end("Not found");
          return;
        }
        const stat = fs.statSync(filePath);
        const total = stat.size;
        const mime = mimeForExt(filePath);
        const range = req.headers.range;
        if (range) {
          const match = /bytes=(\d*)-(\d*)/.exec(range);
          const start = match && match[1] ? Number.parseInt(match[1], 10) : 0;
          const end = match && match[2] ? Math.min(Number.parseInt(match[2], 10), total - 1) : total - 1;
          res.writeHead(206, {
            "Content-Range": `bytes ${start}-${end}/${total}`,
            "Accept-Ranges": "bytes",
            "Content-Length": end - start + 1,
            "Content-Type": mime,
          });
          pipeFileSafe(filePath, { start, end });
        } else {
          res.writeHead(200, {
            "Content-Length": total,
            "Accept-Ranges": "bytes",
            "Content-Type": mime,
          });
          pipeFileSafe(filePath);
        }
        return;
      }

      // 1b) Local embedded / sidecar / cached album artwork endpoint
      if (urlObj.pathname === "/local-art") {
        const filePath = urlObj.searchParams.get("path") || "";
        const title = urlObj.searchParams.get("title") || "";
        const artist = urlObj.searchParams.get("artist") || "";
        if (!filePath) {
          res.writeHead(400);
          res.end("Missing path");
          return;
        }
        try {
          const art = await resolveLocalTrackArtwork(filePath, title, artist);
          if (!art) {
            res.writeHead(404);
            res.end("No artwork");
            return;
          }
          res.writeHead(200, {
            "Content-Type": art.mime,
            "Content-Length": art.data.length,
            "Cache-Control": "public, max-age=86400",
          });
          res.end(art.data);
        } catch {
          if (!res.headersSent) res.writeHead(404);
          if (!res.writableEnded) res.end();
        }
        return;
      }

      // 1c) CORS-safe image proxy so Dynamic Accent canvas extraction works on any remote album cover
      if (urlObj.pathname === "/img-proxy") {
        const rawUrl = urlObj.searchParams.get("url") || "";
        if (!/^https?:\/\//i.test(rawUrl)) {
          res.writeHead(400);
          res.end("Invalid URL");
          return;
        }
        try {
          const img = await fetchImageBuffer(rawUrl, 5000);
          if (!img) {
            res.writeHead(404);
            res.end("Image unavailable");
            return;
          }
          res.writeHead(200, {
            "Content-Type": img.mime,
            "Content-Length": img.data.length,
            "Cache-Control": "public, max-age=86400",
          });
          res.end(img.data);
        } catch {
          if (!res.headersSent) res.writeHead(502);
          if (!res.writableEnded) res.end();
        }
        return;
      }

      // 2) YouTube Music stream proxy endpoint (with bounded LRU disk cache + bitrate cap!)
      if (urlObj.pathname === "/stream") {
        const videoId = urlObj.searchParams.get("videoId") || "";
        const force = urlObj.searchParams.get("refresh") === "1";
        const maxBitrateParam = Number.parseInt(urlObj.searchParams.get("maxBitrate") || "99999", 10);
        const maxBitrateKbps = Number.isFinite(maxBitrateParam) && maxBitrateParam > 0 ? maxBitrateParam : 99999;
        if (!/^[A-Za-z0-9_-]{11}$/.test(videoId)) {
          res.writeHead(400);
          res.end("Invalid videoId");
          return;
        }

        // Serve directly from LRU disk cache when available (instant 0ms seek & offline replay!)
        if (!force) {
          const cached = findCachedAudioFile(videoId);
          if (cached) {
            const stat = fs.statSync(cached.filePath);
            const total = stat.size;
            const range = req.headers.range;
            if (range) {
              const match = /bytes=(\d*)-(\d*)/.exec(range);
              const start = match && match[1] ? Number.parseInt(match[1], 10) : 0;
              const end = match && match[2] ? Math.min(Number.parseInt(match[2], 10), total - 1) : total - 1;
              res.writeHead(206, {
                "Access-Control-Allow-Origin": "*",
                "Content-Range": `bytes ${start}-${end}/${total}`,
                "Accept-Ranges": "bytes",
                "Content-Length": end - start + 1,
                "Content-Type": cached.mime,
              });
              pipeFileSafe(cached.filePath, { start, end });
            } else {
              res.writeHead(200, {
                "Access-Control-Allow-Origin": "*",
                "Content-Length": total,
                "Accept-Ranges": "bytes",
                "Content-Type": cached.mime,
              });
              pipeFileSafe(cached.filePath);
            }
            return;
          }
        }

        const resolved = await resolveAudioStream(videoId, force, "PH", maxBitrateKbps);
        if (!resolved?.streamUrl) {
          res.writeHead(502);
          res.end("Stream unavailable");
          return;
        }

        const isFullStartRange = !req.headers.range || req.headers.range === "bytes=0-";
        const ext = /webm|opus/i.test(resolved.mimeType) ? "webm" : "m4a";
        const uniq = `${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
        const cachePartPath = path.join(getSongCacheDir(), `${videoId}.${ext}.${uniq}.part`);
        const cacheFinalPath = path.join(getSongCacheDir(), `${videoId}.${ext}`);

        const upstreamHeaders: Record<string, string> = {
          "User-Agent": VISIONOS_UA,
          Range: req.headers.range || "bytes=0-",
        };

        const proxyUpstream = (targetUrl: string, redirects = 0, retriedRefresh = false) => {
          const mod = targetUrl.startsWith("https:") ? https : http;
          const upReq = mod.get(targetUrl, { headers: upstreamHeaders }, (upRes) => {
            if (
              upRes.statusCode &&
              upRes.statusCode >= 300 &&
              upRes.statusCode < 400 &&
              upRes.headers.location &&
              redirects < 4
            ) {
              upRes.resume();
              proxyUpstream(upRes.headers.location, redirects + 1, retriedRefresh);
              return;
            }
            // Transparently refresh expired YouTube signed URLs (403/410) once before failing
            if ((upRes.statusCode === 403 || upRes.statusCode === 410) && !retriedRefresh && !res.headersSent) {
              upRes.resume();
              void resolveAudioStream(videoId, true, "PH", maxBitrateKbps).then((fresh) => {
                if (fresh?.streamUrl && !res.writableEnded) {
                  proxyUpstream(fresh.streamUrl, 0, true);
                } else if (!res.headersSent) {
                  res.writeHead(502);
                  res.end("Stream expired");
                }
              });
              return;
            }
            const headers: Record<string, string | string[]> = {
              "Access-Control-Allow-Origin": "*",
              "Content-Type": String(upRes.headers["content-type"] || resolved.mimeType),
              "Accept-Ranges": "bytes",
            };
            if (upRes.headers["content-length"]) headers["Content-Length"] = upRes.headers["content-length"];
            if (upRes.headers["content-range"]) headers["Content-Range"] = upRes.headers["content-range"];
            if (!res.headersSent) {
              res.writeHead(upRes.statusCode || 200, headers);
            }

            let cacheWriter: fs.WriteStream | null = null;
            let aborted = false;
            const unlinkPartSafe = () => {
              try {
                if (fs.existsSync(cachePartPath)) fs.unlinkSync(cachePartPath);
              } catch {
                // ignore
              }
            };
            const abortCache = () => {
              if (aborted) return;
              aborted = true;
              const writer = cacheWriter;
              cacheWriter = null;
              if (writer) {
                writer.once("close", unlinkPartSafe);
                try {
                  if (!writer.destroyed) writer.destroy();
                  else unlinkPartSafe();
                } catch {
                  unlinkPartSafe();
                }
              } else {
                unlinkPartSafe();
              }
            };

            const shouldTee =
              isFullStartRange &&
              (upRes.statusCode === 200 || upRes.statusCode === 206) &&
              !fs.existsSync(cacheFinalPath);
            if (shouldTee) {
              try {
                const w = fs.createWriteStream(cachePartPath);
                // Always attach an error listener so async fs.open/write after destroy
                // (ERR_STREAM_DESTROYED) can NEVER crash the Electron main process!
                w.on("error", () => {
                  abortCache();
                });
                cacheWriter = w;
              } catch {
                cacheWriter = null;
              }
            }

            upRes.on("error", () => {
              abortCache();
              if (!res.writableEnded) res.end();
            });
            upRes.on("data", (chunk: Buffer) => {
              const writer = cacheWriter;
              if (writer && !aborted && !writer.destroyed && !writer.writableEnded) {
                try {
                  writer.write(chunk, (err) => {
                    if (err) abortCache();
                  });
                } catch {
                  abortCache();
                }
              }
            });
            upRes.on("end", () => {
              const writer = cacheWriter;
              if (writer && !aborted && !writer.destroyed && !writer.writableEnded) {
                cacheWriter = null;
                writer.end(() => {
                  if (aborted) {
                    unlinkPartSafe();
                    return;
                  }
                  try {
                    const expectedLen = Number.parseInt(String(upRes.headers["content-length"] || "0"), 10);
                    const actualLen = fs.existsSync(cachePartPath) ? fs.statSync(cachePartPath).size : 0;
                    if (
                      actualLen >= 16384 &&
                      (expectedLen <= 0 || actualLen >= expectedLen * 0.96) &&
                      !fs.existsSync(cacheFinalPath)
                    ) {
                      fs.renameSync(cachePartPath, cacheFinalPath);
                      fs.writeFileSync(
                        path.join(getSongCacheDir(), `${videoId}.json`),
                        JSON.stringify({
                          videoId,
                          codec: resolved.codec,
                          bitrateKbps: resolved.bitrateKbps,
                          sampleRateHz: resolved.sampleRateHz,
                          cachedAt: Date.now(),
                        })
                      );
                      evictSongCacheLru();
                    } else {
                      unlinkPartSafe();
                    }
                  } catch {
                    unlinkPartSafe();
                  }
                });
              }
            });
            req.on("close", () => {
              if (!res.writableEnded) {
                abortCache();
                upReq.destroy();
              }
            });
            upRes.pipe(res);
          });
          upReq.on("error", () => {
            if (!res.headersSent) res.writeHead(502);
            if (!res.writableEnded) res.end();
          });
        };
        proxyUpstream(resolved.streamUrl);
        return;
      }

      // 3) Direct Lossless HTTP Stream Proxy (CORS-safe for Web Audio EQ & FFT visualizer: FLAC / OpenSubsonic / Radio Paradise)
      if (urlObj.pathname === "/lossless-stream") {
        const rawUrl = urlObj.searchParams.get("url") || "";
        if (!/^https?:\/\//i.test(rawUrl)) {
          res.writeHead(400);
          res.end("Invalid lossless stream URL");
          return;
        }
        const proxyRemote = (targetUrl: string, redirects = 0) => {
          const mod = targetUrl.startsWith("https:") ? https : http;
          const headers: Record<string, string> = {
            "User-Agent": "AudraDesktop/1.3 (Lossless Client)",
          };
          if (req.headers.range) headers.Range = String(req.headers.range);
          const upReq = mod.get(targetUrl, { headers }, (upRes) => {
            if (
              upRes.statusCode &&
              upRes.statusCode >= 300 &&
              upRes.statusCode < 400 &&
              upRes.headers.location &&
              redirects < 5
            ) {
              const nextUrl = new URL(upRes.headers.location, targetUrl).toString();
              upRes.resume();
              proxyRemote(nextUrl, redirects + 1);
              return;
            }
            const outHeaders: Record<string, string | string[]> = {
              "Access-Control-Allow-Origin": "*",
              "Content-Type": upRes.headers["content-type"] || "audio/flac",
            };
            if (upRes.headers["content-length"]) outHeaders["Content-Length"] = upRes.headers["content-length"];
            if (upRes.headers["content-range"]) outHeaders["Content-Range"] = upRes.headers["content-range"];
            if (upRes.headers["accept-ranges"]) outHeaders["Accept-Ranges"] = upRes.headers["accept-ranges"];
            if (!res.headersSent) {
              res.writeHead(upRes.statusCode || 200, outHeaders);
            }
            upRes.on("error", () => {
              if (!res.writableEnded) res.end();
            });
            req.on("close", () => upReq.destroy());
            upRes.pipe(res);
          });
          upReq.on("error", () => {
            if (!res.headersSent) res.writeHead(502);
            res.end();
          });
        };
        proxyRemote(rawUrl);
        return;
      }

      res.writeHead(404);
      res.end("Not found");
    });

    server.listen(0, "127.0.0.1", () => {
      const addr = server.address();
      proxyPort = addr && typeof addr === "object" ? addr.port : 0;
      proxyServer = server;
      resolve(proxyPort);
    });
  });
}

function sendToRenderer(channel: string, payload: unknown): void {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send(channel, payload);
  }
}

async function createWindow(): Promise<void> {
  await startAudioProxy();

  const iconCandidates = [
    path.join(__dirname, "../dist/audra-logo.png"),
    path.join(__dirname, "../public/audra-logo.png"),
  ];
  const windowIcon = iconCandidates.find((p) => fs.existsSync(p));

  mainWindow = new BrowserWindow({
    width: 1380,
    height: 880,
    minWidth: 1020,
    minHeight: 680,
    frame: false,
    backgroundColor: "#000000",
    title: "Audra",
    ...(windowIcon ? { icon: windowIcon } : {}),
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true,
      nodeIntegration: false,
    },
  });

  // Initialize encrypted account store & Supabase Cloud Sync + Realtime Connect BEFORE loading renderer
  authStore = new AudraAuthStore(app.getPath("userData"));
  const savedYtCookie = authStore.getYouTubeCookie();
  if (savedYtCookie) {
    setYouTubeAuthCookie(savedYtCookie);
  }

  cloudClient = new AudraSupabaseCloud(app.getPath("userData"), {
    onAccountChanged: () => {
      sendToRenderer("auth:cloudAccountChanged", getFullAccountsState());
    },
    onConnectState: (snapshot) => sendToRenderer("connect:state", snapshot),
    onCloudLibraryLoaded: (bundle) => sendToRenderer("cloud:libraryLoaded", bundle),
    onRemoteStateUpdate: (payload) => sendToRenderer("connect:remoteState", payload),
    onTransferReceived: (payload) => sendToRenderer("connect:transfer", payload),
    onPullRequested: (requesterId, requesterName) =>
      sendToRenderer("connect:pullRequest", { requesterId, requesterName }),
    onRemoteCommand: (payload) => sendToRenderer("connect:remoteCmd", payload),
    onLikeDelta: (payload) => sendToRenderer("connect:likeDelta", payload),
    onPlaylistSynced: (payload) => sendToRenderer("connect:playlistSynced", payload),
    onPlaylistDeleted: (playlistId) => sendToRenderer("connect:playlistDeleted", playlistId),
    onRecentsSynced: (tracks) => sendToRenderer("connect:recentsSynced", tracks),
  });

  // Initialize Desktop In-App Updater (checks GitHub Releases 1nsayne/Audra just like Android)
  appUpdater = new DesktopAppUpdater(app.getPath("userData"), (state) => {
    sendToRenderer("update:state", state);
  });

  const devUrl = process.env.VITE_DEV_SERVER_URL;
  if (devUrl) {
    await mainWindow.loadURL(devUrl);
  } else {
    await mainWindow.loadFile(path.join(__dirname, "../dist/index.html"));
  }

  mainWindow.on("maximize", () => sendToRenderer("window:maximizeChanged", true));
  mainWindow.on("unmaximize", () => sendToRenderer("window:maximizeChanged", false));

  // Register Windows hardware media keys
  for (const key of ["MediaPlayPause", "MediaNextTrack", "MediaPreviousTrack"]) {
    try {
      globalShortcut.register(key, () => sendToRenderer("media:key", key));
    } catch {
      // ignore if another app grabbed the media key
    }
  }
}

// IPC Handlers
ipcMain.handle("window:minimize", () => mainWindow?.minimize());
ipcMain.handle("window:maximize", () => {
  if (!mainWindow) return;
  if (mainWindow.isMaximized()) mainWindow.unmaximize();
  else mainWindow.maximize();
});
ipcMain.handle("window:isMaximized", () => mainWindow?.isMaximized() ?? false);
ipcMain.handle("window:close", () => mainWindow?.close());
ipcMain.handle("window:setTheme", (_, mode: string) => {
  const m = String(mode || "AMOLED").toUpperCase();
  const bg = m === "LIGHT" ? "#f3f3f6" : m === "DARK" ? "#121216" : "#000000";
  nativeTheme.themeSource = m === "LIGHT" ? "light" : "dark";
  mainWindow?.setBackgroundColor(bg);
});
ipcMain.handle("app:getVersion", () => app.getVersion());
ipcMain.handle("audio:proxyBase", () => `http://127.0.0.1:${proxyPort}`);

// In-App Updater IPC (GitHub Releases -> Download -> SHA-256 Verify -> Install)
ipcMain.handle("update:getState", () => appUpdater?.getState() || null);
ipcMain.handle("update:check", () => appUpdater?.checkForUpdates() || null);
ipcMain.handle("update:download", () => appUpdater?.downloadUpdate() || null);
ipcMain.handle("update:cancel", () => appUpdater?.cancelDownload() || null);
ipcMain.handle("update:install", () =>
  appUpdater ? appUpdater.installDownloadedUpdate() : { ok: false, error: "Updater not ready" }
);
ipcMain.handle("update:openReleasePage", () => appUpdater?.openReleasePage());

ipcMain.handle("ytm:search", (_, query: string, preferMusicOnly = true) =>
  searchYouTubeMusic(query, "PH", 20, preferMusicOnly)
);
ipcMain.handle("ytm:findVerified", (_, title: string, artist: string, durationSec: number) =>
  findVerifiedYouTubeTrackMatch(title, artist, durationSec)
);
ipcMain.handle("ytm:charts", () => fetchTopCharts("PH"));
ipcMain.handle("ytm:newReleases", () => fetchNewReleases("PH"));
ipcMain.handle("ytm:collection", (_, browseId: string) => {
  if (browseId.startsWith("lmix:")) {
    return localProfileMixCache.get(browseId) || [];
  }
  if (browseId.startsWith("dz_album:")) {
    return fetchDeezerAlbumTracks(browseId.slice("dz_album:".length));
  }
  if (browseId.startsWith("dz_genre:")) {
    const rest = browseId.slice("dz_genre:".length);
    const sep = rest.indexOf(":");
    const gid = sep >= 0 ? rest.slice(0, sep) : rest;
    const gname = sep >= 0 ? rest.slice(sep + 1) : "Deezer Genre";
    return fetchDeezerGenreTracks(gid, gname);
  }
  return fetchCollectionTracks(browseId, "PH");
});
ipcMain.handle("ytm:artistSpotlight", async (_, artistName: string, lastFmApiKey?: string) => {
  const base = await fetchArtistSpotlight(artistName, "PH");
  return enrichArtistSpotlight(base, artistName, lastFmApiKey);
});
ipcMain.handle("ytm:radio", (_, videoId: string) => fetchSongRadio(videoId));
ipcMain.handle("meta:deezerDiscovery", () => fetchDeezerDiscovery());
ipcMain.handle(
  "meta:trackRecommendations",
  async (_, title: string, artist: string, lastFmApiKey?: string) => {
    const [lfm, dz] = await Promise.all([
      fetchLastFmSimilarTracks(title, artist, lastFmApiKey).catch(() => []),
      fetchDeezerArtistEnrichment(artist).catch(() => null),
    ]);
    const merged: DesktopTrack[] = [];
    const seen = new Set<string>();
    for (const t of [...lfm, ...(dz?.recommendedTracks || [])]) {
      const k = `${t.title.toLowerCase()}|${t.artist.toLowerCase()}`;
      if (seen.has(k)) continue;
      seen.add(k);
      merged.push(t);
    }
    return merged.slice(0, 12);
  }
);

// =============================================================================
// 1-Tap Phone Sign-In (Audra Connect) + Local PC Profiles + Spotify Import
// =============================================================================
async function ensureSpotifyToken(): Promise<string | null> {
  const spDc = authStore?.getSpotifySpDc();
  if (!spDc) return null;
  if (cachedSpotifyToken && Date.now() - cachedSpotifyToken.fetchedAt < 35 * 60 * 1000) {
    return cachedSpotifyToken.token;
  }
  const fresh = await fetchSpotifyAccessToken(spDc);
  if (fresh) {
    cachedSpotifyToken = { token: fresh, fetchedAt: Date.now() };
  }
  return fresh;
}

ipcMain.handle("auth:getState", () => getFullAccountsState());

ipcMain.handle("auth:cloudSignIn", async (_, email: string, password: string) => {
  if (!cloudClient) return { ok: false, error: "Audra Cloud is initializing" };
  const res = await cloudClient.signIn(email, password);
  return { ...res, accounts: getFullAccountsState() };
});

ipcMain.handle("auth:cloudSignInGoogle", async () => {
  if (!cloudClient) return { ok: false, error: "Audra Cloud is initializing" };
  const res = await cloudClient.signInWithGoogle(() => {
    if (mainWindow && !mainWindow.isDestroyed()) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.show();
      mainWindow.focus();
    }
  });
  return { ...res, accounts: getFullAccountsState() };
});

ipcMain.handle(
  "auth:cloudSignUp",
  async (_, email: string, password: string, displayName: string, favoriteArtists: string[] = []) => {
    if (!cloudClient) return { ok: false, error: "Audra Cloud is initializing" };
    const res = await cloudClient.signUp(email, password, displayName, favoriteArtists);
    return { ...res, accounts: getFullAccountsState() };
  }
);

ipcMain.handle("auth:cloudSignOut", async () => {
  localProfileMixCache.clear();
  if (cloudClient) await cloudClient.signOut();
  return getFullAccountsState();
});

ipcMain.handle(
  "auth:cloudUpdateProfile",
  async (
    _,
    displayName: string,
    favoriteArtists: string[],
    avatarColor?: string,
    avatarUrl?: string | null
  ) => {
    if (!cloudClient) return { ok: false, error: "Audra Cloud is initializing", accounts: getFullAccountsState() };
    const res = await cloudClient.updateProfile(displayName, favoriteArtists, avatarColor, avatarUrl);
    return { ...res, accounts: getFullAccountsState() };
  }
);

ipcMain.handle("auth:cloudUploadAvatar", async (_, base64Jpeg: string) => {
  if (!cloudClient) return { ok: false, error: "Audra Cloud is initializing" };
  return cloudClient.uploadProfileAvatar(base64Jpeg);
});

ipcMain.handle("auth:cloudRemoveAvatar", async () => {
  if (!cloudClient) return { ok: false };
  return cloudClient.removeProfileAvatar();
});

ipcMain.handle("storage:clearImageCache", async () => {
  try {
    await session.defaultSession.clearCache();
    localArtMissCache.clear();
    const artDir = getLocalArtCacheDir();
    for (const f of fs.readdirSync(artDir)) {
      try {
        fs.unlinkSync(path.join(artDir, f));
      } catch {
        // ignore
      }
    }
    return { ok: true };
  } catch (err: any) {
    return { ok: false, error: err?.message || "Could not clear cache" };
  }
});

ipcMain.handle("storage:clearSongCache", async () => {
  localProfileMixCache.clear();
  clearStreamCache();
  let freedBytes = 0;
  try {
    const dir = getSongCacheDir();
    for (const f of fs.readdirSync(dir)) {
      const full = path.join(dir, f);
      try {
        const st = fs.statSync(full);
        if (st.isFile()) {
          fs.unlinkSync(full);
          freedBytes += st.size;
        }
      } catch {
        // ignore
      }
    }
  } catch {
    // ignore
  }
  return { ok: true, freedMb: Number((freedBytes / (1024 * 1024)).toFixed(1)) };
});

ipcMain.handle("storage:setSongCacheLimit", (_, limitMb: number) => {
  songCacheLimitMb = Math.max(128, Math.min(2048, Math.round(limitMb || 512)));
  evictSongCacheLru();
  return { ok: true, limitMb: songCacheLimitMb };
});

ipcMain.handle("storage:getCachedSongs", () => {
  const dir = getSongCacheDir();
  const items: Array<{ videoId: string; filePath: string; sizeBytes: number; codec: string; bitrateKbps: number }> = [];
  let totalBytes = 0;
  try {
    for (const f of fs.readdirSync(dir)) {
      if (!/\.(webm|m4a|mp3|opus)$/i.test(f)) continue;
      const full = path.join(dir, f);
      const st = fs.statSync(full);
      totalBytes += st.size;
      const videoId = f.replace(/\.[^.]+$/, "");
      let codec = f.endsWith(".webm") ? "OPUS" : "AAC";
      let bitrateKbps = 160;
      const metaPath = path.join(dir, `${videoId}.json`);
      if (fs.existsSync(metaPath)) {
        try {
          const meta = JSON.parse(fs.readFileSync(metaPath, "utf8"));
          if (meta.codec) codec = meta.codec;
          if (meta.bitrateKbps) bitrateKbps = meta.bitrateKbps;
        } catch {
          // ignore
        }
      }
      items.push({ videoId, filePath: full, sizeBytes: st.size, codec, bitrateKbps });
    }
  } catch {
    // ignore
  }
  return { items, totalMb: Number((totalBytes / (1024 * 1024)).toFixed(1)), folderPath: dir };
});

ipcMain.handle("storage:openCacheFolder", async () => {
  await shell.openPath(getSongCacheDir());
  return { ok: true };
});

ipcMain.handle("cloud:clearRecents", async () => {
  if (!cloudClient) return { ok: false };
  const ok = await cloudClient.clearCloudRecents();
  return { ok };
});

ipcMain.handle(
  "downloads:downloadTrack",
  async (
    _,
    track: DesktopTrack,
    opts?: {
      quality?: "LOSSLESS" | "HIGH" | "NORMAL";
      lossyFallbackEnabled?: boolean;
      preferOpusDownloads?: boolean;
      jellyfin?: JellyfinConfig | null;
      subsonic?: SubsonicConfig | null;
      fileFolderTemplate?: string;
      playlistTemplate?: string;
      playlistName?: string;
      trackNumber?: number;
    }
  ) => {
    const vid = track?.youtubeVideoId;
    const directStreamUrl = track?.streamUrl && /^https?:\/\//i.test(track.streamUrl) ? track.streamUrl : null;
    if (!vid && !directStreamUrl) return { ok: false, error: "Only online or lossless tracks can be downloaded." };
    if (track.id.startsWith("rp_flac_")) {
      return { ok: false, error: "Live lossless radio streams cannot be downloaded." };
    }

    const quality = opts?.quality || "LOSSLESS";
    const lossyFallback = opts?.lossyFallbackEnabled !== false;
    const preferOpus = opts?.preferOpusDownloads !== false;
    const maxBitrate = quality === "NORMAL" ? 128 : quality === "HIGH" ? 256 : 99999;

    let downloadUrl = directStreamUrl;
    let ext = "m4a";
    let fetchHeaders: Record<string, string> = { "User-Agent": VISIONOS_UA };

    if (downloadUrl) {
      ext = /\.wav(\?|$)/i.test(downloadUrl) || /wav/i.test(track.codecLabel) ? "wav" : "flac";
      fetchHeaders = { "User-Agent": "AudraDesktop/1.3 (Lossless Client)" };
    } else {
      // Stash-style priority chain: Jellyfin (token-only) -> Navidrome / OpenSubsonic -> YouTube fallback
      if (quality === "LOSSLESS" && opts?.jellyfin?.serverUrl && opts?.jellyfin?.accessToken && opts?.jellyfin?.userId) {
        const jfMatch = await findJellyfinMatch(opts.jellyfin, track.title, track.artist);
        if (jfMatch?.streamUrl) {
          downloadUrl = jfMatch.streamUrl;
          ext = /wav/i.test(jfMatch.codecLabel) ? "wav" : "flac";
          fetchHeaders = { "User-Agent": "AudraDesktop/1.3 (Lossless Client)" };
        }
      }
      if (!downloadUrl && quality === "LOSSLESS" && opts?.subsonic?.serverUrl && opts?.subsonic?.username) {
        const subMatch = await findSubsonicMatch(opts.subsonic, track.title, track.artist);
        if (subMatch?.streamUrl) {
          downloadUrl = subMatch.streamUrl;
          ext = /wav/i.test(subMatch.codecLabel) ? "wav" : "flac";
          fetchHeaders = { "User-Agent": "AudraDesktop/1.3 (Lossless Client)" };
        }
      }
      if (!downloadUrl && quality === "LOSSLESS" && !lossyFallback) {
        return {
          ok: false,
          error: "Waiting for lossless — no connected FLAC source matched. Turn on Lossy fallback in Settings to download OPUS/AAC.",
        };
      }
      if (!downloadUrl && vid) {
        const preferM4a = !(quality === "LOSSLESS" && preferOpus);
        const resolved = await resolveAudioStream(vid, false, "PH", maxBitrate, preferM4a);
        if (!resolved?.streamUrl) return { ok: false, error: "Could not resolve audio stream." };
        downloadUrl = resolved.streamUrl;
        ext = /webm|opus/i.test(resolved.mimeType) ? "webm" : "m4a";
      }
    }
    if (!downloadUrl) return { ok: false, error: "Could not resolve audio stream." };

    const root = getDownloadsRootDir();
    const artist = sanitizeFilePart(track.artist, "Unknown Artist");
    const album = sanitizeFilePart(track.album, "Singles");
    const title = sanitizeFilePart(track.title, vid || track.id);
    const trackNo = String(opts?.trackNumber || 1).padStart(2, "0");

    const rawTemplate = opts?.playlistName
      ? opts?.playlistTemplate || "{artist} - {title}"
      : opts?.fileFolderTemplate || "{artist} - {title}";

    const relPath = rawTemplate
      .replace(/\{albumartist\}/gi, artist)
      .replace(/\{artist\}/gi, artist)
      .replace(/\{album\}/gi, album)
      .replace(/\{title\}/gi, title)
      .replace(/\{playlist\}/gi, sanitizeFilePart(opts?.playlistName || "Playlist", "Playlist"))
      .replace(/\{tracknumber\}/gi, trackNo)
      .split(/[\\/]/)
      .map((seg) => sanitizeFilePart(seg, "Track"))
      .filter(Boolean);

    const destPath = path.join(root, ...relPath) + `.${ext}`;
    const destDir = path.dirname(destPath);
    if (!fs.existsSync(destDir)) fs.mkdirSync(destDir, { recursive: true });

    try {
      const resp = await fetch(downloadUrl, { headers: fetchHeaders });
      if (!resp.ok || !resp.body) {
        return { ok: false, error: `Download failed (HTTP ${resp.status})` };
      }
      const buf = Buffer.from(await resp.arrayBuffer());
      fs.writeFileSync(destPath, buf);
      // Save cover art alongside download metadata cache so downloaded songs always show art on the Vinyl offline
      if (track.artworkUrl && /^https?:\/\//i.test(track.artworkUrl)) {
        void fetchImageBuffer(track.artworkUrl, 6000).then((art) => {
          if (art) {
            writeCachedArtwork(getDownloadCoversDir(), hashKey(destPath.toLowerCase()), art);
            localArtMissCache.clear();
          }
        });
      }
      return { ok: true, filePath: destPath, sizeBytes: buf.length };
    } catch (err: any) {
      return { ok: false, error: err?.message || "Network error during download." };
    }
  }
);

ipcMain.handle("lossless:testSubsonic", (_, cfg: SubsonicConfig) => testSubsonicConnection(cfg));
ipcMain.handle("lossless:signInJellyfin", (_, serverUrl: string, username: string, password: string) =>
  authenticateJellyfin(serverUrl, username, password)
);
ipcMain.handle("lossless:findJellyfinMatch", (_, cfg: JellyfinConfig, title: string, artist: string) =>
  findJellyfinMatch(cfg, title, artist)
);
ipcMain.handle("lossless:signInTidalOAuth", (_, clientId: string) => signInTidalOAuthLoopback(clientId));
ipcMain.handle("lossless:startPcServer", (_, pin?: string) => pcLosslessServer.start(pin));
ipcMain.handle("lossless:stopPcServer", () => pcLosslessServer.stop());
ipcMain.handle("lossless:getPcServerStatus", () => pcLosslessServer.getStatus());
ipcMain.handle(
  "lossless:search",
  async (
    _,
    query: string,
    opts?: { internetArchive?: boolean; jellyfin?: JellyfinConfig | null; subsonic?: SubsonicConfig | null }
  ) => {
    const tasks: Promise<DesktopTrack[]>[] = [];
    if (opts?.jellyfin?.serverUrl && opts?.jellyfin?.accessToken && opts?.jellyfin?.userId) {
      tasks.push(searchJellyfinLossless(opts.jellyfin, query, 5));
    }
    if (opts?.subsonic?.serverUrl && opts?.subsonic?.username) {
      tasks.push(searchSubsonicLossless(opts.subsonic, query, 5));
    }
    if (opts?.internetArchive) {
      tasks.push(searchInternetArchiveFlac(query, 4));
    }
    const groups = await Promise.all(tasks);
    return groups.flat().slice(0, 8);
  }
);
ipcMain.handle(
  "lossless:findSubsonicMatch",
  (_, cfg: SubsonicConfig, title: string, artist: string) => findSubsonicMatch(cfg, title, artist)
);
ipcMain.handle("lossless:radioTrack", (_, channelIndex = 0) => buildRadioParadiseFlacTrack(channelIndex));

ipcMain.handle("downloads:list", () => {
  const artBase = proxyPort > 0 ? `http://127.0.0.1:${proxyPort}` : "";
  return scanLocalAudioFolder(
    getDownloadsRootDir(),
    {
      filterNonMusicAudio: false,
      ignoreShortAudioSec: 0,
      skipNomediaFolders: false,
    },
    1500,
    artBase
  );
});

ipcMain.handle("downloads:openFolder", async () => {
  await shell.openPath(getDownloadsRootDir());
  return { ok: true, folderPath: getDownloadsRootDir() };
});

ipcMain.handle("data:exportJson", async (_, jsonContent: string, defaultName = "audra-backup.json") => {
  if (!mainWindow) return { ok: false, canceled: true };
  const res = await dialog.showSaveDialog(mainWindow, {
    title: "Export Audra Data",
    defaultPath: defaultName,
    filters: [{ name: "JSON Backup", extensions: ["json"] }],
  });
  if (res.canceled || !res.filePath) return { ok: false, canceled: true };
  fs.writeFileSync(res.filePath, jsonContent, "utf8");
  return { ok: true, filePath: res.filePath };
});

ipcMain.handle("data:importJson", async () => {
  if (!mainWindow) return { ok: false, canceled: true };
  const res = await dialog.showOpenDialog(mainWindow, {
    title: "Import Audra Data",
    properties: ["openFile"],
    filters: [{ name: "JSON Backup", extensions: ["json"] }],
  });
  if (res.canceled || res.filePaths.length === 0) return { ok: false, canceled: true };
  const stat = fs.statSync(res.filePaths[0]);
  if (stat.size > 10 * 1024 * 1024) {
    return { ok: false, error: "Backup file is too large (max 10 MB)." };
  }
  const content = fs.readFileSync(res.filePaths[0], "utf8");
  return { ok: true, content };
});

ipcMain.handle("data:exportDiagnosticLog", async (_, logText: string, defaultName = "audra-diagnostics.txt") => {
  if (!mainWindow) return { ok: false, canceled: true };
  const res = await dialog.showSaveDialog(mainWindow, {
    title: "Export Diagnostic Log",
    defaultPath: defaultName,
    filters: [{ name: "Text Log", extensions: ["txt", "log"] }],
  });
  if (res.canceled || !res.filePath) return { ok: false, canceled: true };
  fs.writeFileSync(res.filePath, logText, "utf8");
  return { ok: true, filePath: res.filePath };
});

ipcMain.handle("auth:cloudPullLibrary", async () => {
  if (!cloudClient) return null;
  return cloudClient.pullFullCloudLibrary();
});

ipcMain.handle("auth:requestPhoneSignIn", async () => ({
  ok: false,
  error: "Sign in with your Audra email & password to sync automatically.",
}));

ipcMain.handle("auth:createLocalProfile", (_, name: string, favoriteArtists: string[], avatarColor?: string) => {
  if (authStore) authStore.createLocalProfile(name, favoriteArtists, avatarColor);
  return getFullAccountsState();
});

ipcMain.handle("auth:selectLocalProfile", (_, profileId: string) => {
  if (authStore) authStore.selectLocalProfile(profileId);
  return getFullAccountsState();
});

ipcMain.handle("auth:deleteLocalProfile", (_, profileId: string) => {
  if (authStore) authStore.deleteLocalProfile(profileId);
  return getFullAccountsState();
});

ipcMain.handle("auth:signOutLocalProfile", () => {
  localProfileMixCache.clear();
  authStore?.clearActiveLocalProfile();
  return getFullAccountsState();
});

ipcMain.handle("auth:signOutYtm", async () => {
  setYouTubeAuthCookie(null);
  authStore?.clearYouTube();
  return getFullAccountsState();
});

ipcMain.handle("auth:fetchYtmPersonal", async () => {
  const cloudAcct = cloudClient?.getAccount();
  if (cloudAcct) {
    const seeds =
      cloudAcct.favoriteArtists.length > 0
        ? cloudAcct.favoriteArtists
        : ["Ben&Ben", "Cup of Joe", "Bruno Mars", "The Weeknd"];
    return buildLocalProfilePersonalizedHome(cloudAcct.displayName, seeds);
  }
  const activeLocal = authStore?.getActiveLocalProfile();
  if (activeLocal) {
    return buildLocalProfilePersonalizedHome(activeLocal.name, activeLocal.favoriteArtists);
  }
  const cookie = authStore?.getYouTubeCookie();
  if (!cookie) return null;
  return fetchPersonalizedYouTubeData(cookie, "PH");
});

ipcMain.handle("auth:signInSpotify", async () => {
  if (!authStore) return { ok: false, error: "Auth store not ready" };
  const partition = "persist:audra_spotify_auth";
  const authSession = session.fromPartition(partition);
  await authSession.clearStorageData({ storages: ["cookies", "localstorage"] });

  return new Promise((resolve) => {
    let settled = false;
    const finish = (result: any) => {
      if (settled) return;
      settled = true;
      clearInterval(pollTimer);
      if (!loginWin.isDestroyed()) loginWin.close();
      resolve(result);
    };

    const loginWin = new BrowserWindow({
      width: 520,
      height: 700,
      parent: mainWindow || undefined,
      modal: false,
      title: "Sign in to Spotify — Audra",
      backgroundColor: "#121212",
      autoHideMenuBar: true,
      webPreferences: {
        partition,
        contextIsolation: true,
        nodeIntegration: false,
      },
    });

    loginWin.webContents.setUserAgent(
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
    );

    let inFlight = false;
    const checkCookies = async () => {
      if (settled || inFlight || loginWin.isDestroyed()) return;
      const url = loginWin.webContents.getURL();
      if (!url.startsWith("https://open.spotify.com")) return;
      inFlight = true;
      try {
        const spCookies = await authSession.cookies.get({
          url: "https://open.spotify.com",
          name: "sp_dc",
        });
        const spDc = spCookies[0]?.value?.trim();
        if (!spDc) return;
        let token = await fetchSpotifyAccessToken(spDc);
        if (!token && !loginWin.isDestroyed()) {
          // Fallback: extract live non-anonymous accessToken from Spotify's own session script
          try {
            token = await loginWin.webContents.executeJavaScript(`(() => {
              try {
                const el = document.getElementById('session');
                if (!el) return null;
                const data = JSON.parse(el.textContent || '{}');
                if (data && !data.isAnonymous && typeof data.accessToken === 'string') return data.accessToken;
              } catch {}
              return null;
            })()`);
          } catch {
            token = null;
          }
        }
        if (!token) return;
        cachedSpotifyToken = { token, fetchedAt: Date.now() };
        const profile = (await fetchSpotifyProfile(token)) || { name: "Spotify User", avatarUrl: null };
        authStore!.saveSpotify({
          spDc,
          name: profile.name,
          avatarUrl: profile.avatarUrl,
        });
        finish({ ok: true, accounts: getFullAccountsState() });
      } catch {
        // retry on next tick
      } finally {
        inFlight = false;
      }
    };

    const pollTimer = setInterval(() => void checkCookies(), 900);
    loginWin.webContents.on("did-navigate", () => void checkCookies());
    loginWin.webContents.on("did-navigate-in-page", () => void checkCookies());
    loginWin.on("closed", () => finish({ ok: false, canceled: true }));

    void loginWin.loadURL("https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F");
  });
});

ipcMain.handle("auth:signOutSpotify", async () => {
  cachedSpotifyToken = null;
  await session.fromPartition("persist:audra_spotify_auth").clearStorageData({ storages: ["cookies", "localstorage"] });
  authStore?.clearSpotify();
  return getFullAccountsState();
});

ipcMain.handle("auth:fetchSpotifyPlaylists", async () => {
  const token = await ensureSpotifyToken();
  if (!token) return [];
  return fetchSpotifyUserPlaylists(token);
});

ipcMain.handle("auth:fetchSpotifyTracks", async (_, playlistId: string) => {
  const token = await ensureSpotifyToken();
  return fetchSpotifyPlaylistTracks(playlistId, token);
});

ipcMain.handle("auth:importSpotifyLink", async (_, rawUrl: string) => importSpotifyLink(rawUrl));
ipcMain.handle("ytm:resolveStream", (_, videoId: string, forceRefresh: boolean, maxBitrateKbps = 99999) =>
  resolveAudioStream(videoId, forceRefresh, "PH", maxBitrateKbps)
);
ipcMain.handle(
  "ytm:lyrics",
  (_, title: string, artist: string, durationSec: number, youtubeVideoId?: string | null, localPath?: string | null) =>
    fetchMultiSourceLyrics(title, artist, durationSec, youtubeVideoId, localPath)
);

ipcMain.handle("local:pickFolder", async () => {
  if (!mainWindow) return null;
  const res = await dialog.showOpenDialog(mainWindow, {
    properties: ["openDirectory"],
    title: "Select Local Music Folder (FLAC, WAV, MP3, M4A, OPUS)",
  });
  return res.canceled || res.filePaths.length === 0 ? null : res.filePaths[0];
});

ipcMain.handle("local:scan", (_, folders: string[], options?: LocalScanOptions) => {
  const seen = new Set<string>();
  const all = [];
  const downloadsDir = getDownloadsRootDir();
  const artBase = proxyPort > 0 ? `http://127.0.0.1:${proxyPort}` : "";
  const effectiveFolders = Array.from(
    new Set([...(Array.isArray(folders) ? folders : []), downloadsDir])
  );
  for (const f of effectiveFolders) {
    for (const track of scanLocalAudioFolder(f, options || {}, 1500, artBase)) {
      if (!seen.has(track.id)) {
        seen.add(track.id);
        all.push(track);
      }
    }
  }
  pcLosslessServer.updateTracks(all);
  return all;
});

ipcMain.handle("connect:getState", () => cloudClient?.getConnectSnapshot() || null);
ipcMain.handle("connect:pair", () => cloudClient?.getConnectSnapshot() || null);
ipcMain.handle("connect:regenerate", () => cloudClient?.getConnectSnapshot() || null);
ipcMain.handle("connect:unpair", async () => {
  if (cloudClient) await cloudClient.signOut();
  return cloudClient?.getConnectSnapshot() || null;
});
ipcMain.handle("connect:updateLocalState", (_, state: any, broadcast: boolean, forceRelay: boolean) => {
  cloudClient?.updateLocalState(state, broadcast, forceRelay);
});
ipcMain.handle("connect:setLocalActive", () => cloudClient?.setLocalAsActive());
ipcMain.handle("connect:transfer", (_, targetDeviceId: string, snapshot: any) => {
  cloudClient?.transferPlaybackTo(targetDeviceId, snapshot);
});
ipcMain.handle("connect:pull", () => cloudClient?.requestPullPlayback());
ipcMain.handle("connect:command", (_, targetDeviceId: string, action: string, extra: any) => {
  cloudClient?.sendRemoteCommand(targetDeviceId, action, extra);
});
ipcMain.handle("connect:syncFavorites", async (_, tracks: any[]) => {
  await cloudClient?.pushFullCloudLibrary(tracks || [], [], []);
});
ipcMain.handle("connect:sendLikeDelta", (_, track: any, isLiked: boolean) => {
  cloudClient?.syncLikeDelta(track, isLiked);
});
ipcMain.handle("connect:sendPlaylistUpsert", (_, playlist: any) => {
  cloudClient?.syncPlaylistUpsert(playlist);
});
ipcMain.handle("connect:sendPlaylistDelete", (_, playlistId: string) => {
  cloudClient?.syncPlaylistDelete(playlistId);
});
ipcMain.handle("connect:sendRecentTrack", (_, track: any) => {
  cloudClient?.syncRecentTrack(track);
});
ipcMain.handle("connect:syncFullLibrary", async (_, liked: any[], playlists: any[], recents: any[]) => {
  await cloudClient?.pushFullCloudLibrary(liked || [], playlists || [], recents || []);
});
ipcMain.handle("connect:requestFullLibrarySync", async () => {
  const bundle = await cloudClient?.pullFullCloudLibrary();
  if (bundle) sendToRenderer("cloud:libraryLoaded", bundle);
});

app.whenReady().then(createWindow);

app.on("will-quit", () => {
  globalShortcut.unregisterAll();
  cloudClient?.shutdown();
  proxyServer?.close();
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
