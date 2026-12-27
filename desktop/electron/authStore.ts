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

export interface LocalUserProfile {
  id: string;
  name: string;
  avatarColor: string;
  favoriteArtists: string[];
  createdAt: number;
}

export interface StoredAccountsData {
  youtube: StoredYouTubeAccount | null;
  spotify: StoredSpotifyAccount | null;
  localProfiles: LocalUserProfile[];
  activeLocalProfileId: string | null;
}

export interface PublicAccountsState {
  youtube: { signedIn: boolean; name: string; email: string; avatarUrl: string | null } | null;
  spotify: { signedIn: boolean; name: string; avatarUrl: string | null } | null;
  localProfiles: LocalUserProfile[];
  activeLocalProfile: LocalUserProfile | null;
}

const PROFILE_COLORS = [
  "#1ED760",
  "#38BDF8",
  "#A78BFA",
  "#FB7185",
  "#F59E0B",
  "#2DD4BF",
];

/**
 * Encrypts synced YouTube Music / Spotify credentials using Electron `safeStorage`
 * (Windows DPAPI per-user encryption) and stores multi-user Local PC Profiles.
 */
export class AudraAuthStore {
  private readonly filePath: string;
  private data: StoredAccountsData = {
    youtube: null,
    spotify: null,
    localProfiles: [],
    activeLocalProfileId: null,
  };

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

  public getActiveLocalProfile(): LocalUserProfile | null {
    if (!this.data.activeLocalProfileId) return null;
    return this.data.localProfiles.find((p) => p.id === this.data.activeLocalProfileId) || null;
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
      localProfiles: this.data.localProfiles,
      activeLocalProfile: this.getActiveLocalProfile(),
    };
  }

  public saveYouTube(account: StoredYouTubeAccount): PublicAccountsState {
    this.data.youtube = account;
    this.data.activeLocalProfileId = null;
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

  public createLocalProfile(name: string, favoriteArtists: string[], avatarColor?: string): PublicAccountsState {
    const cleanName = name.trim().slice(0, 40);
    if (!cleanName) return this.getPublicState();
    const cleanArtists = [...new Set(favoriteArtists.map((a) => a.trim()).filter(Boolean))].slice(0, 10);
    const color =
      avatarColor || PROFILE_COLORS[this.data.localProfiles.length % PROFILE_COLORS.length];
    const profile: LocalUserProfile = {
      id: `loc_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`,
      name: cleanName,
      avatarColor: color,
      favoriteArtists: cleanArtists,
      createdAt: Date.now(),
    };
    this.data.localProfiles = [profile, ...this.data.localProfiles].slice(0, 12);
    this.data.activeLocalProfileId = profile.id;
    this.persist();
    return this.getPublicState();
  }

  public selectLocalProfile(profileId: string): PublicAccountsState {
    const found = this.data.localProfiles.find((p) => p.id === profileId);
    if (found) {
      this.data.activeLocalProfileId = found.id;
      this.persist();
    }
    return this.getPublicState();
  }

  public deleteLocalProfile(profileId: string): PublicAccountsState {
    this.data.localProfiles = this.data.localProfiles.filter((p) => p.id !== profileId);
    if (this.data.activeLocalProfileId === profileId) {
      this.data.activeLocalProfileId = null;
    }
    this.persist();
    return this.getPublicState();
  }

  public clearActiveLocalProfile(): PublicAccountsState {
    this.data.activeLocalProfileId = null;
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
      if (Array.isArray(parsed?.localProfiles)) {
        this.data.localProfiles = parsed.localProfiles
          .filter((p: any) => p?.id && p?.name)
          .map((p: any) => ({
            id: String(p.id),
            name: String(p.name),
            avatarColor: String(p.avatarColor || "#1ED760"),
            favoriteArtists: Array.isArray(p.favoriteArtists)
              ? p.favoriteArtists.map((a: any) => String(a)).filter(Boolean)
              : [],
            createdAt: Number(p.createdAt) || Date.now(),
          }));
      }
      if (typeof parsed?.activeLocalProfileId === "string") {
        this.data.activeLocalProfileId = parsed.activeLocalProfileId;
      }
    } catch {
      this.data = { youtube: null, spotify: null, localProfiles: [], activeLocalProfileId: null };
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
        localProfiles: this.data.localProfiles,
        activeLocalProfileId: this.data.activeLocalProfileId,
      };
      fs.writeFileSync(this.filePath, JSON.stringify(out, null, 2), "utf8");
    } catch {
      // ignore
    }
  }
}
