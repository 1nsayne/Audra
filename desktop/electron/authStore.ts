import fs from "node:fs";
import path from "node:path";
import { safeStorage } from "electron";

export interface StoredYouTubeAccount {
  // Either Google OAuth tokens (external-browser login) or legacy cookie
  authMethod?: "GOOGLE_OAUTH" | "COOKIE";
  accessToken?: string | null;
  refreshToken?: string | null;
  expiresAt?: number;
  cookie?: string | null;
  name: string;
  email: string;
  avatarUrl: string | null;
}

export interface StoredSpotifyAccount {
  spDc: string;
  name: string;
  avatarUrl: string | null;
}

export interface StoredGoogleOAuthConfig {
  clientId: string;
  clientSecret: string;
}

export interface StoredAccountsData {
  youtube: StoredYouTubeAccount | null;
  spotify: StoredSpotifyAccount | null;
  googleOAuthConfig: StoredGoogleOAuthConfig | null;
}

export interface PublicAccountsState {
  youtube: {
    signedIn: boolean;
    name: string;
    email: string;
    avatarUrl: string | null;
    authMethod?: "GOOGLE_OAUTH" | "COOKIE";
  } | null;
  spotify: { signedIn: boolean; name: string; avatarUrl: string | null } | null;
  googleOAuthConfigured: boolean;
  googleClientIdPreview: string | null;
}

/**
 * Encrypts Google OAuth tokens, OAuth config, & Spotify credentials using Electron `safeStorage`
 * (Windows DPAPI per-user encryption) so tokens are never stored in plaintext.
 */
export class AudraAuthStore {
  private readonly filePath: string;
  private data: StoredAccountsData = {
    youtube: null,
    spotify: null,
    googleOAuthConfig: null,
  };

  constructor(userDataDir: string) {
    this.filePath = path.join(userDataDir, "audra-accounts.enc.json");
    this.load();
  }

  public getYouTubeAccount(): StoredYouTubeAccount | null {
    return this.data.youtube;
  }

  public getYouTubeCookie(): string | null {
    return this.data.youtube?.cookie || null;
  }

  public getSpotifySpDc(): string | null {
    return this.data.spotify?.spDc || null;
  }

  public getGoogleOAuthConfig(): StoredGoogleOAuthConfig | null {
    const envId = (process.env.AUDRA_GOOGLE_CLIENT_ID || process.env.GOOGLE_CLIENT_ID || "").trim();
    const envSecret = (
      process.env.AUDRA_GOOGLE_CLIENT_SECRET ||
      process.env.GOOGLE_CLIENT_SECRET ||
      ""
    ).trim();
    if (this.data.googleOAuthConfig?.clientId) {
      return this.data.googleOAuthConfig;
    }
    if (envId) {
      return { clientId: envId, clientSecret: envSecret };
    }
    try {
      // Optional build-time defaults generated into gitignored dist-electron/oauthDefaults.js
      // eslint-disable-next-line @typescript-eslint/no-var-requires
      const bundled = require("./oauthDefaults.js");
      const cid = String(bundled?.clientId || "").trim();
      const csec = String(bundled?.clientSecret || "").trim();
      if (cid && cid.includes(".apps.googleusercontent.com")) {
        return { clientId: cid, clientSecret: csec };
      }
    } catch {
      // no bundled defaults
    }
    return null;
  }

  public saveGoogleOAuthConfig(config: StoredGoogleOAuthConfig): PublicAccountsState {
    this.data.googleOAuthConfig = {
      clientId: config.clientId.trim(),
      clientSecret: config.clientSecret.trim(),
    };
    this.persist();
    return this.getPublicState();
  }

  public clearGoogleOAuthConfig(): PublicAccountsState {
    this.data.googleOAuthConfig = null;
    this.persist();
    return this.getPublicState();
  }

  public getPublicState(): PublicAccountsState {
    const oauthCfg = this.getGoogleOAuthConfig();
    const preview = oauthCfg?.clientId
      ? oauthCfg.clientId.length > 26
        ? `${oauthCfg.clientId.slice(0, 14)}…${oauthCfg.clientId.slice(-14)}`
        : oauthCfg.clientId
      : null;

    return {
      youtube: this.data.youtube
        ? {
            signedIn: true,
            name: this.data.youtube.name,
            email: this.data.youtube.email,
            avatarUrl: this.data.youtube.avatarUrl,
            authMethod: this.data.youtube.authMethod || "GOOGLE_OAUTH",
          }
        : null,
      spotify: this.data.spotify
        ? {
            signedIn: true,
            name: this.data.spotify.name,
            avatarUrl: this.data.spotify.avatarUrl,
          }
        : null,
      googleOAuthConfigured: Boolean(oauthCfg?.clientId),
      googleClientIdPreview: preview,
    };
  }

  public saveYouTube(account: StoredYouTubeAccount): PublicAccountsState {
    this.data.youtube = account;
    this.persist();
    return this.getPublicState();
  }

  public updateYouTubeAccessToken(accessToken: string, expiresAt: number): void {
    if (!this.data.youtube) return;
    this.data.youtube = {
      ...this.data.youtube,
      accessToken,
      expiresAt,
    };
    this.persist();
  }

  public clearYouTube(): PublicAccountsState {
    this.data.youtube = null;
    this.persist();
    return this.getPublicState();
  }

  public saveSpotify(account: StoredSpotifyAccount): PublicAccountsState {
    this.data.spotify = account;
    this.persist();
    return this.getPublicState();
  }

  public clearSpotify(): PublicAccountsState {
    this.data.spotify = null;
    this.persist();
    return this.getPublicState();
  }

  private encryptText(plain: string): string {
    if (safeStorage.isEncryptionAvailable()) {
      return "dpapi:" + safeStorage.encryptString(plain).toString("base64");
    }
    return "b64:" + Buffer.from(plain, "utf8").toString("base64");
  }

  private decryptText(raw: string | undefined | null): string | null {
    if (!raw || typeof raw !== "string") return null;
    try {
      if (raw.startsWith("dpapi:")) {
        if (!safeStorage.isEncryptionAvailable()) return null;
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

  private load(): void {
    try {
      if (!fs.existsSync(this.filePath)) return;
      const parsed = JSON.parse(fs.readFileSync(this.filePath, "utf8"));
      if (parsed?.youtube) {
        const accessToken = this.decryptText(parsed.youtube.accessTokenEnc);
        const refreshToken = this.decryptText(parsed.youtube.refreshTokenEnc);
        const cookie = this.decryptText(parsed.youtube.cookieEnc);
        if (accessToken || refreshToken || cookie) {
          this.data.youtube = {
            authMethod: parsed.youtube.authMethod || (accessToken || refreshToken ? "GOOGLE_OAUTH" : "COOKIE"),
            accessToken,
            refreshToken,
            expiresAt: Number(parsed.youtube.expiresAt) || 0,
            cookie,
            name: String(parsed.youtube.name || "Google User"),
            email: String(parsed.youtube.email || ""),
            avatarUrl: parsed.youtube.avatarUrl || null,
          };
        }
      }
      if (parsed?.spotify?.spDcEnc) {
        const spDc = this.decryptText(parsed.spotify.spDcEnc);
        if (spDc) {
          this.data.spotify = {
            spDc,
            name: String(parsed.spotify.name || "Spotify User"),
            avatarUrl: parsed.spotify.avatarUrl || null,
          };
        }
      }
      if (parsed?.googleOAuthConfig?.clientIdEnc) {
        const clientId = this.decryptText(parsed.googleOAuthConfig.clientIdEnc);
        const clientSecret = this.decryptText(parsed.googleOAuthConfig.clientSecretEnc) || "";
        if (clientId) {
          this.data.googleOAuthConfig = { clientId, clientSecret };
        }
      }
    } catch {
      this.data = { youtube: null, spotify: null, googleOAuthConfig: null };
    }
  }

  private persist(): void {
    try {
      fs.mkdirSync(path.dirname(this.filePath), { recursive: true });
      const out = {
        youtube: this.data.youtube
          ? {
              authMethod: this.data.youtube.authMethod || "GOOGLE_OAUTH",
              accessTokenEnc: this.data.youtube.accessToken
                ? this.encryptText(this.data.youtube.accessToken)
                : null,
              refreshTokenEnc: this.data.youtube.refreshToken
                ? this.encryptText(this.data.youtube.refreshToken)
                : null,
              expiresAt: this.data.youtube.expiresAt || 0,
              cookieEnc: this.data.youtube.cookie ? this.encryptText(this.data.youtube.cookie) : null,
              name: this.data.youtube.name,
              email: this.data.youtube.email,
              avatarUrl: this.data.youtube.avatarUrl,
            }
          : null,
        spotify: this.data.spotify
          ? {
              spDcEnc: this.encryptText(this.data.spotify.spDc),
              name: this.data.spotify.name,
              avatarUrl: this.data.spotify.avatarUrl,
            }
          : null,
        googleOAuthConfig: this.data.googleOAuthConfig
          ? {
              clientIdEnc: this.encryptText(this.data.googleOAuthConfig.clientId),
              clientSecretEnc: this.data.googleOAuthConfig.clientSecret
                ? this.encryptText(this.data.googleOAuthConfig.clientSecret)
                : null,
            }
          : null,
      };
      fs.writeFileSync(this.filePath, JSON.stringify(out, null, 2), "utf8");
    } catch {
      // ignore
    }
  }
}
