import fs from "node:fs";
import http from "node:http";
import https from "node:https";
import path from "node:path";
import { app, BrowserWindow, dialog, globalShortcut, ipcMain, session } from "electron";
import { AudraAuthStore } from "./authStore";
import { AudraConnectEngine } from "./connectEngine";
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
  fetchYouTubeAccountProfile,
  findVerifiedYouTubeTrackMatch,
  isValidYouTubeAuthCookie,
  resolveAudioStream,
  searchYouTubeMusic,
  setYouTubeAuthCookie,
  VISIONOS_UA,
} from "./ytmusic";

const YT_LOGIN_URL =
  "https://accounts.google.com/AccountChooser?service=youtube&hl=en&continue=https%3A%2F%2Fmusic.youtube.com%2F";

/**
 * Strips only the Electron/app wrapper tokens from Electron's real bundled Chromium UA
 * (matching Android YouTubeLoginScreen's `; wv` cleanup) so Client Hints match the real browser engine.
 */
function buildSeamlessDesktopUserAgent(rawUa: string): string {
  const cleaned = rawUa
    .replace(/\s*audra-desktop\/[^\s]+/gi, "")
    .replace(/\s*Electron\/[^\s]+/gi, "")
    .replace(/\s{2,}/g, " ")
    .trim();
  return (
    cleaned ||
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.205 Safari/537.36"
  );
}

function isYouTubeDestinationHost(rawUrl: string): boolean {
  try {
    const u = new URL(rawUrl);
    if (u.protocol !== "https:") return false;
    const h = u.hostname.toLowerCase();
    return (
      h === "music.youtube.com" ||
      h === "m.youtube.com" ||
      h === "www.youtube.com" ||
      h === "youtube.com"
    );
  } catch {
    return false;
  }
}

async function collectMergedYouTubeCookies(authSession: Electron.Session): Promise<string> {
  const origins = [
    "https://youtube.com",
    "https://www.youtube.com",
    "https://m.youtube.com",
    "https://music.youtube.com",
  ];
  const merged = new Map<string, string>();
  for (const origin of origins) {
    try {
      const list = await authSession.cookies.get({ url: origin });
      for (const c of list) {
        if (c.name && c.value) merged.set(c.name, c.value);
      }
    } catch {
      // ignore
    }
  }
  return Array.from(merged.entries())
    .map(([k, v]) => `${k}=${v}`)
    .join("; ");
}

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
ipcMain.handle("ytm:collection", (_, browseId: string) => fetchCollectionTracks(browseId, "PH"));
ipcMain.handle("ytm:artistSpotlight", (_, artistName: string) => fetchArtistSpotlight(artistName, "PH"));
ipcMain.handle("ytm:radio", (_, videoId: string) => fetchSongRadio(videoId));

// =============================================================================
// Seamless Account Sign-In (Matches Audra Mobile — Zero Setup / Zero API Keys)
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

ipcMain.handle("auth:getState", () => authStore?.getPublicState() || { youtube: null, spotify: null });

ipcMain.handle("auth:signInYtm", async () => {
  if (!authStore) return { ok: false, error: "Auth store not ready" };
  const partition = "persist:audra_ytm_auth";
  const authSession = session.fromPartition(partition);
  // Clear previous Google cookies so each user can seamlessly pick their own Google account
  await authSession.clearStorageData({ storages: ["cookies", "localstorage"] });
  const cleanUa = buildSeamlessDesktopUserAgent(authSession.getUserAgent());
  authSession.setUserAgent(cleanUa);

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
      title: "Sign in with Google — Audra",
      backgroundColor: "#0f0f0f",
      autoHideMenuBar: true,
      webPreferences: {
        partition,
        contextIsolation: true,
        nodeIntegration: false,
      },
    });

    loginWin.webContents.setUserAgent(cleanUa);

    // Keep 2FA / account-help popups smoothly inside this same window (mirrors Android YouTubeLoginScreen)
    loginWin.webContents.setWindowOpenHandler(({ url }) => {
      if (url.startsWith("https://")) {
        void loginWin.loadURL(url, { userAgent: cleanUa });
      }
      return { action: "deny" };
    });

    let inFlight = false;
    let pendingDetectTicks = 0;

    const checkCookies = async () => {
      if (settled || inFlight || loginWin.isDestroyed()) return;
      inFlight = true;
      try {
        const currentUrl = loginWin.webContents.getURL();
        const onYouTube = isYouTubeDestinationHost(currentUrl);
        const merged = await collectMergedYouTubeCookies(authSession);
        if (isValidYouTubeAuthCookie(merged) && (onYouTube || pendingDetectTicks >= 2)) {
          // Brief beat so Set-Cookie headers finish flushing across YouTube subdomains
          await new Promise((r) => setTimeout(r, 450));
          const finalCookies = (await collectMergedYouTubeCookies(authSession)) || merged;
          const profile = (await fetchYouTubeAccountProfile(finalCookies)) || {
            name: "YouTube Music User",
            email: "",
            avatarUrl: null,
          };
          setYouTubeAuthCookie(finalCookies);
          const accounts = authStore!.saveYouTube({
            cookie: finalCookies,
            name: profile.name,
            email: profile.email,
            avatarUrl: profile.avatarUrl,
          });
          finish({ ok: true, accounts });
        } else if (isValidYouTubeAuthCookie(merged)) {
          pendingDetectTicks++;
        }
      } catch {
        // retry on next tick
      } finally {
        inFlight = false;
      }
    };

    const pollTimer = setInterval(() => void checkCookies(), 500);
    loginWin.webContents.on("did-navigate", () => void checkCookies());
    loginWin.webContents.on("did-navigate-in-page", () => void checkCookies());
    loginWin.on("closed", () => finish({ ok: false, canceled: true }));

    void loginWin.loadURL(YT_LOGIN_URL, { userAgent: cleanUa });
  });
});

ipcMain.handle("auth:signOutYtm", async () => {
  setYouTubeAuthCookie(null);
  await session.fromPartition("persist:audra_ytm_auth").clearStorageData({ storages: ["cookies", "localstorage"] });
  return authStore?.clearYouTube() || { youtube: null, spotify: null };
});

ipcMain.handle("auth:fetchYtmPersonal", async () => {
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
