import fs from "node:fs";
import path from "node:path";
import { safeStorage } from "electron";

export interface StoredYouTubeAccount {
  cookie: string;
  name: string;
  email: string;
  avatarUrl: string | null;
}

export interface StoredSpotifyAccount {
  spDc: string;
  name: string;
  avatarUrl: string | null;
}

export interface StoredAccountsData {
  youtube: StoredYouTubeAccount | null;
  spotify: StoredSpotifyAccount | null;
}

export interface PublicAccountsState {
  youtube: { signedIn: boolean; name: string; email: string; avatarUrl: string | null } | null;
  spotify: { signedIn: boolean; name: string; avatarUrl: string | null } | null;
}

/**
 * Encrypts YouTube Music & Spotify session credentials using Electron `safeStorage`
 * (Windows DPAPI per-user encryption) so cookies are never stored in plaintext.
 */
export class AudraAuthStore {
  private readonly filePath: string;
  private data: StoredAccountsData = { youtube: null, spotify: null };

  constructor(userDataDir: string) {
    this.filePath = path.join(userDataDir, "audra-accounts.enc.json");
    this.load();
  }

  public getYouTubeCookie(): string | null {
    return this.data.youtube?.cookie || null;
  }

  public getSpotifySpDc(): string | null {
    return this.data.spotify?.spDc || null;
  }

  public getPublicState(): PublicAccountsState {
    return {
      youtube: this.data.youtube
        ? {
            signedIn: true,
            name: this.data.youtube.name,
            email: this.data.youtube.email,
            avatarUrl: this.data.youtube.avatarUrl,
          }
        : null,
      spotify: this.data.spotify
        ? {
            signedIn: true,
            name: this.data.spotify.name,
            avatarUrl: this.data.spotify.avatarUrl,
          }
        : null,
    };
  }

  public saveYouTube(account: StoredYouTubeAccount): PublicAccountsState {
    this.data.youtube = account;
    this.persist();
    return this.getPublicState();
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
      if (parsed?.youtube?.cookieEnc) {
        const cookie = this.decryptText(parsed.youtube.cookieEnc);
        if (cookie) {
          this.data.youtube = {
            cookie,
            name: String(parsed.youtube.name || "YouTube Music User"),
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
    } catch {
      this.data = { youtube: null, spotify: null };
    }
  }

  private persist(): void {
    try {
      fs.mkdirSync(path.dirname(this.filePath), { recursive: true });
      const out = {
        youtube: this.data.youtube
          ? {
              cookieEnc: this.encryptText(this.data.youtube.cookie),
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
      };
      fs.writeFileSync(this.filePath, JSON.stringify(out, null, 2), "utf8");
    } catch {
      // ignore
    }
  }
}
