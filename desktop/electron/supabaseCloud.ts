import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { safeStorage, shell } from "electron";
import type {
  AudraConnectPeer,
  AudraConnectSnapshot,
  ConnectPlaylistWire,
  ConnectTrackWire,
  LocalPlaybackWireState,
} from "./connectEngine";

export const SUPABASE_URL = "https://fnqkaoiuouaiurcyweav.supabase.co";
export const SUPABASE_PUBLISHABLE_KEY = "sb_publishable_PEw6vnWWAkuWxkgfkjJ7yw_xexSmvOD";

const REALTIME_WS_URL = `wss://fnqkaoiuouaiurcyweav.supabase.co/realtime/v1/websocket?apikey=${encodeURIComponent(
  SUPABASE_PUBLISHABLE_KEY
)}&vsn=1.0.0`;

const HEARTBEAT_INTERVAL_MS = 25_000;
const TOKEN_REFRESH_MARGIN_MS = 5 * 60 * 1000;
const PLAYBACK_DB_THROTTLE_MS = 4_500;

export interface AudraCloudAccount {
  userId: string;
  email: string;
  displayName: string;
  avatarColor: string;
  avatarUrl?: string | null;
  favoriteArtists: string[];
}

interface StoredCloudSession {
  accessToken: string;
  refreshToken: string;
  expiresAtMs: number;
  userId: string;
  email: string;
  displayName: string;
  avatarColor: string;
  avatarUrl?: string | null;
  favoriteArtists: string[];
  deviceId: string;
}

export interface CloudLibraryBundle {
  liked: ConnectTrackWire[];
  playlists: ConnectPlaylistWire[];
  recents: ConnectTrackWire[];
}

export interface CloudPlaybackRow {
  activeDeviceId: string;
  activeDeviceName: string;
  activeDeviceType: "ANDROID" | "WINDOWS" | "DESKTOP";
  track: ConnectTrackWire | null;
  isPlaying: boolean;
  positionMs: number;
  volume: number;
  shuffle: boolean;
  repeatMode: string;
  queueLabel: string;
  queue: ConnectTrackWire[];
  sentAtMs: number;
}

export interface AudraCloudCallbacks {
  onAccountChanged: (account: AudraCloudAccount | null) => void;
  onConnectState: (snapshot: AudraConnectSnapshot) => void;
  onCloudLibraryLoaded: (bundle: CloudLibraryBundle) => void;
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
    isTargetMe: boolean;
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
  onLikeDelta: (payload: { track: ConnectTrackWire; isLiked: boolean }) => void;
  onPlaylistSynced: (payload: { playlist: ConnectPlaylistWire; replaceTracks: boolean }) => void;
  onPlaylistDeleted: (playlistId: string) => void;
  onRecentsSynced: (tracks: ConnectTrackWire[]) => void;
}

const AVATAR_COLORS = ["#1ED760", "#38BDF8", "#A78BFA", "#FB7185", "#F59E0B", "#2DD4BF"];

/**
 * Spotify-style Audra Cloud Account + Postgres Library Sync + Private Supabase Realtime Connect.
 * Uses native Node 22 fetch + WebSocket (zero native rebuilds, 100% symmetric with Android OkHttp client).
 */
export class AudraSupabaseCloud {
  private readonly filePath: string;
  private readonly callbacks: AudraCloudCallbacks;
  private readonly myDeviceName: string;
  private myDeviceId: string;

  private session: StoredCloudSession | null = null;
  private ws: WebSocket | null = null;
  private wsConnected = false;
  private channelJoined = false;
  private refCounter = 1;
  private joinRef = "1";
  private heartbeatTimer: NodeJS.Timeout | null = null;
  private reconnectTimer: NodeJS.Timeout | null = null;
  private refreshTimer: NodeJS.Timeout | null = null;
  private reconnectAttempt = 0;
  private stopped = false;

  private peers = new Map<string, AudraConnectPeer>();
  private seenMsgIds = new Set<string>();
  private activeDeviceId: string | null = null;
  private activeDeviceName: string | null = null;
  private remoteIsPlaying = false;
  private remoteVolume = 80;
  private lastPlaybackDbWriteAt = 0;
  private localClaimGraceUntilMs = 0;
  private lastPeerAnnounceAtMs = 0;
  private lastTrackedPresenceKey = "";
  private lastRemoteVolSentAtMs = 0;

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

  constructor(userDataDir: string, callbacks: AudraCloudCallbacks) {
    this.filePath = path.join(userDataDir, "audra-cloud-session.enc.json");
    this.callbacks = callbacks;
    this.myDeviceName = `${os.hostname()} (Windows)`;

    const loaded = this.loadSession();
    this.myDeviceId = loaded?.deviceId || `win_${crypto.randomBytes(5).toString("hex")}`;
    this.activeDeviceId = this.myDeviceId;
    this.activeDeviceName = this.myDeviceName;

    if (loaded) {
      this.session = loaded;
      void this.restoreAndConnect();
    }
  }

  public getAccount(): AudraCloudAccount | null {
    if (!this.session) return null;
    return {
      userId: this.session.userId,
      email: this.session.email,
      displayName: this.session.displayName,
      avatarColor: this.session.avatarColor,
      avatarUrl: this.session.avatarUrl || null,
      favoriteArtists: this.session.favoriteArtists,
    };
  }

  public getConnectSnapshot(): AudraConnectSnapshot {
    const signedIn = Boolean(this.session);
    const devices = Array.from(this.peers.values()).sort((a, b) => b.lastSeenMs - a.lastSeenMs);
    const transport: "OFFLINE" | "RELAY" | "LAN_WIFI" =
      signedIn && this.channelJoined ? "RELAY" : "OFFLINE";

    let statusText = "Sign in to your Audra account to sync devices";
    if (signedIn) {
      if (this.channelJoined && devices.length > 0) {
        statusText = `Connected via Audra Cloud · ${devices[0].name}`;
      } else if (this.channelJoined) {
        statusText = `Audra Cloud active (${this.session!.email}) · Open Audra on your phone`;
      } else {
        statusText = "Connecting to Audra Cloud Realtime…";
      }
    }

    return {
      isPaired: signedIn,
      pairCode: signedIn ? this.session!.userId.slice(0, 8).toUpperCase() : "",
      formattedPairCode: signedIn ? this.session!.email : "",
      pairUri: "",
      qrDataUrl: "",
      myDeviceId: this.myDeviceId,
      myDeviceName: this.myDeviceName,
      lanHost: "",
      lanPort: 0,
      transport,
      lanConnected: false,
      relayConnected: signedIn && this.channelJoined,
      devices,
      activeDeviceId: this.activeDeviceId,
      activeDeviceName: this.activeDeviceName,
      remoteIsPlaying: this.remoteIsPlaying,
      remoteVolume: this.remoteVolume,
      statusText,
    };
  }

  // =========================================================================
  // Auth: Spotify-Style Email + Password Sign Up / Log In / Sign Out
  // =========================================================================

  public async signUp(
    rawEmail: string,
    password: string,
    rawDisplayName: string,
    favoriteArtists: string[] = []
  ): Promise<{
    ok: boolean;
    needsEmailConfirm?: boolean;
    message?: string;
    error?: string;
    account?: AudraCloudAccount | null;
  }> {
    const email = rawEmail.trim().toLowerCase();
    const displayName = rawDisplayName.trim().slice(0, 40) || email.split("@")[0] || "Audra Listener";
    if (!email || !email.includes("@")) return { ok: false, error: "Enter a valid email address." };
    if (password.length < 6) return { ok: false, error: "Password must be at least 6 characters." };

    const cleanArtists = [...new Set(favoriteArtists.map((a) => a.trim()).filter(Boolean))].slice(0, 10);
    const avatarColor = AVATAR_COLORS[Math.floor(Math.random() * AVATAR_COLORS.length)];

    try {
      const res = await fetch(`${SUPABASE_URL}/auth/v1/signup`, {
        method: "POST",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          email,
          password,
          data: {
            display_name: displayName,
            avatar_color: avatarColor,
            favorite_artists: cleanArtists,
          },
        }),
      });
      const json: any = await res.json().catch(() => ({}));
      if (!res.ok) {
        return {
          ok: false,
          error: this.extractAuthError(json, "Could not create account. Please try again."),
        };
      }

      const accessToken = typeof json.access_token === "string" ? json.access_token : "";
      const refreshToken = typeof json.refresh_token === "string" ? json.refresh_token : "";
      const user = json.user || json;
      const userId = String(user?.id || "");

      if (!accessToken || !userId) {
        // Email confirmation is enabled on the Supabase project
        return {
          ok: true,
          needsEmailConfirm: true,
          message: `Account created for ${email}! Open the confirmation link in your email inbox, then log in.`,
          account: null,
        };
      }

      const expiresInSec = Number(json.expires_in) || 3600;
      this.session = {
        accessToken,
        refreshToken,
        expiresAtMs: Date.now() + expiresInSec * 1000,
        userId,
        email,
        displayName,
        avatarColor,
        favoriteArtists: cleanArtists,
        deviceId: this.myDeviceId,
      };
      this.persistSession();

      await this.upsertProfileToDb(displayName, avatarColor, cleanArtists);
      this.callbacks.onAccountChanged(this.getAccount());
      this.scheduleTokenRefresh();
      this.connectRealtime();
      void this.pullLibraryAndPlaybackOnJoin();

      return { ok: true, needsEmailConfirm: false, account: this.getAccount() };
    } catch (err: any) {
      return { ok: false, error: err?.message || "Network error while creating account." };
    }
  }

  public async signIn(
    rawEmail: string,
    password: string
  ): Promise<{
    ok: boolean;
    error?: string;
    account?: AudraCloudAccount | null;
  }> {
    const email = rawEmail.trim().toLowerCase();
    if (!email || !email.includes("@")) return { ok: false, error: "Enter a valid email address." };
    if (!password) return { ok: false, error: "Enter your password." };

    try {
      const res = await fetch(`${SUPABASE_URL}/auth/v1/token?grant_type=password`, {
        method: "POST",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ email, password }),
      });
      const json: any = await res.json().catch(() => ({}));
      if (!res.ok || !json?.access_token || !json?.user?.id) {
        return {
          ok: false,
          error: this.extractAuthError(json, "Invalid email or password."),
        };
      }

      const user = json.user;
      const meta = user.user_metadata || {};
      const expiresInSec = Number(json.expires_in) || 3600;
      const fallbackName = String(meta.display_name || email.split("@")[0] || "Audra Listener").slice(0, 40);
      const fallbackColor = String(meta.avatar_color || AVATAR_COLORS[0]);
      const fallbackArtists = Array.isArray(meta.favorite_artists)
        ? meta.favorite_artists.map((a: any) => String(a)).filter(Boolean)
        : [];

      this.session = {
        accessToken: json.access_token,
        refreshToken: json.refresh_token || "",
        expiresAtMs: Date.now() + expiresInSec * 1000,
        userId: String(user.id),
        email: String(user.email || email),
        displayName: fallbackName,
        avatarColor: fallbackColor,
        favoriteArtists: fallbackArtists,
        deviceId: this.myDeviceId,
      };
      this.persistSession();

      // Hydrate canonical profile from Postgres (creating one on first login if missing)
      const dbProfile = await this.fetchProfileFromDb();
      if (dbProfile) {
        this.session.displayName = dbProfile.display_name || this.session.displayName;
        this.session.avatarColor = dbProfile.avatar_color || this.session.avatarColor;
        if (typeof dbProfile.avatar_url === "string" && dbProfile.avatar_url.startsWith("https://")) {
          this.session.avatarUrl = dbProfile.avatar_url;
        }
        this.session.favoriteArtists = Array.isArray(dbProfile.favorite_artists)
          ? dbProfile.favorite_artists
          : this.session.favoriteArtists;
        this.persistSession();
      } else {
        await this.upsertProfileToDb(
          this.session.displayName,
          this.session.avatarColor,
          this.session.favoriteArtists,
          this.session.avatarUrl || null
        );
      }

      this.callbacks.onAccountChanged(this.getAccount());
      this.scheduleTokenRefresh();
      this.connectRealtime();
      void this.pullLibraryAndPlaybackOnJoin();

      return { ok: true, account: this.getAccount() };
    } catch (err: any) {
      return { ok: false, error: err?.message || "Network error while signing in." };
    }
  }

  public async signInWithGoogle(
    onFocusWindow?: () => void
  ): Promise<{
    ok: boolean;
    error?: string;
    account?: AudraCloudAccount | null;
  }> {
    // Verify Google provider is enabled on Supabase before opening a browser tab
    try {
      const settingsRes = await fetch(`${SUPABASE_URL}/auth/v1/settings`, {
        headers: { apikey: SUPABASE_PUBLISHABLE_KEY },
      });
      if (settingsRes.ok) {
        const settingsJson: any = await settingsRes.json().catch(() => ({}));
        if (settingsJson?.external?.google === false) {
          return {
            ok: false,
            error:
              "Google Sign-In isn't turned on in Supabase yet. Enable Google under Supabase Dashboard → Authentication → Providers → Google.",
          };
        }
      }
    } catch {
      // continue and let browser/token exchange report network errors if any
    }

    const codeVerifier = crypto.randomBytes(32).toString("base64url");
    const codeChallenge = crypto.createHash("sha256").update(codeVerifier).digest("base64url");

    return new Promise((resolve) => {
      let settled = false;
      const finish = (result: { ok: boolean; error?: string; account?: AudraCloudAccount | null }) => {
        if (settled) return;
        settled = true;
        clearTimeout(timeoutTimer);
        try {
          server.close();
        } catch {
          // ignore
        }
        resolve(result);
      };

      const renderHtml = (title: string, body: string, ok: boolean) => `<!doctype html>
<html><head><meta charset="utf-8"><title>${title}</title>
<style>
body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0b0b0e;color:#fff;font-family:system-ui,-apple-system,Segoe UI,sans-serif}
.card{max-width:420px;padding:32px;border-radius:20px;background:#141418;border:1px solid rgba(255,255,255,.1);text-align:center;box-shadow:0 24px 60px rgba(0,0,0,.6)}
.dot{width:48px;height:48px;border-radius:999px;margin:0 auto 16px;display:flex;align-items:center;justify-content:center;font-size:24px;font-weight:900;background:${ok ? "#1ED760" : "#ef4444"};color:#000}
h1{font-size:20px;margin:0 0 8px}p{font-size:13px;color:#a1a1aa;margin:0;line-height:1.5}
</style></head><body><div class="card"><div class="dot">${ok ? "✓" : "!"}</div><h1>${title}</h1><p>${body}</p></div></body></html>`;

      const server = http.createServer(async (req, res) => {
        const reqUrl = new URL(req.url || "/", "http://127.0.0.1");
        if (reqUrl.pathname !== "/auth/callback") {
          res.writeHead(404);
          res.end("Not found");
          return;
        }
        const oauthErr = reqUrl.searchParams.get("error_description") || reqUrl.searchParams.get("error");
        if (oauthErr) {
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderHtml("Sign-in canceled", oauthErr, false));
          finish({ ok: false, error: oauthErr });
          return;
        }
        const authCode = reqUrl.searchParams.get("code");
        if (!authCode) {
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(
            renderHtml(
              "Missing authorization code",
              "Make sure http://127.0.0.1:47928/auth/callback is added in Supabase Redirect URLs.",
              false
            )
          );
          finish({ ok: false, error: "Google sign-in did not return a PKCE code." });
          return;
        }

        const exchanged = await this.exchangePkceCode(authCode, codeVerifier);
        if (exchanged.ok) {
          res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
          res.end(
            renderHtml(
              `Signed in as ${exchanged.account?.displayName || "Audra User"}`,
              "You can close this browser tab and return to Audra Desktop.",
              true
            )
          );
          onFocusWindow?.();
          finish(exchanged);
        } else {
          res.writeHead(400, { "Content-Type": "text/html; charset=utf-8" });
          res.end(renderHtml("Sign-in failed", exchanged.error || "Please try again.", false));
          finish(exchanged);
        }
      });

      const timeoutTimer = setTimeout(() => {
        finish({ ok: false, error: "Google sign-in timed out — try again." });
      }, 3 * 60 * 1000);

      const startBrowser = () => {
        const addr = server.address();
        const port = addr && typeof addr === "object" ? addr.port : 47928;
        const redirectTo = `http://127.0.0.1:${port}/auth/callback`;
        const authUrl =
          `${SUPABASE_URL}/auth/v1/authorize` +
          `?provider=google` +
          `&redirect_to=${encodeURIComponent(redirectTo)}` +
          `&code_challenge=${encodeURIComponent(codeChallenge)}` +
          `&code_challenge_method=s256` +
          `&prompt=select_account`;
        void shell.openExternal(authUrl);
      };

      server.on("error", () => {
        try {
          server.listen(0, "127.0.0.1", startBrowser);
        } catch (err: any) {
          finish({ ok: false, error: err?.message || "Could not start local login callback server." });
        }
      });

      server.listen(47928, "127.0.0.1", startBrowser);
    });
  }

  private async exchangePkceCode(
    authCode: string,
    codeVerifier: string
  ): Promise<{ ok: boolean; error?: string; account?: AudraCloudAccount | null }> {
    try {
      const res = await fetch(`${SUPABASE_URL}/auth/v1/token?grant_type=pkce`, {
        method: "POST",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ auth_code: authCode, code_verifier: codeVerifier }),
      });
      const json: any = await res.json().catch(() => ({}));
      if (!res.ok || !json?.access_token || !json?.user?.id) {
        return {
          ok: false,
          error: this.extractAuthError(json, "Could not finish Google sign-in."),
        };
      }
      const user = json.user;
      const meta = user.user_metadata || {};
      const email = String(user.email || "").toLowerCase();
      const displayName = String(
        meta.full_name || meta.name || meta.display_name || email.split("@")[0] || "Audra Listener"
      ).slice(0, 40);
      const avatarUrl =
        typeof meta.avatar_url === "string" && meta.avatar_url.startsWith("https://")
          ? meta.avatar_url
          : typeof meta.picture === "string" && meta.picture.startsWith("https://")
            ? meta.picture
            : null;
      const avatarColor = String(meta.avatar_color || AVATAR_COLORS[0]);
      const expiresInSec = Number(json.expires_in) || 3600;

      this.session = {
        accessToken: json.access_token,
        refreshToken: json.refresh_token || "",
        expiresAtMs: Date.now() + expiresInSec * 1000,
        userId: String(user.id),
        email,
        displayName,
        avatarColor,
        avatarUrl,
        favoriteArtists: Array.isArray(meta.favorite_artists)
          ? meta.favorite_artists.map((a: any) => String(a)).filter(Boolean)
          : [],
        deviceId: this.myDeviceId,
      };
      this.persistSession();

      const dbProfile = await this.fetchProfileFromDb();
      if (dbProfile) {
        this.session.displayName = dbProfile.display_name || this.session.displayName;
        this.session.avatarColor = dbProfile.avatar_color || this.session.avatarColor;
        if (typeof dbProfile.avatar_url === "string" && dbProfile.avatar_url.startsWith("https://")) {
          this.session.avatarUrl = dbProfile.avatar_url;
        } else if (this.session.avatarUrl) {
          await this.upsertProfileToDb(
            this.session.displayName,
            this.session.avatarColor,
            Array.isArray(dbProfile.favorite_artists) ? dbProfile.favorite_artists : this.session.favoriteArtists,
            this.session.avatarUrl
          );
        }
        this.session.favoriteArtists = Array.isArray(dbProfile.favorite_artists)
          ? dbProfile.favorite_artists
          : this.session.favoriteArtists;
        this.persistSession();
      } else {
        await this.upsertProfileToDb(
          this.session.displayName,
          this.session.avatarColor,
          this.session.favoriteArtists,
          this.session.avatarUrl || null
        );
      }

      this.callbacks.onAccountChanged(this.getAccount());
      this.scheduleTokenRefresh();
      this.connectRealtime();
      void this.pullLibraryAndPlaybackOnJoin();
      return { ok: true, account: this.getAccount() };
    } catch (err: any) {
      return { ok: false, error: err?.message || "Network error during Google sign-in." };
    }
  }

  public async updateProfile(
    displayName: string,
    favoriteArtists: string[],
    avatarColor?: string,
    avatarUrl?: string | null
  ): Promise<{ ok: boolean; error?: string; account?: AudraCloudAccount | null }> {
    if (!this.session) return { ok: false, error: "Sign in first to edit your profile." };
    const cleanName = displayName.trim().slice(0, 40) || this.session.displayName;
    const cleanArtists = [...new Set(favoriteArtists.map((a) => a.trim()).filter(Boolean))].slice(0, 10);
    const cleanColor =
      typeof avatarColor === "string" && /^#[0-9A-Fa-f]{6}$/.test(avatarColor.trim())
        ? avatarColor.trim()
        : this.session.avatarColor;
    const nextAvatarUrl =
      avatarUrl === undefined
        ? this.session.avatarUrl || null
        : typeof avatarUrl === "string" && avatarUrl.startsWith("https://") && avatarUrl.length <= 512
          ? avatarUrl
          : null;

    this.session.displayName = cleanName;
    this.session.favoriteArtists = cleanArtists;
    this.session.avatarColor = cleanColor;
    this.session.avatarUrl = nextAvatarUrl;
    this.persistSession();

    const ok = await this.upsertProfileToDb(cleanName, cleanColor, cleanArtists, nextAvatarUrl);
    if (!ok) {
      return { ok: false, error: "Could not save profile to Audra Cloud.", account: this.getAccount() };
    }
    this.sendBroadcastEvent("PROFILE_UPDATED", {
      displayName: cleanName,
      avatarColor: cleanColor,
      avatarUrl: nextAvatarUrl,
    });
    const acct = this.getAccount();
    this.callbacks.onAccountChanged(acct);
    return { ok: true, account: acct };
  }

  public async uploadProfileAvatar(
    base64Jpeg: string
  ): Promise<{ ok: boolean; avatarUrl?: string; sizeBytes?: number; error?: string }> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) {
      return { ok: false, error: "Sign in first to upload a profile picture." };
    }
    const cleanB64 = String(base64Jpeg || "").replace(/^data:image\/[a-zA-Z0-9+.-]+;base64,/, "").trim();
    if (!cleanB64) return { ok: false, error: "Empty image data." };

    const bytes = Buffer.from(cleanB64, "base64");
    if (bytes.length === 0) return { ok: false, error: "Invalid image data." };
    if (bytes.length > 95 * 1024) {
      return {
        ok: false,
        error: `Compressed image is still too large (${Math.round(bytes.length / 1024)} KB). Max allowed is 95 KB.`,
      };
    }

    const uid = this.session.userId;
    const storagePath = `${uid}/avatar.jpg`;
    try {
      const res = await fetch(`${SUPABASE_URL}/storage/v1/object/audra-avatars/${storagePath}`, {
        method: "POST",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${tok}`,
          "Content-Type": "image/jpeg",
          "x-upsert": "true",
          "cache-control": "3600",
        },
        body: bytes,
      });
      if (!res.ok) {
        const errText = await res.text().catch(() => "");
        return {
          ok: false,
          error: errText.includes("Payload too large")
            ? "Image exceeds the 100 KB avatar limit."
            : `Upload failed (HTTP ${res.status}).`,
        };
      }
      const publicUrl = `${SUPABASE_URL}/storage/v1/object/public/audra-avatars/${storagePath}?v=${Date.now()}`;
      return { ok: true, avatarUrl: publicUrl, sizeBytes: bytes.length };
    } catch (err: any) {
      return { ok: false, error: err?.message || "Network error uploading avatar." };
    }
  }

  public async removeProfileAvatar(): Promise<{ ok: boolean }> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return { ok: false };
    const uid = this.session.userId;
    try {
      await fetch(`${SUPABASE_URL}/storage/v1/object/audra-avatars/${uid}/avatar.jpg`, {
        method: "DELETE",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${tok}`,
        },
      });
    } catch {
      // ignore if file did not exist
    }
    return { ok: true };
  }

  public async signOut(): Promise<void> {
    const token = this.session?.accessToken;
    if (this.channelJoined) {
      this.sendBroadcastEvent("BYE", {});
    }
    this.disconnectRealtime();
    this.peers.clear();
    this.session = null;
    this.activeDeviceId = this.myDeviceId;
    this.activeDeviceName = this.myDeviceName;
    try {
      if (fs.existsSync(this.filePath)) fs.unlinkSync(this.filePath);
    } catch {
      // ignore
    }
    if (token) {
      void fetch(`${SUPABASE_URL}/auth/v1/logout`, {
        method: "POST",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${token}`,
        },
      }).catch(() => {});
    }
    this.callbacks.onAccountChanged(null);
    this.emitConnectSnapshot();
  }

  // =========================================================================
  // Cloud Library Persistence (Postgres) + Live Realtime Deltas
  // =========================================================================

  public async pullFullCloudLibrary(): Promise<CloudLibraryBundle | null> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return null;
    const uid = this.session.userId;

    const [likedRes, plRes, recRes] = await Promise.all([
      this.restFetch(`/rest/v1/audra_liked_tracks?user_id=eq.${uid}&order=liked_at.desc&limit=300`, tok),
      this.restFetch(`/rest/v1/audra_playlists?user_id=eq.${uid}&order=updated_at.desc&limit=50`, tok),
      this.restFetch(`/rest/v1/audra_recent_tracks?user_id=eq.${uid}&order=played_at.desc&limit=60`, tok),
    ]);

    const liked: ConnectTrackWire[] = Array.isArray(likedRes)
      ? likedRes
          .map((r: any) => this.rowToTrack(r))
          .filter(Boolean) as ConnectTrackWire[]
      : [];

    const playlists: ConnectPlaylistWire[] = Array.isArray(plRes)
      ? plRes
          .filter((r: any) => r?.id && r?.name)
          .map((r: any) => ({
            id: String(r.id),
            name: String(r.name),
            description: String(r.description || ""),
            createdAtMs: Number(r.created_at_ms) || Date.now(),
            tracks: Array.isArray(r.tracks)
              ? (r.tracks.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
              : [],
          }))
      : [];

    const recents: ConnectTrackWire[] = Array.isArray(recRes)
      ? recRes
          .map((r: any) => this.rowToTrack(r))
          .filter(Boolean) as ConnectTrackWire[]
      : [];

    return { liked, playlists, recents };
  }

  public async clearCloudRecents(): Promise<boolean> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return false;
    return this.restDelete(
      `/rest/v1/audra_recent_tracks?user_id=eq.${encodeURIComponent(this.session.userId)}`,
      tok
    );
  }

  public async pushFullCloudLibrary(
    liked: ConnectTrackWire[],
    playlists: ConnectPlaylistWire[],
    recents: ConnectTrackWire[]
  ): Promise<void> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return;
    const uid = this.session.userId;

    const likedRows = liked
      .filter((t) => Boolean(t.youtubeVideoId))
      .slice(0, 200)
      .map((t) => ({
        user_id: uid,
        track_id: t.id,
        title: t.title.slice(0, 140),
        artist: t.artist.slice(0, 100),
        album: t.album.slice(0, 100),
        duration_sec: Math.max(0, Math.round(t.durationSec || 0)),
        youtube_video_id: t.youtubeVideoId || null,
        artwork_url: t.artworkUrl || null,
      }));

    if (likedRows.length > 0) {
      await this.restWrite(
        "/rest/v1/audra_liked_tracks?on_conflict=user_id,track_id",
        "POST",
        likedRows,
        tok,
        "resolution=merge-duplicates,return=minimal"
      );
    }

    const plRows = playlists.slice(0, 40).map((pl) => ({
      user_id: uid,
      id: pl.id,
      name: pl.name.slice(0, 80),
      description: (pl.description || "").slice(0, 160),
      tracks: (pl.tracks || []).filter((t) => Boolean(t.youtubeVideoId)).slice(0, 120),
      created_at_ms: pl.createdAtMs || Date.now(),
      updated_at: new Date().toISOString(),
    }));

    if (plRows.length > 0) {
      await this.restWrite(
        "/rest/v1/audra_playlists?on_conflict=user_id,id",
        "POST",
        plRows,
        tok,
        "resolution=merge-duplicates,return=minimal"
      );
    }

    const recentRows = recents
      .filter((t) => Boolean(t.youtubeVideoId))
      .slice(0, 50)
      .map((t) => ({
        user_id: uid,
        track_id: t.id,
        title: t.title.slice(0, 140),
        artist: t.artist.slice(0, 100),
        album: t.album.slice(0, 100),
        duration_sec: Math.max(0, Math.round(t.durationSec || 0)),
        youtube_video_id: t.youtubeVideoId || null,
        artwork_url: t.artworkUrl || null,
        played_at: new Date().toISOString(),
      }));

    if (recentRows.length > 0) {
      await this.restWrite(
        "/rest/v1/audra_recent_tracks?on_conflict=user_id,track_id",
        "POST",
        recentRows,
        tok,
        "resolution=merge-duplicates,return=minimal"
      );
    }
  }

  public syncLikeDelta(track: ConnectTrackWire, isLiked: boolean): void {
    if (!this.session || !track.youtubeVideoId) return;
    this.sendBroadcastEvent("LIKE_DELTA", { track, isLiked });
    void (async () => {
      const tok = await this.ensureValidAccessToken();
      if (!tok || !this.session) return;
      const uid = this.session.userId;
      if (isLiked) {
        await this.restWrite(
          "/rest/v1/audra_liked_tracks?on_conflict=user_id,track_id",
          "POST",
          {
            user_id: uid,
            track_id: track.id,
            title: track.title.slice(0, 140),
            artist: track.artist.slice(0, 100),
            album: track.album.slice(0, 100),
            duration_sec: Math.max(0, Math.round(track.durationSec || 0)),
            youtube_video_id: track.youtubeVideoId,
            artwork_url: track.artworkUrl || null,
            liked_at: new Date().toISOString(),
          },
          tok,
          "resolution=merge-duplicates,return=minimal"
        );
      } else {
        await this.restDelete(
          `/rest/v1/audra_liked_tracks?user_id=eq.${uid}&track_id=eq.${encodeURIComponent(track.id)}`,
          tok
        );
      }
    })();
  }

  public syncPlaylistUpsert(playlist: ConnectPlaylistWire): void {
    if (!this.session || !playlist.id || !playlist.name) return;
    const onlineTracks = (playlist.tracks || []).filter((t) => Boolean(t.youtubeVideoId)).slice(0, 120);
    this.sendBroadcastEvent("PLAYLIST_DELTA", {
      action: "UPSERT",
      id: playlist.id,
      name: playlist.name.slice(0, 80),
      description: (playlist.description || "").slice(0, 160),
      createdAtMs: playlist.createdAtMs || Date.now(),
      replaceTracks: true,
      tracks: onlineTracks,
    });
    void (async () => {
      const tok = await this.ensureValidAccessToken();
      if (!tok || !this.session) return;
      await this.restWrite(
        "/rest/v1/audra_playlists?on_conflict=user_id,id",
        "POST",
        {
          user_id: this.session.userId,
          id: playlist.id,
          name: playlist.name.slice(0, 80),
          description: (playlist.description || "").slice(0, 160),
          tracks: onlineTracks,
          created_at_ms: playlist.createdAtMs || Date.now(),
          updated_at: new Date().toISOString(),
        },
        tok,
        "resolution=merge-duplicates,return=minimal"
      );
    })();
  }

  public syncPlaylistDelete(playlistId: string): void {
    if (!this.session || !playlistId) return;
    this.sendBroadcastEvent("PLAYLIST_DELTA", { action: "DELETE", playlistId });
    void (async () => {
      const tok = await this.ensureValidAccessToken();
      if (!tok || !this.session) return;
      await this.restDelete(
        `/rest/v1/audra_playlists?user_id=eq.${this.session.userId}&id=eq.${encodeURIComponent(playlistId)}`,
        tok
      );
    })();
  }

  public syncRecentTrack(track: ConnectTrackWire): void {
    if (!this.session || !track.youtubeVideoId) return;
    this.sendBroadcastEvent("RECENTS_SYNC", { tracks: [track] });
    void (async () => {
      const tok = await this.ensureValidAccessToken();
      if (!tok || !this.session) return;
      await this.restWrite(
        "/rest/v1/audra_recent_tracks?on_conflict=user_id,track_id",
        "POST",
        {
          user_id: this.session.userId,
          track_id: track.id,
          title: track.title.slice(0, 140),
          artist: track.artist.slice(0, 100),
          album: track.album.slice(0, 100),
          duration_sec: Math.max(0, Math.round(track.durationSec || 0)),
          youtube_video_id: track.youtubeVideoId,
          artwork_url: track.artworkUrl || null,
          played_at: new Date().toISOString(),
        },
        tok,
        "resolution=merge-duplicates,return=minimal"
      );
    })();
  }

  // =========================================================================
  // Spotify Connect–Style Live Playback Sync & Sound Switching
  // =========================================================================

  public updateLocalState(state: LocalPlaybackWireState, broadcast = false, forceDb = false): void {
    // Never let a periodic tick or late renderer update steal activeDeviceId from a remote player.
    if (this.activeDeviceId && this.activeDeviceId !== this.myDeviceId) {
      this.latestLocalState = {
        ...state,
        isActivePlayer: false,
        isPlaying: false,
      };
      return;
    }
    this.latestLocalState = state;
    if (!this.session) return;
    if (broadcast && state.isActivePlayer && state.track) {
      this.activeDeviceId = this.myDeviceId;
      this.activeDeviceName = this.myDeviceName;
      const sentAtMs = Date.now();
      const wire = {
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
        sentAtMs,
      };
      this.sendBroadcastEvent("STATE_UPDATE", wire);
      this.maybeTrackPresence(false);

      if (forceDb || sentAtMs - this.lastPlaybackDbWriteAt >= PLAYBACK_DB_THROTTLE_MS) {
        this.lastPlaybackDbWriteAt = sentAtMs;
        void this.upsertPlaybackStateToDb(wire);
      }
    }
  }

  public setLocalAsActive(): void {
    this.activeDeviceId = this.myDeviceId;
    this.activeDeviceName = this.myDeviceName;
    this.localClaimGraceUntilMs = Date.now() + 8_000;
    this.latestLocalState = {
      ...this.latestLocalState,
      isActivePlayer: true,
    };
    this.maybeTrackPresence(false);
    this.emitConnectSnapshot();
  }

  public transferPlaybackTo(targetDeviceId: string, snapshot: LocalPlaybackWireState): void {
    if (!this.session || !targetDeviceId) return;
    if (targetDeviceId === this.myDeviceId) {
      this.requestPullPlayback();
      return;
    }
    const targetPeer = this.peers.get(targetDeviceId);
    this.activeDeviceId = targetDeviceId;
    this.activeDeviceName = targetPeer?.name || "Android Phone";
    this.remoteIsPlaying = snapshot.isPlaying;
    this.remoteVolume = targetPeer?.volume ?? this.remoteVolume;
    this.localClaimGraceUntilMs = 0;
    this.latestLocalState = {
      ...snapshot,
      isActivePlayer: false,
      isPlaying: false,
    };
    this.sendBroadcastEvent("TRANSFER_PLAYBACK", {
      targetDeviceId,
      track: snapshot.track,
      isPlaying: snapshot.isPlaying,
      positionMs: Math.max(0, Math.round(snapshot.positionMs)),
      shuffle: snapshot.shuffle,
      repeatMode: snapshot.repeatMode,
      queueLabel: snapshot.queueLabel,
      queue: snapshot.queue.slice(0, 35),
    });
    this.maybeTrackPresence(false);
    this.emitConnectSnapshot();
  }

  public requestPullPlayback(): void {
    if (!this.session) return;
    this.sendBroadcastEvent("PULL_REQUEST", {
      targetDeviceId: this.myDeviceId,
      fromDeviceId: this.activeDeviceId || "",
    });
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
    if (!this.session || !targetDeviceId) return;
    if (action === "SET_VOLUME" && typeof extra.volume === "number") {
      this.remoteVolume = Math.max(0, Math.min(100, Math.round(extra.volume)));
      this.lastRemoteVolSentAtMs = Date.now();
      this.emitConnectSnapshot();
    }
    this.sendBroadcastEvent("REMOTE_CMD", {
      targetDeviceId,
      action,
      ...extra,
    });
  }

  public shutdown(): void {
    this.stopped = true;
    if (this.channelJoined) {
      this.sendBroadcastEvent("BYE", {});
    }
    this.disconnectRealtime();
    if (this.refreshTimer) clearTimeout(this.refreshTimer);
  }

  // =========================================================================
  // Supabase Realtime WebSocket (Phoenix v1.0.0 — Private Broadcast & Presence)
  // =========================================================================

  private channelTopic(): string {
    return `realtime:audra-sync:${this.session?.userId || ""}`;
  }

  private async restoreAndConnect(): Promise<void> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) {
      this.session = null;
      this.callbacks.onAccountChanged(null);
      this.emitConnectSnapshot();
      return;
    }
    const dbProfile = await this.fetchProfileFromDb();
    if (dbProfile && this.session) {
      this.session.displayName = dbProfile.display_name || this.session.displayName;
      this.session.avatarColor = dbProfile.avatar_color || this.session.avatarColor;
      if (typeof dbProfile.avatar_url === "string" && dbProfile.avatar_url.startsWith("https://")) {
        this.session.avatarUrl = dbProfile.avatar_url;
      } else if (dbProfile.avatar_url === null) {
        this.session.avatarUrl = null;
      }
      if (Array.isArray(dbProfile.favorite_artists)) {
        this.session.favoriteArtists = dbProfile.favorite_artists;
      }
      this.persistSession();
    }
    this.callbacks.onAccountChanged(this.getAccount());
    this.scheduleTokenRefresh();
    this.connectRealtime();
    void this.pullLibraryAndPlaybackOnJoin();
  }

  private async pullLibraryAndPlaybackOnJoin(): Promise<void> {
    const bundle = await this.pullFullCloudLibrary();
    if (bundle) {
      this.callbacks.onCloudLibraryLoaded(bundle);
    }
    // Check if another device was actively playing in the last 3 minutes (never hijack active local playback)
    const pb = await this.fetchPlaybackStateFromDb();
    if (
      pb &&
      pb.activeDeviceId &&
      pb.activeDeviceId !== this.myDeviceId &&
      pb.track &&
      pb.isPlaying &&
      Date.now() - pb.sentAtMs < 3 * 60 * 1000 &&
      Date.now() >= this.localClaimGraceUntilMs &&
      !(this.latestLocalState.isActivePlayer && this.latestLocalState.isPlaying)
    ) {
      this.activeDeviceId = pb.activeDeviceId;
      this.activeDeviceName = pb.activeDeviceName;
      this.remoteIsPlaying = pb.isPlaying;
      this.remoteVolume = pb.volume;
      this.latestLocalState = {
        ...this.latestLocalState,
        isActivePlayer: false,
        isPlaying: false,
      };
      this.emitConnectSnapshot();
      this.callbacks.onRemoteStateUpdate({
        activeDeviceId: pb.activeDeviceId,
        activeDeviceName: pb.activeDeviceName,
        track: pb.track,
        isPlaying: pb.isPlaying,
        positionMs: pb.positionMs,
        volume: pb.volume,
        shuffle: pb.shuffle,
        repeatMode: pb.repeatMode,
        queueLabel: pb.queueLabel,
        queue: pb.queue,
        sentAtMs: pb.sentAtMs,
      });
    }
  }

  private connectRealtime(): void {
    if (this.stopped || !this.session) return;
    this.disconnectRealtime(false);

    const token = this.session.accessToken;
    const topic = this.channelTopic();
    const ws = new WebSocket(REALTIME_WS_URL);
    this.ws = ws;

    ws.onopen = () => {
      if (this.ws !== ws) return;
      this.wsConnected = true;
      this.reconnectAttempt = 0;
      this.joinRef = String(this.refCounter++);
      this.sendRawWs({
        topic,
        event: "phx_join",
        payload: {
          config: {
            broadcast: { ack: false, self: false },
            presence: { enabled: true, key: this.myDeviceId },
            private: true,
          },
          access_token: token,
        },
        ref: this.joinRef,
        join_ref: this.joinRef,
      });
      this.startHeartbeat();
    };

    ws.onmessage = (evt) => {
      if (this.ws !== ws) return;
      try {
        const text = typeof evt.data === "string" ? evt.data : String(evt.data);
        const frame = JSON.parse(text);
        this.handleWsFrame(frame);
      } catch {
        // ignore malformed frames
      }
    };

    ws.onerror = () => {
      // onclose handles reconnect cleanly
    };

    ws.onclose = () => {
      if (this.ws !== ws) return;
      this.wsConnected = false;
      this.channelJoined = false;
      if (this.heartbeatTimer) {
        clearInterval(this.heartbeatTimer);
        this.heartbeatTimer = null;
      }
      this.emitConnectSnapshot();
      this.scheduleRealtimeReconnect();
    };
  }

  private disconnectRealtime(clearTimers = true): void {
    if (clearTimers && this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
    this.wsConnected = false;
    this.channelJoined = false;
    if (this.ws) {
      try {
        this.ws.onopen = null;
        this.ws.onmessage = null;
        this.ws.onerror = null;
        this.ws.onclose = null;
        this.ws.close();
      } catch {
        // ignore
      }
      this.ws = null;
    }
  }

  private scheduleRealtimeReconnect(): void {
    if (this.stopped || !this.session) return;
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
    const delays = [1500, 3000, 5000, 10000];
    const delayMs = delays[Math.min(this.reconnectAttempt++, delays.length - 1)];
    this.reconnectTimer = setTimeout(async () => {
      if (this.stopped || !this.session) return;
      await this.ensureValidAccessToken();
      this.connectRealtime();
    }, delayMs);
  }

  private startHeartbeat(): void {
    if (this.heartbeatTimer) clearInterval(this.heartbeatTimer);
    this.heartbeatTimer = setInterval(() => {
      if (!this.wsConnected || !this.ws || this.ws.readyState !== WebSocket.OPEN) return;
      this.sendRawWs({
        topic: "phoenix",
        event: "heartbeat",
        payload: {},
        ref: String(this.refCounter++),
      });
    }, HEARTBEAT_INTERVAL_MS);
  }

  private sendRawWs(obj: Record<string, unknown>): void {
    if (!this.ws || this.ws.readyState !== WebSocket.OPEN) return;
    try {
      this.ws.send(JSON.stringify(obj));
    } catch {
      // ignore
    }
  }

  private maybeTrackPresence(force = false): void {
    if (!this.channelJoined || !this.session) return;
    const isActive =
      this.activeDeviceId === this.myDeviceId &&
      this.latestLocalState.isActivePlayer &&
      this.latestLocalState.isPlaying &&
      Boolean(this.latestLocalState.track);
    const key = isActive ? `1|${this.latestLocalState.track?.id || ""}` : "0|";
    if (!force && key === this.lastTrackedPresenceKey) return;
    this.lastTrackedPresenceKey = key;
    this.trackPresence();
  }

  private trackPresence(): void {
    if (!this.channelJoined || !this.session) return;
    const isActive =
      this.activeDeviceId === this.myDeviceId &&
      this.latestLocalState.isActivePlayer &&
      this.latestLocalState.isPlaying &&
      Boolean(this.latestLocalState.track);
    this.sendRawWs({
      topic: this.channelTopic(),
      event: "presence",
      payload: {
        type: "presence",
        event: "track",
        payload: {
          deviceId: this.myDeviceId,
          name: this.myDeviceName,
          type: "WINDOWS",
          isActivePlayer: isActive,
          volume: Math.round(this.latestLocalState.volume),
          nowPlayingTitle: isActive ? this.latestLocalState.track?.title || "" : "",
          nowPlayingArtist: isActive ? this.latestLocalState.track?.artist || "" : "",
          updatedAtMs: Date.now(),
        },
      },
      ref: String(this.refCounter++),
      join_ref: this.joinRef,
    });
  }

  private sendBroadcastEvent(type: string, data: Record<string, unknown>): void {
    if (!this.channelJoined || !this.session) return;
    const msgId = crypto.randomBytes(6).toString("hex");
    this.rememberMsgId(msgId);
    this.sendRawWs({
      topic: this.channelTopic(),
      event: "broadcast",
      payload: {
        type: "broadcast",
        event: "audra_event",
        payload: {
          ...data,
          v: 2,
          msgId,
          type,
          senderId: this.myDeviceId,
          senderName: this.myDeviceName,
          deviceType: "WINDOWS",
          sentAtMs: Date.now(),
        },
      },
      ref: String(this.refCounter++),
      join_ref: this.joinRef,
    });
  }

  private handleWsFrame(frame: any): void {
    const event = String(frame?.event || "");
    const payload = frame?.payload;

    if (event === "phx_reply" && String(frame?.ref || "") === this.joinRef) {
      if (payload?.status === "ok") {
        this.channelJoined = true;
        this.lastTrackedPresenceKey = "";
        this.maybeTrackPresence(true);
        // Announce current playback ONLY if we are actively playing locally
        if (
          this.activeDeviceId === this.myDeviceId &&
          this.latestLocalState.isActivePlayer &&
          this.latestLocalState.isPlaying &&
          this.latestLocalState.track
        ) {
          this.updateLocalState(this.latestLocalState, true, false);
        } else {
          this.sendBroadcastEvent("HELLO", {
            isActivePlayer: false,
            volume: Math.round(this.latestLocalState.volume),
          });
        }
        this.emitConnectSnapshot();
      } else {
        const reason = String(payload?.response?.reason || "");
        if (/expired|jwt|unauthorized/i.test(reason)) {
          void this.refreshSessionToken().then(() => this.connectRealtime());
        }
      }
      return;
    }

    if (event === "presence_state" && payload && typeof payload === "object") {
      this.peers.clear();
      for (const [key, entry] of Object.entries<any>(payload)) {
        this.absorbPresenceMeta(key, entry?.metas?.[0]);
      }
      this.emitConnectSnapshot();
      return;
    }

    if (event === "presence_diff" && payload && typeof payload === "object") {
      // Phoenix Presence emits BOTH `leaves` (old meta) and `joins` (new meta) on metadata updates!
      // A key in `leaves` is ONLY an actual disconnect if it is NOT also in `joins`.
      const joinKeys = new Set(
        payload.joins && typeof payload.joins === "object" ? Object.keys(payload.joins) : []
      );
      const leaveKeys = new Set(
        payload.leaves && typeof payload.leaves === "object" ? Object.keys(payload.leaves) : []
      );

      for (const key of leaveKeys) {
        if (joinKeys.has(key)) continue;
        this.peers.delete(key);
        if (this.activeDeviceId === key) {
          this.activeDeviceId = this.myDeviceId;
          this.activeDeviceName = this.myDeviceName;
          this.remoteIsPlaying = false;
        }
      }

      let brandNewRemoteJoined = false;
      if (payload.joins && typeof payload.joins === "object") {
        for (const [key, entry] of Object.entries<any>(payload.joins)) {
          const alreadyKnown = this.peers.has(key) || leaveKeys.has(key);
          if (key !== this.myDeviceId && !alreadyKnown) {
            brandNewRemoteJoined = true;
          }
          this.absorbPresenceMeta(key, entry?.metas?.[0]);
        }
      }
      this.emitConnectSnapshot();

      // Only push current playback when a genuinely NEW peer joins AND we are actively playing locally
      const now = Date.now();
      if (
        brandNewRemoteJoined &&
        now - this.lastPeerAnnounceAtMs >= 1_500 &&
        this.activeDeviceId === this.myDeviceId &&
        this.latestLocalState.isActivePlayer &&
        this.latestLocalState.isPlaying &&
        this.latestLocalState.track
      ) {
        this.lastPeerAnnounceAtMs = now;
        this.updateLocalState(this.latestLocalState, true, false);
      }
      return;
    }

    if (event === "broadcast" && payload?.event === "audra_event" && payload?.payload) {
      this.handleAudraBroadcast(payload.payload);
      return;
    }

    if (event === "phx_error" || event === "phx_close") {
      this.channelJoined = false;
      this.emitConnectSnapshot();
      this.scheduleRealtimeReconnect();
    }
  }

  private absorbPresenceMeta(key: string, meta: any): void {
    const devId = String(meta?.deviceId || key || "").trim();
    if (!devId || devId === this.myDeviceId) return;
    const devType: "ANDROID" | "WINDOWS" | "DESKTOP" =
      meta?.type === "WINDOWS" ? "WINDOWS" : meta?.type === "DESKTOP" ? "DESKTOP" : "ANDROID";
    this.peers.set(devId, {
      deviceId: devId,
      name: String(meta?.name || (devType === "ANDROID" ? "Android Phone" : "Audra Desktop")).slice(0, 40),
      type: devType,
      isActivePlayer: Boolean(meta?.isActivePlayer),
      transport: "RELAY",
      lanHost: null,
      lanPort: 0,
      volume: typeof meta?.volume === "number" ? Math.max(0, Math.min(100, meta.volume)) : 80,
      nowPlayingTitle: typeof meta?.nowPlayingTitle === "string" && meta.nowPlayingTitle ? meta.nowPlayingTitle : null,
      nowPlayingArtist: typeof meta?.nowPlayingArtist === "string" && meta.nowPlayingArtist ? meta.nowPlayingArtist : null,
      lastSeenMs: Date.now(),
    });
  }

  private handleAudraBroadcast(msg: Record<string, any>): void {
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
      this.emitConnectSnapshot();
      return;
    }

    const prev = this.peers.get(senderId);
    const peer: AudraConnectPeer = {
      deviceId: senderId,
      name: senderName,
      type: devType,
      isActivePlayer: Boolean(msg.isActivePlayer ?? prev?.isActivePlayer ?? false),
      transport: "RELAY",
      lanHost: null,
      lanPort: 0,
      volume: typeof msg.volume === "number" ? Math.max(0, Math.min(100, msg.volume)) : (prev?.volume ?? 80),
      nowPlayingTitle: msg.nowPlayingTitle || msg.track?.title || prev?.nowPlayingTitle || null,
      nowPlayingArtist: msg.nowPlayingArtist || msg.track?.artist || prev?.nowPlayingArtist || null,
      lastSeenMs: Date.now(),
    };
    this.peers.set(senderId, peer);
    this.emitConnectSnapshot();

    switch (type) {
      case "HELLO": {
        const now = Date.now();
        if (
          now - this.lastPeerAnnounceAtMs >= 1_500 &&
          this.activeDeviceId === this.myDeviceId &&
          this.latestLocalState.isActivePlayer &&
          this.latestLocalState.isPlaying &&
          this.latestLocalState.track
        ) {
          this.lastPeerAnnounceAtMs = now;
          this.updateLocalState(this.latestLocalState, true, false);
        }
        break;
      }
      case "STATE_UPDATE": {
        const activeId = String(msg.activeDeviceId || senderId);
        const activeName = String(msg.activeDeviceName || senderName);
        const incomingPlaying = Boolean(msg.isPlaying);
        const incomingTrack = this.parseWireTrack(msg.track);
        const alreadyActiveRemote = this.activeDeviceId === activeId;

        this.peers.set(senderId, {
          ...peer,
          isActivePlayer: activeId === senderId && incomingPlaying,
          nowPlayingTitle: incomingTrack?.title || peer.nowPlayingTitle,
          nowPlayingArtist: incomingTrack?.artist || peer.nowPlayingArtist,
        });

        if (activeId === this.myDeviceId) {
          this.emitConnectSnapshot();
          break;
        }

        // Ignore in-flight STATE_UPDATEs right after we explicitly started local play / took over
        if (Date.now() < this.localClaimGraceUntilMs && !alreadyActiveRemote) {
          this.emitConnectSnapshot();
          break;
        }

        // Never let a paused remote device hijack activeDeviceId unless it was ALREADY the active remote device
        if (!incomingPlaying && !alreadyActiveRemote) {
          this.emitConnectSnapshot();
          break;
        }

        // Only adopt a new remote active device if it actually has a track playing (or was already active)
        if (!incomingTrack && !alreadyActiveRemote) {
          this.emitConnectSnapshot();
          break;
        }

        this.activeDeviceId = activeId;
        this.activeDeviceName = activeName;
        this.remoteIsPlaying = incomingPlaying;
        if (typeof msg.volume === "number" && Date.now() - this.lastRemoteVolSentAtMs > 700) {
          this.remoteVolume = Math.max(0, Math.min(100, msg.volume));
        }
        this.latestLocalState = {
          ...this.latestLocalState,
          isActivePlayer: false,
          isPlaying: false,
        };
        this.maybeTrackPresence(false);
        this.emitConnectSnapshot();
        this.callbacks.onRemoteStateUpdate({
          activeDeviceId: activeId,
          activeDeviceName: activeName,
          track: incomingTrack,
          isPlaying: incomingPlaying,
          positionMs: Math.max(0, Number(msg.positionMs) || 0),
          volume: typeof msg.volume === "number" ? msg.volume : peer.volume,
          shuffle: Boolean(msg.shuffle),
          repeatMode: String(msg.repeatMode || "OFF"),
          queueLabel: String(msg.queueLabel || "Audra Connect"),
          queue: Array.isArray(msg.queue)
            ? (msg.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
            : [],
          sentAtMs: Number(msg.sentAtMs) || Date.now(),
        });
        break;
      }
      case "TRANSFER_PLAYBACK": {
        const targetId = String(msg.targetDeviceId || "");
        const isTargetMe = targetId === this.myDeviceId;
        if (isTargetMe) {
          this.activeDeviceId = this.myDeviceId;
          this.activeDeviceName = this.myDeviceName;
          this.localClaimGraceUntilMs = Date.now() + 8_000;
          this.latestLocalState = {
            ...this.latestLocalState,
            isActivePlayer: true,
          };
        } else if (targetId) {
          this.activeDeviceId = targetId;
          this.activeDeviceName = this.peers.get(targetId)?.name || senderName;
          this.remoteIsPlaying = Boolean(msg.isPlaying);
          this.localClaimGraceUntilMs = 0;
          this.latestLocalState = {
            ...this.latestLocalState,
            isActivePlayer: false,
            isPlaying: false,
          };
        }
        this.maybeTrackPresence(false);
        this.emitConnectSnapshot();
        this.callbacks.onTransferReceived({
          fromDeviceId: senderId,
          fromDeviceName: senderName,
          targetDeviceId: targetId,
          isTargetMe,
          track: this.parseWireTrack(msg.track),
          isPlaying: msg.isPlaying !== false,
          positionMs: Math.max(0, Number(msg.positionMs) || 0),
          shuffle: Boolean(msg.shuffle),
          repeatMode: String(msg.repeatMode || "OFF"),
          queueLabel: String(msg.queueLabel || "Audra Connect"),
          queue: Array.isArray(msg.queue)
            ? (msg.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
            : [],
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
          queue: Array.isArray(msg.queue)
            ? (msg.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
            : [],
          queueLabel: typeof msg.queueLabel === "string" ? msg.queueLabel : undefined,
        });
        break;
      }
      case "LIKE_DELTA": {
        const track = this.parseWireTrack(msg.track);
        if (track) this.callbacks.onLikeDelta({ track, isLiked: Boolean(msg.isLiked) });
        break;
      }
      case "PLAYLIST_DELTA": {
        const action = String(msg.action || "").toUpperCase();
        if (action === "DELETE") {
          const pid = String(msg.playlistId || "").trim();
          if (pid) this.callbacks.onPlaylistDeleted(pid);
        } else {
          const id = String(msg.id || "").trim();
          const name = String(msg.name || "").trim();
          if (id && name) {
            const tracks = Array.isArray(msg.tracks)
              ? (msg.tracks.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
              : [];
            this.callbacks.onPlaylistSynced({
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
          const parsed = msg.tracks
            .map((t: any) => this.parseWireTrack(t))
            .filter(Boolean) as ConnectTrackWire[];
          if (parsed.length > 0) this.callbacks.onRecentsSynced(parsed);
        }
        break;
      }
      case "PROFILE_UPDATED": {
        if (this.session) {
          if (typeof msg.displayName === "string" && msg.displayName.trim()) {
            this.session.displayName = msg.displayName.trim().slice(0, 40);
          }
          if (typeof msg.avatarColor === "string" && /^#[0-9A-Fa-f]{6}$/.test(msg.avatarColor.trim())) {
            this.session.avatarColor = msg.avatarColor.trim();
          }
          if (msg.avatarUrl === null) {
            this.session.avatarUrl = null;
          } else if (typeof msg.avatarUrl === "string" && msg.avatarUrl.startsWith("https://")) {
            this.session.avatarUrl = msg.avatarUrl.slice(0, 512);
          }
          this.persistSession();
          this.callbacks.onAccountChanged(this.getAccount());
        }
        break;
      }
    }
  }

  // =========================================================================
  // Token Refresh & PostgREST Helpers
  // =========================================================================

  private scheduleTokenRefresh(): void {
    if (this.refreshTimer) clearTimeout(this.refreshTimer);
    if (!this.session || this.stopped) return;
    const msUntil = Math.max(30_000, this.session.expiresAtMs - Date.now() - TOKEN_REFRESH_MARGIN_MS);
    this.refreshTimer = setTimeout(async () => {
      const ok = await this.refreshSessionToken();
      if (ok && this.channelJoined && this.session) {
        this.sendRawWs({
          topic: this.channelTopic(),
          event: "access_token",
          payload: { access_token: this.session.accessToken },
          ref: String(this.refCounter++),
          join_ref: this.joinRef,
        });
      }
      this.scheduleTokenRefresh();
    }, msUntil);
  }

  private async ensureValidAccessToken(): Promise<string | null> {
    if (!this.session) return null;
    if (Date.now() < this.session.expiresAtMs - 60_000) {
      return this.session.accessToken;
    }
    const refreshed = await this.refreshSessionToken();
    return refreshed && this.session ? this.session.accessToken : null;
  }

  private async refreshSessionToken(): Promise<boolean> {
    if (!this.session?.refreshToken) return false;
    try {
      const res = await fetch(`${SUPABASE_URL}/auth/v1/token?grant_type=refresh_token`, {
        method: "POST",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ refresh_token: this.session.refreshToken }),
      });
      const json: any = await res.json().catch(() => null);
      if (!res.ok || !json?.access_token) return false;
      this.session.accessToken = json.access_token;
      if (json.refresh_token) this.session.refreshToken = json.refresh_token;
      this.session.expiresAtMs = Date.now() + (Number(json.expires_in) || 3600) * 1000;
      this.persistSession();
      return true;
    } catch {
      return false;
    }
  }

  private async fetchProfileFromDb(): Promise<any | null> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return null;
    const rows = await this.restFetch(
      `/rest/v1/audra_profiles?user_id=eq.${this.session.userId}&limit=1`,
      tok
    );
    return Array.isArray(rows) && rows.length > 0 ? rows[0] : null;
  }

  private async upsertProfileToDb(
    displayName: string,
    avatarColor: string,
    favoriteArtists: string[],
    avatarUrl?: string | null
  ): Promise<boolean> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return false;
    const row: Record<string, unknown> = {
      user_id: this.session.userId,
      display_name: displayName,
      avatar_color: avatarColor,
      favorite_artists: favoriteArtists,
      updated_at: new Date().toISOString(),
    };
    if (avatarUrl !== undefined) {
      row.avatar_url = avatarUrl;
    }
    return this.restWrite(
      "/rest/v1/audra_profiles?on_conflict=user_id",
      "POST",
      row,
      tok,
      "resolution=merge-duplicates,return=minimal"
    );
  }

  private async upsertPlaybackStateToDb(wire: {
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
  }): Promise<void> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return;
    await this.restWrite(
      "/rest/v1/audra_playback_state?on_conflict=user_id",
      "POST",
      {
        user_id: this.session.userId,
        active_device_id: wire.activeDeviceId,
        active_device_name: wire.activeDeviceName,
        active_device_type: "WINDOWS",
        track: wire.track,
        is_playing: wire.isPlaying,
        position_ms: wire.positionMs,
        volume: wire.volume,
        shuffle: wire.shuffle,
        repeat_mode: wire.repeatMode,
        queue_label: wire.queueLabel,
        queue: wire.queue.slice(0, 35),
        sent_at_ms: wire.sentAtMs,
        updated_at: new Date().toISOString(),
      },
      tok,
      "resolution=merge-duplicates,return=minimal"
    );
  }

  private async fetchPlaybackStateFromDb(): Promise<CloudPlaybackRow | null> {
    const tok = await this.ensureValidAccessToken();
    if (!tok || !this.session) return null;
    const rows = await this.restFetch(
      `/rest/v1/audra_playback_state?user_id=eq.${this.session.userId}&limit=1`,
      tok
    );
    const r = Array.isArray(rows) ? rows[0] : null;
    if (!r) return null;
    return {
      activeDeviceId: String(r.active_device_id || ""),
      activeDeviceName: String(r.active_device_name || ""),
      activeDeviceType: r.active_device_type === "ANDROID" ? "ANDROID" : "WINDOWS",
      track: this.parseWireTrack(r.track),
      isPlaying: Boolean(r.is_playing),
      positionMs: Math.max(0, Number(r.position_ms) || 0),
      volume: typeof r.volume === "number" ? r.volume : 80,
      shuffle: Boolean(r.shuffle),
      repeatMode: String(r.repeat_mode || "OFF"),
      queueLabel: String(r.queue_label || "Audra Connect"),
      queue: Array.isArray(r.queue)
        ? (r.queue.map((t: any) => this.parseWireTrack(t)).filter(Boolean) as ConnectTrackWire[])
        : [],
      sentAtMs: Number(r.sent_at_ms) || 0,
    };
  }

  private async restFetch(urlPath: string, token: string): Promise<any | null> {
    try {
      const res = await fetch(`${SUPABASE_URL}${urlPath}`, {
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${token}`,
        },
      });
      if (!res.ok) return null;
      return await res.json();
    } catch {
      return null;
    }
  }

  private async restWrite(
    urlPath: string,
    method: "POST" | "PATCH",
    body: unknown,
    token: string,
    prefer = "return=minimal"
  ): Promise<boolean> {
    try {
      const res = await fetch(`${SUPABASE_URL}${urlPath}`, {
        method,
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
          Prefer: prefer,
        },
        body: JSON.stringify(body),
      });
      return res.ok;
    } catch {
      return false;
    }
  }

  private async restDelete(urlPath: string, token: string): Promise<boolean> {
    try {
      const res = await fetch(`${SUPABASE_URL}${urlPath}`, {
        method: "DELETE",
        headers: {
          apikey: SUPABASE_PUBLISHABLE_KEY,
          Authorization: `Bearer ${token}`,
        },
      });
      return res.ok;
    } catch {
      return false;
    }
  }

  private rowToTrack(r: any): ConnectTrackWire | null {
    if (!r || !r.title) return null;
    const vid =
      typeof r.youtube_video_id === "string" && /^[A-Za-z0-9_-]{11}$/.test(r.youtube_video_id.trim())
        ? r.youtube_video_id.trim()
        : null;
    return {
      id: String(r.track_id || (vid ? `yt_${vid}` : `cn_${r.title}`)),
      title: String(r.title).slice(0, 140),
      artist: String(r.artist || "Unknown Artist").slice(0, 100),
      album: String(r.album || "Audra").slice(0, 100),
      durationSec: Math.max(0, Number(r.duration_sec) || 210),
      youtubeVideoId: vid,
      artworkUrl: typeof r.artwork_url === "string" && r.artwork_url.startsWith("https://") ? r.artwork_url : null,
    };
  }

  private parseWireTrack(raw: any): ConnectTrackWire | null {
    if (!raw || typeof raw !== "object") return null;
    const title = String(raw.title || "").trim().slice(0, 140);
    if (!title) return null;
    const vid =
      typeof raw.youtubeVideoId === "string" && /^[A-Za-z0-9_-]{11}$/.test(raw.youtubeVideoId.trim())
        ? raw.youtubeVideoId.trim()
        : null;
    return {
      id: String(raw.id || (vid ? `yt_${vid}` : `cn_${title}`)).trim(),
      title,
      artist: String(raw.artist || "Unknown Artist").trim().slice(0, 100),
      album: String(raw.album || "Audra Connect").trim().slice(0, 100),
      durationSec: Math.max(0, Math.min(36_000, Number(raw.durationSec) || 210)),
      youtubeVideoId: vid,
      artworkUrl:
        typeof raw.artworkUrl === "string" && raw.artworkUrl.startsWith("https://") ? raw.artworkUrl : null,
    };
  }

  private extractAuthError(json: any, fallback: string): string {
    const raw = String(json?.msg || json?.error_description || json?.message || json?.error || "").trim();
    if (!raw) return fallback;
    if (/invalid login credentials/i.test(raw)) return "Incorrect email or password.";
    if (/email not confirmed/i.test(raw)) return "Please confirm your email inbox link before logging in.";
    if (/user already registered/i.test(raw)) return "An account with this email already exists — try logging in.";
    return raw;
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

  private emitConnectSnapshot(): void {
    this.callbacks.onConnectState(this.getConnectSnapshot());
  }

  private encryptText(plain: string): string {
    try {
      if (safeStorage?.isEncryptionAvailable()) {
        return "dpapi:" + safeStorage.encryptString(plain).toString("base64");
      }
    } catch {
      // fallback when running in plain Node E2E tests
    }
    return "b64:" + Buffer.from(plain, "utf8").toString("base64");
  }

  private decryptText(raw: string | undefined | null): string | null {
    if (!raw || typeof raw !== "string") return null;
    try {
      if (raw.startsWith("dpapi:")) {
        if (!safeStorage?.isEncryptionAvailable()) return null;
        return safeStorage.decryptString(Buffer.from(raw.slice(6), "base64"));
      }
      if (raw.startsWith("b64:")) {
        return Buffer.from(raw.slice(4), "base64").toString("utf8");
      }
      return null;
    } catch {
      return null;
    }
  }

  private loadSession(): StoredCloudSession | null {
    try {
      if (!fs.existsSync(this.filePath)) return null;
      const parsed = JSON.parse(fs.readFileSync(this.filePath, "utf8"));
      const accessToken = this.decryptText(parsed.accessTokenEnc);
      const refreshToken = this.decryptText(parsed.refreshTokenEnc);
      if (!accessToken || !parsed.userId) return null;
      return {
        accessToken,
        refreshToken: refreshToken || "",
        expiresAtMs: Number(parsed.expiresAtMs) || 0,
        userId: String(parsed.userId),
        email: String(parsed.email || ""),
        displayName: String(parsed.displayName || "Audra Listener"),
        avatarColor: String(parsed.avatarColor || "#1ED760"),
        avatarUrl: typeof parsed.avatarUrl === "string" ? parsed.avatarUrl : null,
        favoriteArtists: Array.isArray(parsed.favoriteArtists)
          ? parsed.favoriteArtists.map((a: any) => String(a)).filter(Boolean)
          : [],
        deviceId: String(parsed.deviceId || `win_${crypto.randomBytes(5).toString("hex")}`),
      };
    } catch {
      return null;
    }
  }

  private persistSession(): void {
    if (!this.session) return;
    try {
      fs.mkdirSync(path.dirname(this.filePath), { recursive: true });
      const out = {
        accessTokenEnc: this.encryptText(this.session.accessToken),
        refreshTokenEnc: this.encryptText(this.session.refreshToken),
        expiresAtMs: this.session.expiresAtMs,
        userId: this.session.userId,
        email: this.session.email,
        displayName: this.session.displayName,
        avatarColor: this.session.avatarColor,
        avatarUrl: this.session.avatarUrl || null,
        favoriteArtists: this.session.favoriteArtists,
        deviceId: this.session.deviceId,
      };
      fs.writeFileSync(this.filePath, JSON.stringify(out, null, 2), "utf8");
    } catch {
      // ignore
    }
  }
}
