import fs from "node:fs";
import http from "node:http";
import https from "node:https";
import path from "node:path";
import { app, BrowserWindow, dialog, globalShortcut, ipcMain } from "electron";
import { AudraConnectEngine } from "./connectEngine";
import { scanLocalAudioFolder } from "./localMusic";
import {
  fetchArtistSpotlight,
  fetchCollectionTracks,
  fetchNewReleases,
  fetchSongRadio,
  fetchSyncedLyrics,
  fetchTopCharts,
  resolveAudioStream,
  searchYouTubeMusic,
  VISIONOS_UA,
} from "./ytmusic";

let mainWindow: BrowserWindow | null = null;
let connectEngine: AudraConnectEngine | null = null;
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

  const devUrl = process.env.VITE_DEV_SERVER_URL;
  if (devUrl) {
    await mainWindow.loadURL(devUrl);
  } else {
    await mainWindow.loadFile(path.join(__dirname, "../dist/index.html"));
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
ipcMain.handle("ytm:charts", () => fetchTopCharts("PH"));
ipcMain.handle("ytm:newReleases", () => fetchNewReleases("PH"));
ipcMain.handle("ytm:collection", (_, browseId: string) => fetchCollectionTracks(browseId, "PH"));
ipcMain.handle("ytm:artistSpotlight", (_, artistName: string) => fetchArtistSpotlight(artistName, "PH"));
ipcMain.handle("ytm:radio", (_, videoId: string) => fetchSongRadio(videoId));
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
