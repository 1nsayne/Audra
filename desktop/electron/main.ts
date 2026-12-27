import fs from "node:fs";
import http from "node:http";
import https from "node:https";
import path from "node:path";
import { app, BrowserWindow, dialog, globalShortcut, ipcMain, session } from "electron";
import { AudraAuthStore } from "./authStore";
import { AudraSupabaseCloud } from "./supabaseCloud";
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
  type DesktopPersonalizedHome,
  type DesktopReleaseCard,
  type DesktopTrack,
} from "./ytmusic";

// Cache for taste-seeded Local PC Profile mixes so clicking any card loads instantaneously
const localProfileMixCache = new Map<string, DesktopTrack[]>();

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
ipcMain.handle("ytm:collection", (_, browseId: string) => {
  if (browseId.startsWith("lmix:")) {
    return localProfileMixCache.get(browseId) || [];
  }
  return fetchCollectionTracks(browseId, "PH");
});
ipcMain.handle("ytm:artistSpotlight", (_, artistName: string) => fetchArtistSpotlight(artistName, "PH"));
ipcMain.handle("ytm:radio", (_, videoId: string) => fetchSongRadio(videoId));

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

ipcMain.handle("auth:cloudUpdateProfile", async (_, displayName: string, favoriteArtists: string[]) => {
  if (cloudClient) await cloudClient.updateProfile(displayName, favoriteArtists);
  return getFullAccountsState();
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
