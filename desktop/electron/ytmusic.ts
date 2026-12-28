import crypto from "node:crypto";

export interface DesktopTrack {
  id: string;
  title: string;
  artist: string;
  album: string;
  durationSec: number;
  source: "YOUTUBE_MUSIC" | "LOCAL";
  youtubeVideoId?: string | null;
  streamUrl?: string | null;
  localPath?: string | null;
  artworkUrl?: string | null;
  codecLabel: string;
  bitrateKbps?: number;
  sampleRateHz?: number;
  isHiRes?: boolean;
  isVideo?: boolean;
  replayGainTrackDb?: number | null;
  replayGainAlbumDb?: number | null;
  downloadedPath?: string | null;
}

export interface DesktopLyricLine {
  timeSec: number;
  text: string;
}

export interface DesktopReleaseCard {
  id: string;
  title: string;
  subtitle: string;
  artworkUrl: string | null;
  browseId: string;
}

export interface DesktopPersonalizedHome {
  quickPicks: DesktopTrack[];
  mixes: DesktopReleaseCard[];
  playlists: DesktopReleaseCard[];
  likedSongs: DesktopTrack[];
}

export interface DesktopAccountProfile {
  name: string;
  email: string;
  avatarUrl: string | null;
}

export interface DesktopArtistSpotlight {
  name: string;
  subtitle: string;
  avatarUrl: string | null;
  description: string;
  topTracks: DesktopTrack[];
  genres?: string[];
  country?: string;
  similarArtists?: Array<{ name: string; artworkUrl: string | null; source: "Last.fm" | "Deezer" }>;
  sourceLabel?: string;
}

export interface ResolvedStreamInfo {
  streamUrl: string;
  mimeType: string;
  codec: string;
  bitrateKbps: number;
  sampleRateHz: number;
  durationSec: number;
  loudnessDb: number | null;
  cachedAt: number;
}

const WEB_REMIX_VERSION = "1.20260401.01.00";
const YT_WEB_VERSION = "2.20260401.01.00";
const WEB_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36";
export const VISIONOS_UA =
  "com.google.ios.youtube/1.04 (RealityDevice17,1; U; CPU OS 26_6_0 like Mac OS X; en_US)";

const streamCache = new Map<string, ResolvedStreamInfo>();
let cachedVisitorData: string | null = null;
let cachedVisitorDataAt = 0;

export function clearStreamCache(): number {
  const count = streamCache.size;
  streamCache.clear();
  cachedVisitorData = null;
  cachedVisitorDataAt = 0;
  return count;
}

function collectRenderers(node: any, targetKey: string, out: any[]): void {
  if (!node || typeof node !== "object") return;
  if (Array.isArray(node)) {
    for (const item of node) collectRenderers(item, targetKey, out);
    return;
  }
  if (targetKey in node && node[targetKey] && typeof node[targetKey] === "object") {
    out.push(node[targetKey]);
  }
  for (const val of Object.values(node)) {
    collectRenderers(val, targetKey, out);
  }
}

function runsText(obj: any): string {
  if (!obj || typeof obj !== "object") return "";
  if (typeof obj.simpleText === "string") return obj.simpleText.trim();
  if (!Array.isArray(obj.runs)) return "";
  return obj.runs.map((r: any) => String(r?.text || "")).join("").trim();
}

function parseDurationToSeconds(raw: string | null | undefined): number | null {
  if (!raw) return null;
  const parts = raw.trim().split(":").map((p) => Number.parseInt(p, 10));
  if (parts.some((n) => Number.isNaN(n))) return null;
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  return null;
}

function isNoiseSubtitle(t: string): boolean {
  const s = t.trim().toLowerCase();
  return (
    !s ||
    s === "•" ||
    s === "·" ||
    s === "&" ||
    s === "," ||
    s === "-" ||
    s === "song" ||
    s === "video" ||
    s === "episode" ||
    s === "single" ||
    s === "ep" ||
    s === "album"
  );
}

/**
 * Bullet-aware subtitle parser matching Audra Android — keeps multi-artist credits like
 * `gaspari & Uncle Dags` intact without truncating co-artists into the album field.
 */
function parseSubtitleRuns(runs: any[]): { artist: string | null; album: string | null; durationSec: number | null } {
  if (!Array.isArray(runs) || runs.length === 0) {
    return { artist: null, album: null, durationSec: null };
  }
  const segments: { text: string; isArtist: boolean; isAlbum: boolean }[] = [];
  let buf = "";
  let isArtist = false;
  let isAlbum = false;
  const flush = () => {
    const txt = buf.trim();
    if (txt) segments.push({ text: txt, isArtist, isAlbum });
    buf = "";
    isArtist = false;
    isAlbum = false;
  };
  for (const run of runs) {
    const raw = String(run?.text || "");
    const tr = raw.trim();
    if (tr === "•" || tr === "·") {
      flush();
      continue;
    }
    const pt = String(
      run?.navigationEndpoint?.browseEndpoint?.browseEndpointContextSupportedConfigs?.browseEndpointContextMusicConfig
        ?.pageType || ""
    );
    if (pt.includes("ARTIST") || pt.includes("USER_CHANNEL")) isArtist = true;
    else if (pt.includes("ALBUM")) isAlbum = true;
    buf += raw;
  }
  flush();

  const durRe = /^\d{1,2}:\d{2}(:\d{2})?$/;
  let durationSec: number | null = null;
  const meaningful: typeof segments = [];
  for (const seg of segments) {
    if (isNoiseSubtitle(seg.text)) continue;
    if (durRe.test(seg.text)) {
      durationSec = parseDurationToSeconds(seg.text);
      continue;
    }
    if (/plays|views/i.test(seg.text) || /^\d{4}$/.test(seg.text)) continue;
    meaningful.push(seg);
  }
  const artistSeg = meaningful.find((s) => s.isArtist) || meaningful.find((s) => !s.isAlbum) || meaningful[0];
  const albumSeg = meaningful.find((s) => s.isAlbum && s !== artistSeg) || meaningful.find((s) => s !== artistSeg);
  return {
    artist: artistSeg?.text || null,
    album: albumSeg?.text || null,
    durationSec,
  };
}

function extractVideoId(item: any): string | null {
  const candidates = [
    item?.playlistItemData?.videoId,
    item?.navigationEndpoint?.watchEndpoint?.videoId,
    item?.overlay?.musicItemThumbnailOverlayRenderer?.content?.musicPlayButtonRenderer?.playNavigationEndpoint
      ?.watchEndpoint?.videoId,
    item?.flexColumns?.[0]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs?.[0]?.navigationEndpoint
      ?.watchEndpoint?.videoId,
  ];
  for (const c of candidates) {
    if (typeof c === "string" && c.trim().length >= 8) return c.trim();
  }
  return null;
}

function extractBestThumb(item: any, videoId: string): string {
  const thumbs: any[] = [];
  collectRenderers(item, "thumbnails", []);
  const arr =
    item?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails ||
    item?.thumbnail?.thumbnails ||
    thumbs;
  if (Array.isArray(arr) && arr.length > 0) {
    const best = arr[arr.length - 1]?.url;
    if (typeof best === "string" && best.startsWith("https://")) {
      return best.replace(/=w\d+-h\d+/, "=w544-h544");
    }
  }
  return `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`;
}

function parseMusicListItem(item: any): DesktopTrack | null {
  const videoId = extractVideoId(item);
  if (!videoId) return null;
  const cols = item?.flexColumns;
  if (!Array.isArray(cols) || cols.length === 0) return null;
  const title = runsText(cols[0]?.musicResponsiveListItemFlexColumnRenderer?.text);
  if (!title) return null;

  const subRuns = cols[1]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs || [];
  const parsed = parseSubtitleRuns(subRuns);
  const fixedDurText = runsText(item?.fixedColumns?.[0]?.musicResponsiveListItemFixedColumnRenderer?.text);
  const durationSec = parsed.durationSec || parseDurationToSeconds(fixedDurText) || 210;

  return {
    id: `yt_${videoId}`,
    title,
    artist: parsed.artist || "YouTube Music",
    album: parsed.album || "YouTube Music",
    durationSec,
    source: "YOUTUBE_MUSIC",
    youtubeVideoId: videoId,
    artworkUrl: extractBestThumb(item, videoId),
    codecLabel: "OPUS · 160k",
    bitrateKbps: 160,
    sampleRateHz: 48000,
  };
}

let currentYtAuthCookie: string | null = null;

export function setYouTubeAuthCookie(cookie: string | null): void {
  currentYtAuthCookie = cookie?.trim() || null;
}

export function parseCookieMap(cookie: string): Record<string, string> {
  const map: Record<string, string> = {};
  for (const part of cookie.split(";")) {
    const trimmed = part.trim();
    const eq = trimmed.indexOf("=");
    if (eq > 0) {
      map[trimmed.slice(0, eq).trim()] = trimmed.slice(eq + 1).trim();
    }
  }
  return map;
}

export function isValidYouTubeAuthCookie(cookie: string | null): boolean {
  if (!cookie?.trim()) return false;
  const map = parseCookieMap(cookie);
  const hasSapisid = Boolean(map["SAPISID"] || map["__Secure-3PAPISID"] || map["__Secure-1PAPISID"]);
  const hasSession = Boolean(
    map["SID"] || map["__Secure-3PSID"] || map["__Secure-1PSID"] || map["LOGIN_INFO"]
  );
  return hasSapisid && hasSession;
}

function buildSapisidHash(cookie: string, origin = "https://music.youtube.com"): string | null {
  const map = parseCookieMap(cookie);
  const sapisid = map["SAPISID"] || map["__Secure-3PAPISID"] || map["__Secure-1PAPISID"];
  if (!sapisid) return null;
  const unixSec = Math.floor(Date.now() / 1000);
  const sha1 = crypto.createHash("sha1").update(`${unixSec} ${sapisid} ${origin}`, "utf8").digest("hex");
  return `SAPISIDHASH ${unixSec}_${sha1}`;
}

async function ytmPost(
  endpoint: string,
  payload: Record<string, unknown>,
  cookieOverride?: string | null
): Promise<any | null> {
  const activeCookie = cookieOverride !== undefined ? cookieOverride : currentYtAuthCookie;
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    "User-Agent": WEB_UA,
    Origin: "https://music.youtube.com",
    Referer: "https://music.youtube.com/",
    "Accept-Language": "en-US,en;q=0.9",
    "X-YouTube-Client-Name": "67",
    "X-YouTube-Client-Version": WEB_REMIX_VERSION,
  };
  if (activeCookie) {
    headers["Cookie"] = activeCookie;
    headers["X-Origin"] = "https://music.youtube.com";
    headers["X-Goog-AuthUser"] = "0";
    const auth = buildSapisidHash(activeCookie);
    if (auth) headers["Authorization"] = auth;
  } else {
    headers["Cookie"] = "SOCS=CAI";
  }
  try {
    const res = await fetch(`https://music.youtube.com/youtubei/v1/${endpoint}?prettyPrint=false`, {
      method: "POST",
      headers,
      body: JSON.stringify(payload),
    });
    if (!res.ok) return null;
    return await res.json();
  } catch {
    return null;
  }
}

export async function searchYouTubeMusic(
  query: string,
  gl = "PH",
  limit = 20,
  preferMusicOnly = true
): Promise<DesktopTrack[]> {
  const trimmed = query.trim();
  if (!trimmed) return [];

  const seen = new Set<string>();
  const out: DesktopTrack[] = [];
  const absorb = (tracks: DesktopTrack[]) => {
    for (const t of tracks) {
      const k = t.youtubeVideoId || t.id;
      if (!seen.has(k)) {
        seen.add(k);
        out.push(t);
      }
    }
  };

  // 1) Songs search + Unfiltered General search in parallel
  const [songsRoot, generalRoot] = await Promise.all([
    ytmPost("search", {
      context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
      query: trimmed,
      params: "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D",
    }),
    ytmPost("search", {
      context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
      query: trimmed,
    }),
  ]);

  if (songsRoot) {
    const items: any[] = [];
    collectRenderers(songsRoot, "musicResponsiveListItemRenderer", items);
    absorb(items.map(parseMusicListItem).filter(Boolean) as DesktopTrack[]);
  }
  if (!preferMusicOnly || out.length < 8) {
    if (generalRoot) {
      const items: any[] = [];
      collectRenderers(generalRoot, "musicResponsiveListItemRenderer", items);
      absorb(items.map(parseMusicListItem).filter(Boolean) as DesktopTrack[]);
    }
  }

  // 2) YouTube Videos fallback (always included when preferMusicOnly=false, or sparse fallback)
  if (!preferMusicOnly || out.length < 4) {
    try {
      const res = await fetch("https://www.youtube.com/youtubei/v1/search?prettyPrint=false", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "User-Agent": WEB_UA,
          Origin: "https://www.youtube.com",
          Referer: "https://www.youtube.com/",
          "X-YouTube-Client-Name": "1",
          "X-YouTube-Client-Version": YT_WEB_VERSION,
          Cookie: "SOCS=CAI",
        },
        body: JSON.stringify({
          context: { client: { clientName: "WEB", clientVersion: YT_WEB_VERSION, hl: "en", gl } },
          query: trimmed,
          params: "EgIQAQ%3D%3D",
        }),
      });
      if (res.ok) {
        const root = await res.json();
        const videos: any[] = [];
        collectRenderers(root, "videoRenderer", videos);
        const mapped: DesktopTrack[] = [];
        for (const v of videos) {
          const vid = String(v?.videoId || "").trim();
          const title = runsText(v?.title);
          const dur = parseDurationToSeconds(v?.lengthText?.simpleText || runsText(v?.lengthText));
          if (!vid || !title || !dur || dur < 20 || dur > 7200) continue;
          mapped.push({
            id: `yt_${vid}`,
            title,
            artist: runsText(v?.ownerText) || runsText(v?.longBylineText) || "YouTube",
            album: "YouTube Video",
            durationSec: dur,
            source: "YOUTUBE_MUSIC",
            youtubeVideoId: vid,
            artworkUrl: `https://i.ytimg.com/vi/${vid}/hqdefault.jpg`,
            codecLabel: "OPUS · 160k",
            bitrateKbps: 160,
            sampleRateHz: 48000,
            isVideo: true,
          });
        }
        absorb(mapped);
      }
    } catch {
      // ignore
    }
  }

  return out.slice(0, limit);
}

export async function fetchTopCharts(gl = "PH"): Promise<{ title: string; tracks: DesktopTrack[] }[]> {
  const browseIds: { title: string; browseId: string }[] = [
    {
      title: gl.toUpperCase() === "PH" ? "Top Songs — Philippines" : "Top Songs — Regional",
      browseId:
        gl.toUpperCase() === "PH"
          ? "VLPL4fGSI1pDJn4TGgtEDLeFOonvba_jrsdc"
          : "VLPL4fGSI1pDJn6O1LS0XSdF3RyO0Rq_LDeI",
    },
    {
      title: "Global Top Hits",
      browseId: "VLPL4fGSI1pDJn6puJdseH2Rt9sMvt9E2M4i",
    },
  ];

  const results = await Promise.all(
    browseIds.map(async ({ title, browseId }) => {
      const root = await ytmPost("browse", {
        context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
        browseId,
      });
      if (!root) return { title, tracks: [] };
      const items: any[] = [];
      collectRenderers(root, "musicResponsiveListItemRenderer", items);
      const seen = new Set<string>();
      const tracks: DesktopTrack[] = [];
      for (const it of items) {
        if (tracks.length >= 25) break;
        const t = parseMusicListItem(it);
        if (t && t.youtubeVideoId && !seen.has(t.youtubeVideoId)) {
          seen.add(t.youtubeVideoId);
          tracks.push(t);
        }
      }
      return { title, tracks };
    })
  );

  return results.filter((r) => r.tracks.length > 0);
}

export async function fetchSongRadio(videoId: string, gl = "PH", limit = 20): Promise<DesktopTrack[]> {
  if (!videoId) return [];
  const root = await ytmPost("next", {
    context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
    videoId,
    playlistId: `RDAMVM${videoId}`,
    isAudioOnly: true,
    enablePersistentPlaylistPanel: true,
  });
  if (!root) return [];

  const panels: any[] = [];
  collectRenderers(root, "playlistPanelVideoRenderer", panels);
  const out: DesktopTrack[] = [];
  const seen = new Set<string>([videoId]);
  for (const p of panels) {
    if (out.length >= limit) break;
    const vid = String(p?.videoId || "").trim();
    const title = runsText(p?.title);
    if (!vid || !title || seen.has(vid)) continue;
    seen.add(vid);
    const parsedSub = parseSubtitleRuns(p?.longBylineText?.runs || p?.shortBylineText?.runs || []);
    const dur = parseDurationToSeconds(runsText(p?.lengthText)) || 210;
    const thumbs = p?.thumbnail?.thumbnails;
    const art =
      Array.isArray(thumbs) && thumbs.length > 0
        ? String(thumbs[thumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
        : `https://i.ytimg.com/vi/${vid}/hqdefault.jpg`;
    out.push({
      id: `yt_${vid}`,
      title,
      artist: parsedSub.artist || runsText(p?.shortBylineText) || "YouTube Music",
      album: parsedSub.album || "Radio Mix",
      durationSec: dur,
      source: "YOUTUBE_MUSIC",
      youtubeVideoId: vid,
      artworkUrl: art,
      codecLabel: "OPUS · 160k",
      bitrateKbps: 160,
      sampleRateHz: 48000,
    });
  }
  return out;
}

async function getVisionOsVisitorData(gl = "PH"): Promise<string | null> {
  if (cachedVisitorData && Date.now() - cachedVisitorDataAt < 25 * 60 * 1000) {
    return cachedVisitorData;
  }
  try {
    const res = await fetch("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "User-Agent": VISIONOS_UA,
        "X-Goog-Api-Format-Version": "2",
      },
      body: JSON.stringify({
        context: {
          client: {
            clientName: "VISIONOS",
            clientVersion: "1.04",
            clientScreen: "WATCH",
            platform: "MOBILE",
            deviceMake: "Apple",
            deviceModel: "RealityDevice17,1",
            osName: "visionOS",
            osVersion: "26.6.0.23O770",
            hl: "en",
            gl,
            utcOffsetMinutes: 0,
          },
        },
      }),
    });
    if (!res.ok) return null;
    const json: any = await res.json();
    const vd = json?.responseContext?.visitorData;
    if (typeof vd === "string" && vd.trim()) {
      cachedVisitorData = vd.trim();
      cachedVisitorDataAt = Date.now();
      return cachedVisitorData;
    }
  } catch {
    // ignore
  }
  return null;
}

export async function resolveAudioStream(
  videoId: string,
  forceRefresh = false,
  gl = "PH",
  maxBitrateKbps = 99999,
  preferM4a = false
): Promise<ResolvedStreamInfo | null> {
  const capKbps = Number.isFinite(maxBitrateKbps) && maxBitrateKbps > 0 ? Math.round(maxBitrateKbps) : 99999;
  const cacheKey = `${videoId}_${capKbps}_${preferM4a ? "m4a" : "max"}`;
  if (!forceRefresh) {
    const cached = streamCache.get(cacheKey);
    if (cached && Date.now() - cached.cachedAt < 40 * 60 * 1000) {
      return cached;
    }
  } else {
    for (const k of Array.from(streamCache.keys())) {
      if (k.startsWith(`${videoId}_`)) streamCache.delete(k);
    }
    cachedVisitorData = null;
  }

  const vd = await getVisionOsVisitorData(gl);
  const cpn = crypto.randomBytes(12).toString("base64url").slice(0, 16);
  const tParam = crypto.randomBytes(9).toString("base64url").slice(0, 12);

  try {
    const res = await fetch(`https://www.youtube.com/youtubei/v1/player?prettyPrint=false&t=${tParam}&id=${videoId}`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "User-Agent": VISIONOS_UA,
        "X-Goog-Api-Format-Version": "2",
      },
      body: JSON.stringify({
        videoId,
        cpn,
        contentCheckOk: true,
        racyCheckOk: true,
        context: {
          client: {
            clientName: "VISIONOS",
            clientVersion: "1.04",
            clientScreen: "WATCH",
            platform: "MOBILE",
            deviceMake: "Apple",
            deviceModel: "RealityDevice17,1",
            osName: "visionOS",
            osVersion: "26.6.0.23O770",
            hl: "en",
            gl,
            utcOffsetMinutes: 0,
            ...(vd ? { visitorData: vd } : {}),
          },
        },
      }),
    });
    if (!res.ok) return null;
    const root: any = await res.json();
    if (root?.playabilityStatus?.status !== "OK") return null;

    const adaptive: any[] = root?.streamingData?.adaptiveFormats || [];
    const audioFormats = adaptive.filter(
      (fmt) => String(fmt?.mimeType || "").startsWith("audio/") && Boolean(fmt?.url)
    );
    if (audioFormats.length === 0) return null;

    const capBps = capKbps >= 1000 ? Infinity : capKbps * 1000 * 1.15;
    const eligible = audioFormats.filter((fmt) => Number(fmt.averageBitrate || fmt.bitrate || 128000) <= capBps);
    const pool = eligible.length > 0 ? eligible : audioFormats;

    let best: any = null;
    let bestScore = -1;
    for (const fmt of pool) {
      const mime = String(fmt?.mimeType || "");
      const bitrate = Number(fmt.averageBitrate || fmt.bitrate || 128000);
      const isOpus = /opus|webm/i.test(mime);
      const isMp4 = /mp4|m4a/i.test(mime);
      const score =
        eligible.length === 0 && Number.isFinite(capBps)
          ? -bitrate
          : bitrate + (preferM4a ? (isMp4 ? 500000 : isOpus ? 10000 : 0) : isOpus ? 25000 : isMp4 ? 15000 : 0);
      if (best === null || score > bestScore) {
        bestScore = score;
        best = fmt;
      }
    }
    if (!best?.url) return null;

    const mime = String(best.mimeType).split(";")[0].trim();
    const isOpus = /opus|webm/i.test(mime);
    const info: ResolvedStreamInfo = {
      streamUrl: String(best.url),
      mimeType: mime,
      codec: isOpus ? "OPUS" : "AAC",
      bitrateKbps: Math.max(48, Math.round(Number(best.averageBitrate || best.bitrate || 128000) / 1000)),
      sampleRateHz: Number(best.audioSampleRate) || (isOpus ? 48000 : 44100),
      durationSec: Number(root?.videoDetails?.lengthSeconds) || 0,
      loudnessDb:
        typeof root?.playerConfig?.audioConfig?.loudnessDb === "number"
          ? root.playerConfig.audioConfig.loudnessDb
          : null,
      cachedAt: Date.now(),
    };
    streamCache.set(cacheKey, info);
    return info;
  } catch {
    return null;
  }
}

export async function fetchSyncedLyrics(
  title: string,
  artist: string,
  durationSec: number
): Promise<DesktopLyricLine[]> {
  const cleanTitle = title.replace(/\([^)]*\)|\[[^\]]*\]/g, "").trim();
  const cleanArtist = artist.split(/,|&|feat\.|ft\./i)[0].trim();
  if (!cleanTitle) return [];

  try {
    const qs = new URLSearchParams({
      track_name: cleanTitle,
      artist_name: cleanArtist,
      ...(durationSec > 0 ? { duration: String(Math.round(durationSec)) } : {}),
    });
    const res = await fetch(`https://lrclib.net/api/get?${qs.toString()}`, {
      headers: { "User-Agent": "AudraDesktop/1.2 (https://audra-player.vercel.app)" },
    });
    let data: any = res.ok ? await res.json() : null;
    if (!data?.syncedLyrics) {
      const sRes = await fetch(
        `https://lrclib.net/api/search?q=${encodeURIComponent(`${cleanTitle} ${cleanArtist}`)}`,
        { headers: { "User-Agent": "AudraDesktop/1.2 (https://audra-player.vercel.app)" } }
      );
      if (sRes.ok) {
        const arr: any[] = await sRes.json();
        data = arr.find((x) => typeof x?.syncedLyrics === "string" && x.syncedLyrics.trim()) || arr[0];
      }
    }
    const rawLrc = String(data?.syncedLyrics || "");
    if (!rawLrc) return [];
    const lines: DesktopLyricLine[] = [];
    for (const line of rawLrc.split(/\r?\n/)) {
      const m = line.trim().match(/^\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]\s*(.*)$/);
      if (!m) continue;
      const mins = Number.parseInt(m[1], 10);
      const secs = Number.parseInt(m[2], 10);
      const frac = m[3] ? Number.parseInt(m[3].padEnd(3, "0"), 10) / 1000 : 0;
      const text = m[4].trim();
      if (text) lines.push({ timeSec: mins * 60 + secs + frac, text });
    }
    return lines.sort((a, b) => a.timeSec - b.timeSec);
  } catch {
    return [];
  }
}

export async function fetchNewReleases(gl = "PH", limit = 12): Promise<DesktopReleaseCard[]> {
  const root = await ytmPost("browse", {
    context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
    browseId: "FEmusic_new_releases",
  });
  if (!root) return [];
  const cards: any[] = [];
  collectRenderers(root, "musicTwoRowItemRenderer", cards);
  const out: DesktopReleaseCard[] = [];
  const seen = new Set<string>();
  for (const c of cards) {
    if (out.length >= limit) break;
    const title = runsText(c?.title);
    const subtitle = runsText(c?.subtitle);
    const browseId = String(c?.navigationEndpoint?.browseEndpoint?.browseId || "").trim();
    if (!title || !browseId || seen.has(browseId)) continue;
    seen.add(browseId);
    const thumbs = c?.thumbnailRenderer?.musicThumbnailRenderer?.thumbnail?.thumbnails;
    const art =
      Array.isArray(thumbs) && thumbs.length > 0
        ? String(thumbs[thumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
        : null;
    out.push({ id: `rel_${browseId}`, title, subtitle: subtitle || "New Release", artworkUrl: art, browseId });
  }
  return out;
}

export async function fetchCollectionTracks(browseId: string, gl = "PH", limit = 30): Promise<DesktopTrack[]> {
  if (!browseId) return [];
  const resolved = /^(PL|RD|OL)/.test(browseId) ? `VL${browseId}` : browseId;
  const root = await ytmPost("browse", {
    context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
    browseId: resolved,
  });
  if (!root) return [];
  const items: any[] = [];
  collectRenderers(root, "musicResponsiveListItemRenderer", items);
  const seen = new Set<string>();
  const out: DesktopTrack[] = [];
  // Fallback header art for albums where individual tracks omit thumbnails
  const headers: any[] = [];
  collectRenderers(root, "musicResponsiveHeaderRenderer", headers);
  collectRenderers(root, "musicDetailHeaderRenderer", headers);
  const hThumbs = headers[0]?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails;
  const headerArt =
    Array.isArray(hThumbs) && hThumbs.length > 0
      ? String(hThumbs[hThumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
      : null;

  for (const it of items) {
    if (out.length >= limit) break;
    const t = parseMusicListItem(it);
    if (!t || !t.youtubeVideoId || seen.has(t.youtubeVideoId)) continue;
    seen.add(t.youtubeVideoId);
    out.push({
      ...t,
      artworkUrl: t.artworkUrl && !t.artworkUrl.includes("hqdefault") ? t.artworkUrl : headerArt || t.artworkUrl,
    });
  }

  // Fallback for personalized YouTube Music Mixes (RDCLAK / RDTMAK / RDAM / PL) served via /next panel
  const rawPlId = browseId.replace(/^VL/, "");
  if (out.length < 2 && /^(RD|PL|OLAK|LM|LL)/.test(rawPlId)) {
    const nextRoot = await ytmPost("next", {
      context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
      playlistId: rawPlId,
      isAudioOnly: true,
      enablePersistentPlaylistPanel: true,
    });
    if (nextRoot) {
      const panels: any[] = [];
      collectRenderers(nextRoot, "playlistPanelVideoRenderer", panels);
      for (const p of panels) {
        if (out.length >= limit) break;
        const vid = String(p?.videoId || "").trim();
        const title = runsText(p?.title);
        if (!vid || !title || seen.has(vid)) continue;
        seen.add(vid);
        const parsedSub = parseSubtitleRuns(p?.longBylineText?.runs || p?.shortBylineText?.runs || []);
        const dur = parseDurationToSeconds(runsText(p?.lengthText)) || 210;
        const thumbs = p?.thumbnail?.thumbnails;
        const art =
          Array.isArray(thumbs) && thumbs.length > 0
            ? String(thumbs[thumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
            : `https://i.ytimg.com/vi/${vid}/hqdefault.jpg`;
        out.push({
          id: `yt_${vid}`,
          title,
          artist: parsedSub.artist || runsText(p?.shortBylineText) || "YouTube Music",
          album: parsedSub.album || "Audra Mix",
          durationSec: dur,
          source: "YOUTUBE_MUSIC",
          youtubeVideoId: vid,
          artworkUrl: art,
          codecLabel: "OPUS · 160k",
          bitrateKbps: 160,
          sampleRateHz: 48000,
        });
      }
    }
  }
  return out;
}

const artistSpotlightCache = new Map<string, DesktopArtistSpotlight>();

export async function fetchArtistSpotlight(rawArtist: string, gl = "PH"): Promise<DesktopArtistSpotlight | null> {
  const primary = rawArtist.split(/,|&|feat\.|ft\.|•|·/i)[0].trim();
  if (!primary || primary.toLowerCase() === "youtube music" || primary.toLowerCase() === "local artist") {
    return null;
  }
  const cacheKey = primary.toLowerCase();
  const cached = artistSpotlightCache.get(cacheKey);
  if (cached) return cached;

  try {
    const searchRoot = await ytmPost("search", {
      context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
      query: primary,
      params: "EgWKAQIgAWoKEAkQBRAKEAMQBA%3D%3D",
    });
    const items: any[] = [];
    if (searchRoot) collectRenderers(searchRoot, "musicResponsiveListItemRenderer", items);
    const firstArtist = items[0];
    const browseId = String(firstArtist?.navigationEndpoint?.browseEndpoint?.browseId || "").trim();
    const fallbackName = runsText(firstArtist?.flexColumns?.[0]?.musicResponsiveListItemFlexColumnRenderer?.text) || primary;
    const fallbackSub = runsText(firstArtist?.flexColumns?.[1]?.musicResponsiveListItemFlexColumnRenderer?.text) || "Artist";
    const fallbackThumbs = firstArtist?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails;
    const fallbackAvatar =
      Array.isArray(fallbackThumbs) && fallbackThumbs.length > 0
        ? String(fallbackThumbs[fallbackThumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
        : null;

    let name = fallbackName;
    let subtitle = fallbackSub;
    let avatarUrl = fallbackAvatar;
    let description = "";
    const topTracks: DesktopTrack[] = [];

    if (browseId.startsWith("UC")) {
      const prof = await ytmPost("browse", {
        context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } },
        browseId,
      });
      if (prof) {
        const hdr = prof?.header?.musicImmersiveHeaderRenderer || prof?.header?.musicVisualHeaderRenderer;
        if (hdr) {
          name = runsText(hdr.title) || name;
          description = runsText(hdr.description) || "";
          const monthly = runsText(hdr.monthlyListenerCount) || runsText(hdr.subscriptionButton?.subscribeButtonRenderer?.longSubscriberCountText);
          if (monthly) subtitle = monthly;
          const hThumbs = hdr.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails;
          if (Array.isArray(hThumbs) && hThumbs.length > 0) {
            avatarUrl = String(hThumbs[hThumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w720-h720");
          }
        }
        const songItems: any[] = [];
        collectRenderers(prof, "musicResponsiveListItemRenderer", songItems);
        const seen = new Set<string>();
        for (const si of songItems) {
          if (topTracks.length >= 8) break;
          const parsed = parseMusicListItem(si);
          if (parsed && parsed.youtubeVideoId && !seen.has(parsed.youtubeVideoId)) {
            seen.add(parsed.youtubeVideoId);
            topTracks.push(parsed);
          }
        }
      }
    }

    const result: DesktopArtistSpotlight = {
      name,
      subtitle,
      avatarUrl,
      description: description || `Listen to ${name}'s top tracks, mixes, and radio right inside Audra.`,
      topTracks,
    };
    artistSpotlightCache.set(cacheKey, result);
    return result;
  } catch {
    return null;
  }
}

export async function fetchYouTubeAccountProfile(cookie: string): Promise<DesktopAccountProfile | null> {
  const root = await ytmPost(
    "account/account_menu",
    { context: { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl: "PH" } } },
    cookie
  );
  if (!root) return null;
  const headers: any[] = [];
  collectRenderers(root, "activeAccountHeaderRenderer", headers);
  const h = headers[0];
  if (!h) return null;
  const name = runsText(h.accountName) || "YouTube Music User";
  const email = runsText(h.email) || runsText(h.channelHandle) || "";
  const thumbs = h.accountPhoto?.thumbnails;
  const avatarUrl =
    Array.isArray(thumbs) && thumbs.length > 0 ? String(thumbs[thumbs.length - 1]?.url || "") || null : null;
  return { name, email, avatarUrl };
}

/**
 * Fetches per-user personalized YouTube Music Home (Quick Picks + Mixed For You / Daily Mixes),
 * Liked Songs, and User Playlists using the user's authenticated SAPISIDHASH cookie.
 */
export async function fetchPersonalizedYouTubeData(
  cookie: string,
  gl = "PH"
): Promise<DesktopPersonalizedHome> {
  const ctx = { client: { clientName: "WEB_REMIX", clientVersion: WEB_REMIX_VERSION, hl: "en", gl } };
  const [homeRoot, likedRoot, playlistsRoot] = await Promise.all([
    ytmPost("browse", { context: ctx, browseId: "FEmusic_home" }, cookie),
    ytmPost("browse", { context: ctx, browseId: "FEmusic_liked_videos" }, cookie),
    ytmPost("browse", { context: ctx, browseId: "FEmusic_liked_playlists" }, cookie),
  ]);

  // 1) Personalized Quick Picks songs from Home
  const quickPicks: DesktopTrack[] = [];
  const seenQp = new Set<string>();
  if (homeRoot) {
    const songItems: any[] = [];
    collectRenderers(homeRoot, "musicResponsiveListItemRenderer", songItems);
    for (const it of songItems) {
      if (quickPicks.length >= 24) break;
      const t = parseMusicListItem(it);
      if (t?.youtubeVideoId && !seenQp.has(t.youtubeVideoId)) {
        seenQp.add(t.youtubeVideoId);
        quickPicks.push(t);
      }
    }
  }

  // 2) Personalized Mixes & Recommended Playlists from Home (`musicTwoRowItemRenderer`)
  const mixes: DesktopReleaseCard[] = [];
  const seenMix = new Set<string>();
  if (homeRoot) {
    const cards: any[] = [];
    collectRenderers(homeRoot, "musicTwoRowItemRenderer", cards);
    for (const c of cards) {
      if (mixes.length >= 16) break;
      const title = runsText(c?.title);
      const subtitle = runsText(c?.subtitle);
      const browseId = String(c?.navigationEndpoint?.browseEndpoint?.browseId || "").trim();
      const watchPlaylistId = String(
        c?.navigationEndpoint?.watchPlaylistEndpoint?.playlistId ||
          c?.navigationEndpoint?.watchEndpoint?.playlistId ||
          ""
      ).trim();
      const resolvedBrowseId = browseId || (watchPlaylistId ? `VL${watchPlaylistId}` : "");
      if (!title || !resolvedBrowseId || seenMix.has(resolvedBrowseId)) continue;
      if (resolvedBrowseId.startsWith("UC")) continue; // skip artist-only cards in mixes shelf
      seenMix.add(resolvedBrowseId);
      const thumbs = c?.thumbnailRenderer?.musicThumbnailRenderer?.thumbnail?.thumbnails;
      const art =
        Array.isArray(thumbs) && thumbs.length > 0
          ? String(thumbs[thumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
          : null;
      mixes.push({
        id: `yt_mix_${resolvedBrowseId}`,
        title,
        subtitle: subtitle || "Made for you",
        artworkUrl: art,
        browseId: resolvedBrowseId,
      });
    }
  }

  // 3) User's Liked Songs
  const likedSongs: DesktopTrack[] = [];
  const seenLiked = new Set<string>();
  if (likedRoot) {
    const items: any[] = [];
    collectRenderers(likedRoot, "musicResponsiveListItemRenderer", items);
    for (const it of items) {
      if (likedSongs.length >= 60) break;
      const t = parseMusicListItem(it);
      if (t?.youtubeVideoId && !seenLiked.has(t.youtubeVideoId)) {
        seenLiked.add(t.youtubeVideoId);
        likedSongs.push(t);
      }
    }
  }

  // 4) User's YouTube Music Playlists
  const playlists: DesktopReleaseCard[] = [];
  const seenPl = new Set<string>();
  if (playlistsRoot) {
    const cards: any[] = [];
    collectRenderers(playlistsRoot, "musicTwoRowItemRenderer", cards);
    for (const c of cards) {
      const browseId = String(c?.navigationEndpoint?.browseEndpoint?.browseId || "").trim();
      if (!browseId || browseId === "FEplaylist_aggregation" || browseId === "FEmusic_liked_videos") continue;
      if (seenPl.has(browseId)) continue;
      const title = runsText(c?.title);
      if (!title) continue;
      seenPl.add(browseId);
      const subtitle = runsText(c?.subtitle) || "YouTube Music Playlist";
      const thumbs = c?.thumbnailRenderer?.musicThumbnailRenderer?.thumbnail?.thumbnails;
      const art =
        Array.isArray(thumbs) && thumbs.length > 0
          ? String(thumbs[thumbs.length - 1]?.url || "").replace(/=w\d+-h\d+/, "=w544-h544")
          : null;
      playlists.push({
        id: `yt_pl_${browseId}`,
        title,
        subtitle,
        artworkUrl: art,
        browseId,
      });
    }
  }

  return { quickPicks, mixes, playlists, likedSongs };
}

/**
 * Verified YouTube Music track matcher for Spotify playlist tracks (strict title + artist + duration check).
 */
export async function findVerifiedYouTubeTrackMatch(
  title: string,
  artist: string,
  expectedDurationSec = 0,
  gl = "PH"
): Promise<DesktopTrack | null> {
  const norm = (s: string) =>
    s
      .toLowerCase()
      .replace(/\([^)]*\)|\[[^\]]*\]/g, " ")
      .replace(/[^a-z0-9]+/g, " ")
      .trim();
  const targetTitle = norm(title);
  const compactTarget = targetTitle.replace(/\s+/g, "");
  const targetArtists = artist
    .split(/\s*,\s*|\s+&\s+|\s+(?:feat\.?|ft\.?)\s+/i)
    .map((a) => norm(a))
    .filter(Boolean);
  const primaryArtist = artist.split(/,|&|feat\./i)[0].trim();

  const candidates = await searchYouTubeMusic(`${title} ${primaryArtist}`, gl, 10);
  let best: DesktopTrack | null = null;
  let bestScore = -9999;

  for (let i = 0; i < candidates.length; i++) {
    const c = candidates[i];
    if (!c.youtubeVideoId) continue;
    const ct = norm(c.title);
    const cc = ct.replace(/\s+/g, "");
    let titleScore = 0;
    if (ct === targetTitle || (compactTarget.length >= 3 && cc === compactTarget)) titleScore = 76;
    else if (targetTitle.length >= 2 && ` ${ct} `.includes(` ${targetTitle} `)) titleScore = 58;
    else if (compactTarget.length >= 5 && cc.includes(compactTarget)) titleScore = 52;
    if (titleScore <= 0) continue; // HARD REJECT unrelated tracks!

    const ca = norm(c.artist);
    const artistMatched =
      targetArtists.length === 0 ||
      targetArtists.some((a) => ` ${ca} `.includes(` ${a} `) || ` ${ct} `.includes(` ${a} `));
    if (!artistMatched) continue;

    let durScore = 0;
    if (expectedDurationSec >= 30 && c.durationSec > 0) {
      const diff = Math.abs(c.durationSec - expectedDurationSec);
      if (diff > 90 && c.durationSec > expectedDurationSec * 2) continue;
      durScore = diff <= 5 ? 24 : diff <= 15 ? 12 : diff > 45 ? -30 : 0;
    }

    const low = `${c.title} ${c.artist}`.toLowerCase();
    let penalty = 0;
    if (/instrumental|karaoke|sped up|slowed|cover/.test(low) && !/instrumental|karaoke|sped up|slowed|cover/.test(title.toLowerCase())) {
      penalty -= 50;
    }
    const score = titleScore + 50 + durScore + penalty + Math.max(0, 8 - i) * 2;
    if (score > bestScore) {
      bestScore = score;
      best = c;
    }
  }
  return bestScore >= 75 ? best : null;
}
