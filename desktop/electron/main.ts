import fs from "node:fs";
import http from "node:http";
import https from "node:https";
import path from "node:path";
import { app, BrowserWindow, dialog, globalShortcut, ipcMain, session, shell } from "electron";
import { AudraAuthStore } from "./authStore";
import { AudraConnectEngine } from "./connectEngine";
import {
  cancelPendingGoogleSignIn,
  clearGeneratedMixCache,
  fetchGooglePersonalizedHome,
  fetchGooglePlaylistTracks,
  getGeneratedMixTracks,
  parseGoogleClientJson,
  refreshGoogleAccessToken,
  startGoogleBrowserSignIn,
} from "./googleOAuth";
import { scanLocalAudioFolder } from "./localMusic";
import {
  fetchSpotifyAccessToken,
  fetchSpotifyPlaylistTracks,
  fetchSpotifyProfile,
  fetchSpotifyUserPlaylists,
  importSpotifyLink,
} from "./spotify";
import {
  fetchArtistSpotlight,
  fetchCollectionTracks,
  fetchNewReleases,
  fetchPersonalizedYouTubeData,
  fetchSongRadio,
  fetchSyncedLyrics,
  fetchTopCharts,
  findVerifiedYouTubeTrackMatch,
  resolveAudioStream,
  searchYouTubeMusic,
  setYouTubeAuthCookie,
  VISIONOS_UA,
} from "./ytmusic";

function loadLocalEnvFile(): void {
  const candidates = [
    path.join(__dirname, "../.env"),
    path.join(process.cwd(), ".env"),
  ];
  for (const envPath of candidates) {
    try {
      if (!fs.existsSync(envPath)) continue;
      const lines = fs.readFileSync(envPath, "utf8").split(/\r?\n/);
      for (const rawLine of lines) {
        const line = rawLine.trim();
        if (!line || line.startsWith("#")) continue;
        const eq = line.indexOf("=");
        if (eq <= 0) continue;
        const key = line.slice(0, eq).trim();
        let val = line.slice(eq + 1).trim();
        if ((val.startsWith('"') && val.endsWith('"')) || (val.startsWith("'") && val.endsWith("'"))) {
          val = val.slice(1, -1);
        }
        if (key && !(key in process.env)) {
          process.env[key] = val;
        }
      }
      break;
    } catch {
      // ignore invalid .env
    }
  }
}
loadLocalEnvFile();

let mainWindow: BrowserWindow | null = null;
let connectEngine: AudraConnectEngine | null = null;
let authStore: AudraAuthStore | null = null;
let cachedSpotifyToken: { token: string; fetchedAt: number } | null = null;
let proxyServer: http.Server | null = null;
let proxyPort = 0;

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
          fs.createReadStream(filePath, { start, end }).pipe(res);
        } else {
          res.writeHead(200, {
            "Content-Length": total,
            "Accept-Ranges": "bytes",
            "Content-Type": mime,
          });
          fs.createReadStream(filePath).pipe(res);
        }
        return;
      }

      // 2) YouTube Music stream proxy endpoint
      if (urlObj.pathname === "/stream") {
        const videoId = urlObj.searchParams.get("videoId") || "";
        const force = urlObj.searchParams.get("refresh") === "1";
        if (!/^[A-Za-z0-9_-]{11}$/.test(videoId)) {
          res.writeHead(400);
          res.end("Invalid videoId");
          return;
        }
        const resolved = await resolveAudioStream(videoId, force);
        if (!resolved?.streamUrl) {
          res.writeHead(502);
          res.end("Stream unavailable");
          return;
        }

        const upstreamHeaders: Record<string, string> = {
          "User-Agent": VISIONOS_UA,
          Range: req.headers.range || "bytes=0-",
        };

        const proxyUpstream = (targetUrl: string, redirects = 0) => {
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
              proxyUpstream(upRes.headers.location, redirects + 1);
              return;
            }
            const headers: Record<string, string | string[]> = {
              "Access-Control-Allow-Origin": "*",
              "Content-Type": String(upRes.headers["content-type"] || resolved.mimeType),
              "Accept-Ranges": "bytes",
            };
            if (upRes.headers["content-length"]) headers["Content-Length"] = upRes.headers["content-length"];
            if (upRes.headers["content-range"]) headers["Content-Range"] = upRes.headers["content-range"];
            res.writeHead(upRes.statusCode || 200, headers);
            upRes.pipe(res);
          });
          upReq.on("error", () => {
            if (!res.headersSent) res.writeHead(502);
            res.end();
          });
          req.on("close", () => upReq.destroy());
        };
        proxyUpstream(resolved.streamUrl);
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

  // Initialize encrypted account store & Connect engine BEFORE loading renderer
  // so startup IPC calls immediately see restored sessions and pairings.
  authStore = new AudraAuthStore(app.getPath("userData"));
  const savedYtCookie = authStore.getYouTubeCookie();
  if (savedYtCookie) {
    setYouTubeAuthCookie(savedYtCookie);
  }

  connectEngine = new AudraConnectEngine(app.getPath("userData"), {
    onStateChange: (snapshot) => sendToRenderer("connect:state", snapshot),
    onRemoteStateUpdate: (payload) => sendToRenderer("connect:remoteState", payload),
    onTransferReceived: (payload) => sendToRenderer("connect:transfer", payload),
    onPullRequested: (requesterId, requesterName) =>
      sendToRenderer("connect:pullRequest", { requesterId, requesterName }),
    onRemoteCommand: (payload) => sendToRenderer("connect:remoteCmd", payload),
    onFavoritesSynced: (tracks) => sendToRenderer("connect:favoritesSynced", tracks),
  });

  const devUrl = process.env.VITE_DEV_SERVER_URL;
  if (devUrl) {
    await mainWindow.loadURL(devUrl);
  } else {
    await mainWindow.loadFile(path.join(__dirname, "../dist/index.html"));
  }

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
ipcMain.handle("window:close", () => mainWindow?.close());
ipcMain.handle("audio:proxyBase", () => `http://127.0.0.1:${proxyPort}`);

ipcMain.handle("ytm:search", (_, query: string) => searchYouTubeMusic(query));
ipcMain.handle("ytm:findVerified", (_, title: string, artist: string, durationSec: number) =>
  findVerifiedYouTubeTrackMatch(title, artist, durationSec)
);
ipcMain.handle("ytm:charts", () => fetchTopCharts("PH"));
ipcMain.handle("ytm:newReleases", () => fetchNewReleases("PH"));
ipcMain.handle("ytm:collection", async (_, browseId: string) => {
  if (browseId.startsWith("gmix:")) {
    return getGeneratedMixTracks(browseId) || [];
  }
  if (browseId.startsWith("gpl:")) {
    const playlistId = browseId.slice(4);
    const token = await ensureGoogleAccessToken();
    if (token) {
      const tracks = await fetchGooglePlaylistTracks(playlistId, token);
      if (tracks.length > 0) return tracks;
    }
    return fetchCollectionTracks(`VL${playlistId}`, "PH");
  }
  return fetchCollectionTracks(browseId, "PH");
});
ipcMain.handle("ytm:artistSpotlight", (_, artistName: string) => fetchArtistSpotlight(artistName, "PH"));
ipcMain.handle("ytm:radio", (_, videoId: string) => fetchSongRadio(videoId));

// =============================================================================
// Account Sign-In & Per-User Personalized Recommendations (Google Browser OAuth + Spotify)
// =============================================================================
async function ensureGoogleAccessToken(): Promise<string | null> {
  const acct = authStore?.getYouTubeAccount();
  if (!acct || acct.authMethod === "COOKIE") return null;
  if (acct.accessToken && acct.expiresAt && Date.now() < acct.expiresAt - 120_000) {
    return acct.accessToken;
  }
  const cfg = authStore?.getGoogleOAuthConfig();
  if (cfg && acct.refreshToken) {
    const refreshed = await refreshGoogleAccessToken(cfg, acct.refreshToken);
    if (refreshed) {
      authStore!.updateYouTubeAccessToken(refreshed.accessToken, refreshed.expiresAt);
      return refreshed.accessToken;
    }
  }
  return acct.accessToken || null;
}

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

ipcMain.handle(
  "auth:getState",
  () =>
    authStore?.getPublicState() || {
      youtube: null,
      spotify: null,
      googleOAuthConfigured: false,
      googleClientIdPreview: null,
    }
);

ipcMain.handle("auth:openExternal", async (_, rawUrl: string) => {
  if (typeof rawUrl === "string" && rawUrl.startsWith("https://")) {
    await shell.openExternal(rawUrl);
  }
});

ipcMain.handle("auth:saveGoogleOAuthConfig", (_, clientId: string, clientSecret: string) => {
  if (!authStore) return { ok: false, error: "Auth store not ready" };
  const cid = String(clientId || "").trim();
  const csec = String(clientSecret || "").trim();
  if (!cid || !cid.includes(".apps.googleusercontent.com")) {
    return { ok: false, error: "Enter a valid Google OAuth Client ID (*.apps.googleusercontent.com)." };
  }
  const accounts = authStore.saveGoogleOAuthConfig({ clientId: cid, clientSecret: csec });
  return { ok: true, accounts };
});

ipcMain.handle("auth:importGoogleOAuthJson", async () => {
  if (!authStore || !mainWindow) return { ok: false, error: "App not ready" };
  const picked = await dialog.showOpenDialog(mainWindow, {
    title: "Select Google OAuth client_secret_*.json",
    properties: ["openFile"],
    filters: [{ name: "Google OAuth JSON", extensions: ["json"] }],
  });
  if (picked.canceled || picked.filePaths.length === 0) {
    return { ok: false, canceled: true };
  }
  try {
    const raw = fs.readFileSync(picked.filePaths[0], "utf8");
    const parsed = parseGoogleClientJson(raw);
    if (!parsed) {
      return {
        ok: false,
        error: "That file does not look like a Google Cloud Desktop OAuth client_secret_*.json file.",
      };
    }
    const accounts = authStore.saveGoogleOAuthConfig(parsed);
    return { ok: true, accounts };
  } catch (err: any) {
    return { ok: false, error: err?.message || "Failed to read JSON file" };
  }
});

ipcMain.handle("auth:cancelGoogleSignIn", () => {
  cancelPendingGoogleSignIn();
});

ipcMain.handle("auth:signInYtm", async () => {
  if (!authStore) return { ok: false, error: "Auth store not ready" };
  const cfg = authStore.getGoogleOAuthConfig();
  if (!cfg || !cfg.clientId) {
    return {
      ok: false,
      needsSetup: true,
      error: "Add your Google OAuth Desktop Client ID once to enable 1-click browser sign-in.",
    };
  }

  const result = await startGoogleBrowserSignIn(cfg, () => {
    if (mainWindow && !mainWindow.isDestroyed()) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.show();
      mainWindow.focus();
    }
  });

  if (!result.ok) {
    return result;
  }

  const accounts = authStore.saveYouTube({
    authMethod: "GOOGLE_OAUTH",
    accessToken: result.tokens.accessToken,
    refreshToken: result.tokens.refreshToken,
    expiresAt: result.tokens.expiresAt,
    cookie: null,
    name: result.tokens.name,
    email: result.tokens.email,
    avatarUrl: result.tokens.avatarUrl,
  });
  return { ok: true, accounts };
});

ipcMain.handle("auth:signOutYtm", async () => {
  cancelPendingGoogleSignIn();
  clearGeneratedMixCache();
  setYouTubeAuthCookie(null);
  return (
    authStore?.clearYouTube() || {
      youtube: null,
      spotify: null,
      googleOAuthConfigured: false,
      googleClientIdPreview: null,
    }
  );
});

ipcMain.handle("auth:fetchYtmPersonal", async () => {
  const acct = authStore?.getYouTubeAccount();
  if (!acct) return null;
  if (acct.authMethod !== "COOKIE") {
    const token = await ensureGoogleAccessToken();
    if (!token) return null;
    return fetchGooglePersonalizedHome(token, acct.name || "You");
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
        const accounts = authStore!.saveSpotify({
          spDc,
          name: profile.name,
          avatarUrl: profile.avatarUrl,
        });
        finish({ ok: true, accounts });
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
  return authStore?.clearSpotify() || { youtube: null, spotify: null };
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
ipcMain.handle("ytm:resolveStream", (_, videoId: string, forceRefresh: boolean) =>
  resolveAudioStream(videoId, forceRefresh)
);
ipcMain.handle("ytm:lyrics", (_, title: string, artist: string, durationSec: number) =>
  fetchSyncedLyrics(title, artist, durationSec)
);

ipcMain.handle("local:pickFolder", async () => {
  if (!mainWindow) return null;
  const res = await dialog.showOpenDialog(mainWindow, {
    properties: ["openDirectory"],
    title: "Select Local Music Folder (FLAC, WAV, MP3, M4A, OPUS)",
  });
  return res.canceled || res.filePaths.length === 0 ? null : res.filePaths[0];
});

ipcMain.handle("local:scan", (_, folders: string[]) => {
  const seen = new Set<string>();
  const all = [];
  for (const f of folders) {
    for (const track of scanLocalAudioFolder(f)) {
      if (!seen.has(track.id)) {
        seen.add(track.id);
        all.push(track);
      }
    }
  }
  return all;
});

ipcMain.handle("connect:getState", () => connectEngine?.getSnapshot() || null);
ipcMain.handle("connect:pair", (_, code: string) => connectEngine?.startPairing(code));
ipcMain.handle("connect:regenerate", () => connectEngine?.regenerateCode());
ipcMain.handle("connect:unpair", () => connectEngine?.unpair());
ipcMain.handle("connect:updateLocalState", (_, state: any, broadcast: boolean, forceRelay: boolean) => {
  connectEngine?.updateLocalState(state, broadcast, forceRelay);
});
ipcMain.handle("connect:setLocalActive", () => connectEngine?.setLocalAsActive());
ipcMain.handle("connect:transfer", (_, targetDeviceId: string, snapshot: any) => {
  connectEngine?.transferPlaybackTo(targetDeviceId, snapshot);
});
ipcMain.handle("connect:pull", () => connectEngine?.requestPullPlayback());
ipcMain.handle("connect:command", (_, targetDeviceId: string, action: string, extra: any) => {
  connectEngine?.sendRemoteCommand(targetDeviceId, action, extra);
});
ipcMain.handle("connect:syncFavorites", (_, tracks: any[]) => {
  connectEngine?.sendFavoritesSync(tracks);
});

app.whenReady().then(createWindow);

app.on("will-quit", () => {
  globalShortcut.unregisterAll();
  connectEngine?.shutdown();
  proxyServer?.close();
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
