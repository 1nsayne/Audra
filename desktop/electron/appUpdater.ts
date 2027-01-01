import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { app, shell } from "electron";

export type DesktopUpdateStatus =
  | "IDLE"
  | "CHECKING"
  | "UP_TO_DATE"
  | "AVAILABLE"
  | "DOWNLOADING"
  | "VERIFYING"
  | "READY_TO_INSTALL"
  | "INSTALLING"
  | "ERROR";

export interface DesktopWhatsNewItem {
  title: string;
  detail: string;
}

export interface DesktopUpdateInfo {
  latestVersion: string;
  tagName: string;
  releaseTitle: string;
  downloadUrl: string;
  fileName: string;
  sizeBytes: number;
  sha256Url: string | null;
  releaseHtmlUrl: string;
  summaryHeadline: string;
  whatsNewItems: DesktopWhatsNewItem[];
  combinedReleaseCount: number;
  isPortableBuild: boolean;
}

export interface DesktopUpdateState {
  status: DesktopUpdateStatus;
  currentVersion: string;
  info: DesktopUpdateInfo | null;
  downloadedBytes: number;
  totalBytes: number;
  progress: number;
  downloadedFilePath: string | null;
  errorMessage: string | null;
  lastCheckedAt: number | null;
}

const REPO_OWNER = "1nsayne";
const REPO_NAME = "Audra";
const RELEASES_LIST_API = `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/releases?per_page=25`;
const LATEST_RELEASE_API = `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/releases/latest`;

const ALLOWED_DOWNLOAD_HOSTS = new Set([
  "github.com",
  "objects.githubusercontent.com",
  "release-assets.githubusercontent.com",
  "github-releases.githubusercontent.com",
  "raw.githubusercontent.com",
]);

function isTrustedReleaseUrl(rawUrl: string): boolean {
  try {
    const u = new URL(rawUrl);
    if (u.protocol !== "https:") return false;
    const host = u.hostname.toLowerCase();
    return ALLOWED_DOWNLOAD_HOSTS.has(host) || host.endsWith(".githubusercontent.com");
  } catch {
    return false;
  }
}

function parseSemVer(raw: string): [number, number, number] | null {
  const clean = String(raw || "")
    .trim()
    .replace(/^[vV]/, "")
    .split("-")[0];
  const parts = clean.split(".");
  if (parts.length < 2) return null;
  const maj = Number.parseInt(parts[0], 10);
  const min = Number.parseInt(parts[1], 10);
  const pat = parts[2] !== undefined ? Number.parseInt(parts[2], 10) : 0;
  if ([maj, min, pat].some((n) => Number.isNaN(n))) return null;
  return [maj, min, pat];
}

export function compareSemVer(aRaw: string, bRaw: string): number {
  const a = parseSemVer(aRaw);
  const b = parseSemVer(bRaw);
  if (!a || !b) return 0;
  if (a[0] !== b[0]) return a[0] - b[0];
  if (a[1] !== b[1]) return a[1] - b[1];
  return a[2] - b[2];
}

export function isNewerVersion(remoteRaw: string, currentRaw: string): boolean {
  return compareSemVer(remoteRaw, currentRaw) > 0;
}

function humanizeLine(raw: string): string {
  return String(raw || "")
    .replace(/\[([^\]]+)\]\([^)]*\)/g, "$1")
    .replace(/`([^`]*)`/g, "$1")
    .replace(/\*\*([^*]+)\*\*/g, "$1")
    .replace(/\*([^*]+)\*/g, "$1")
    .replace(/\s+/g, " ")
    .trim();
}

function humanizeBulletToEntry(rawBullet: string): DesktopWhatsNewItem | null {
  const clean = humanizeLine(rawBullet);
  if (clean.length < 4) return null;
  // Filter noisy internal/CI-only lines
  if (/^(sha-?256|checksum|full changelog|commit|workflow)/i.test(clean)) return null;

  const sepIdx = clean.search(/\s*[—–:]\s+/);
  if (sepIdx > 2 && sepIdx < 78) {
    const title = clean.slice(0, sepIdx).trim();
    const detail = clean.slice(sepIdx).replace(/^\s*[—–:]\s+/, "").trim();
    if (title.length >= 2) {
      return { title, detail };
    }
  }
  return { title: clean, detail: "" };
}

function summarizeCombinedReleasesForUsers(
  releaseBodiesNewestFirst: string[],
  fallbackTitle: string
): { title: string; headline: string; items: DesktopWhatsNewItem[] } {
  let cleanTitle = (fallbackTitle || "").trim();
  const highlights: string[] = [];
  const collectedItems: DesktopWhatsNewItem[] = [];
  const seenKeys = new Set<string>();

  for (let releaseIdx = 0; releaseIdx < releaseBodiesNewestFirst.length; releaseIdx++) {
    const rawBody = releaseBodiesNewestFirst[releaseIdx] || "";
    const withoutInstall = rawBody
      .split("### Download & Install")[0]
      .split("### Install")[0]
      .replace(/<table[\s\S]*?<\/table>/gi, "")
      .replace(/!\[[^\]]*\]\([^)]*\)/g, "");

    let inHighlights = false;
    let inIncludedPatchesTable = false;

    for (const rawLine of withoutInstall.split(/\r?\n/)) {
      const line = rawLine.trim();
      if (!line || line === "---") continue;

      if (releaseIdx === 0 && line.startsWith("## ") && line.includes("—")) {
        const codename = line.split("—").slice(1).join("—").replace(/\*/g, "").trim();
        if (codename) cleanTitle = codename;
        continue;
      }

      if (line.startsWith("### ")) {
        const heading = line.slice(4).toLowerCase();
        inHighlights = heading.includes("highlight");
        inIncludedPatchesTable = heading.includes("included patches");
        continue;
      }
      if (line.startsWith("#### ")) {
        inHighlights = false;
        inIncludedPatchesTable = false;
        continue;
      }
      if (inIncludedPatchesTable || line.startsWith("|")) continue;
      if (line.startsWith(">") && /release scope/i.test(line)) continue;

      if (inHighlights && (line.startsWith(">") || line.startsWith("- ") || line.startsWith("* "))) {
        const cleaned = humanizeLine(line.replace(/^[>\-*]\s*/, ""));
        if (cleaned) highlights.push(cleaned);
        continue;
      }

      if (line.startsWith("- ") || line.startsWith("* ")) {
        const parsed = humanizeBulletToEntry(line.slice(2));
        if (parsed) {
          const dedupKey = parsed.title.toLowerCase().replace(/[^a-z0-9]+/g, "");
          if (dedupKey && !seenKeys.has(dedupKey)) {
            seenKeys.add(dedupKey);
            collectedItems.push(parsed);
          }
        }
      }
    }
  }

  const rawHeadline =
    highlights[0] || "New features, smoother playback, and improvements are ready for Audra Desktop.";
  const headline = rawHeadline.length > 170 ? `${rawHeadline.slice(0, 167).trim()}…` : rawHeadline;

  return {
    title: cleanTitle || "Audra Update",
    headline,
    items: collectedItems.slice(0, 40),
  };
}

interface ParsedReleaseCandidate {
  cleanVersion: string;
  tagName: string;
  rawName: string;
  rawBody: string;
  htmlUrl: string;
  exeUrl: string | null;
  exeName: string | null;
  exeSize: number;
  sha256Url: string | null;
}

export class DesktopAppUpdater {
  private readonly updatesDir: string;
  private readonly isPortable: boolean;
  private readonly onStateChange: (state: DesktopUpdateState) => void;
  private state: DesktopUpdateState;
  private downloadAbort: AbortController | null = null;

  constructor(userDataDir: string, onStateChange: (state: DesktopUpdateState) => void) {
    this.updatesDir = path.join(userDataDir, "updates");
    if (!fs.existsSync(this.updatesDir)) {
      fs.mkdirSync(this.updatesDir, { recursive: true });
    }
    this.isPortable = Boolean(process.env.PORTABLE_EXECUTABLE_FILE);
    this.onStateChange = onStateChange;
    this.state = {
      status: "IDLE",
      currentVersion: app.getVersion(),
      info: null,
      downloadedBytes: 0,
      totalBytes: 0,
      progress: 0,
      downloadedFilePath: null,
      errorMessage: null,
      lastCheckedAt: null,
    };
  }

  getState(): DesktopUpdateState {
    return { ...this.state };
  }

  private emit(patch: Partial<DesktopUpdateState>): DesktopUpdateState {
    this.state = { ...this.state, ...patch };
    this.onStateChange(this.getState());
    return this.getState();
  }

  private getUserAgent(): string {
    return `Audra-Desktop/${app.getVersion()}`;
  }

  clearCachedUpdates(keepFileName?: string): void {
    try {
      if (!fs.existsSync(this.updatesDir)) return;
      for (const name of fs.readdirSync(this.updatesDir)) {
        if (keepFileName && name === keepFileName) continue;
        try {
          fs.unlinkSync(path.join(this.updatesDir, name));
        } catch {
          // ignore
        }
      }
    } catch {
      // ignore
    }
  }

  private parseReleaseCandidateIfNewer(json: any, installedVersion: string): ParsedReleaseCandidate | null {
    if (!json || json.draft || json.prerelease) return null;
    const tagName = String(json.tag_name || "").trim();
    const cleanVersion = tagName.replace(/^[vV]/, "");
    if (!cleanVersion || !isNewerVersion(cleanVersion, installedVersion)) return null;

    const assets: any[] = Array.isArray(json.assets) ? json.assets : [];
    const exeAssets: Array<{ name: string; url: string; size: number }> = [];
    const shaAssets: Array<{ name: string; url: string }> = [];

    for (const a of assets) {
      const name = String(a?.name || "").trim();
      const dlUrl = String(a?.browser_download_url || "").trim();
      if (!name || !isTrustedReleaseUrl(dlUrl)) continue;
      if (/\.exe$/i.test(name) && !/uninstaller/i.test(name)) {
        exeAssets.push({ name, url: dlUrl, size: Number(a?.size) || 0 });
      } else if (/\.exe\.sha256$/i.test(name) || /windows.*checksums\.txt$/i.test(name)) {
        shaAssets.push({ name, url: dlUrl });
      }
    }

    let pickedExe: { name: string; url: string; size: number } | null = null;
    if (exeAssets.length > 0) {
      if (this.isPortable) {
        pickedExe =
          exeAssets.find((e) => /portable/i.test(e.name)) ||
          exeAssets.find((e) => /setup/i.test(e.name)) ||
          exeAssets[0];
      } else {
        pickedExe =
          exeAssets.find((e) => /setup/i.test(e.name)) ||
          exeAssets.find((e) => !/portable/i.test(e.name)) ||
          exeAssets[0];
      }
    }

    const pickedSha = pickedExe
      ? shaAssets.find((s) => s.name.toLowerCase() === `${pickedExe!.name.toLowerCase()}.sha256`) ||
        shaAssets.find((s) => /windows.*checksums\.txt$/i.test(s.name)) ||
        shaAssets.find((s) => /\.exe\.sha256$/i.test(s.name)) ||
        null
      : null;

    return {
      cleanVersion,
      tagName,
      rawName: String(json.name || "").trim() || `Audra ${tagName}`,
      rawBody: String(json.body || ""),
      htmlUrl:
        String(json.html_url || "").trim() ||
        `https://github.com/${REPO_OWNER}/${REPO_NAME}/releases/tag/${tagName}`,
      exeUrl: pickedExe?.url || null,
      exeName: pickedExe?.name || null,
      exeSize: pickedExe?.size || 0,
      sha256Url: pickedSha?.url || null,
    };
  }

  private async fetchJson(url: string, timeoutMs = 12000): Promise<any | null> {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const res = await fetch(url, {
        signal: controller.signal,
        headers: {
          Accept: "application/vnd.github+json",
          "User-Agent": this.getUserAgent(),
        },
      });
      if (!res.ok) return null;
      return await res.json();
    } catch {
      return null;
    } finally {
      clearTimeout(timer);
    }
  }

  async checkForUpdates(): Promise<DesktopUpdateState> {
    if (
      this.state.status === "DOWNLOADING" ||
      this.state.status === "VERIFYING" ||
      this.state.status === "INSTALLING"
    ) {
      return this.getState();
    }

    const currentVersion = app.getVersion();
    this.emit({ status: "CHECKING", currentVersion, errorMessage: null });

    try {
      const listRaw = await this.fetchJson(RELEASES_LIST_API);
      let candidates: ParsedReleaseCandidate[] = [];

      if (Array.isArray(listRaw)) {
        for (const item of listRaw) {
          const parsed = this.parseReleaseCandidateIfNewer(item, currentVersion);
          if (parsed) candidates.push(parsed);
        }
      }

      if (candidates.length === 0) {
        const latestRaw = await this.fetchJson(LATEST_RELEASE_API);
        if (latestRaw) {
          const parsed = this.parseReleaseCandidateIfNewer(latestRaw, currentVersion);
          if (parsed) candidates.push(parsed);
        } else if (!Array.isArray(listRaw)) {
          return this.emit({
            status: "ERROR",
            lastCheckedAt: Date.now(),
            errorMessage: "Could not reach GitHub Releases. Check your internet connection and try again.",
          });
        }
      }

      if (candidates.length === 0) {
        this.clearCachedUpdates();
        return this.emit({
          status: "UP_TO_DATE",
          info: null,
          downloadedFilePath: null,
          downloadedBytes: 0,
          totalBytes: 0,
          progress: 0,
          errorMessage: null,
          lastCheckedAt: Date.now(),
        });
      }

      candidates.sort((a, b) => compareSemVer(b.cleanVersion, a.cleanVersion));
      const targetIndex = candidates.findIndex((c) => Boolean(c.exeUrl));
      if (targetIndex < 0) {
        // Newer release exists (e.g. Android-only build still compiling Windows), treat as up-to-date for Desktop
        return this.emit({
          status: "UP_TO_DATE",
          info: null,
          downloadedFilePath: null,
          errorMessage: null,
          lastCheckedAt: Date.now(),
        });
      }

      const target = candidates[targetIndex];
      const releasesToCombine = candidates.slice(targetIndex);
      const summary = summarizeCombinedReleasesForUsers(
        releasesToCombine.map((r) => r.rawBody),
        target.rawName
      );

      const info: DesktopUpdateInfo = {
        latestVersion: target.cleanVersion,
        tagName: target.tagName,
        releaseTitle: summary.title,
        downloadUrl: target.exeUrl!,
        fileName: target.exeName || `Audra-Windows-${target.tagName}-Setup.exe`,
        sizeBytes: target.exeSize,
        sha256Url: target.sha256Url,
        releaseHtmlUrl: target.htmlUrl,
        summaryHeadline: summary.headline,
        whatsNewItems: summary.items,
        combinedReleaseCount: releasesToCombine.length,
        isPortableBuild: this.isPortable,
      };

      const cachedReady = this.getCachedInstaller(info);
      return this.emit({
        status: cachedReady ? "READY_TO_INSTALL" : "AVAILABLE",
        info,
        downloadedFilePath: cachedReady,
        downloadedBytes: cachedReady ? info.sizeBytes : 0,
        totalBytes: info.sizeBytes,
        progress: cachedReady ? 1 : 0,
        errorMessage: null,
        lastCheckedAt: Date.now(),
      });
    } catch (err: any) {
      return this.emit({
        status: "ERROR",
        lastCheckedAt: Date.now(),
        errorMessage: err?.message || "Update check failed. Please try again.",
      });
    }
  }

  private getSafeFileName(raw: string): string {
    return String(raw || "Audra-Update.exe").replace(/[^a-zA-Z0-9._-]/g, "_");
  }

  private getCachedInstaller(info: DesktopUpdateInfo): string | null {
    const safeName = this.getSafeFileName(info.fileName);
    const full = path.join(this.updatesDir, safeName);
    if (!fs.existsSync(full)) return null;
    try {
      const size = fs.statSync(full).size;
      if (size < 10_000_000 || (info.sizeBytes > 0 && size !== info.sizeBytes)) {
        fs.unlinkSync(full);
        return null;
      }
      return full;
    } catch {
      return null;
    }
  }

  private async verifySha256IfAvailable(
    filePath: string,
    expectedFileName: string,
    sha256Url: string | null
  ): Promise<boolean> {
    if (!sha256Url || !isTrustedReleaseUrl(sha256Url)) return true;
    try {
      const res = await fetch(sha256Url, { headers: { "User-Agent": this.getUserAgent() } });
      if (!res.ok) return true;
      const lines = (await res.text())
        .split(/\r?\n/)
        .map((l) => l.trim())
        .filter(Boolean);
      const matchedLine =
        lines.find((l) => l.toLowerCase().includes(expectedFileName.toLowerCase())) ||
        lines.find((l) => /\.exe\b/i.test(l)) ||
        lines.find((l) => /^[0-9a-fA-F]{64}$/.test(l));
      const expectedHex = matchedLine?.split(/\s+/)[0];
      if (!expectedHex || !/^[0-9a-fA-F]{64}$/.test(expectedHex)) return true;

      const actualHex = await new Promise<string>((resolve, reject) => {
        const hash = crypto.createHash("sha256");
        const rs = fs.createReadStream(filePath);
        rs.on("data", (chunk) => hash.update(chunk));
        rs.on("end", () => resolve(hash.digest("hex")));
        rs.on("error", reject);
      });
      return actualHex.toLowerCase() === expectedHex.toLowerCase();
    } catch {
      return true;
    }
  }

  async downloadUpdate(): Promise<DesktopUpdateState> {
    const info = this.state.info;
    if (!info || !isTrustedReleaseUrl(info.downloadUrl)) {
      return this.emit({
        status: "ERROR",
        errorMessage: "No valid update available to download.",
      });
    }

    const safeName = this.getSafeFileName(info.fileName);
    const targetPath = path.join(this.updatesDir, safeName);
    const partPath = path.join(this.updatesDir, `${safeName}.part`);

    // Reuse cached installer if already valid
    const cached = this.getCachedInstaller(info);
    if (cached) {
      this.emit({ status: "VERIFYING", progress: 1, errorMessage: null });
      const ok = await this.verifySha256IfAvailable(cached, info.fileName, info.sha256Url);
      if (ok) {
        return this.emit({
          status: "READY_TO_INSTALL",
          downloadedFilePath: cached,
          downloadedBytes: info.sizeBytes,
          totalBytes: info.sizeBytes,
          progress: 1,
          errorMessage: null,
        });
      }
      try {
        fs.unlinkSync(cached);
      } catch {
        // ignore
      }
    }

    this.clearCachedUpdates(safeName);
    if (fs.existsSync(partPath)) {
      try {
        fs.unlinkSync(partPath);
      } catch {
        // ignore
      }
    }

    const abort = new AbortController();
    this.downloadAbort = abort;

    this.emit({
      status: "DOWNLOADING",
      downloadedBytes: 0,
      totalBytes: info.sizeBytes,
      progress: 0,
      downloadedFilePath: null,
      errorMessage: null,
    });

    let ws: fs.WriteStream | null = null;
    try {
      const res = await fetch(info.downloadUrl, {
        signal: abort.signal,
        headers: { "User-Agent": this.getUserAgent() },
        redirect: "follow",
      });
      if (!res.ok) {
        throw new Error(`Download failed (HTTP ${res.status})`);
      }
      if (res.url && !isTrustedReleaseUrl(res.url)) {
        throw new Error("Redirected to an untrusted download host");
      }
      if (!res.body) {
        throw new Error("Empty download response");
      }

      const contentLen = Number.parseInt(res.headers.get("content-length") || "0", 10);
      const totalBytes = contentLen > 0 ? contentLen : info.sizeBytes;
      let downloadedBytes = 0;
      let lastEmitMs = 0;

      ws = fs.createWriteStream(partPath);
      const reader = res.body.getReader();

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        if (abort.signal.aborted) throw new Error("CANCELED");
        if (value && value.byteLength > 0) {
          const ok = ws.write(Buffer.from(value));
          if (!ok) {
            await new Promise<void>((resolve) => ws!.once("drain", resolve));
          }
          downloadedBytes += value.byteLength;
          const now = Date.now();
          if (now - lastEmitMs >= 140 || (totalBytes > 0 && downloadedBytes >= totalBytes)) {
            lastEmitMs = now;
            const progress = totalBytes > 0 ? Math.min(1, downloadedBytes / totalBytes) : 0;
            this.emit({
              status: "DOWNLOADING",
              downloadedBytes,
              totalBytes,
              progress,
            });
          }
        }
      }

      await new Promise<void>((resolve, reject) => {
        ws!.on("error", reject);
        ws!.end(() => resolve());
      });
      ws = null;

      this.emit({
        status: "VERIFYING",
        downloadedBytes,
        totalBytes: totalBytes || downloadedBytes,
        progress: 1,
      });

      const hashOk = await this.verifySha256IfAvailable(partPath, info.fileName, info.sha256Url);
      if (!hashOk) {
        try {
          fs.unlinkSync(partPath);
        } catch {
          // ignore
        }
        throw new Error("Integrity verification failed — please try downloading again.");
      }

      if (fs.existsSync(targetPath)) {
        fs.unlinkSync(targetPath);
      }
      fs.renameSync(partPath, targetPath);

      this.downloadAbort = null;
      return this.emit({
        status: "READY_TO_INSTALL",
        downloadedFilePath: targetPath,
        downloadedBytes: totalBytes || downloadedBytes,
        totalBytes: totalBytes || downloadedBytes,
        progress: 1,
        errorMessage: null,
      });
    } catch (err: any) {
      if (ws) {
        try {
          ws.destroy();
        } catch {
          // ignore
        }
      }
      try {
        if (fs.existsSync(partPath)) fs.unlinkSync(partPath);
      } catch {
        // ignore
      }
      this.downloadAbort = null;

      if (abort.signal.aborted || err?.name === "AbortError" || err?.message === "CANCELED") {
        return this.emit({
          status: "AVAILABLE",
          downloadedBytes: 0,
          progress: 0,
          errorMessage: null,
        });
      }
      return this.emit({
        status: "ERROR",
        errorMessage: err?.message || "Update download failed. Please try again.",
      });
    }
  }

  cancelDownload(): DesktopUpdateState {
    if (this.downloadAbort) {
      this.downloadAbort.abort();
      this.downloadAbort = null;
    }
    return this.emit({
      status: this.state.info ? "AVAILABLE" : "IDLE",
      downloadedBytes: 0,
      progress: 0,
      errorMessage: null,
    });
  }

  async installDownloadedUpdate(): Promise<{ ok: boolean; error?: string }> {
    const filePath = this.state.downloadedFilePath;
    if (!filePath || !fs.existsSync(filePath)) {
      this.emit({
        status: "ERROR",
        errorMessage: "Update installer file is missing. Click Try again to re-download.",
      });
      return { ok: false, error: "Update installer file is missing." };
    }

    this.emit({ status: "INSTALLING", errorMessage: null });

    const openErr = await shell.openPath(filePath);
    if (openErr) {
      this.emit({
        status: "ERROR",
        errorMessage: `Could not launch installer (${openErr}). Try downloading from GitHub.`,
      });
      return { ok: false, error: openErr };
    }

    // Give the Windows installer a brief moment to spawn, then quit Audra cleanly so files aren't locked
    setTimeout(() => {
      app.quit();
    }, 550);
    return { ok: true };
  }

  async openReleasePage(): Promise<void> {
    const url =
      this.state.info?.releaseHtmlUrl || `https://github.com/${REPO_OWNER}/${REPO_NAME}/releases/latest`;
    if (isTrustedReleaseUrl(url)) {
      await shell.openExternal(url);
    }
  }
}
