import crypto from "node:crypto";
import http from "node:http";
import { shell } from "electron";
import {
  fetchSongRadio,
  type DesktopPersonalizedHome,
  type DesktopReleaseCard,
  type DesktopTrack,
} from "./ytmusic";

export interface GoogleOAuthTokens {
  accessToken: string;
  refreshToken: string | null;
  expiresAt: number;
  name: string;
  email: string;
  avatarUrl: string | null;
}

export interface GoogleClientConfig {
  clientId: string;
  clientSecret: string;
}

const GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
const GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
const GOOGLE_USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v3/userinfo";
const YOUTUBE_API_BASE = "https://www.googleapis.com/youtube/v3";

const GOOGLE_SCOPES = [
  "openid",
  "email",
  "profile",
  "https://www.googleapis.com/auth/youtube.readonly",
].join(" ");

let activeCancelFn: (() => void) | null = null;

// In-memory cache of generated per-user mixes so clicking any mix card loads instantly
const generatedMixTracks = new Map<string, DesktopTrack[]>();

export function getGeneratedMixTracks(browseId: string): DesktopTrack[] | null {
  return generatedMixTracks.get(browseId) || null;
}

export function clearGeneratedMixCache(): void {
  generatedMixTracks.clear();
}

export function cancelPendingGoogleSignIn(): void {
  if (activeCancelFn) {
    const fn = activeCancelFn;
    activeCancelFn = null;
    fn();
  }
}

export function parseGoogleClientJson(rawText: string): GoogleClientConfig | null {
  try {
    const parsed = JSON.parse(rawText);
    const root = parsed?.installed || parsed?.web || parsed;
    const clientId = String(root?.client_id || "").trim();
    const clientSecret = String(root?.client_secret || "").trim();
    if (!clientId || !clientId.includes(".apps.googleusercontent.com")) return null;
    return { clientId, clientSecret };
  } catch {
    return null;
  }
}

function base64Url(buf: Buffer): string {
  return buf.toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function escapeHtml(s: string): string {
  return s
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function renderResultHtml(success: boolean, title: string, detail: string): string {
  const accent = success ? "#1ED760" : "#FB7185";
  const badge = success ? "✓" : "!";
  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Audra — Google Sign-In</title>
  <style>
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: radial-gradient(circle at top, #1f1b33 0%, #09090b 65%);
      color: #ffffff;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      padding: 24px;
    }
    .card {
      width: 100%;
      max-width: 440px;
      background: #141418;
      border: 1px solid rgba(255, 255, 255, 0.1);
      border-radius: 20px;
      padding: 36px 28px;
      text-align: center;
      box-shadow: 0 24px 64px rgba(0, 0, 0, 0.65);
    }
    .badge {
      width: 56px;
      height: 56px;
      margin: 0 auto 18px;
      border-radius: 50%;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 26px;
      font-weight: 800;
      color: #000;
      background: ${accent};
    }
    h1 { margin: 0 0 10px; font-size: 22px; font-weight: 800; letter-spacing: -0.02em; }
    p { margin: 0; color: #b3b3b3; font-size: 14px; line-height: 1.55; }
    .hint {
      margin-top: 22px;
      font-size: 12px;
      color: #71717a;
    }
  </style>
</head>
<body>
  <div class="card">
    <div class="badge">${badge}</div>
    <h1>${escapeHtml(title)}</h1>
    <p>${escapeHtml(detail)}</p>
    <div class="hint">You can safely close this browser tab and return to Audra Desktop.</div>
  </div>
</body>
</html>`;
}

/**
 * Official RFC 8252 External-Browser Google OAuth 2.0 (PKCE + Local Loopback) flow.
 * Opens the user's real default browser (Chrome, Edge, Brave, Firefox) so they can
 * sign in with their Google account in 1 click without embedded-webview blocks.
 */
export async function startGoogleBrowserSignIn(
  config: GoogleClientConfig,
  onSignedInFocus?: () => void
): Promise<{ ok: true; tokens: GoogleOAuthTokens } | { ok: false; canceled?: boolean; error?: string }> {
  cancelPendingGoogleSignIn();

  const clientId = config.clientId.trim();
  const clientSecret = config.clientSecret.trim();
  if (!clientId) {
    return { ok: false, error: "Google OAuth Client ID is not configured." };
  }

  const codeVerifier = base64Url(crypto.randomBytes(48));
  const codeChallenge = base64Url(crypto.createHash("sha256").update(codeVerifier).digest());
  const state = base64Url(crypto.randomBytes(24));

  return new Promise((resolve) => {
    let settled = false;
    let timeoutHandle: NodeJS.Timeout | null = null;
    let redirectUri = "";

    const cleanup = () => {
      if (timeoutHandle) {
        clearTimeout(timeoutHandle);
        timeoutHandle = null;
      }
      if (activeCancelFn === cancelSelf) {
        activeCancelFn = null;
      }
      try {
        server.close();
      } catch {
        // ignore
      }
    };

    const finish = (
      result: { ok: true; tokens: GoogleOAuthTokens } | { ok: false; canceled?: boolean; error?: string }
    ) => {
      if (settled) return;
      settled = true;
      cleanup();
      resolve(result);
    };

    const cancelSelf = () => finish({ ok: false, canceled: true });
    activeCancelFn = cancelSelf;

    const server = http.createServer(async (req, res) => {
      const url = new URL(req.url || "/", "http://127.0.0.1");
      if (url.pathname !== "/oauth/google/callback") {
        res.writeHead(404, { "Content-Type": "text/plain" });
        res.end("Not found");
        return;
      }

      const errParam = url.searchParams.get("error");
      const code = url.searchParams.get("code");
      const returnedState = url.searchParams.get("state");

      if (errParam) {
        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end(
          renderResultHtml(
            false,
            "Google Sign-In Canceled",
            `Google returned "${errParam}". You can try again anytime from Audra.`
          )
        );
        onSignedInFocus?.();
        finish({ ok: false, canceled: errParam === "access_denied", error: `Google sign-in declined (${errParam})` });
        return;
      }

      if (!code || !returnedState || returnedState !== state) {
        res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
        res.end(
          renderResultHtml(
            false,
            "Sign-In Verification Failed",
            "The OAuth state check did not match. Please click Sign in with Google again in Audra."
          )
        );
        finish({ ok: false, error: "Invalid OAuth callback state" });
        return;
      }

      try {
        const body = new URLSearchParams({
          client_id: clientId,
          code,
          code_verifier: codeVerifier,
          grant_type: "authorization_code",
          redirect_uri: redirectUri,
        });
        if (clientSecret) {
          body.set("client_secret", clientSecret);
        }

        const tokenRes = await fetch(GOOGLE_TOKEN_ENDPOINT, {
          method: "POST",
          headers: {
            "Content-Type": "application/x-www-form-urlencoded",
            Accept: "application/json",
          },
          body: body.toString(),
        });
        const tokenJson: any = await tokenRes.json().catch(() => ({}));
        if (!tokenRes.ok || !tokenJson?.access_token) {
          const desc =
            tokenJson?.error_description ||
            tokenJson?.error ||
            `Google token exchange failed (HTTP ${tokenRes.status})`;
          res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderResultHtml(false, "Could Not Complete Sign-In", desc));
          onSignedInFocus?.();
          finish({ ok: false, error: desc });
          return;
        }

        const accessToken = String(tokenJson.access_token);
        const refreshToken =
          typeof tokenJson.refresh_token === "string" && tokenJson.refresh_token.trim()
            ? tokenJson.refresh_token.trim()
            : null;
        const expiresIn = Math.max(60, Number(tokenJson.expires_in) || 3500);
        const expiresAt = Date.now() + expiresIn * 1000;

        // Fetch Google account profile (name, email, picture)
        let name = "Google User";
        let email = "";
        let avatarUrl: string | null = null;
        try {
          const profRes = await fetch(GOOGLE_USERINFO_ENDPOINT, {
            headers: { Authorization: `Bearer ${accessToken}`, Accept: "application/json" },
          });
          if (profRes.ok) {
            const prof: any = await profRes.json();
            name = String(prof?.name || prof?.given_name || prof?.email || "Google User").trim();
            email = String(prof?.email || "").trim();
            avatarUrl = typeof prof?.picture === "string" ? prof.picture : null;
          }
        } catch {
          // keep fallback profile
        }

        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end(
          renderResultHtml(
            true,
            `Welcome, ${name}!`,
            "Your Google account is now connected to Audra Desktop. Your personal mixes, liked songs, and playlists are loading."
          )
        );
        onSignedInFocus?.();
        finish({
          ok: true,
          tokens: { accessToken, refreshToken, expiresAt, name, email, avatarUrl },
        });
      } catch (e: any) {
        const msg = e?.message || "Network error during Google sign-in";
        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end(renderResultHtml(false, "Sign-In Failed", msg));
        finish({ ok: false, error: msg });
      }
    });

    server.on("error", (err) => {
      finish({ ok: false, error: `Local callback listener error: ${err.message}` });
    });

    server.listen(0, "127.0.0.1", async () => {
      const addr = server.address();
      if (!addr || typeof addr === "string") {
        finish({ ok: false, error: "Could not start local OAuth callback server" });
        return;
      }
      redirectUri = `http://127.0.0.1:${addr.port}/oauth/google/callback`;

      const authParams = new URLSearchParams({
        client_id: clientId,
        redirect_uri: redirectUri,
        response_type: "code",
        scope: GOOGLE_SCOPES,
        code_challenge: codeChallenge,
        code_challenge_method: "S256",
        state,
        access_type: "offline",
        prompt: "select_account consent",
      });
      const authUrl = `${GOOGLE_AUTH_ENDPOINT}?${authParams.toString()}`;

      timeoutHandle = setTimeout(() => {
        finish({ ok: false, canceled: true, error: "Sign-in timed out after 5 minutes" });
      }, 5 * 60 * 1000);

      try {
        await shell.openExternal(authUrl);
      } catch (err: any) {
        finish({ ok: false, error: `Could not open system browser: ${err?.message || err}` });
      }
    });
  });
}

export async function refreshGoogleAccessToken(
  config: GoogleClientConfig,
  refreshToken: string
): Promise<{ accessToken: string; expiresAt: number } | null> {
  if (!config.clientId.trim() || !refreshToken.trim()) return null;
  try {
    const body = new URLSearchParams({
      client_id: config.clientId.trim(),
      grant_type: "refresh_token",
      refresh_token: refreshToken.trim(),
    });
    if (config.clientSecret.trim()) {
      body.set("client_secret", config.clientSecret.trim());
    }
    const res = await fetch(GOOGLE_TOKEN_ENDPOINT, {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded",
        Accept: "application/json",
      },
      body: body.toString(),
    });
    if (!res.ok) return null;
    const json: any = await res.json();
    if (!json?.access_token) return null;
    const expiresIn = Math.max(60, Number(json.expires_in) || 3500);
    return {
      accessToken: String(json.access_token),
      expiresAt: Date.now() + expiresIn * 1000,
    };
  } catch {
    return null;
  }
}

// =============================================================================
// YouTube Data API v3 + Per-User Personalized Mix Builder
// =============================================================================
function parseIsoDuration(iso: string | undefined | null): number {
  if (!iso) return 210;
  const m = iso.match(/PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?/);
  if (!m) return 210;
  const h = Number(m[1] || 0);
  const min = Number(m[2] || 0);
  const s = Number(m[3] || 0);
  const total = h * 3600 + min * 60 + s;
  return total > 0 ? total : 210;
}

function cleanChannelArtist(raw: string): string {
  return raw
    .replace(/\s*-\s*Topic$/i, "")
    .replace(/\s*VEVO$/i, "")
    .replace(/\s*Official$/i, "")
    .trim();
}

function cleanTrackTitleAndArtist(rawTitle: string, rawChannel: string): { title: string; artist: string } {
  const cleanedChannel = cleanChannelArtist(rawChannel || "YouTube Music") || "YouTube Music";
  let title = rawTitle.trim();
  let artist = cleanedChannel;

  // Strip common YouTube video tags like (Official Music Video), [Official Audio], (Lyric Video)
  title = title
    .replace(/\s*[\(\[](?:official\s+(?:music\s+)?video|official\s+audio|official\s+lyric\s+video|lyric\s+video|lyrics|audio|mv|hd|4k)[\)\]]/gi, "")
    .trim();

  // If title is formatted as "Artist - Song Title", split cleanly
  const dashIdx = title.indexOf(" - ");
  if (dashIdx > 1 && dashIdx < title.length - 3) {
    const left = title.slice(0, dashIdx).trim();
    const right = title.slice(dashIdx + 3).trim();
    if (left.length <= 45 && right.length >= 2) {
      artist = left;
      title = right;
    }
  }
  return { title: title || rawTitle.trim(), artist: artist || cleanedChannel };
}

function pickBestThumb(thumbs: any, fallbackVideoId?: string): string | null {
  return (
    thumbs?.maxres?.url ||
    thumbs?.high?.url ||
    thumbs?.medium?.url ||
    thumbs?.default?.url ||
    (fallbackVideoId ? `https://i.ytimg.com/vi/${fallbackVideoId}/hqdefault.jpg` : null)
  );
}

async function fetchVideoDurations(videoIds: string[], accessToken: string): Promise<Map<string, number>> {
  const map = new Map<string, number>();
  const unique = [...new Set(videoIds.filter(Boolean))].slice(0, 50);
  if (unique.length === 0) return map;
  try {
    const url = `${YOUTUBE_API_BASE}/videos?part=contentDetails&id=${encodeURIComponent(unique.join(","))}`;
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}`, Accept: "application/json" },
    });
    if (!res.ok) return map;
    const json: any = await res.json();
    for (const item of json?.items || []) {
      if (item?.id) {
        map.set(String(item.id), parseIsoDuration(item?.contentDetails?.duration));
      }
    }
  } catch {
    // ignore duration lookup errors
  }
  return map;
}

export async function fetchGoogleUserPlaylists(accessToken: string): Promise<DesktopReleaseCard[]> {
  try {
    const url = `${YOUTUBE_API_BASE}/playlists?part=snippet,contentDetails&mine=true&maxResults=30`;
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}`, Accept: "application/json" },
    });
    if (!res.ok) return [];
    const json: any = await res.json();
    const out: DesktopReleaseCard[] = [];
    for (const item of json?.items || []) {
      const pid = String(item?.id || "").trim();
      const title = String(item?.snippet?.title || "").trim();
      if (!pid || !title) continue;
      const count = Number(item?.contentDetails?.itemCount) || 0;
      out.push({
        id: `gpl_${pid}`,
        title,
        subtitle: `YouTube Playlist · ${count} songs`,
        artworkUrl: pickBestThumb(item?.snippet?.thumbnails),
        browseId: `gpl:${pid}`,
      });
    }
    return out;
  } catch {
    return [];
  }
}

export async function fetchGooglePlaylistTracks(
  playlistId: string,
  accessToken: string
): Promise<DesktopTrack[]> {
  try {
    const url = `${YOUTUBE_API_BASE}/playlistItems?part=snippet,contentDetails&playlistId=${encodeURIComponent(
      playlistId
    )}&maxResults=50`;
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}`, Accept: "application/json" },
    });
    if (!res.ok) return [];
    const json: any = await res.json();
    const rawItems: any[] = json?.items || [];
    const videoIds: string[] = [];
    for (const it of rawItems) {
      const vid = String(it?.contentDetails?.videoId || it?.snippet?.resourceId?.videoId || "").trim();
      if (vid) videoIds.push(vid);
    }
    const durations = await fetchVideoDurations(videoIds, accessToken);

    const tracks: DesktopTrack[] = [];
    const seen = new Set<string>();
    for (const it of rawItems) {
      const vid = String(it?.contentDetails?.videoId || it?.snippet?.resourceId?.videoId || "").trim();
      const rawTitle = String(it?.snippet?.title || "").trim();
      if (!vid || !rawTitle || seen.has(vid)) continue;
      if (rawTitle === "Private video" || rawTitle === "Deleted video") continue;
      seen.add(vid);
      const rawChannel = String(it?.snippet?.videoOwnerChannelTitle || it?.snippet?.channelTitle || "");
      const { title, artist } = cleanTrackTitleAndArtist(rawTitle, rawChannel);
      tracks.push({
        id: `yt_${vid}`,
        title,
        artist,
        album: "YouTube Playlist",
        durationSec: durations.get(vid) || 210,
        source: "YOUTUBE_MUSIC",
        youtubeVideoId: vid,
        artworkUrl: pickBestThumb(it?.snippet?.thumbnails, vid),
        codecLabel: "OPUS · 160k",
        bitrateKbps: 160,
        sampleRateHz: 48000,
      });
    }
    return tracks;
  } catch {
    return [];
  }
}

export async function fetchGoogleLikedMusic(accessToken: string): Promise<DesktopTrack[]> {
  try {
    const url = `${YOUTUBE_API_BASE}/videos?part=snippet,contentDetails&myRating=like&maxResults=45`;
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}`, Accept: "application/json" },
    });
    if (!res.ok) return [];
    const json: any = await res.json();
    const items: any[] = json?.items || [];

    const musicOnly: DesktopTrack[] = [];
    const fallbackAll: DesktopTrack[] = [];
    const seen = new Set<string>();

    for (const item of items) {
      const vid = String(item?.id || "").trim();
      const rawTitle = String(item?.snippet?.title || "").trim();
      if (!vid || !rawTitle || seen.has(vid)) continue;
      seen.add(vid);

      const durationSec = parseIsoDuration(item?.contentDetails?.duration);
      const categoryId = String(item?.snippet?.categoryId || "");
      const rawChannel = String(item?.snippet?.channelTitle || "");
      const isMusic =
        categoryId === "10" ||
        /topic|vevo|music|records|audio/i.test(rawChannel) ||
        /\b(official\s+(?:music\s+)?video|official\s+audio|lyric\s+video|feat\.|ft\.)\b/i.test(rawTitle);

      // Skip very long non-music videos (>12m) from music picks
      const { title, artist } = cleanTrackTitleAndArtist(rawTitle, rawChannel);
      const track: DesktopTrack = {
        id: `yt_${vid}`,
        title,
        artist,
        album: "Liked Songs",
        durationSec,
        source: "YOUTUBE_MUSIC",
        youtubeVideoId: vid,
        artworkUrl: pickBestThumb(item?.snippet?.thumbnails, vid),
        codecLabel: "OPUS · 160k",
        bitrateKbps: 160,
        sampleRateHz: 48000,
      };

      if (isMusic && durationSec <= 780) {
        musicOnly.push(track);
      } else if (durationSec >= 45 && durationSec <= 600) {
        fallbackAll.push(track);
      }
    }

    return musicOnly.length >= 3 ? musicOnly : [...musicOnly, ...fallbackAll].slice(0, 35);
  } catch {
    return [];
  }
}

async function fetchGoogleSubscribedArtists(accessToken: string): Promise<string[]> {
  try {
    const url = `${YOUTUBE_API_BASE}/subscriptions?part=snippet&mine=true&maxResults=25`;
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}`, Accept: "application/json" },
    });
    if (!res.ok) return [];
    const json: any = await res.json();
    const out: string[] = [];
    for (const it of json?.items || []) {
      const name = cleanChannelArtist(String(it?.snippet?.title || ""));
      if (name && !out.includes(name)) out.push(name);
    }
    return out;
  } catch {
    return [];
  }
}

function dedupeTracks(list: DesktopTrack[]): DesktopTrack[] {
  const seen = new Set<string>();
  const out: DesktopTrack[] = [];
  for (const t of list) {
    const key = t.youtubeVideoId || t.id;
    if (!key || seen.has(key)) continue;
    seen.add(key);
    out.push(t);
  }
  return out;
}

/**
 * Builds a truly per-user personalized YouTube Music Home feed using the signed-in
 * Google user's real Liked Songs, Playlists, Subscriptions, and YouTube Music Radio.
 */
export async function fetchGooglePersonalizedHome(
  accessToken: string,
  userName: string
): Promise<DesktopPersonalizedHome> {
  clearGeneratedMixCache();

  const [playlists, likedSongs, subscriptions] = await Promise.all([
    fetchGoogleUserPlaylists(accessToken),
    fetchGoogleLikedMusic(accessToken),
    fetchGoogleSubscribedArtists(accessToken),
  ]);

  // If the user has few liked songs, grab seed tracks from their first playlist too
  let seedPool = [...likedSongs];
  if (seedPool.length < 4 && playlists.length > 0) {
    const firstPid = playlists[0].browseId.replace(/^gpl:/, "");
    const firstTracks = await fetchGooglePlaylistTracks(firstPid, accessToken);
    seedPool = dedupeTracks([...seedPool, ...firstTracks]);
  }

  // Pick up to 4 distinct-artist seeds from THIS user's own library
  const distinctSeeds: DesktopTrack[] = [];
  const seenSeedArtists = new Set<string>();
  for (const t of seedPool) {
    if (!t.youtubeVideoId) continue;
    const ak = t.artist.toLowerCase();
    if (seenSeedArtists.has(ak) && distinctSeeds.length < 4) continue;
    seenSeedArtists.add(ak);
    distinctSeeds.push(t);
    if (distinctSeeds.length >= 4) break;
  }
  if (distinctSeeds.length < 2) {
    for (const t of seedPool) {
      if (t.youtubeVideoId && !distinctSeeds.some((x) => x.youtubeVideoId === t.youtubeVideoId)) {
        distinctSeeds.push(t);
        if (distinctSeeds.length >= 2) break;
      }
    }
  }

  // Pull fresh YouTube Music Radio recommendations for each of THIS user's seeds in parallel
  const radioBuckets = await Promise.all(
    distinctSeeds.map(async (seed) => {
      const radio = seed.youtubeVideoId ? await fetchSongRadio(seed.youtubeVideoId) : [];
      return { seed, tracks: dedupeTracks([seed, ...radio]) };
    })
  );

  // Interleave into personalized Quick Picks (different for every Google user!)
  const quickPicksRaw: DesktopTrack[] = [];
  const maxLen = Math.max(likedSongs.length, ...radioBuckets.map((b) => b.tracks.length), 0);
  for (let i = 0; i < Math.min(maxLen, 12); i++) {
    if (likedSongs[i]) quickPicksRaw.push(likedSongs[i]);
    for (const b of radioBuckets) {
      if (b.tracks[i]) quickPicksRaw.push(b.tracks[i]);
    }
  }
  const quickPicks = dedupeTracks(quickPicksRaw).slice(0, 28);

  // Build per-user "Made For <User>" Mix cards
  const mixes: DesktopReleaseCard[] = [];
  const firstName = userName.split(/\s+/)[0] || "You";

  // 1) My Supermix — blend of user's liked songs + top radio picks
  const supermixTracks = dedupeTracks([
    ...likedSongs.slice(0, 8),
    ...radioBuckets.flatMap((b) => b.tracks.slice(1, 7)),
  ]).slice(0, 30);
  if (supermixTracks.length >= 3) {
    const bid = "gmix:supermix";
    generatedMixTracks.set(bid, supermixTracks);
    const artists = [...new Set(supermixTracks.map((t) => t.artist))].slice(0, 3).join(", ");
    mixes.push({
      id: "gmix_supermix",
      title: "My Supermix",
      subtitle: `${artists} & more for ${firstName}`,
      artworkUrl: supermixTracks[0]?.artworkUrl || null,
      browseId: bid,
    });
  }

  // 2) Discover Mix — fresh radio discoveries excluding tracks already in likedSongs
  const likedSet = new Set(likedSongs.map((t) => t.youtubeVideoId).filter(Boolean));
  const discoverTracks = dedupeTracks(
    radioBuckets.flatMap((b) => b.tracks.filter((t) => !likedSet.has(t.youtubeVideoId)))
  ).slice(0, 25);
  if (discoverTracks.length >= 3) {
    const bid = "gmix:discover";
    generatedMixTracks.set(bid, discoverTracks);
    const artists = [...new Set(discoverTracks.map((t) => t.artist))].slice(0, 3).join(", ");
    mixes.push({
      id: "gmix_discover",
      title: "Discover Mix",
      subtitle: `Fresh picks like ${artists}`,
      artworkUrl: discoverTracks[0]?.artworkUrl || null,
      browseId: bid,
    });
  }

  // 3) Replay Mix — user's own liked songs
  if (likedSongs.length >= 3) {
    const bid = "gmix:replay";
    generatedMixTracks.set(bid, likedSongs.slice(0, 30));
    const artists = [...new Set(likedSongs.map((t) => t.artist))].slice(0, 3).join(", ");
    mixes.push({
      id: "gmix_replay",
      title: "Replay Mix",
      subtitle: `Your favorites: ${artists}`,
      artworkUrl: likedSongs[Math.min(1, likedSongs.length - 1)]?.artworkUrl || likedSongs[0]?.artworkUrl || null,
      browseId: bid,
    });
  }

  // 4) Individual Daily Mixes per seed artist
  radioBuckets.forEach((bucket, idx) => {
    if (bucket.tracks.length < 3) return;
    const bid = `gmix:daily_${idx + 1}`;
    generatedMixTracks.set(bid, bucket.tracks.slice(0, 25));
    const artists = [...new Set(bucket.tracks.map((t) => t.artist))].slice(0, 3).join(", ");
    mixes.push({
      id: `gmix_daily_${idx + 1}`,
      title: `Daily Mix 0${idx + 1}`,
      subtitle: artists || `${bucket.seed.artist} & more`,
      artworkUrl: bucket.seed.artworkUrl || bucket.tracks[0]?.artworkUrl || null,
      browseId: bid,
    });
  });

  // Note: if user has subscribed artists and zero likes/playlists yet, include them cleanly via mixes metadata
  if (mixes.length === 0 && subscriptions.length > 0) {
    // Still return clean empty mixes so charts + user's playlists show gracefully
  }

  return {
    quickPicks,
    mixes,
    playlists,
    likedSongs,
  };
}
