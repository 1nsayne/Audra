import { AUDRA_LINKS, AUDRA_META } from "./audra-data";

export interface AudraReleaseInfo {
  tagName: string;
  version: string;
  name: string;
  publishedAt: string;
  publishedDateFormatted: string;
  htmlUrl: string;
  apkUrl: string;
  apkName: string;
  apkSizeBytes: number | null;
  apkSizeLabel: string | null;
  winSetupUrl: string | null;
  winSetupName: string | null;
  winSetupSizeLabel: string | null;
  winPortableUrl: string | null;
  winPortableName: string | null;
  winPortableSizeLabel: string | null;
  downloadCount: number | null;
  sha256Url: string | null;
  sha256Hash: string | null;
  body: string | null;
  isLive: boolean;
}

interface GitHubAsset {
  name: string;
  browser_download_url: string;
  size: number;
  download_count: number;
}

interface GitHubReleasePayload {
  tag_name: string;
  name: string | null;
  published_at: string;
  html_url: string;
  body: string | null;
  prerelease: boolean;
  draft: boolean;
  assets: GitHubAsset[];
}

function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return "";
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(1)} MB`;
}

function formatDate(iso: string): string {
  try {
    return new Intl.DateTimeFormat("en-US", {
      month: "long",
      day: "numeric",
      year: "numeric",
    }).format(new Date(iso));
  } catch {
    return AUDRA_META.fallbackDate;
  }
}

function extractSha256(body: string | null): string | null {
  if (!body) return null;
  const match = body.match(/\b([a-fA-F0-9]{64})\b/);
  return match ? match[1].toLowerCase() : null;
}

function mapGitHubRelease(payload: GitHubReleasePayload): AudraReleaseInfo {
  const apkAsset =
    payload.assets?.find((a) => a.name.toLowerCase().endsWith(".apk")) ?? null;
  const shaAsset =
    payload.assets?.find((a) => a.name.toLowerCase().endsWith(".apk.sha256")) ??
    payload.assets?.find((a) => a.name.toLowerCase().endsWith(".sha256")) ??
    null;
  const winSetupAsset =
    payload.assets?.find(
      (a) =>
        a.name.toLowerCase().endsWith(".exe") &&
        (a.name.toLowerCase().includes("setup") || a.name.toLowerCase().includes("nsis"))
    ) ??
    payload.assets?.find((a) => a.name.toLowerCase().endsWith(".exe")) ??
    null;
  const winPortableAsset =
    payload.assets?.find(
      (a) => a.name.toLowerCase().endsWith(".exe") && a.name.toLowerCase().includes("portable")
    ) ?? null;

  const cleanVersion = payload.tag_name.replace(/^v/i, "");

  return {
    tagName: payload.tag_name,
    version: cleanVersion,
    name: payload.name || `Audra ${payload.tag_name}`,
    publishedAt: payload.published_at,
    publishedDateFormatted: formatDate(payload.published_at),
    htmlUrl: payload.html_url || AUDRA_LINKS.releasesLatest,
    apkUrl: apkAsset?.browser_download_url || payload.html_url || AUDRA_LINKS.releasesLatest,
    apkName: apkAsset?.name || `Audra-${payload.tag_name}.apk`,
    apkSizeBytes: apkAsset?.size ?? null,
    apkSizeLabel: apkAsset?.size ? formatBytes(apkAsset.size) : null,
    winSetupUrl: winSetupAsset?.browser_download_url ?? null,
    winSetupName: winSetupAsset?.name ?? null,
    winSetupSizeLabel: winSetupAsset?.size ? formatBytes(winSetupAsset.size) : null,
    winPortableUrl: winPortableAsset?.browser_download_url ?? null,
    winPortableName: winPortableAsset?.name ?? null,
    winPortableSizeLabel: winPortableAsset?.size ? formatBytes(winPortableAsset.size) : null,
    downloadCount: apkAsset?.download_count ?? null,
    sha256Url: shaAsset?.browser_download_url ?? null,
    sha256Hash: extractSha256(payload.body),
    body: payload.body ?? null,
    isLive: true,
  };
}

export const FALLBACK_RELEASE: AudraReleaseInfo = {
  tagName: AUDRA_META.fallbackTag,
  version: AUDRA_META.fallbackVersion,
  name: `Audra ${AUDRA_META.fallbackTag}`,
  publishedAt: AUDRA_META.fallbackPublishedAt,
  publishedDateFormatted: AUDRA_META.fallbackDate,
  htmlUrl: `https://github.com/1nsayne/Audra/releases/tag/${AUDRA_META.fallbackTag}`,
  apkUrl: AUDRA_META.fallbackApkUrl,
  apkName: `Audra-${AUDRA_META.fallbackTag}.apk`,
  apkSizeBytes: AUDRA_META.fallbackApkSizeBytes,
  apkSizeLabel: AUDRA_META.fallbackApkSizeLabel,
  winSetupUrl: AUDRA_META.fallbackWinSetupUrl,
  winSetupName: AUDRA_META.fallbackWinSetupName,
  winSetupSizeLabel: null,
  winPortableUrl: AUDRA_META.fallbackWinPortableUrl,
  winPortableName: AUDRA_META.fallbackWinPortableName,
  winPortableSizeLabel: null,
  downloadCount: null,
  sha256Url: AUDRA_META.fallbackSha256Url,
  sha256Hash: AUDRA_META.fallbackSha256Hash || null,
  body: null,
  isLive: true,
};

function githubHeaders(): HeadersInit {
  const headers: Record<string, string> = {
    Accept: "application/vnd.github+json",
    "User-Agent": "audra-website",
  };
  if (process.env.GITHUB_TOKEN) {
    headers.Authorization = `Bearer ${process.env.GITHUB_TOKEN}`;
  }
  return headers;
}

export async function getLatestAudraRelease(): Promise<AudraReleaseInfo> {
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3500);

    const response = await fetch(
      "https://api.github.com/repos/1nsayne/Audra/releases/latest",
      {
        headers: githubHeaders(),
        next: { revalidate: 300 },
        signal: controller.signal,
      }
    );
    clearTimeout(timer);

    if (!response.ok) {
      return FALLBACK_RELEASE;
    }

    const payload = (await response.json()) as GitHubReleasePayload;
    if (!payload || !payload.tag_name) {
      return FALLBACK_RELEASE;
    }

    return mapGitHubRelease(payload);
  } catch {
    return FALLBACK_RELEASE;
  }
}

export async function getRecentAudraReleases(
  limit = 8
): Promise<AudraReleaseInfo[]> {
  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 3500);

    const response = await fetch(
      `https://api.github.com/repos/1nsayne/Audra/releases?per_page=${limit}`,
      {
        headers: githubHeaders(),
        next: { revalidate: 300 },
        signal: controller.signal,
      }
    );
    clearTimeout(timer);

    if (!response.ok) {
      return [];
    }

    const payloads = (await response.json()) as GitHubReleasePayload[];
    if (!Array.isArray(payloads)) {
      return [];
    }

    return payloads
      .filter((r) => !r.draft)
      .map(mapGitHubRelease);
  } catch {
    return [];
  }
}
