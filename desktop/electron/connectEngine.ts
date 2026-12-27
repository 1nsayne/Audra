import crypto from "node:crypto";
import dgram from "node:dgram";
import fs from "node:fs";
import https from "node:https";
import net from "node:net";
import os from "node:os";
import path from "node:path";
import QRCode from "qrcode";

export const DEFAULT_LAN_PORT = 47922;
export const DISCOVERY_UDP_PORT = 47921;
const FRAME_PREFIX = "ac1:";
const HEARTBEAT_INTERVAL_MS = 10_000;
const PEER_STALE_MS = 38_000;

export interface ConnectTrackWire {
  id: string;
  title: string;
  artist: string;
  album: string;
  durationSec: number;
  youtubeVideoId?: string | null;
  artworkUrl?: string | null;
}

export interface AudraConnectPeer {
  deviceId: string;
  name: string;
  type: "ANDROID" | "WINDOWS" | "DESKTOP";
  isActivePlayer: boolean;
  transport: "OFFLINE" | "RELAY" | "LAN_WIFI";
  lanHost?: string | null;
  lanPort: number;
  volume: number;
  nowPlayingTitle?: string | null;
  nowPlayingArtist?: string | null;
  lastSeenMs: number;
}

export interface AudraConnectSnapshot {
  isPaired: boolean;
  pairCode: string;
  formattedPairCode: string;
  pairUri: string;
  qrDataUrl: string;
  myDeviceId: string;
  myDeviceName: string;
  lanHost: string;
  lanPort: number;
  transport: "OFFLINE" | "RELAY" | "LAN_WIFI";
  lanConnected: boolean;
  relayConnected: boolean;
  devices: AudraConnectPeer[];
  activeDeviceId: string | null;
  activeDeviceName: string | null;
  remoteIsPlaying: boolean;
  remoteVolume: number;
  statusText: string;
}

export interface LocalPlaybackWireState {
  isActivePlayer: boolean;
  track: ConnectTrackWire | null;
  isPlaying: boolean;
  positionMs: number;
  volume: number;
  shuffle: boolean;
  repeatMode: string;
  queueLabel: string;
  queue: ConnectTrackWire[];
}

export interface ConnectPlaylistWire {
  id: string;
  name: string;
  description: string;
  createdAtMs: number;
  tracks: ConnectTrackWire[];
}

export interface ConnectEventCallbacks {
  onStateChange: (snapshot: AudraConnectSnapshot) => void;
  onRemoteStateUpdate: (payload: {
    activeDeviceId: string;
    activeDeviceName: string;
    track: ConnectTrackWire | null;
    isPlaying: boolean;
    positionMs: number;
    volume: number;
    shuffle: boolean;
    repeatMode: string;
    queueLabel: string;
    queue: ConnectTrackWire[];
    sentAtMs: number;
  }) => void;
  onTransferReceived: (payload: {
    fromDeviceId: string;
    fromDeviceName: string;
    targetDeviceId: string;
    track: ConnectTrackWire | null;
    isPlaying: boolean;
    positionMs: number;
    shuffle: boolean;
    repeatMode: string;
    queueLabel: string;
    queue: ConnectTrackWire[];
    sentAtMs: number;
  }) => void;
  onPullRequested: (requesterId: string, requesterName: string) => void;
  onRemoteCommand: (payload: {
    fromDeviceId: string;
    fromDeviceName: string;
    action: string;
    positionMs?: number;
    volume?: number;
    shuffle?: boolean;
    repeatMode?: string;
    track?: ConnectTrackWire | null;
    queue?: ConnectTrackWire[];
    queueLabel?: string;
  }) => void;
  onFavoritesSynced: (tracks: ConnectTrackWire[]) => void;
  onLikeDelta?: (payload: { track: ConnectTrackWire; isLiked: boolean }) => void;
  onPlaylistSynced?: (payload: { playlist: ConnectPlaylistWire; replaceTracks: boolean }) => void;
  onPlaylistDeleted?: (playlistId: string) => void;
  onRecentsSynced?: (tracks: ConnectTrackWire[]) => void;
  onLibrarySyncRequested?: () => void;
  onAccountSynced?: (payload: {
    fromDeviceName: string;
    youtube?: { cookie: string; name: string; email: string; avatarUrl: string | null } | null;
    spotify?: { spDc: string; name: string; avatarUrl: string | null } | null;
  }) => void;
  onAccountLoginDenied?: (fromDeviceName: string) => void;
}

interface PersistedConnectConfig {
  deviceId: string;
  pairCode: string;
}

export class AudraConnectEngine {
  private readonly configPath: string;
  private readonly callbacks: ConnectEventCallbacks;
  private myDeviceId: string;
  private readonly myDeviceName: string;
  private pairCode = "";
  private lanHost = "";
  private lanPort = DEFAULT_LAN_PORT;
  private qrDataUrl = "";
  private activeDeviceId: string | null = null;
  private activeDeviceName: string | null = null;
  private remoteIsPlaying = false;
  private remoteVolume = 80;
  private relayConnected = false;

  private peers = new Map<string, AudraConnectPeer>();
  private pendingRelayChunks = new Map<string, Map<number, string>>();
  private seenMsgIds = new Set<string>();
  private tcpServer: net.Server | null = null;
  private lanClients = new Set<net.Socket>();
  private udpSocket: dgram.Socket | null = null;
  private udpBeaconTimer: NodeJS.Timeout | null = null;
  private heartbeatTimer: NodeJS.Timeout | null = null;
  private relayReq: ReturnType<typeof https.get> | null = null;
  private relayReconnectTimer: NodeJS.Timeout | null = null;
  private stopped = false;

  private latestLocalState: LocalPlaybackWireState = {
    isActivePlayer: true,
    track: null,
    isPlaying: false,
    positionMs: 0,
    volume: 80,
    shuffle: false,
    repeatMode: "OFF",
    queueLabel: "Up Next",
    queue: [],
  };

  constructor(userDataDir: string, callbacks: ConnectEventCallbacks) {
    this.configPath = path.join(userDataDir, "audra-connect.json");
    this.callbacks = callbacks;
    this.myDeviceName = `${os.hostname()} (Windows)`;
    this.lanHost = this.detectLocalLanIp();

    const loaded = this.loadConfig();
    this.myDeviceId = loaded?.deviceId || `win_${crypto.randomBytes(4).toString("hex")}`;
    this.activeDeviceId = this.myDeviceId;
    this.activeDeviceName = this.myDeviceName;

    if (loaded?.pairCode) {
      void this.startPairing(loaded.pairCode);
    } else {
      // Auto-generate a ready-to-pair code on first launch so user sees a scannable QR immediately!
      const fresh = this.generateCode();
      void this.startPairing(fresh);
    }
  }

  public getSnapshot(): AudraConnectSnapshot {
    const lanConnected = this.lanClients.size > 0;
    const transport: "OFFLINE" | "RELAY" | "LAN_WIFI" = lanConnected
      ? "LAN_WIFI"
      : this.relayConnected
        ? "RELAY"
        : "OFFLINE";
    const devices = Array.from(this.peers.values()).sort((a, b) => b.lastSeenMs - a.lastSeenMs);
    const formatted = this.formatCode(this.pairCode);
    const pairUri = this.pairCode
      ? `audra://connect?code=${this.pairCode}&host=${encodeURIComponent(this.lanHost)}&port=${this.lanPort}`
      : "";

    let statusText = "Not paired";
    if (this.pairCode) {
      if (lanConnected && devices.length > 0) {
        statusText = `Connected over Local Wi-Fi · ${devices[0].name}`;
      } else if (devices.length > 0) {
        statusText = `Connected via Cloud Relay · ${devices[0].name}`;
      } else if (this.relayConnected) {
        statusText = `Ready · Enter ${formatted} in Audra Android`;
      } else {
        statusText = `Listening on Wi-Fi (${this.lanHost || "LAN"})`;
      }
    }

    return {
      isPaired: this.pairCode.length >= 6,
      pairCode: this.pairCode,
      formattedPairCode: formatted,
      pairUri,
      qrDataUrl: this.qrDataUrl,
      myDeviceId: this.myDeviceId,
      myDeviceName: this.myDeviceName,
      lanHost: this.lanHost,
      lanPort: this.lanPort,
      transport,
      lanConnected,
      relayConnected: this.relayConnected,
      devices,
      activeDeviceId: this.activeDeviceId,
      activeDeviceName: this.activeDeviceName,
      remoteIsPlaying: this.remoteIsPlaying,
      remoteVolume: this.remoteVolume,
      statusText,
    };
  }

  public updateLocalState(state: LocalPlaybackWireState, broadcast = false, forceRelay = false): void {
    this.latestLocalState = state;
    if (state.isActivePlayer) {
      this.activeDeviceId = this.myDeviceId;
      this.activeDeviceName = this.myDeviceName;
    }
    if (broadcast && this.pairCode && state.isActivePlayer && state.track) {
      this.sendEnvelope(
        "STATE_UPDATE",
        {
          activeDeviceId: this.myDeviceId,
          activeDeviceName: this.myDeviceName,
          track: state.track,
          isPlaying: state.isPlaying,
          positionMs: Math.max(0, Math.round(state.positionMs)),
          volume: Math.max(0, Math.min(100, Math.round(state.volume))),
          shuffle: state.shuffle,
          repeatMode: state.repeatMode,
          queueLabel: state.queueLabel,
          queue: state.queue.slice(0, 35),
        },
        forceRelay
      );
    }
  }

  public async startPairing(rawCode: string): Promise<AudraConnectSnapshot> {
    const code = this.normalizeCode(rawCode);
    if (code.length < 6) return this.getSnapshot();

    this.stopTransports();
    this.peers.clear();
    this.pairCode = code;
    this.lanHost = this.detectLocalLanIp();
    this.saveConfig({ deviceId: this.myDeviceId, pairCode: code });

    const pairUri = `audra://connect?code=${code}&host=${encodeURIComponent(this.lanHost)}&port=${this.lanPort}`;
    try {
      this.qrDataUrl = await QRCode.toDataURL(pairUri, {
        width: 320,
        margin: 1,
        errorCorrectionLevel: "H",
        color: { dark: "#09090B", light: "#FFFFFF" },
      });
    } catch {
      this.qrDataUrl = "";
    }

    this.startLanTcpServer();
    this.startUdpDiscovery();
    this.startRelayStream();
    this.startHeartbeat();
    this.sendHello(true);
    this.emitSnapshot();
    return this.getSnapshot();
  }

  public async regenerateCode(): Promise<AudraConnectSnapshot> {
    const fresh = this.generateCode();
    return this.startPairing(fresh);
  }

  public unpair(): AudraConnectSnapshot {
    if (this.pairCode) {
      this.sendEnvelope("BYE", {}, true);
    }
    this.stopTransports();
    this.peers.clear();
    this.pairCode = "";
    this.qrDataUrl = "";
    this.activeDeviceId = this.myDeviceId;
    this.activeDeviceName = this.myDeviceName;
    try {
      if (fs.existsSync(this.configPath)) fs.unlinkSync(this.configPath);
    } catch {
      // ignore
    }
    this.emitSnapshot();
    return this.getSnapshot();
  }

  public setLocalAsActive(): void {
    this.activeDeviceId = this.myDeviceId;
    this.activeDeviceName = this.myDeviceName;
    this.emitSnapshot();
  }

  public transferPlaybackTo(targetDeviceId: string, snapshot: LocalPlaybackWireState): void {
    if (!this.pairCode || !targetDeviceId) return;
    if (targetDeviceId === this.myDeviceId) {
      this.requestPullPlayback();
      return;
    }
    const targetPeer = this.peers.get(targetDeviceId);
    this.activeDeviceId = targetDeviceId;
    this.activeDeviceName = targetPeer?.name || "Android Phone";
    this.remoteIsPlaying = snapshot.isPlaying;
    this.remoteVolume = targetPeer?.volume ?? this.remoteVolume;
    this.sendEnvelope(
      "TRANSFER_PLAYBACK",
      {
        targetDeviceId,
        track: snapshot.track,
        isPlaying: snapshot.isPlaying,
        positionMs: Math.max(0, Math.round(snapshot.positionMs)),
        shuffle: snapshot.shuffle,
        repeatMode: snapshot.repeatMode,
        queueLabel: snapshot.queueLabel,
        queue: snapshot.queue.slice(0, 35),
      },
      true
    );
    this.emitSnapshot();
  }

  public requestPullPlayback(): void {
    if (!this.pairCode) return;
    this.sendEnvelope(
      "PULL_REQUEST",
      {
        targetDeviceId: this.myDeviceId,
        fromDeviceId: this.activeDeviceId || "",
      },
      true
    );
  }

  public sendRemoteCommand(
    targetDeviceId: string,
    action: string,
    extra: {
      positionMs?: number;
      volume?: number;
      shuffle?: boolean;
      repeatMode?: string;
      track?: ConnectTrackWire | null;
      queue?: ConnectTrackWire[];
      queueLabel?: string;
    } = {}
  ): void {
    if (!this.pairCode || !targetDeviceId) return;
    if (action === "SET_VOLUME" && typeof extra.volume === "number") {
      this.remoteVolume = Math.max(0, Math.min(100, Math.round(extra.volume)));
      this.emitSnapshot();
    }
    const critical = ["PLAY_TRACK", "TOGGLE_PLAY", "PLAY", "PAUSE", "NEXT", "PREVIOUS"].includes(action);
    this.sendEnvelope(
      "REMOTE_CMD",
      {
        targetDeviceId,
        action,
        ...extra,
      },
      critical
    );
  }

  public sendFavoritesSync(tracks: ConnectTrackWire[]): void {
    if (!this.pairCode || tracks.length === 0) return;
    const online = tracks.filter((t) => Boolean(t.youtubeVideoId)).slice(0, 150);
    const lan = this.lanClients.size > 0;
    const chunkSize = lan ? 35 : 8;
    void (async () => {
      for (let i = 0; i < online.length; i += chunkSize) {
        this.sendEnvelope("LIBRARY_SYNC", { tracks: online.slice(i, i + chunkSize) }, !lan);
        if (!lan) await new Promise((r) => setTimeout(r, 180));
      }
    })();
  }

  public sendLikeDelta(track: ConnectTrackWire, isLiked: boolean): void {
    if (!this.pairCode || !track.youtubeVideoId) return;
    this.sendEnvelope("LIKE_DELTA", { track, isLiked }, true);
  }

  public sendPlaylistUpsert(playlist: ConnectPlaylistWire): void {
    if (!this.pairCode || !playlist.id || !playlist.name) return;
    const online = (playlist.tracks || []).filter((t) => Boolean(t.youtubeVideoId)).slice(0, 80);
    const lan = this.lanClients.size > 0;
    const chunkSize = lan ? 35 : 8;
    void (async () => {
      if (online.length === 0) {
        this.sendEnvelope(
          "PLAYLIST_DELTA",
          {
            action: "UPSERT",
            id: playlist.id,
            name: playlist.name.slice(0, 80),
            description: (playlist.description || "").slice(0, 160),
            createdAtMs: playlist.createdAtMs || Date.now(),
            replaceTracks: true,
            tracks: [],
          },
          true
        );
        return;
      }
      for (let i = 0; i < online.length; i += chunkSize) {
        this.sendEnvelope(
          "PLAYLIST_DELTA",
          {
            action: "UPSERT",
            id: playlist.id,
            name: playlist.name.slice(0, 80),
            description: (playlist.description || "").slice(0, 160),
            createdAtMs: playlist.createdAtMs || Date.now(),
            replaceTracks: i === 0,
            tracks: online.slice(i, i + chunkSize),
          },
          true
        );
        if (!lan) await new Promise((r) => setTimeout(r, 180));
      }
    })();
  }

  public sendPlaylistDelete(playlistId: string): void {
    if (!this.pairCode || !playlistId) return;
    this.sendEnvelope("PLAYLIST_DELTA", { action: "DELETE", playlistId }, true);
  }

  public sendRecentTrack(track: ConnectTrackWire): void {
    if (!this.pairCode || !track.youtubeVideoId) return;
    this.sendEnvelope("RECENTS_SYNC", { tracks: [track] }, this.lanClients.size === 0);
  }

  public requestFullLibrarySync(): void {
    if (!this.pairCode) return;
    this.sendEnvelope("LIBRARY_SYNC_REQUEST", {}, true);
  }

  public sendFullLibrarySync(
    likedTracks: ConnectTrackWire[],
    playlists: ConnectPlaylistWire[],
    recentTracks: ConnectTrackWire[]
  ): void {
    if (!this.pairCode) return;
    const lan = this.lanClients.size > 0;
    const chunkSize = lan ? 35 : 8;
    void (async () => {
      const onlineLikes = likedTracks.filter((t) => Boolean(t.youtubeVideoId)).slice(0, 150);
      for (let i = 0; i < onlineLikes.length; i += chunkSize) {
        this.sendEnvelope("LIBRARY_SYNC", { tracks: onlineLikes.slice(i, i + chunkSize) }, !lan);
        if (!lan) await new Promise((r) => setTimeout(r, 200));
      }
      for (const pl of playlists.slice(0, 25)) {
        const online = (pl.tracks || []).filter((t) => Boolean(t.youtubeVideoId)).slice(0, 80);
        if (online.length === 0) {
          this.sendEnvelope(
            "PLAYLIST_DELTA",
            {
              action: "UPSERT",
              id: pl.id,
              name: pl.name.slice(0, 80),
              description: (pl.description || "").slice(0, 160),
              createdAtMs: pl.createdAtMs || Date.now(),
              replaceTracks: false,
              tracks: [],
            },
            !lan
          );
          if (!lan) await new Promise((r) => setTimeout(r, 160));
        } else {
          for (let i = 0; i < online.length; i += chunkSize) {
            this.sendEnvelope(
              "PLAYLIST_DELTA",
              {
                action: "UPSERT",
                id: pl.id,
                name: pl.name.slice(0, 80),
                description: (pl.description || "").slice(0, 160),
                createdAtMs: pl.createdAtMs || Date.now(),
                replaceTracks: false,
                tracks: online.slice(i, i + chunkSize),
              },
              !lan
            );
            if (!lan) await new Promise((r) => setTimeout(r, 200));
          }
        }
      }
      const onlineRecents = recentTracks.filter((t) => Boolean(t.youtubeVideoId)).slice(0, 35);
      for (let i = 0; i < onlineRecents.length; i += chunkSize) {
        this.sendEnvelope("RECENTS_SYNC", { tracks: onlineRecents.slice(i, i + chunkSize) }, !lan);
        if (!lan) await new Promise((r) => setTimeout(r, 180));
      }
    })();
  }

  public requestAccountLoginFromPhone(): boolean {
    if (!this.pairCode) return false;
    this.sendEnvelope(
      "ACCOUNT_LOGIN_REQUEST",
      {
        requesterDeviceId: this.myDeviceId,
        requesterName: this.myDeviceName,
      },
      true
    );
    return true;
  }

  public shutdown(): void {
    this.stopped = true;
    if (this.pairCode) {
      this.sendEnvelope("BYE", {}, true);
    }
    this.stopTransports();
  }

  private startLanTcpServer(): void {
    const server = net.createServer((socket) => {
      socket.setNoDelay(true);
      socket.setKeepAlive(true, 10_000);
      this.lanClients.add(socket);
      this.emitSnapshot();

      let buffer = "";
      socket.on("data", (chunk) => {
        buffer += chunk.toString("utf8");
        let nl = buffer.indexOf("\n");
        while (nl >= 0) {
          const line = buffer.slice(0, nl).trim();
          buffer = buffer.slice(nl + 1);
          if (line) this.handleEncryptedFrame(line, "LAN_WIFI");
          nl = buffer.indexOf("\n");
        }
      });

      const cleanup = () => {
        this.lanClients.delete(socket);
        this.emitSnapshot();
      };
      socket.on("close", cleanup);
      socket.on("error", cleanup);
    });

    server.on("error", () => {
      // If default port busy, fallback to ephemeral LAN port
      try {
        server.listen(0, "0.0.0.0", () => {
          const addr = server.address();
          if (addr && typeof addr === "object") {
            this.lanPort = addr.port;
            this.emitSnapshot();
          }
        });
      } catch {
        // Relay still covers sync seamlessly
      }
    });

    server.listen(DEFAULT_LAN_PORT, "0.0.0.0", () => {
      this.lanPort = DEFAULT_LAN_PORT;
    });
    this.tcpServer = server;
  }

  private startUdpDiscovery(): void {
    try {
      const sock = dgram.createSocket({ type: "udp4", reuseAddr: true });
      const fp = this.deriveLanFingerprint(this.pairCode);

      const makeBeacon = () =>
        Buffer.from(
          JSON.stringify({
            magic: "AUDRA_CONNECT",
            fp,
            port: this.lanPort,
            deviceId: this.myDeviceId,
            name: this.myDeviceName,
          }),
          "utf8"
        );

      sock.on("message", (msg, rinfo) => {
        try {
          const parsed = JSON.parse(msg.toString("utf8"));
          if (parsed.magic === "AUDRA_DISCOVER" && parsed.fp === fp) {
            const reply = makeBeacon();
            sock.send(reply, 0, reply.length, rinfo.port, rinfo.address);
            sock.send(reply, 0, reply.length, DISCOVERY_UDP_PORT, rinfo.address);
          }
        } catch {
          // ignore non-Audra UDP packets
        }
      });

      sock.on("error", () => {
        // Ignore if UDP port unavailable
      });

      sock.bind(DISCOVERY_UDP_PORT, () => {
        try {
          sock.setBroadcast(true);
        } catch {
          // ignore
        }
        const broadcastBeacon = () => {
          if (!this.pairCode || this.stopped) return;
          const payload = makeBeacon();
          try {
            sock.send(payload, 0, payload.length, DISCOVERY_UDP_PORT, "255.255.255.255");
          } catch {
            // ignore
          }
        };
        broadcastBeacon();
        this.udpBeaconTimer = setInterval(broadcastBeacon, 4_000);
      });

      this.udpSocket = sock;
    } catch {
      // LAN direct IP / Relay still active
    }
  }

  private startRelayStream(): void {
    const code = this.pairCode;
    if (!code || this.stopped) return;
    const topic = this.deriveRelayTopic(code);
    const url = `https://ntfy.sh/${topic}/json?since=30s`;

    const req = https.get(
      url,
      { headers: { "User-Agent": "AudraConnect/1.0 (Windows)" } },
      (res) => {
        if (res.statusCode !== 200) {
          this.relayConnected = false;
          this.emitSnapshot();
          this.scheduleRelayReconnect(code);
          return;
        }
        this.relayConnected = true;
        this.emitSnapshot();

        let buf = "";
        res.setTimeout(90_000, () => {
          try {
            req.destroy();
          } catch {
            // ignore
          }
        });
        res.on("data", (chunk: Buffer) => {
          buf += chunk.toString("utf8");
          let idx = buf.indexOf("\n");
          while (idx >= 0) {
            const line = buf.slice(0, idx).trim();
            buf = buf.slice(idx + 1);
            if (line) {
              try {
                const env = JSON.parse(line);
                if (env.event === "message" && typeof env.message === "string") {
                  this.handleEncryptedFrame(env.message.trim(), "RELAY");
                }
              } catch {
                // ignore keepalive lines
              }
            }
            idx = buf.indexOf("\n");
          }
        });

        res.on("end", () => {
          this.relayConnected = false;
          this.emitSnapshot();
          this.scheduleRelayReconnect(code);
        });
      }
    );

    req.on("error", () => {
      this.relayConnected = false;
      this.emitSnapshot();
      this.scheduleRelayReconnect(code);
    });
    this.relayReq = req;
  }

  private scheduleRelayReconnect(code: string): void {
    if (this.stopped || this.pairCode !== code) return;
    if (this.relayReconnectTimer) clearTimeout(this.relayReconnectTimer);
    this.relayReconnectTimer = setTimeout(() => {
      if (!this.stopped && this.pairCode === code) {
        this.startRelayStream();
      }
    }, 3_500);
  }

  private startHeartbeat(): void {
    if (this.heartbeatTimer) clearInterval(this.heartbeatTimer);
    this.heartbeatTimer = setInterval(() => {
      if (!this.pairCode || this.stopped) return;
      const cutoff = Date.now() - PEER_STALE_MS;
      let changed = false;
      for (const [id, peer] of this.peers.entries()) {
        if (peer.lastSeenMs < cutoff) {
          this.peers.delete(id);
          changed = true;
        }
      }
      if (changed) this.emitSnapshot();
      this.sendHello(this.lanClients.size === 0);
    }, HEARTBEAT_INTERVAL_MS);
  }

  private sendHello(forceRelay: boolean): void {
    if (!this.pairCode) return;
    this.sendEnvelope(
      "HELLO",
      {
        isActivePlayer: this.latestLocalState.isActivePlayer && !!this.latestLocalState.track,
        volume: Math.round(this.latestLocalState.volume),
        lanHost: this.lanHost,
        lanPort: this.lanPort,
        nowPlayingTitle: this.latestLocalState.track?.title || "",
        nowPlayingArtist: this.latestLocalState.track?.artist || "",
      },
      forceRelay
    );
  }

  private sendEnvelope(type: string, payload: Record<string, unknown>, forceRelay = false): void {
    const code = this.pairCode;
    if (!code) return;
    const msgId = crypto.randomBytes(6).toString("hex");
    this.rememberMsgId(msgId);

    const envelope = {
      ...payload,
      v: 1,
      msgId,
      type,
      senderId: this.myDeviceId,
      senderName: this.myDeviceName,
      deviceType: "WINDOWS",
      lanHost: this.lanHost,
      lanPort: this.lanPort,
      sentAtMs: Date.now(),
    };

    const encrypted = this.encryptFrame(code, JSON.stringify(envelope));
    if (!encrypted) return;

    let sentLan = false;
    for (const sock of this.lanClients) {
      if (!sock.destroyed && sock.writable) {
        try {
          sock.write(`${encrypted}\n`);
          sentLan = true;
        } catch {
          // ignore
        }
      }
    }

    if (!sentLan || forceRelay) {
      const topic = this.deriveRelayTopic(code);
      const relayPayloads: string[] = [];
      if (encrypted.length > 2_600) {
        const partId = crypto.randomBytes(4).toString("hex");
        const chunkLen = 2_200;
        const total = Math.ceil(encrypted.length / chunkLen);
        for (let i = 0; i < total; i++) {
          relayPayloads.push(
            `ac1p:${partId}:${i + 1}/${total}:${encrypted.slice(i * chunkLen, (i + 1) * chunkLen)}`
          );
        }
      } else {
        relayPayloads.push(encrypted);
      }

      void (async () => {
        for (let i = 0; i < relayPayloads.length; i++) {
          const body = Buffer.from(relayPayloads[i], "utf8");
          for (let attempt = 0; attempt < 3; attempt++) {
            const status = await new Promise<number>((resolve) => {
              const req = https.request(
                `https://ntfy.sh/${topic}`,
                {
                  method: "POST",
                  headers: {
                    "Content-Type": "text/plain; charset=utf-8",
                    "Content-Length": body.length,
                    "User-Agent": "AudraConnect/1.0 (Windows)",
                  },
                },
                (res) => {
                  res.resume();
                  resolve(res.statusCode || 0);
                }
              );
              req.setTimeout(4000, () => {
                req.destroy();
                resolve(0);
              });
              req.on("error", () => resolve(0));
              req.write(body);
              req.end();
            });
            if (status >= 200 && status < 300) break;
            if (attempt < 2) {
              await new Promise((r) => setTimeout(r, status === 429 ? 700 * (attempt + 1) : 350 * (attempt + 1)));
            }
          }
          if (i + 1 < relayPayloads.length) {
            await new Promise((r) => setTimeout(r, 150));
          }
        }
      })();
    }
  }

  private reassembleFrameIfNeeded(rawFrame: string): string | null {
    if (!rawFrame.startsWith("ac1p:")) return rawFrame;
    const firstColon = rawFrame.indexOf(":", 5);
    if (firstColon <= 5) return null;
    const secondColon = rawFrame.indexOf(":", firstColon + 1);
    if (secondColon <= firstColon + 1) return null;
    const partId = rawFrame.slice(5, firstColon);
    const [idxStr, totalStr] = rawFrame.slice(firstColon + 1, secondColon).split("/");
    const idx = Number.parseInt(idxStr || "", 10);
    const total = Number.parseInt(totalStr || "", 10);
    if (!Number.isFinite(idx) || !Number.isFinite(total) || idx < 1 || total < 1 || total > 24 || idx > total) {
      return null;
    }
    const slice = rawFrame.slice(secondColon + 1);
    let bucket = this.pendingRelayChunks.get(partId);
    if (!bucket) {
      bucket = new Map<number, string>();
      this.pendingRelayChunks.set(partId, bucket);
    }
    bucket.set(idx, slice);
    if (bucket.size < total) return null;
    this.pendingRelayChunks.delete(partId);
    let combined = "";
    for (let i = 1; i <= total; i++) {
      const part = bucket.get(i);
      if (part === undefined) return null;
      combined += part;
    }
    return combined;
  }

  private handleEncryptedFrame(frame: string, transport: "LAN_WIFI" | "RELAY"): void {
    if (!this.pairCode) return;
    const assembled = this.reassembleFrameIfNeeded(frame);
    if (!assembled) return;
    const plaintext = this.decryptFrame(this.pairCode, assembled);
    if (!plaintext) return;

    let msg: Record<string, any>;
    try {
      msg = JSON.parse(plaintext);
    } catch {
      return;
    }

    const senderId = String(msg.senderId || "").trim();
    if (!senderId || senderId === this.myDeviceId) return;

    const msgId = String(msg.msgId || "").trim();
    if (msgId && !this.rememberMsgId(msgId)) return;

    const senderName = String(msg.senderName || "Android Phone").trim().slice(0, 40) || "Android Phone";
    const devType: "ANDROID" | "WINDOWS" | "DESKTOP" =
      msg.deviceType === "WINDOWS" ? "WINDOWS" : msg.deviceType === "DESKTOP" ? "DESKTOP" : "ANDROID";
    const type = String(msg.type || "");

    if (type === "BYE") {
      this.peers.delete(senderId);
      if (this.activeDeviceId === senderId) {
        this.activeDeviceId = this.myDeviceId;
        this.activeDeviceName = this.myDeviceName;
      }
      this.emitSnapshot();
      return;
    }

    const prev = this.peers.get(senderId);
    const peer: AudraConnectPeer = {
      deviceId: senderId,
      name: senderName,
      type: devType,
      isActivePlayer: Boolean(msg.isActivePlayer ?? prev?.isActivePlayer ?? false),
      transport: transport === "LAN_WIFI" || (prev?.transport === "LAN_WIFI" && this.lanClients.size > 0)
        ? "LAN_WIFI"
        : transport,
      lanHost: msg.lanHost || prev?.lanHost || null,
      lanPort: Number(msg.lanPort) || DEFAULT_LAN_PORT,
      volume: typeof msg.volume === "number" ? Math.max(0, Math.min(100, msg.volume)) : (prev?.volume ?? 80),
      nowPlayingTitle: msg.nowPlayingTitle || msg.track?.title || prev?.nowPlayingTitle || null,
      nowPlayingArtist: msg.nowPlayingArtist || msg.track?.artist || prev?.nowPlayingArtist || null,
      lastSeenMs: Date.now(),
    };
    this.peers.set(senderId, peer);
    this.emitSnapshot();

    switch (type) {
      case "HELLO": {
        this.sendEnvelope(
          "HEARTBEAT",
          {
            isActivePlayer: this.latestLocalState.isActivePlayer && !!this.latestLocalState.track,
            volume: Math.round(this.latestLocalState.volume),
            lanHost: this.lanHost,
            lanPort: this.lanPort,
            nowPlayingTitle: this.latestLocalState.track?.title || "",
            nowPlayingArtist: this.latestLocalState.track?.artist || "",
          },
          this.lanClients.size === 0
        );
        if (this.latestLocalState.isActivePlayer && this.latestLocalState.track) {
          this.updateLocalState(this.latestLocalState, true, true);
        }
        // Auto-converge full library (Likes + Playlists + Recents) when phone connects
        this.callbacks.onLibrarySyncRequested?.();
        this.requestFullLibrarySync();
        break;
      }
      case "STATE_UPDATE": {
        const activeId = String(msg.activeDeviceId || senderId);
        const activeName = String(msg.activeDeviceName || senderName);
        this.activeDeviceId = activeId;
        this.activeDeviceName = activeName;
        if (activeId !== this.myDeviceId) {
          this.remoteIsPlaying = Boolean(msg.isPlaying);
          if (typeof msg.volume === "number") this.remoteVolume = Math.max(0, Math.min(100, msg.volume));
        }
        this.peers.set(senderId, {
          ...peer,
          isActivePlayer: activeId === senderId,
          nowPlayingTitle: msg.track?.title || peer.nowPlayingTitle,
          nowPlayingArtist: msg.track?.artist || peer.nowPlayingArtist,
        });
        this.emitSnapshot();
        if (activeId !== this.myDeviceId) {
          this.callbacks.onRemoteStateUpdate({
            activeDeviceId: activeId,
            activeDeviceName: activeName,
            track: this.parseWireTrack(msg.track),
            isPlaying: Boolean(msg.isPlaying),
            positionMs: Math.max(0, Number(msg.positionMs) || 0),
            volume: typeof msg.volume === "number" ? msg.volume : peer.volume,
            shuffle: Boolean(msg.shuffle),
            repeatMode: String(msg.repeatMode || "OFF"),
            queueLabel: String(msg.queueLabel || "Audra Connect"),
            queue: Array.isArray(msg.queue) ? msg.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[] : [],
            sentAtMs: Number(msg.sentAtMs) || Date.now(),
          });
        }
        break;
      }
      case "TRANSFER_PLAYBACK": {
        const targetId = String(msg.targetDeviceId || "");
        if (targetId === this.myDeviceId) {
          this.activeDeviceId = this.myDeviceId;
          this.activeDeviceName = this.myDeviceName;
        } else if (targetId) {
          this.activeDeviceId = targetId;
          this.activeDeviceName = this.peers.get(targetId)?.name || senderName;
          this.remoteIsPlaying = Boolean(msg.isPlaying);
        }
        this.emitSnapshot();
        this.callbacks.onTransferReceived({
          fromDeviceId: senderId,
          fromDeviceName: senderName,
          targetDeviceId: targetId,
          track: this.parseWireTrack(msg.track),
          isPlaying: msg.isPlaying !== false,
          positionMs: Math.max(0, Number(msg.positionMs) || 0),
          shuffle: Boolean(msg.shuffle),
          repeatMode: String(msg.repeatMode || "OFF"),
          queueLabel: String(msg.queueLabel || "Audra Connect"),
          queue: Array.isArray(msg.queue) ? msg.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[] : [],
          sentAtMs: Number(msg.sentAtMs) || Date.now(),
        });
        break;
      }
      case "PULL_REQUEST": {
        const requesterId = String(msg.targetDeviceId || senderId);
        this.callbacks.onPullRequested(requesterId, senderName);
        break;
      }
      case "REMOTE_CMD": {
        const targetId = String(msg.targetDeviceId || "");
        if (targetId && targetId !== this.myDeviceId) return;
        const action = String(msg.action || "");
        if (!action) return;
        this.callbacks.onRemoteCommand({
          fromDeviceId: senderId,
          fromDeviceName: senderName,
          action,
          positionMs: typeof msg.positionMs === "number" ? msg.positionMs : undefined,
          volume: typeof msg.volume === "number" ? msg.volume : undefined,
          shuffle: typeof msg.shuffle === "boolean" ? msg.shuffle : undefined,
          repeatMode: typeof msg.repeatMode === "string" ? msg.repeatMode : undefined,
          track: this.parseWireTrack(msg.track),
          queue: Array.isArray(msg.queue) ? msg.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[] : [],
          queueLabel: typeof msg.queueLabel === "string" ? msg.queueLabel : undefined,
        });
        break;
      }
      case "LIBRARY_SYNC": {
        if (Array.isArray(msg.tracks)) {
          const parsed = msg.tracks.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[];
          if (parsed.length > 0) this.callbacks.onFavoritesSynced(parsed);
        }
        break;
      }
      case "LIKE_DELTA": {
        const track = this.parseWireTrack(msg.track);
        if (track) {
          this.callbacks.onLikeDelta?.({ track, isLiked: Boolean(msg.isLiked) });
        }
        break;
      }
      case "PLAYLIST_DELTA": {
        const action = String(msg.action || "").toUpperCase();
        if (action === "DELETE") {
          const pid = String(msg.playlistId || "").trim();
          if (pid) this.callbacks.onPlaylistDeleted?.(pid);
        } else {
          const id = String(msg.id || "").trim();
          const name = String(msg.name || "").trim();
          if (id && name) {
            const tracks = Array.isArray(msg.tracks)
              ? (msg.tracks.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
              : [];
            this.callbacks.onPlaylistSynced?.({
              playlist: {
                id,
                name,
                description: String(msg.description || ""),
                createdAtMs: Number(msg.createdAtMs) || Date.now(),
                tracks,
              },
              replaceTracks: Boolean(msg.replaceTracks),
            });
          }
        }
        break;
      }
      case "RECENTS_SYNC": {
        if (Array.isArray(msg.tracks)) {
          const parsed = msg.tracks.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[];
          if (parsed.length > 0) this.callbacks.onRecentsSynced?.(parsed);
        }
        break;
      }
      case "LIBRARY_SYNC_REQUEST": {
        this.callbacks.onLibrarySyncRequested?.();
        break;
      }
      case "ACCOUNT_SYNC": {
        const targetId = String(msg.targetDeviceId || "");
        if (targetId && targetId !== this.myDeviceId) return;
        const yt =
          msg.youtube && typeof msg.youtube === "object" && typeof msg.youtube.cookie === "string"
            ? {
                cookie: String(msg.youtube.cookie).trim(),
                name: String(msg.youtube.name || "YouTube Music").trim(),
                email: String(msg.youtube.email || "").trim(),
                avatarUrl:
                  typeof msg.youtube.avatarUrl === "string" && msg.youtube.avatarUrl.startsWith("https://")
                    ? msg.youtube.avatarUrl
                    : null,
              }
            : null;
        const sp =
          msg.spotify && typeof msg.spotify === "object" && typeof msg.spotify.spDc === "string"
            ? {
                spDc: String(msg.spotify.spDc).trim(),
                name: String(msg.spotify.name || "Spotify User").trim(),
                avatarUrl:
                  typeof msg.spotify.avatarUrl === "string" && msg.spotify.avatarUrl.startsWith("https://")
                    ? msg.spotify.avatarUrl
                    : null,
              }
            : null;
        if (yt || sp) {
          this.callbacks.onAccountSynced?.({
            fromDeviceName: senderName,
            youtube: yt,
            spotify: sp,
          });
        }
        break;
      }
      case "ACCOUNT_LOGIN_DENIED": {
        const targetId = String(msg.targetDeviceId || "");
        if (targetId && targetId !== this.myDeviceId) return;
        this.callbacks.onAccountLoginDenied?.(senderName);
        break;
      }
    }
  }

  private parseWireTrack(raw: any): ConnectTrackWire | null {
    if (!raw || typeof raw !== "object") return null;
    const title = String(raw.title || "").trim().slice(0, 140);
    if (!title) return null;
    const vid = typeof raw.youtubeVideoId === "string" && /^[A-Za-z0-9_-]{11}$/.test(raw.youtubeVideoId.trim())
      ? raw.youtubeVideoId.trim()
      : null;
    return {
      id: String(raw.id || (vid ? `yt_${vid}` : `cn_${title}`)).trim(),
      title,
      artist: String(raw.artist || "Unknown Artist").trim().slice(0, 100),
      album: String(raw.album || "Audra Connect").trim().slice(0, 100),
      durationSec: Math.max(0, Math.min(36_000, Number(raw.durationSec) || 210)),
      youtubeVideoId: vid,
      artworkUrl: typeof raw.artworkUrl === "string" && raw.artworkUrl.startsWith("https://")
        ? raw.artworkUrl
        : null,
    };
  }

  private stopTransports(): void {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
    if (this.udpBeaconTimer) {
      clearInterval(this.udpBeaconTimer);
      this.udpBeaconTimer = null;
    }
    if (this.relayReconnectTimer) {
      clearTimeout(this.relayReconnectTimer);
      this.relayReconnectTimer = null;
    }
    try {
      this.relayReq?.destroy();
    } catch {
      // ignore
    }
    this.relayReq = null;
    this.relayConnected = false;

    try {
      this.udpSocket?.close();
    } catch {
      // ignore
    }
    this.udpSocket = null;

    for (const sock of this.lanClients) {
      try {
        sock.destroy();
      } catch {
        // ignore
      }
    }
    this.lanClients.clear();

    try {
      this.tcpServer?.close();
    } catch {
      // ignore
    }
    this.tcpServer = null;
  }

  private rememberMsgId(id: string): boolean {
    if (this.seenMsgIds.has(id)) return false;
    this.seenMsgIds.add(id);
    if (this.seenMsgIds.size > 250) {
      const first = this.seenMsgIds.values().next().value;
      if (first) this.seenMsgIds.delete(first);
    }
    return true;
  }

  private emitSnapshot(): void {
    this.callbacks.onStateChange(this.getSnapshot());
  }

  private deriveRelayTopic(code: string): string {
    const hash = crypto.createHash("sha256").update(`audra-connect-topic-v1:${code}`, "utf8").digest();
    return `audra_cn_${hash.subarray(0, 12).toString("hex")}`;
  }

  private deriveLanFingerprint(code: string): string {
    const hash = crypto.createHash("sha256").update(`audra-connect-lan-v1:${code}`, "utf8").digest();
    return hash.subarray(0, 8).toString("hex");
  }

  private deriveAesKey(code: string): Buffer {
    return crypto.createHash("sha256").update(`audra-connect-key-v1:${code}`, "utf8").digest();
  }

  private encryptFrame(code: string, plaintext: string): string | null {
    try {
      const iv = crypto.randomBytes(12);
      const cipher = crypto.createCipheriv("aes-256-gcm", this.deriveAesKey(code), iv);
      const enc = Buffer.concat([cipher.update(plaintext, "utf8"), cipher.final()]);
      const tag = cipher.getAuthTag();
      return FRAME_PREFIX + Buffer.concat([iv, enc, tag]).toString("base64");
    } catch {
      return null;
    }
  }

  private decryptFrame(code: string, frame: string): string | null {
    if (!frame.startsWith(FRAME_PREFIX)) return null;
    try {
      const raw = Buffer.from(frame.slice(FRAME_PREFIX.length), "base64");
      if (raw.length <= 28) return null;
      const iv = raw.subarray(0, 12);
      const tag = raw.subarray(raw.length - 16);
      const ciphertext = raw.subarray(12, raw.length - 16);
      const decipher = crypto.createDecipheriv("aes-256-gcm", this.deriveAesKey(code), iv);
      decipher.setAuthTag(tag);
      return Buffer.concat([decipher.update(ciphertext), decipher.final()]).toString("utf8");
    } catch {
      return null;
    }
  }

  private generateCode(): string {
    const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    let out = "";
    const bytes = crypto.randomBytes(8);
    for (let i = 0; i < 8; i++) {
      out += alphabet[bytes[i] % alphabet.length];
    }
    return out;
  }

  private normalizeCode(raw: string): string {
    const match = raw.match(/[?&]code=([A-Za-z0-9-]+)/i);
    const base = match ? match[1] : raw;
    return base.toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 8);
  }

  private formatCode(code: string): string {
    return code.length === 8 ? `${code.slice(0, 4)}-${code.slice(4)}` : code;
  }

  private detectLocalLanIp(): string {
    const nets = os.networkInterfaces();
    const virtualRe =
      /vethernet|wsl|hyper-v|virtual|vmware|vbox|docker|loopback|tailscale|zerotier|hamachi|bluetooth|npcap|radmin|openvpn|wireguard/i;
    let preferred192: string | null = null;
    let preferredOther: string | null = null;
    let fallback = "127.0.0.1";
    for (const [name, addrs] of Object.entries(nets)) {
      if (!addrs || virtualRe.test(name)) continue;
      for (const a of addrs) {
        if (a.family !== "IPv4" || a.internal || a.address.startsWith("169.254.")) continue;
        if (/wi-?fi|ethernet|wlan|eth/i.test(name)) {
          if (a.address.startsWith("192.168.")) {
            preferred192 = preferred192 || a.address;
          } else if (a.address.startsWith("10.") || /^172\.(1[6-9]|2\d|3[0-1])\./.test(a.address)) {
            preferredOther = preferredOther || a.address;
          }
        }
        if (fallback === "127.0.0.1") fallback = a.address;
      }
    }
    return preferred192 || preferredOther || fallback;
  }

  private loadConfig(): PersistedConnectConfig | null {
    try {
      if (!fs.existsSync(this.configPath)) return null;
      return JSON.parse(fs.readFileSync(this.configPath, "utf8")) as PersistedConnectConfig;
    } catch {
      return null;
    }
  }

  private saveConfig(cfg: PersistedConnectConfig): void {
    try {
      fs.mkdirSync(path.dirname(this.configPath), { recursive: true });
      fs.writeFileSync(this.configPath, JSON.stringify(cfg, null, 2), "utf8");
    } catch {
      // ignore
    }
  }
}
