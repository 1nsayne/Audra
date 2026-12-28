import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { shell } from "electron";
import type { DesktopTrack } from "./ytmusic";

const SUBSONIC_API_VERSION = "1.16.1";
const SUBSONIC_CLIENT = "AudraDesktop";

export interface SubsonicConfig {
  serverUrl: string;
  username: string;
  password: string;
}

export interface JellyfinConfig {
  serverUrl: string;
  userId: string;
  accessToken: string;
}

export interface PcLanServerStatus {
  running: boolean;
  url: string;
  pin: string;
  port: number;
  totalTracks: number;
  losslessTracks: number;
  serverName: string;
}

export interface RadioParadiseChannelDef {
  chanId: number;
  id: string;
  name: string;
  subtitle: string;
  streamUrl: string;
}

export const RADIO_PARADISE_CHANNELS: RadioParadiseChannelDef[] = [
  {
    chanId: 0,
    id: "rp_flac_main",
    name: "Radio Paradise — Main Mix",
    subtitle: "Eclectic lossless 16-bit / 44.1 kHz FLAC radio",
    streamUrl: "https://stream.radioparadise.com/flac",
  },
  {
    chanId: 1,
    id: "rp_flac_mellow",
    name: "Radio Paradise — Mellow Mix",
    subtitle: "Warm acoustic 16-bit / 44.1 kHz FLAC stream",
    streamUrl: "https://stream.radioparadise.com/mellow-flac",
  },
  {
    chanId: 2,
    id: "rp_flac_rock",
    name: "Radio Paradise — Rock Mix",
    subtitle: "Guitar-forward lossless FLAC radio",
    streamUrl: "https://stream.radioparadise.com/rock-flac",
  },
  {
    chanId: 3,
    id: "rp_flac_global",
    name: "Radio Paradise — Global Mix",
    subtitle: "World & global grooves in lossless FLAC",
    streamUrl: "https://stream.radioparadise.com/global-flac",
  },
];

function normalizeServerBase(raw: string): string {
  const trimmed = String(raw || "").trim().replace(/\/+$/, "");
  if (!trimmed) return "";
  return /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
}

function buildSubsonicAuth(username: string, password: string): string {
  const salt = crypto.randomBytes(6).toString("hex");
  const token = crypto.createHash("md5").update(`${password}${salt}`).digest("hex");
  const params = new URLSearchParams({
    u: username.trim(),
    t: token,
    s: salt,
    v: SUBSONIC_API_VERSION,
    c: SUBSONIC_CLIENT,
    f: "json",
  });
  return params.toString();
}

function normalizeMatch(raw: string): string {
  return String(raw || "")
    .toLowerCase()
    .replace(/\([^)]*\)|\[[^\]]*\]/g, " ")
    .replace(/[^a-z0-9\s]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

export async function testSubsonicConnection(
  cfg: SubsonicConfig
): Promise<{ ok: boolean; info?: string; error?: string }> {
  const base = normalizeServerBase(cfg.serverUrl);
  if (!base || !cfg.username.trim()) {
    return { ok: false, error: "Enter server URL and username" };
  }
  try {
    const url = `${base}/rest/ping.view?${buildSubsonicAuth(cfg.username, cfg.password)}`;
    const res = await fetch(url);
    if (!res.ok) return { ok: false, error: `HTTP ${res.status} from server` };
    const data: any = await res.json();
    const sub = data?.["subsonic-response"];
    if (!sub) return { ok: false, error: "Invalid OpenSubsonic / Navidrome response" };
    if (String(sub.status).toLowerCase() !== "ok") {
      return { ok: false, error: sub?.error?.message || "Authentication failed" };
    }
    const label = `${sub.type || "OpenSubsonic"} ${sub.serverVersion || sub.version || SUBSONIC_API_VERSION}`.trim();
    return { ok: true, info: label };
  } catch (err: any) {
    return { ok: false, error: err?.message || "Could not reach server" };
  }
}

export async function searchSubsonicLossless(
  cfg: SubsonicConfig,
  query: string,
  limit = 6
): Promise<DesktopTrack[]> {
  const base = normalizeServerBase(cfg.serverUrl);
  const q = query.trim();
  if (!base || !cfg.username.trim() || !q) return [];
  try {
    const auth = buildSubsonicAuth(cfg.username, cfg.password);
    const url = `${base}/rest/search3.view?query=${encodeURIComponent(q)}&songCount=${limit}&albumCount=0&artistCount=0&${auth}`;
    const res = await fetch(url);
    if (!res.ok) return [];
    const data: any = await res.json();
    const songs: any[] = data?.["subsonic-response"]?.searchResult3?.song || [];
    return songs.map((s): DesktopTrack => {
      const songId = String(s.id);
      const suffix = String(s.suffix || "flac").toLowerCase();
      const codec =
        suffix === "flac"
          ? "FLAC"
          : suffix === "wav"
            ? "WAV"
            : suffix === "alac"
              ? "ALAC"
              : suffix.toUpperCase();
      const isLossless = codec === "FLAC" || codec === "WAV" || codec === "ALAC";
      const bitDepth = Number(s.bitDepth) || (isLossless ? 16 : 0);
      const sampleRate = Number(s.samplingRate) || 44100;
      const bitrate = Number(s.bitRate) || (isLossless ? 1000 : 256);
      const streamUrl = `${base}/rest/stream.view?id=${encodeURIComponent(songId)}&format=raw&${buildSubsonicAuth(cfg.username, cfg.password)}`;
      const coverUrl = s.coverArt
        ? `${base}/rest/getCoverArt.view?id=${encodeURIComponent(String(s.coverArt))}&size=600&${buildSubsonicAuth(cfg.username, cfg.password)}`
        : null;
      return {
        id: `subsonic_${songId}`,
        title: String(s.title || "Untitled"),
        artist: String(s.artist || "Unknown Artist"),
        album: String(s.album || "Lossless Library"),
        durationSec: Math.max(1, Number(s.duration) || 180),
        source: "YOUTUBE_MUSIC",
        youtubeVideoId: null,
        streamUrl,
        artworkUrl: coverUrl,
        codecLabel: isLossless
          ? `${codec} · ${bitDepth}-bit/${(sampleRate / 1000).toFixed(1)}kHz · Navidrome`
          : `${codec} · ${bitrate}k · Navidrome`,
        bitrateKbps: bitrate,
        sampleRateHz: sampleRate,
        isHiRes: isLossless,
      };
    });
  } catch {
    return [];
  }
}

export async function findSubsonicMatch(
  cfg: SubsonicConfig,
  title: string,
  artist: string
): Promise<DesktopTrack | null> {
  const candidates = await searchSubsonicLossless(cfg, `${title} ${artist}`.trim(), 6);
  if (candidates.length === 0) return null;
  const targetT = normalizeMatch(title);
  const targetA = normalizeMatch(artist);
  return (
    candidates.find((c) => {
      const ct = normalizeMatch(c.title);
      const ca = normalizeMatch(c.artist);
      const titleOk = ct === targetT || ct.includes(targetT) || targetT.includes(ct);
      const artistOk = !targetA || ca.includes(targetA) || targetA.includes(ca);
      return titleOk && artistOk && Boolean(c.isHiRes) && Boolean(c.streamUrl);
    }) || null
  );
}

function parseArchiveLengthSec(raw: unknown): number {
  const str = String(raw || "").trim();
  if (!str) return 0;
  if (str.includes(":")) {
    const parts = str.split(":").map((p) => Number.parseInt(p, 10));
    if (parts.some((n) => Number.isNaN(n))) return 0;
    if (parts.length === 2) return parts[0] * 60 + parts[1];
    if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  }
  const n = Number.parseFloat(str);
  return Number.isFinite(n) ? Math.round(n) : 0;
}

export async function searchInternetArchiveFlac(query: string, limit = 4): Promise<DesktopTrack[]> {
  const q = query.trim().replace(/["()]/g, "");
  if (q.length < 2) return [];
  try {
    const lucene = `mediatype:audio AND format:"Flac" AND (${q})`;
    const url = `https://archive.org/advancedsearch.php?q=${encodeURIComponent(lucene)}&fl[]=identifier&fl[]=title&fl[]=creator&sort[]=downloads+desc&rows=4&output=json`;
    const res = await fetch(url, {
      headers: { "User-Agent": "AudraDesktop/1.3 (Open Lossless Client)" },
    });
    if (!res.ok) return [];
    const data: any = await res.json();
    const docs: any[] = data?.response?.docs || [];
    const results: DesktopTrack[] = [];

    for (const doc of docs) {
      if (results.length >= limit) break;
      const identifier = String(doc?.identifier || "").trim();
      if (!identifier) continue;
      const itemTitle = String(doc?.title || identifier);
      const itemArtist = Array.isArray(doc?.creator)
        ? String(doc.creator[0] || "Internet Archive")
        : String(doc?.creator || "Internet Archive");

      try {
        const metaRes = await fetch(`https://archive.org/metadata/${encodeURIComponent(identifier)}`, {
          headers: { "User-Agent": "AudraDesktop/1.3 (Open Lossless Client)" },
        });
        if (!metaRes.ok) continue;
        const meta: any = await metaRes.json();
        const files: any[] = meta?.files || [];
        let addedForItem = 0;

        for (const f of files) {
          if (results.length >= limit || addedForItem >= 2) break;
          const fileName = String(f?.name || "");
          if (!/\.flac$/i.test(fileName)) continue;
          const sizeBytes = Number(f?.size || 0);
          if (sizeBytes < 200_000) continue;
          const lenSec = parseArchiveLengthSec(f?.length);
          if (lenSec > 0 && lenSec <= 25) continue;

          const trackTitle =
            String(f?.title || "").trim() ||
            fileName
              .split("/")
              .pop()!
              .replace(/\.flac$/i, "")
              .replace(/_/g, " ")
              .trim();
          const trackArtist = String(f?.artist || f?.creator || itemArtist).trim();
          const trackAlbum = String(f?.album || itemTitle).trim();
          const encodedPath = fileName
            .split("/")
            .map((seg) => encodeURIComponent(seg))
            .join("/");
          const streamUrl = `https://archive.org/download/${encodeURIComponent(identifier)}/${encodedPath}`;
          const kbps =
            lenSec > 0 && sizeBytes > 0
              ? Math.max(500, Math.min(4800, Math.round((sizeBytes * 8) / (lenSec * 1000))))
              : 950;
          const is24 = kbps >= 1800;

          results.push({
            id: `ia_flac_${crypto.createHash("md5").update(`${identifier}_${fileName}`).digest("hex").slice(0, 12)}`,
            title: trackTitle,
            artist: trackArtist,
            album: trackAlbum,
            durationSec: lenSec > 0 ? lenSec : 210,
            source: "YOUTUBE_MUSIC",
            youtubeVideoId: null,
            streamUrl,
            artworkUrl: `https://archive.org/services/img/${encodeURIComponent(identifier)}`,
            codecLabel: is24 ? "FLAC · 24-bit/96kHz · Archive" : "FLAC · 16-bit/44.1kHz · Archive",
            bitrateKbps: kbps,
            sampleRateHz: is24 ? 96000 : 44100,
            isHiRes: true,
          });
          addedForItem++;
        }
      } catch {
        // skip broken archive item
      }
    }
    return results;
  } catch {
    return [];
  }
}

export async function buildRadioParadiseFlacTrack(channelIndex = 0): Promise<DesktopTrack> {
  const ch = RADIO_PARADISE_CHANNELS[channelIndex] || RADIO_PARADISE_CHANNELS[0];
  let title = ch.name;
  let artist = "Radio Paradise · Live 16-bit FLAC";
  let album = ch.subtitle;
  let artworkUrl: string | null = null;
  try {
    const res = await fetch(`https://api.radioparadise.com/api/now_playing?chan=${ch.chanId}`);
    if (res.ok) {
      const obj: any = await res.json();
      if (obj?.title) title = `${obj.title} (${ch.name.split("—")[1]?.trim() || "FLAC"})`;
      if (obj?.artist) artist = `${obj.artist} · Radio Paradise FLAC`;
      if (obj?.album) album = obj.album;
      if (obj?.cover) artworkUrl = String(obj.cover);
    }
  } catch {
    // keep defaults
  }
  return {
    id: ch.id,
    title,
    artist,
    album,
    durationSec: 0,
    source: "YOUTUBE_MUSIC",
    youtubeVideoId: null,
    streamUrl: ch.streamUrl,
    artworkUrl,
    codecLabel: "FLAC · 16-bit/44.1kHz · Radio Paradise",
    bitrateKbps: 920,
    sampleRateHz: 44100,
    isHiRes: true,
  };
}

// -----------------------------------------------------------------------------
// Jellyfin Account (Official Token Auth — stores AccessToken ONLY, never password!)
// -----------------------------------------------------------------------------

function jellyfinHeader(token?: string): string {
  const base = `MediaBrowser Client="AudraDesktop", Device="Windows", DeviceId="audra-desktop-lossless", Version="1.3.6"`;
  return token ? `${base}, Token="${token}"` : base;
}

export async function authenticateJellyfin(
  serverUrl: string,
  username: string,
  password: string
): Promise<{ ok: boolean; serverUrl?: string; accessToken?: string; userId?: string; userName?: string; error?: string }> {
  const base = normalizeServerBase(serverUrl);
  if (!base || !username.trim()) return { ok: false, error: "Enter Jellyfin server URL and username" };
  try {
    const res = await fetch(`${base}/Users/AuthenticateByName`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
        "X-Emby-Authorization": jellyfinHeader(),
      },
      body: JSON.stringify({ Username: username.trim(), Pw: password }),
    });
    if (!res.ok) return { ok: false, error: `Jellyfin login failed (HTTP ${res.status})` };
    const data: any = await res.json();
    const accessToken = String(data?.AccessToken || "");
    const userId = String(data?.User?.Id || "");
    const userName = String(data?.User?.Name || username.trim());
    if (!accessToken || !userId) return { ok: false, error: "Missing AccessToken from Jellyfin" };
    return { ok: true, serverUrl: base, accessToken, userId, userName };
  } catch (err: any) {
    return { ok: false, error: err?.message || "Could not reach Jellyfin server" };
  }
}

export async function searchJellyfinLossless(
  cfg: JellyfinConfig,
  query: string,
  limit = 6
): Promise<DesktopTrack[]> {
  const base = normalizeServerBase(cfg.serverUrl);
  const q = query.trim();
  if (!base || !cfg.userId || !cfg.accessToken || !q) return [];
  try {
    const url = `${base}/Users/${encodeURIComponent(cfg.userId)}/Items?searchTerm=${encodeURIComponent(q)}&IncludeItemTypes=Audio&Recursive=true&Fields=MediaSources&Limit=${limit}`;
    const res = await fetch(url, {
      headers: {
        Accept: "application/json",
        "X-Emby-Authorization": jellyfinHeader(cfg.accessToken),
      },
    });
    if (!res.ok) return [];
    const data: any = await res.json();
    const items: any[] = data?.Items || [];
    return items.map((item): DesktopTrack => {
      const id = String(item.Id);
      const ms = item?.MediaSources?.[0];
      const audio = (ms?.MediaStreams || []).find((s: any) => String(s.Type).toLowerCase() === "audio");
      const rawCodec = String(audio?.Codec || ms?.Container || "flac").toLowerCase();
      const codec = rawCodec.includes("flac")
        ? "FLAC"
        : rawCodec.includes("alac")
          ? "ALAC"
          : rawCodec.includes("wav") || rawCodec.includes("pcm")
            ? "WAV"
            : rawCodec.includes("opus")
              ? "OPUS"
              : rawCodec.includes("aac")
                ? "AAC"
                : rawCodec.toUpperCase();
      const isLossless = codec === "FLAC" || codec === "WAV" || codec === "ALAC";
      const bitDepth = Number(audio?.BitDepth) || (isLossless ? 16 : 0);
      const sampleRate = Number(audio?.SampleRate) || 44100;
      const kbps = Math.max(96, Math.round(Number(ms?.Bitrate || audio?.BitRate || (isLossless ? 1000000 : 256000)) / 1000));
      const encToken = encodeURIComponent(cfg.accessToken);
      const streamUrl = `${base}/Audio/${encodeURIComponent(id)}/stream?static=true&api_key=${encToken}`;
      const coverUrl = `${base}/Items/${encodeURIComponent(id)}/Images/Primary?maxWidth=600&api_key=${encToken}`;
      return {
        id: `jf_${id}`,
        title: String(item.Name || "Untitled"),
        artist: String(item.Artists?.[0] || item.AlbumArtist || "Unknown Artist"),
        album: String(item.Album || "Jellyfin Library"),
        durationSec: item.RunTimeTicks ? Math.max(1, Math.round(Number(item.RunTimeTicks) / 10_000_000)) : 200,
        source: "YOUTUBE_MUSIC",
        youtubeVideoId: null,
        streamUrl,
        artworkUrl: coverUrl,
        codecLabel: isLossless
          ? `${codec} · ${bitDepth}-bit/${(sampleRate / 1000).toFixed(1)}kHz · Jellyfin`
          : `${codec} · ${kbps}k · Jellyfin`,
        bitrateKbps: kbps,
        sampleRateHz: sampleRate,
        isHiRes: isLossless,
      };
    });
  } catch {
    return [];
  }
}

export async function findJellyfinMatch(
  cfg: JellyfinConfig,
  title: string,
  artist: string
): Promise<DesktopTrack | null> {
  const candidates = await searchJellyfinLossless(cfg, `${title} ${artist}`.trim(), 6);
  if (candidates.length === 0) return null;
  const targetT = normalizeMatch(title);
  const targetA = normalizeMatch(artist);
  return (
    candidates.find((c) => {
      const ct = normalizeMatch(c.title);
      const ca = normalizeMatch(c.artist);
      const titleOk = ct === targetT || ct.includes(targetT) || targetT.includes(ct);
      const artistOk = !targetA || ca.includes(targetA) || targetA.includes(ca);
      return titleOk && artistOk && Boolean(c.isHiRes) && Boolean(c.streamUrl);
    }) || null
  );
}

// -----------------------------------------------------------------------------
// Official TIDAL Developer Platform OAuth 2.1 + PKCE (Loopback Browser Sign-In)
// -----------------------------------------------------------------------------

export async function signInTidalOAuthLoopback(
  rawClientId: string
): Promise<{
  ok: boolean;
  accessToken?: string;
  refreshToken?: string;
  displayName?: string;
  error?: string;
}> {
  const clientId = rawClientId.trim();
  if (clientId.length < 8) {
    return { ok: false, error: "Enter your TIDAL Developer Client ID from developer.tidal.com first" };
  }

  const port = 43822;
  const redirectUri = `http://127.0.0.1:${port}/tidal-callback`;
  const verifier = crypto.randomBytes(48).toString("base64url");
  const challenge = crypto.createHash("sha256").update(verifier).digest("base64url");
  const state = crypto.randomBytes(16).toString("base64url");

  return new Promise((resolve) => {
    let settled = false;
    const finish = (payload: {
      ok: boolean;
      accessToken?: string;
      refreshToken?: string;
      displayName?: string;
      error?: string;
    }) => {
      if (settled) return;
      settled = true;
      clearTimeout(timeout);
      try {
        cbServer.close();
      } catch {
        // ignore
      }
      resolve(payload);
    };

    const cbServer = http.createServer(async (req, res) => {
      const urlObj = new URL(req.url || "/", `http://127.0.0.1:${port}`);
      if (urlObj.pathname !== "/tidal-callback") {
        res.writeHead(404);
        res.end();
        return;
      }
      const errParam = urlObj.searchParams.get("error");
      const code = urlObj.searchParams.get("code") || "";
      const retState = urlObj.searchParams.get("state") || "";
      if (errParam || !code || retState !== state) {
        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end("<h2>TIDAL sign-in cancelled.</h2><p>You can close this tab and return to Audra Desktop.</p>");
        finish({ ok: false, error: errParam || "Authorization cancelled or state mismatch" });
        return;
      }

      try {
        const body = new URLSearchParams({
          grant_type: "authorization_code",
          client_id: clientId,
          code,
          redirect_uri: redirectUri,
          code_verifier: verifier,
        });
        const tokRes = await fetch("https://auth.tidal.com/v1/oauth2/token", {
          method: "POST",
          headers: { "Content-Type": "application/x-www-form-urlencoded" },
          body: body.toString(),
        });
        const tokJson: any = await tokRes.json().catch(() => ({}));
        if (!tokRes.ok || !tokJson?.access_token) {
          res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
          res.end("<h2>TIDAL sign-in failed.</h2><p>Return to Audra Desktop to check your Client ID & Redirect URI.</p>");
          finish({ ok: false, error: tokJson?.error_description || `Token exchange failed (HTTP ${tokRes.status})` });
          return;
        }

        let displayName = "TIDAL Member";
        try {
          const meRes = await fetch("https://openapi.tidal.com/v2/users/me", {
            headers: {
              Authorization: `Bearer ${tokJson.access_token}`,
              Accept: "application/vnd.api+json",
            },
          });
          if (meRes.ok) {
            const me: any = await meRes.json();
            const attrs = me?.data?.attributes;
            displayName =
              attrs?.username || attrs?.firstName || String(attrs?.email || "").split("@")[0] || displayName;
          }
        } catch {
          // keep default display name
        }

        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end("<h2>Connected to TIDAL!</h2><p>You can close this tab and return to Audra Desktop.</p>");
        finish({
          ok: true,
          accessToken: String(tokJson.access_token),
          refreshToken: String(tokJson.refresh_token || ""),
          displayName,
        });
      } catch (e: any) {
        res.writeHead(500);
        res.end("Error");
        finish({ ok: false, error: e?.message || "TIDAL OAuth error" });
      }
    });

    const timeout = setTimeout(() => {
      finish({ ok: false, error: "TIDAL sign-in timed out after 3 minutes" });
    }, 180_000);

    cbServer.on("error", (err: any) => {
      finish({ ok: false, error: `Could not bind OAuth callback port ${port}: ${err?.message}` });
    });

    cbServer.listen(port, "127.0.0.1", () => {
      const authUrl = new URL("https://login.tidal.com/authorize");
      authUrl.searchParams.set("response_type", "code");
      authUrl.searchParams.set("client_id", clientId);
      authUrl.searchParams.set("redirect_uri", redirectUri);
      authUrl.searchParams.set("scope", "user.read playlists.read collection.read");
      authUrl.searchParams.set("code_challenge_method", "S256");
      authUrl.searchParams.set("code_challenge", challenge);
      authUrl.searchParams.set("state", state);
      void shell.openExternal(authUrl.toString());
    });
  });
}

// -----------------------------------------------------------------------------
// Audra Desktop Built-In Wi-Fi Lossless Server (PC <-> Phone LAN FLAC)
// -----------------------------------------------------------------------------

function detectPrimaryLanIpv4(): string {
  const ifaces = os.networkInterfaces();
  let fallback = "127.0.0.1";
  for (const [name, list] of Object.entries(ifaces)) {
    if (!list) continue;
    const lowerName = name.toLowerCase();
    const isVirtual = /vethernet|wsl|docker|vmware|virtualbox|loopback|tailscale/.test(lowerName);
    for (const info of list) {
      if (info.family !== "IPv4" || info.internal) continue;
      if (!isVirtual && (/^(192\.168\.|10\.|172\.(1[6-9]|2\d|3[01])\.)/.test(info.address))) {
        return info.address;
      }
      fallback = info.address;
    }
  }
  return fallback;
}

export class PcLosslessLanServer {
  private server: http.Server | null = null;
  private port = 45330;
  private pin = String(crypto.randomInt(100000, 999999));
  private tracks: DesktopTrack[] = [];
  private tracksById = new Map<string, DesktopTrack>();
  private serverName = `${os.hostname()} · Audra Lossless`;

  updateTracks(tracks: DesktopTrack[]): void {
    this.tracks = tracks.filter((t) => Boolean(t.localPath && fs.existsSync(t.localPath)));
    this.tracksById.clear();
    for (const t of this.tracks) {
      this.tracksById.set(t.id, t);
    }
  }

  getStatus(): PcLanServerStatus {
    const ip = detectPrimaryLanIpv4();
    const losslessCount = this.tracks.filter((t) => Boolean(t.isHiRes) || /\.(flac|wav|alac)$/i.test(t.localPath || "")).length;
    return {
      running: Boolean(this.server),
      url: `http://${ip}:${this.port}`,
      pin: this.pin,
      port: this.port,
      totalTracks: this.tracks.length,
      losslessTracks: losslessCount,
      serverName: this.serverName,
    };
  }

  async start(customPin?: string): Promise<PcLanServerStatus> {
    if (customPin && customPin.trim().length >= 4) {
      this.pin = customPin.trim();
    }
    if (this.server) return this.getStatus();

    return new Promise((resolve) => {
      const srv = http.createServer((req, res) => {
        res.setHeader("Access-Control-Allow-Origin", "*");
        const urlObj = new URL(req.url || "/", `http://127.0.0.1:${this.port}`);
        const reqToken = (urlObj.searchParams.get("token") || "").trim();
        if (this.pin && reqToken !== this.pin) {
          res.writeHead(401, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ ok: false, error: "Invalid PIN token" }));
          return;
        }

        if (urlObj.pathname === "/api/ping") {
          const st = this.getStatus();
          res.writeHead(200, { "Content-Type": "application/json" });
          res.end(
            JSON.stringify({
              ok: true,
              name: st.serverName,
              totalTracks: st.totalTracks,
              losslessTracks: st.losslessTracks,
            })
          );
          return;
        }

        if (urlObj.pathname === "/api/search") {
          const q = normalizeMatch(urlObj.searchParams.get("q") || "");
          const limit = Math.min(25, Math.max(1, Number.parseInt(urlObj.searchParams.get("limit") || "10", 10) || 10));
          const tokens = q.split(" ").filter(Boolean);
          const matched = this.tracks
            .filter((t) => {
              if (tokens.length === 0) return true;
              const hay = normalizeMatch(`${t.title} ${t.artist} ${t.album}`);
              return tokens.every((tok) => hay.includes(tok));
            })
            .sort((a, b) => Number(Boolean(b.isHiRes)) - Number(Boolean(a.isHiRes)))
            .slice(0, limit)
            .map((t) => {
              const ext = path.extname(t.localPath || "").replace(".", "").toUpperCase();
              const codec =
                ext === "FLAC" ? "FLAC" : ext === "WAV" ? "WAV" : ext === "ALAC" ? "ALAC" : ext === "MP3" ? "MP3" : ext === "OPUS" ? "OPUS" : "AAC";
              return {
                id: t.id,
                title: t.title,
                artist: t.artist,
                album: t.album,
                durationSec: t.durationSec || 200,
                codec,
                bitDepth: t.isHiRes ? (t.codecLabel.includes("24") ? 24 : 16) : 0,
                sampleRateHz: t.sampleRateHz || 44100,
                bitrateKbps: t.bitrateKbps || (t.isHiRes ? 1000 : 256),
                streamPath: `/api/stream?id=${encodeURIComponent(t.id)}&token=${encodeURIComponent(this.pin)}`,
              };
            });
          res.writeHead(200, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ ok: true, tracks: matched }));
          return;
        }

        if (urlObj.pathname === "/api/stream") {
          const id = urlObj.searchParams.get("id") || "";
          const track = this.tracksById.get(id);
          const filePath = track?.localPath;
          if (!filePath || !fs.existsSync(filePath)) {
            res.writeHead(404);
            res.end("Track not found");
            return;
          }
          const stat = fs.statSync(filePath);
          const total = stat.size;
          const ext = path.extname(filePath).toLowerCase();
          const mime =
            ext === ".flac"
              ? "audio/flac"
              : ext === ".wav"
                ? "audio/wav"
                : ext === ".mp3"
                  ? "audio/mpeg"
                  : ext === ".opus" || ext === ".ogg"
                    ? "audio/ogg"
                    : "audio/mp4";

          const range = req.headers.range;
          const pipeLanFile = (opts?: { start?: number; end?: number }) => {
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
            pipeLanFile({ start, end });
          } else {
            res.writeHead(200, {
              "Content-Length": total,
              "Accept-Ranges": "bytes",
              "Content-Type": mime,
            });
            pipeLanFile();
          }
          return;
        }

        res.writeHead(404);
        res.end("Not found");
      });

      srv.on("error", () => {
        this.server = null;
        resolve(this.getStatus());
      });

      srv.listen(this.port, "0.0.0.0", () => {
        this.server = srv;
        resolve(this.getStatus());
      });
    });
  }

  stop(): PcLanServerStatus {
    if (this.server) {
      try {
        this.server.close();
      } catch {
        // ignore
      }
      this.server = null;
    }
    return this.getStatus();
  }
}
