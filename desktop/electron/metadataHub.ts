import fs from "node:fs";
import path from "node:path";
import {
  findVerifiedYouTubeTrackMatch,
  type DesktopArtistSpotlight,
  type DesktopLyricLine,
  type DesktopReleaseCard,
  type DesktopTrack,
} from "./ytmusic";

const AUDRA_UA = "AudraMusic/1.3 ( https://audra-player.vercel.app )";
const WEB_REMIX_VERSION = "1.20250421.01.00";
const WEB_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36";
const ANDROID_MUSIC_UA = "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 14)";

export interface DeezerGenreChip {
  id: string;
  name: string;
  pictureUrl: string | null;
}

export interface DeezerDiscoveryBundle {
  trendingTracks: DesktopTrack[];
  topAlbums: DesktopReleaseCard[];
  genres: DeezerGenreChip[];
}

export interface MusicBrainzTrackMeta {
  mbid: string;
  title: string;
  artist: string;
  album: string | null;
  releaseId: string | null;
  releaseYear: string | null;
  genres: string[];
}

export interface MusicBrainzArtistMeta {
  mbid: string;
  name: string;
  country: string | null;
  type: string | null;
  disambiguation: string | null;
  beginYear: string | null;
  genres: string[];
}

export interface SimilarArtistItem {
  name: string;
  artworkUrl: string | null;
  source: "Last.fm" | "Deezer";
}

async function fetchJsonWithTimeout(
  url: string,
  init: RequestInit = {},
  timeoutMs = 4500
): Promise<any | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, { ...init, signal: controller.signal });
    if (!res.ok) return null;
    return await res.json();
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

function cleanSongTitle(raw: string, artistHint = ""): string {
  let s = String(raw || "").trim();
  // Strip leading "Artist - " prefix when embedded in YouTube/filename titles
  if (artistHint) {
    const prim = artistHint.split(/,|&|feat\.|ft\./i)[0].trim();
    if (prim.length >= 2) {
      const escaped = prim.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
      s = s.replace(new RegExp(`^${escaped}\\s*[-–—:]\\s*`, "i"), "");
    }
  }
  s = s
    .replace(/\([^)]*(?:official|lyric|audio|video|mv|hd|hq|remaster|explicit|live|visualizer|feat\.?|ft\.?|prod\.?|radio\s*edit|version)[^)]*\)/gi, " ")
    .replace(/\[[^\]]*\]/g, " ")
    .replace(/\b(?:feat\.?|ft\.?|featuring)\s+[^-–—|]+$/i, " ")
    .replace(/\s*[-–—|]\s*(?:official\s*(?:music\s*)?(?:video|audio|lyric\s*video)|lyric\s*video|lyrics|audio|mv|hd|hq).*$/i, "")
    .replace(/\s+/g, " ")
    .trim();
  return s || String(raw || "").trim();
}

function cleanPrimaryArtist(raw: string): string {
  return String(raw || "")
    .replace(/\s*-\s*Topic$/i, "")
    .replace(/\s*VEVO$/i, "")
    .split(/,|&|\bfeat\.?\b|\bft\.?\b|\bx\b|•|·/i)[0]
    .replace(/\s+/g, " ")
    .trim();
}

function parseLrcText(rawLrc: string): DesktopLyricLine[] {
  const lines: DesktopLyricLine[] = [];
  const lineRegex = /\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]/g;
  for (const rawLine of rawLrc.split(/\r?\n/)) {
    const trimmed = rawLine.trim();
    if (!trimmed) continue;
    const matches = Array.from(trimmed.matchAll(lineRegex));
    if (matches.length === 0) continue;
    const text = trimmed.replace(lineRegex, "").trim();
    if (!text) continue;
    for (const m of matches) {
      const mins = Number.parseInt(m[1], 10);
      const secs = Number.parseInt(m[2], 10);
      const frac = m[3] ? Number.parseInt(m[3].padEnd(3, "0"), 10) / 1000 : 0;
      lines.push({ timeSec: mins * 60 + secs + frac, text });
    }
  }
  return lines.sort((a, b) => a.timeSec - b.timeSec);
}

function plainTextToLyricLines(plain: string, durationSec: number): DesktopLyricLine[] {
  const cleaned = plain
    .replace(/^Paroles de la chanson[^\n]*\n+/i, "")
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0 && !/^\[(?:verse|chorus|bridge|intro|outro|pre-chorus|hook|refrain)/i.test(l));
  if (cleaned.length === 0) return [];
  const totalSec = Math.max(45, durationSec > 10 ? durationSec - 8 : cleaned.length * 3.5);
  const startOffset = durationSec > 30 ? 4 : 0;
  const step = Math.max(1.5, totalSec / cleaned.length);
  return cleaned.map((text, idx) => ({
    timeSec: Number((startOffset + idx * step).toFixed(2)),
    text,
  }));
}

function findNestedKey(obj: any, targetKey: string): any {
  if (!obj || typeof obj !== "object") return null;
  if (targetKey in obj) return obj[targetKey];
  if (Array.isArray(obj)) {
    for (const item of obj) {
      const hit = findNestedKey(item, targetKey);
      if (hit) return hit;
    }
  } else {
    for (const val of Object.values(obj)) {
      const hit = findNestedKey(val, targetKey);
      if (hit) return hit;
    }
  }
  return null;
}

// =============================================================================
// 1. MULTI-SOURCE LYRICS WATERFALL
//    Sidecar .lrc -> LRCLIB (Synced) -> YTM Musixmatch/LyricFind (Timed Synced)
//    -> LRCLIB (Plain) -> YTM Plain -> Lyrics.ovh
// =============================================================================

const lyricsCache = new Map<string, DesktopLyricLine[]>();

function loadLocalSidecarLrc(localPath?: string | null): DesktopLyricLine[] {
  if (!localPath) return [];
  try {
    const parsed = path.parse(localPath);
    const lrcPath = path.join(parsed.dir, `${parsed.name}.lrc`);
    if (!fs.existsSync(lrcPath)) return [];
    const content = fs.readFileSync(lrcPath, "utf8");
    return parseLrcText(content);
  } catch {
    return [];
  }
}

function extractArtistTokens(rawArtist: string, rawTitle: string): string[] {
  const stop = new Set([
    "feat", "ft", "featuring", "official", "audio", "video", "lyric", "lyrics",
    "topic", "vevo", "music", "records", "prod", "remix", "version", "edit",
    "radio", "live", "hd", "hq", "mv", "the", "and", "with", "explicit", "remaster",
  ]);
  const combined = `${rawArtist} ${rawTitle}`.toLowerCase();
  const tokens = combined
    .replace(/['’]/g, "")
    .split(/[^a-z0-9]+/)
    .filter((w) => w.length >= 3 && !stop.has(w));
  return Array.from(new Set(tokens));
}

function isVerifiedLrclibItem(
  item: any,
  cleanTitle: string,
  cleanArtist: string,
  rawTitle: string,
  rawArtist: string,
  durationSec: number
): boolean {
  const norm = (v: string) => String(v || "").toLowerCase().replace(/[^a-z0-9]/g, "");
  const targetTitle = norm(cleanTitle);
  const itemTitle = norm(item?.trackName || item?.name || "");
  if (!targetTitle || !itemTitle) return false;

  const exactTitle = itemTitle === targetTitle;
  const titleOk = exactTitle || itemTitle.includes(targetTitle) || targetTitle.includes(itemTitle);
  if (!titleOk) return false;

  const itemArtistNorm = norm(item?.artistName || "");
  const cleanArtistNorm = norm(cleanArtist);
  const itemCombined = `${String(item?.artistName || "")} ${String(item?.trackName || "")}`.toLowerCase().replace(/['’]/g, "");

  let artistOk = false;
  if (cleanArtistNorm.length >= 3 && itemArtistNorm.length >= 3) {
    if (itemArtistNorm.includes(cleanArtistNorm) || cleanArtistNorm.includes(itemArtistNorm)) {
      artistOk = true;
    }
  }
  if (!artistOk) {
    const artistTokens = extractArtistTokens(rawArtist, rawTitle);
    const titleWordSet = new Set(cleanTitle.toLowerCase().replace(/['’]/g, "").split(/[^a-z0-9]+/).filter(Boolean));
    const distinctiveArtistTokens = artistTokens.filter((t) => !titleWordSet.has(t));
    artistOk = distinctiveArtistTokens.some((tok) => itemCombined.includes(tok));
  }

  const itemDur = Number(item?.duration) || 0;
  const durationTightOk = durationSec > 0 && itemDur > 0 && Math.abs(itemDur - durationSec) <= 8;

  if (artistOk) {
    // Even if artist matches, reject wildly wrong versions (> 60s off) when duration is known
    if (durationSec > 0 && itemDur > 0 && Math.abs(itemDur - durationSec) > 65) return false;
    return true;
  }
  // Allow uploader-channel mismatch (e.g. YouTube "JEBeats" vs studio artist) ONLY if title is exact AND duration matches within 8s
  return exactTitle && durationTightOk;
}

async function fetchLrclibCandidate(
  cleanTitle: string,
  cleanArtist: string,
  rawTitle: string,
  rawArtist: string,
  durationSec: number
): Promise<{ synced: DesktopLyricLine[]; plain: string | null }> {
  let plainFallback: string | null = null;
  const pickBest = (arr: any[]): { synced: DesktopLyricLine[]; plain: string | null } => {
    let bestSyncedRaw = "";
    let bestDiff = Infinity;
    let bestPlain: string | null = null;
    for (const item of arr) {
      if (!isVerifiedLrclibItem(item, cleanTitle, cleanArtist, rawTitle, rawArtist, durationSec)) continue;
      const s = typeof item?.syncedLyrics === "string" ? item.syncedLyrics.trim() : "";
      const p = typeof item?.plainLyrics === "string" ? item.plainLyrics.trim() : "";
      if (p && !bestPlain) bestPlain = p;
      if (s) {
        const d = Number(item?.duration) || 0;
        const diff = durationSec > 0 && d > 0 ? Math.abs(d - durationSec) : 0;
        if (diff < bestDiff) {
          bestDiff = diff;
          bestSyncedRaw = s;
        }
      }
    }
    return { synced: bestSyncedRaw ? parseLrcText(bestSyncedRaw) : [], plain: bestPlain };
  };

  // A) Exact /api/get
  if (cleanTitle && cleanArtist) {
    const qs = new URLSearchParams({
      track_name: cleanTitle,
      artist_name: cleanArtist,
      ...(durationSec > 0 ? { duration: String(Math.round(durationSec)) } : {}),
    });
    const exact = await fetchJsonWithTimeout(
      `https://lrclib.net/api/get?${qs.toString()}`,
      { headers: { "User-Agent": AUDRA_UA } },
      4000
    );
    if (exact) {
      if (typeof exact.syncedLyrics === "string" && exact.syncedLyrics.trim()) {
        const parsed = parseLrcText(exact.syncedLyrics);
        if (parsed.length > 0) return { synced: parsed, plain: null };
      }
      if (typeof exact.plainLyrics === "string" && exact.plainLyrics.trim()) {
        plainFallback = exact.plainLyrics.trim();
      }
    }
  }

  // B) Multi-variant /api/search (handles Filipino apostrophes like "Sa'yo" vs "Sayo", extra features, topic channels)
  const queries = Array.from(
    new Set(
      [
        `${cleanTitle} ${cleanArtist}`.trim(),
        `${cleanTitle.replace(/['’]/g, "")} ${cleanArtist}`.trim(),
        cleanTitle.length >= 4 ? cleanTitle : "",
      ].filter(Boolean)
    )
  );

  for (const q of queries) {
    const arr = await fetchJsonWithTimeout(
      `https://lrclib.net/api/search?q=${encodeURIComponent(q)}`,
      { headers: { "User-Agent": AUDRA_UA } },
      4000
    );
    if (!Array.isArray(arr) || arr.length === 0) continue;

    const picked = pickBest(arr);
    if (picked.synced.length > 0) return picked;
    if (!plainFallback && picked.plain) plainFallback = picked.plain;
  }

  return { synced: [], plain: plainFallback };
}

/**
 * Fetches real Musixmatch / LyricFind synced (`timedLyricsData`) or plain lyrics straight from YouTube Music!
 * Works for classic OPM / Curse One songs and brand-new releases alike.
 */
async function fetchYouTubeMusicNativeLyrics(
  videoId: string,
  durationSec: number
): Promise<{ synced: DesktopLyricLine[]; plain: string | null }> {
  if (!videoId || videoId.length < 8) return { synced: [], plain: null };

  // 1) Resolve MPLYt... lyrics browseId from /next
  const nextJson = await fetchJsonWithTimeout(
    "https://music.youtube.com/youtubei/v1/next?prettyPrint=false",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "User-Agent": WEB_UA,
        Origin: "https://music.youtube.com",
        "X-YouTube-Client-Name": "67",
        "X-YouTube-Client-Version": WEB_REMIX_VERSION,
      },
      body: JSON.stringify({
        videoId,
        context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl: "PH" } },
      }),
    },
    4500
  );

  const tabs: any[] =
    nextJson?.contents?.singleColumnMusicWatchNextResultsRenderer?.tabbedRenderer?.watchNextTabbedResultsRenderer
      ?.tabs || [];
  const lyricsTab = tabs.find((t) =>
    String(t?.tabRenderer?.endpoint?.browseEndpoint?.browseId || "").startsWith("MPLYt")
  );
  const lyricsBrowseId = String(lyricsTab?.tabRenderer?.endpoint?.browseEndpoint?.browseId || "").trim();
  if (!lyricsBrowseId) return { synced: [], plain: null };

  // 2) Try ANDROID_MUSIC browse first -> returns true millisecond-synced `timedLyricsData`!
  const androidBrowse = await fetchJsonWithTimeout(
    "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "User-Agent": ANDROID_MUSIC_UA,
      },
      body: JSON.stringify({
        browseId: lyricsBrowseId,
        context: {
          client: {
            clientName: "ANDROID_MUSIC",
            clientVersion: "7.27.52",
            androidSdkVersion: 34,
            hl: "en",
            gl: "PH",
          },
        },
      }),
    },
    5000
  );

  const timedArr = findNestedKey(androidBrowse, "timedLyricsData");
  if (Array.isArray(timedArr) && timedArr.length > 0) {
    const synced: DesktopLyricLine[] = [];
    for (const row of timedArr) {
      const text = String(row?.lyricLine || "").trim();
      const startMs = Number(row?.cueRange?.startTimeMilliseconds);
      if (!text || text === "♪" || Number.isNaN(startMs)) continue;
      synced.push({ timeSec: Math.max(0, startMs / 1000), text });
    }
    if (synced.length > 0) {
      return { synced: synced.sort((a, b) => a.timeSec - b.timeSec), plain: null };
    }
  }

  // 3) Fallback to WEB_REMIX plain lyrics shelf (Musixmatch / LyricFind full text)
  const webBrowse = await fetchJsonWithTimeout(
    "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "User-Agent": WEB_UA,
        Origin: "https://music.youtube.com",
        "X-YouTube-Client-Name": "67",
        "X-YouTube-Client-Version": WEB_REMIX_VERSION,
      },
      body: JSON.stringify({
        browseId: lyricsBrowseId,
        context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl: "PH" } },
      }),
    },
    4500
  );

  const shelf = findNestedKey(webBrowse, "musicDescriptionShelfRenderer");
  const runs: any[] = shelf?.description?.runs || [];
  const plain = runs.map((r) => String(r?.text || "")).join("").trim();
  if (plain.length > 20) {
    return { synced: [], plain };
  }
  return { synced: [], plain: null };
}

async function fetchLyricsOvhPlain(title: string, artist: string): Promise<string | null> {
  if (!title || !artist) return null;
  const json = await fetchJsonWithTimeout(
    `https://api.lyrics.ovh/v1/${encodeURIComponent(artist)}/${encodeURIComponent(title)}`,
    { headers: { "User-Agent": AUDRA_UA } },
    4000
  );
  const raw = typeof json?.lyrics === "string" ? json.lyrics.trim() : "";
  return raw.length > 20 ? raw : null;
}

export async function fetchMultiSourceLyrics(
  title: string,
  artist: string,
  durationSec: number,
  youtubeVideoId?: string | null,
  localPath?: string | null
): Promise<DesktopLyricLine[]> {
  // 1) Local `.lrc` sidecar (instant)
  const sidecar = loadLocalSidecarLrc(localPath);
  if (sidecar.length > 0) return sidecar;

  const cleanTitle = cleanSongTitle(title, artist);
  const cleanArtist = cleanPrimaryArtist(artist);
  if (!cleanTitle) return [];

  const cacheKey = `${(youtubeVideoId || "").trim()}|${cleanTitle.toLowerCase()}|${cleanArtist.toLowerCase()}`;
  const cached = lyricsCache.get(cacheKey);
  if (cached) return cached;

  let bestPlain: string | null = null;

  // 2) LRCLIB (Synced preferred; keep plain fallback)
  const lrc = await fetchLrclibCandidate(cleanTitle, cleanArtist, title, artist, durationSec);
  if (lrc.synced.length > 0) {
    lyricsCache.set(cacheKey, lrc.synced);
    return lrc.synced;
  }
  if (lrc.plain) bestPlain = lrc.plain;

  // 3) YouTube Music Native Lyrics (Musixmatch / LyricFind timed synced OR plain!)
  let resolvedVid = youtubeVideoId?.trim() || null;
  if (!resolvedVid && cleanTitle) {
    try {
      const matched = await findVerifiedYouTubeTrackMatch(cleanTitle, cleanArtist, durationSec || 0, "PH");
      resolvedVid = matched?.youtubeVideoId || null;
    } catch {
      resolvedVid = null;
    }
  }
  if (resolvedVid) {
    const ytm = await fetchYouTubeMusicNativeLyrics(resolvedVid, durationSec);
    if (ytm.synced.length > 0) {
      lyricsCache.set(cacheKey, ytm.synced);
      return ytm.synced;
    }
    if (ytm.plain) bestPlain = ytm.plain;
  }

  // 4) Return plain lyrics from LRCLIB or YTM (Musixmatch/LyricFind) if we already have them
  if (bestPlain) {
    const lines = plainTextToLyricLines(bestPlain, durationSec);
    if (lines.length > 0) {
      lyricsCache.set(cacheKey, lines);
      return lines;
    }
  }

  // 5) Lyrics.ovh public fallback (great for older/classic tracks)
  const ovh = await fetchLyricsOvhPlain(cleanTitle, cleanArtist);
  if (ovh) {
    const lines = plainTextToLyricLines(ovh, durationSec);
    if (lines.length > 0) {
      lyricsCache.set(cacheKey, lines);
      return lines;
    }
  }

  return [];
}

// =============================================================================
// 2. MUSICBRAINZ + COVER ART ARCHIVE (Song Metadata, Genres, Artist Info, Artwork)
// =============================================================================

const mbTrackCache = new Map<string, MusicBrainzTrackMeta | null>();
const mbArtistCache = new Map<string, MusicBrainzArtistMeta | null>();

export async function fetchMusicBrainzRecording(
  title: string,
  artist: string
): Promise<MusicBrainzTrackMeta | null> {
  const t = cleanSongTitle(title, artist);
  const a = cleanPrimaryArtist(artist);
  if (t.length < 2) return null;
  const key = `${a.toLowerCase()}|${t.toLowerCase()}`;
  if (mbTrackCache.has(key)) return mbTrackCache.get(key) || null;

  const lucene = a ? `recording:"${t.replace(/"/g, "")}" AND artist:"${a.replace(/"/g, "")}"` : `recording:"${t.replace(/"/g, "")}"`;
  const json = await fetchJsonWithTimeout(
    `https://musicbrainz.org/ws/2/recording?query=${encodeURIComponent(lucene)}&fmt=json&limit=3`,
    { headers: { "User-Agent": AUDRA_UA, Accept: "application/json" } },
    4000
  );
  const rec = json?.recordings?.[0];
  if (!rec?.id) {
    mbTrackCache.set(key, null);
    return null;
  }
  const rel = rec.releases?.[0];
  const genres = Array.isArray(rec.tags)
    ? rec.tags
        .sort((x: any, y: any) => (Number(y.count) || 0) - (Number(x.count) || 0))
        .map((x: any) => String(x.name || "").trim())
        .filter(Boolean)
        .slice(0, 5)
    : [];
  const meta: MusicBrainzTrackMeta = {
    mbid: String(rec.id),
    title: String(rec.title || t),
    artist: String(rec["artist-credit"]?.[0]?.name || a),
    album: rel?.title ? String(rel.title) : null,
    releaseId: rel?.id ? String(rel.id) : null,
    releaseYear: rel?.date ? String(rel.date).slice(0, 4) : null,
    genres,
  };
  mbTrackCache.set(key, meta);
  return meta;
}

export async function fetchCoverArtArchiveUrl(title: string, artist: string): Promise<string | null> {
  const rec = await fetchMusicBrainzRecording(title, artist);
  if (!rec?.releaseId) return null;
  const caa = await fetchJsonWithTimeout(
    `https://coverartarchive.org/release/${encodeURIComponent(rec.releaseId)}`,
    { headers: { "User-Agent": AUDRA_UA, Accept: "application/json" } },
    3500
  );
  const front = caa?.images?.find((img: any) => img?.front) || caa?.images?.[0];
  const thumb = front?.thumbnails?.["500"] || front?.thumbnails?.large || front?.image;
  return typeof thumb === "string" && /^https?:\/\//i.test(thumb) ? thumb : null;
}

export async function fetchMusicBrainzArtist(rawArtist: string): Promise<MusicBrainzArtistMeta | null> {
  const a = cleanPrimaryArtist(rawArtist);
  if (a.length < 2) return null;
  const key = a.toLowerCase();
  if (mbArtistCache.has(key)) return mbArtistCache.get(key) || null;

  const json = await fetchJsonWithTimeout(
    `https://musicbrainz.org/ws/2/artist?query=${encodeURIComponent(`artist:"${a.replace(/"/g, "")}"`)}&fmt=json&limit=3`,
    { headers: { "User-Agent": AUDRA_UA, Accept: "application/json" } },
    4000
  );
  const artist = json?.artists?.[0];
  if (!artist?.id) {
    mbArtistCache.set(key, null);
    return null;
  }
  const genres = Array.isArray(artist.tags)
    ? artist.tags
        .sort((x: any, y: any) => (Number(y.count) || 0) - (Number(x.count) || 0))
        .map((x: any) => String(x.name || "").trim())
        .filter(Boolean)
        .slice(0, 5)
    : [];
  const meta: MusicBrainzArtistMeta = {
    mbid: String(artist.id),
    name: String(artist.name || a),
    country: artist.country ? String(artist.country) : null,
    type: artist.type ? String(artist.type) : null,
    disambiguation: artist.disambiguation ? String(artist.disambiguation) : null,
    beginYear: artist["life-span"]?.begin ? String(artist["life-span"].begin).slice(0, 4) : null,
    genres,
  };
  mbArtistCache.set(key, meta);
  return meta;
}

// =============================================================================
// 3. DEEZER API (Music Discovery, Artist Stats, Related Artists, Cover Fallback)
// =============================================================================

let deezerDiscoveryCache: { data: DeezerDiscoveryBundle; fetchedAt: number } | null = null;

export async function fetchDeezerTrackCover(title: string, artist: string): Promise<string | null> {
  const t = cleanSongTitle(title, artist);
  const a = cleanPrimaryArtist(artist);
  if (t.length < 2 || a.length < 2) return null;
  const queries = [
    `artist:"${a}" track:"${t}"`,
    `${a} ${t.replace(/['’]/g, "")}`,
  ];
  const normA = a.toLowerCase().replace(/[^a-z0-9]/g, "");
  for (const q of queries) {
    const json = await fetchJsonWithTimeout(
      `https://api.deezer.com/search?q=${encodeURIComponent(q)}&limit=3`,
      { headers: { "User-Agent": AUDRA_UA } },
      3500
    );
    const items: any[] = json?.data || [];
    const hit = items.find((item) => {
      const ia = String(item?.artist?.name || "").toLowerCase().replace(/[^a-z0-9]/g, "");
      return !normA || ia.includes(normA) || normA.includes(ia);
    }) || (q.startsWith("artist:") ? items[0] : null);
    const cover = hit?.album?.cover_xl || hit?.album?.cover_big || hit?.album?.cover_medium;
    if (typeof cover === "string" && /^https?:\/\//i.test(cover)) return cover;
  }
  return null;
}

export async function fetchDeezerDiscovery(): Promise<DeezerDiscoveryBundle> {
  if (deezerDiscoveryCache && Date.now() - deezerDiscoveryCache.fetchedAt < 20 * 60 * 1000) {
    return deezerDiscoveryCache.data;
  }

  const [tracksJson, albumsJson, genresJson] = await Promise.all([
    fetchJsonWithTimeout("https://api.deezer.com/chart/0/tracks?limit=16", {}, 4500),
    fetchJsonWithTimeout("https://api.deezer.com/chart/0/albums?limit=12", {}, 4500),
    fetchJsonWithTimeout("https://api.deezer.com/genre", {}, 4500),
  ]);

  const trendingTracks: DesktopTrack[] = (tracksJson?.data || [])
    .filter((t: any) => t?.title && t?.artist?.name)
    .map((t: any): DesktopTrack => ({
      id: `dz_${t.id}`,
      title: String(t.title),
      artist: String(t.artist.name),
      album: String(t.album?.title || "Deezer Global Chart"),
      durationSec: Number(t.duration) || 200,
      source: "YOUTUBE_MUSIC",
      youtubeVideoId: null,
      artworkUrl: t.album?.cover_xl || t.album?.cover_big || t.album?.cover_medium || null,
      codecLabel: "OPUS · 160k · Deezer",
      bitrateKbps: 160,
      sampleRateHz: 48000,
    }));

  const topAlbums: DesktopReleaseCard[] = (albumsJson?.data || [])
    .filter((a: any) => a?.title && a?.artist?.name)
    .map((a: any): DesktopReleaseCard => ({
      id: `dz_alb_${a.id}`,
      title: String(a.title),
      subtitle: `${a.artist.name} · Deezer`,
      artworkUrl: a.cover_xl || a.cover_big || a.cover_medium || null,
      browseId: `dz_album:${a.id}`,
    }));

  const genres: DeezerGenreChip[] = (genresJson?.data || [])
    .filter((g: any) => g?.id && Number(g.id) > 0 && g?.name && g.name !== "All")
    .slice(0, 14)
    .map((g: any) => ({
      id: String(g.id),
      name: String(g.name),
      pictureUrl: g.picture_medium || g.picture || null,
    }));

  const data: DeezerDiscoveryBundle = { trendingTracks, topAlbums, genres };
  if (trendingTracks.length > 0 || topAlbums.length > 0) {
    deezerDiscoveryCache = { data, fetchedAt: Date.now() };
  }
  return data;
}

export async function fetchDeezerAlbumTracks(albumId: string): Promise<DesktopTrack[]> {
  const json = await fetchJsonWithTimeout(
    `https://api.deezer.com/album/${encodeURIComponent(albumId)}`,
    {},
    4500
  );
  if (!json?.tracks?.data) return [];
  const albumTitle = String(json.title || "Album");
  const cover = json.cover_xl || json.cover_big || json.cover_medium || null;
  return (json.tracks.data || []).map((t: any): DesktopTrack => ({
    id: `dz_${t.id}`,
    title: String(t.title || "Untitled"),
    artist: String(t.artist?.name || json.artist?.name || "Artist"),
    album: albumTitle,
    durationSec: Number(t.duration) || 200,
    source: "YOUTUBE_MUSIC",
    youtubeVideoId: null,
    artworkUrl: cover,
    codecLabel: "OPUS · 160k · Deezer",
    bitrateKbps: 160,
    sampleRateHz: 48000,
  }));
}

export async function fetchDeezerGenreTracks(genreId: string, genreName = "Deezer Genre"): Promise<DesktopTrack[]> {
  const json = await fetchJsonWithTimeout(
    `https://api.deezer.com/chart/${encodeURIComponent(genreId)}/tracks?limit=20`,
    {},
    4500
  );
  return (json?.data || [])
    .filter((t: any) => t?.title && t?.artist?.name)
    .map((t: any): DesktopTrack => ({
      id: `dz_${t.id}`,
      title: String(t.title),
      artist: String(t.artist.name),
      album: String(t.album?.title || genreName),
      durationSec: Number(t.duration) || 200,
      source: "YOUTUBE_MUSIC",
      youtubeVideoId: null,
      artworkUrl: t.album?.cover_xl || t.album?.cover_big || t.album?.cover_medium || null,
      codecLabel: "OPUS · 160k · Deezer",
      bitrateKbps: 160,
      sampleRateHz: 48000,
    }));
}

export async function fetchDeezerArtistEnrichment(rawArtist: string): Promise<{
  fans: number;
  avatarUrl: string | null;
  similarArtists: SimilarArtistItem[];
  recommendedTracks: DesktopTrack[];
} | null> {
  const a = cleanPrimaryArtist(rawArtist);
  if (a.length < 2) return null;
  const search = await fetchJsonWithTimeout(
    `https://api.deezer.com/search/artist?q=${encodeURIComponent(a)}&limit=3`,
    {},
    3500
  );
  const artist = search?.data?.[0];
  if (!artist?.id) return null;

  const [relatedJson, topJson] = await Promise.all([
    fetchJsonWithTimeout(`https://api.deezer.com/artist/${artist.id}/related?limit=6`, {}, 3500),
    fetchJsonWithTimeout(`https://api.deezer.com/artist/${artist.id}/top?limit=8`, {}, 3500),
  ]);

  const similarArtists: SimilarArtistItem[] = (relatedJson?.data || [])
    .filter((r: any) => r?.name)
    .map((r: any) => ({
      name: String(r.name),
      artworkUrl: r.picture_medium || r.picture || null,
      source: "Deezer" as const,
    }));

  const recommendedTracks: DesktopTrack[] = (topJson?.data || [])
    .filter((t: any) => t?.title)
    .map((t: any): DesktopTrack => ({
      id: `dz_${t.id}`,
      title: String(t.title),
      artist: String(t.artist?.name || artist.name),
      album: String(t.album?.title || "Top Tracks"),
      durationSec: Number(t.duration) || 200,
      source: "YOUTUBE_MUSIC",
      youtubeVideoId: null,
      artworkUrl: t.album?.cover_xl || t.album?.cover_big || t.album?.cover_medium || null,
      codecLabel: "OPUS · 160k · Deezer",
      bitrateKbps: 160,
      sampleRateHz: 48000,
    }));

  return {
    fans: Number(artist.nb_fan) || 0,
    avatarUrl: artist.picture_xl || artist.picture_big || artist.picture_medium || null,
    similarArtists,
    recommendedTracks,
  };
}

// =============================================================================
// 4. LAST.FM API (Similar Artists & Track Recommendations — optional free API key)
// =============================================================================

export async function fetchLastFmSimilarArtists(
  rawArtist: string,
  apiKey?: string
): Promise<SimilarArtistItem[]> {
  const key = (apiKey || process.env.LASTFM_API_KEY || "").trim();
  const a = cleanPrimaryArtist(rawArtist);
  if (!key || a.length < 2) return [];
  const json = await fetchJsonWithTimeout(
    `https://ws.audioscrobbler.com/2.0/?method=artist.getsimilar&artist=${encodeURIComponent(a)}&api_key=${encodeURIComponent(key)}&format=json&limit=6`,
    { headers: { "User-Agent": AUDRA_UA } },
    3500
  );
  const arr: any[] = json?.similarartists?.artist || [];
  return arr
    .filter((x) => x?.name)
    .map((x) => ({
      name: String(x.name),
      artworkUrl: null,
      source: "Last.fm" as const,
    }));
}

export async function fetchLastFmSimilarTracks(
  title: string,
  artist: string,
  apiKey?: string
): Promise<DesktopTrack[]> {
  const key = (apiKey || process.env.LASTFM_API_KEY || "").trim();
  const t = cleanSongTitle(title, artist);
  const a = cleanPrimaryArtist(artist);
  if (!key || t.length < 2 || a.length < 2) return [];
  const json = await fetchJsonWithTimeout(
    `https://ws.audioscrobbler.com/2.0/?method=track.getsimilar&artist=${encodeURIComponent(a)}&track=${encodeURIComponent(t)}&api_key=${encodeURIComponent(key)}&format=json&limit=10`,
    { headers: { "User-Agent": AUDRA_UA } },
    3500
  );
  const arr: any[] = json?.similartracks?.track || [];
  return arr
    .filter((x) => x?.name && x?.artist?.name)
    .map((x, idx): DesktopTrack => ({
      id: `lfm_${idx}_${String(x.name).toLowerCase().replace(/[^a-z0-9]/g, "")}`,
      title: String(x.name),
      artist: String(x.artist.name),
      album: "Recommended via Last.fm",
      durationSec: Number(x.duration) || 210,
      source: "YOUTUBE_MUSIC",
      youtubeVideoId: null,
      artworkUrl: null,
      codecLabel: "OPUS · 160k · Last.fm",
      bitrateKbps: 160,
      sampleRateHz: 48000,
    }));
}

// =============================================================================
// 5. UNIFIED ENRICHED ARTIST SPOTLIGHT (YouTube Music + MusicBrainz + Deezer + Last.fm)
// =============================================================================

export async function enrichArtistSpotlight(
  base: DesktopArtistSpotlight | null,
  rawArtist: string,
  lastFmApiKey?: string
): Promise<DesktopArtistSpotlight | null> {
  const primary = cleanPrimaryArtist(rawArtist);
  if (!primary) return base;

  const [mb, dz, lfmSim] = await Promise.all([
    fetchMusicBrainzArtist(primary).catch(() => null),
    fetchDeezerArtistEnrichment(primary).catch(() => null),
    fetchLastFmSimilarArtists(primary, lastFmApiKey).catch(() => []),
  ]);

  if (!base && !mb && !dz) return null;

  const mergedSimilar: SimilarArtistItem[] = [];
  const seenSim = new Set<string>([primary.toLowerCase()]);
  for (const item of [...lfmSim, ...(dz?.similarArtists || [])]) {
    const k = item.name.toLowerCase();
    if (seenSim.has(k)) continue;
    seenSim.add(k);
    mergedSimilar.push(item);
    if (mergedSimilar.length >= 6) break;
  }

  const fansLabel =
    dz && dz.fans > 0
      ? `${dz.fans >= 1_000_000 ? `${(dz.fans / 1_000_000).toFixed(1)}M` : dz.fans >= 1_000 ? `${Math.round(dz.fans / 1_000)}K` : dz.fans} fans`
      : null;

  const originBits = [
    mb?.type,
    mb?.country,
    mb?.beginYear ? `Since ${mb.beginYear}` : null,
  ].filter(Boolean);

  const subtitle =
    base?.subtitle && base.subtitle !== "Artist"
      ? base.subtitle
      : [fansLabel, ...originBits].filter(Boolean).join(" · ") || "Artist";

  const genres = mb?.genres || [];
  const sources = [
    base ? "YouTube Music" : null,
    mb ? "MusicBrainz" : null,
    dz ? "Deezer" : null,
    lfmSim.length > 0 ? "Last.fm" : null,
  ].filter(Boolean);

  return {
    name: base?.name || mb?.name || primary,
    subtitle,
    avatarUrl: base?.avatarUrl || dz?.avatarUrl || null,
    description:
      base?.description ||
      (mb?.disambiguation
        ? `${mb.name} — ${mb.disambiguation}.`
        : `Listen to ${primary}'s top tracks, mixes, and radio right inside Audra.`),
    topTracks: base?.topTracks?.length ? base.topTracks : dz?.recommendedTracks || [],
    genres,
    country: mb?.country || undefined,
    similarArtists: mergedSimilar,
    sourceLabel: sources.join(" · "),
  };
}
