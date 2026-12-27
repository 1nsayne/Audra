"use client";

import React, { useState } from "react";
import { ArrowUpRight, Check, Copy, Download, Monitor } from "lucide-react";
import { AUDRA_LINKS, AUDRA_META } from "@/lib/audra-data";
import type { AudraReleaseInfo } from "@/lib/releases";

interface DownloadSectionProps {
  release: AudraReleaseInfo;
}

interface BrandGuide {
  id: string;
  label: string;
  path: string;
  note: string;
}

const BRAND_GUIDES: BrandGuide[] = [
  {
    id: "stock",
    label: "Android / Pixel",
    path: "Settings → Apps → Special app access → Install unknown apps → Chrome (or Files) → Allow from this source",
    note: "You can switch this permission back off immediately after Audra finishes installing.",
  },
  {
    id: "samsung",
    label: "Samsung One UI",
    path: "Settings → Apps → ⋮ (top right) → Special access → Install unknown apps → Chrome or My Files → On",
    note: "If Samsung Auto Blocker blocks sideloading, temporarily toggle Settings → Security and privacy → Auto Blocker off while installing.",
  },
  {
    id: "xiaomi",
    label: "Xiaomi HyperOS / MIUI",
    path: "Settings → Privacy protection → Special permissions → Install unknown apps → Chrome or File Manager → Allow",
    note: "HyperOS/MIUI shows a 10-second security confirmation timer before enabling unknown app installs — wait for OK to activate.",
  },
  {
    id: "oppo",
    label: "OnePlus / OPPO / Realme",
    path: "Settings → Security & privacy → More security & privacy → Install unknown apps → Chrome or My Files → Allow",
    note: "ColorOS / OxygenOS may run a quick built-in security scan before showing the Install button.",
  },
];

function TapChip({ children }: { children: React.ReactNode }) {
  return (
    <span className="inline-block rounded border border-[var(--border-subtle)] bg-[var(--bg-elevated)] px-1.5 py-0.5 font-mono text-[11px] font-medium text-[var(--text-primary)]">
      {children}
    </span>
  );
}

export function DownloadSection({ release }: DownloadSectionProps) {
  const [copiedSha, setCopiedSha] = useState(false);
  const [brandId, setBrandId] = useState<string>(BRAND_GUIDES[0].id);

  const activeBrand =
    BRAND_GUIDES.find((b) => b.id === brandId) ?? BRAND_GUIDES[0];

  const handleCopySha = async () => {
    if (!release.sha256Hash) return;
    try {
      await navigator.clipboard.writeText(release.sha256Hash);
      setCopiedSha(true);
      setTimeout(() => setCopiedSha(false), 2000);
    } catch {
      // Ignore clipboard permission errors
    }
  };

  const installSteps = [
    {
      num: "01",
      title: "Download the APK on your Android phone",
      cue: `Browser → ${release.apkName}`,
      content: (
        <>
          Tap <TapChip>Download {release.apkName}</TapChip> above on any device running{" "}
          <span className="text-[var(--text-primary)]">{AUDRA_META.minAndroid}</span>. If Chrome
          shows <span className="italic">&ldquo;File might be harmful&rdquo;</span>, tap{" "}
          <TapChip>Download anyway</TapChip> — Android displays this standard notice for every APK
          downloaded outside the Play Store.
        </>
      ),
    },
    {
      num: "02",
      title: "Open the downloaded file",
      cue: "Notifications or Files → Downloads",
      content: (
        <>
          Once the download finishes, tap <TapChip>Open</TapChip> directly on the browser banner —
          or open your phone&apos;s <TapChip>Files</TapChip> / <TapChip>My Files</TapChip> app, go
          to <TapChip>Downloads</TapChip>, and tap <TapChip>{release.apkName}</TapChip>.
        </>
      ),
    },
    {
      num: "03",
      title: "Allow installing from this source",
      cue: "One-time Android permission",
      content: (
        <>
          If Android prompts that your browser or Files app isn&apos;t allowed to install unknown
          apps yet, tap <TapChip>Settings</TapChip>, turn on{" "}
          <TapChip>Allow from this source</TapChip>, then press <TapChip>Back</TapChip> to return
          to the installer.
        </>
      ),
    },
    {
      num: "04",
      title: "Confirm installation",
      cue: "Package Installer / Play Protect",
      content: (
        <>
          Tap <TapChip>Install</TapChip>. If Google Play Protect shows{" "}
          <span className="italic">&ldquo;Unrecognized app&rdquo;</span>, tap{" "}
          <TapChip>More details</TapChip> → <TapChip>Install anyway</TapChip>. Every official build
          is compiled publicly on GitHub Actions with a verifiable SHA-256 hash.
        </>
      ),
    },
    {
      num: "05",
      title: "Grant Music & audio access on first launch",
      cue: "Local Hi-Res & offline downloads",
      content: (
        <>
          Open <span className="text-[var(--text-primary)]">Audra</span> and allow{" "}
          <TapChip>Music &amp; audio</TapChip> (plus <TapChip>Notifications</TapChip> for
          lockscreen controls) so Audra can scan your local FLAC/WAV/MP3 library and save offline
          tracks into <TapChip>Music/Audra</TapChip>.
        </>
      ),
    },
    {
      num: "06",
      title: "Update seamlessly in-app from now on",
      cue: "Settings → About → Check for Updates",
      content: (
        <>
          You only need to install via browser once. Every official release uses a permanent
          V1/V2/V3 signing certificate, so future updates download and install in-place via{" "}
          <TapChip>Settings</TapChip> → <TapChip>About</TapChip> →{" "}
          <TapChip>Check for Updates</TapChip> without losing playlists, history, or downloads.
        </>
      ),
    },
  ];

  return (
    <section
      id="download"
      className="scroll-mt-16 border-b border-[var(--border-subtle)] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        {/* Top Split: Download CTA + Release Integrity Specs */}
        <div className="grid items-start gap-12 lg:grid-cols-[1.08fr_0.92fr] lg:gap-16">
          <div>
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Download for Android &amp; Windows
            </p>
            <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Get Audra {release.tagName}
            </h2>
            <p className="mt-4 max-w-lg text-base leading-relaxed text-[var(--text-secondary)]">
              Official permanently signed release APK for {AUDRA_META.minAndroid} plus native
              Audra Desktop for {AUDRA_META.minWindows} with seamless Audra Connect Phone ↔ PC
              sync. Free, ad-free, and open source.
            </p>

            {/* Primary & Secondary Actions */}
            <div className="mt-8 flex flex-wrap items-center gap-3">
              <a
                href={release.apkUrl}
                target={release.isLive ? undefined : "_blank"}
                rel={release.isLive ? undefined : "noopener noreferrer"}
                className="inline-flex h-11 items-center gap-2.5 rounded-full bg-[var(--cta-bg)] px-6 text-sm font-semibold text-[var(--cta-text)] transition-colors hover:bg-[var(--cta-hover)]"
              >
                <Download className="h-4 w-4" />
                <span>Download {release.apkName}</span>
              </a>

              {release.winSetupUrl && (
                <a
                  href={release.winSetupUrl}
                  className="inline-flex h-11 items-center gap-2 rounded-full border border-[var(--border-strong)] bg-[var(--bg-elevated)] px-5 text-sm font-semibold text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-subtle)]"
                >
                  <Monitor className="h-4 w-4 text-[var(--accent)]" />
                  <span>
                    Windows Setup (.exe)
                    {release.winSetupSizeLabel ? ` · ${release.winSetupSizeLabel}` : ""}
                  </span>
                </a>
              )}

              <a
                href={release.htmlUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex h-11 items-center gap-1.5 rounded-full border border-[var(--border-strong)] px-5 text-sm font-medium text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-elevated)]"
              >
                <span>GitHub Release</span>
                <ArrowUpRight className="h-3.5 w-3.5 text-[var(--text-tertiary)]" />
              </a>
            </div>

            {release.winPortableUrl && (
              <p className="mt-3 text-xs text-[var(--text-tertiary)]">
                Prefer no installation on PC?{" "}
                <a
                  href={release.winPortableUrl}
                  className="font-mono text-[var(--text-secondary)] underline decoration-[var(--border-strong)] underline-offset-4 hover:text-[var(--text-primary)]"
                >
                  Download {release.winPortableName || "Windows Portable (.exe)"}
                  {release.winPortableSizeLabel ? ` (${release.winPortableSizeLabel})` : ""}
                </a>
              </p>
            )}
          </div>

          {/* Release Metadata & Verification Table */}
          <div className="lg:pt-7">
            <dl className="divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)] text-xs">
              <div className="flex items-center justify-between gap-4 py-3.5">
                <dt className="text-[var(--text-tertiary)]">Version</dt>
                <dd className="text-right font-mono text-[var(--text-primary)]">
                  {release.tagName} · {release.publishedDateFormatted}
                  {release.apkSizeLabel ? ` · ${release.apkSizeLabel}` : ""}
                </dd>
              </div>

              <div className="flex items-center justify-between gap-4 py-3.5">
                <dt className="text-[var(--text-tertiary)]">Platforms</dt>
                <dd className="text-right font-mono text-[var(--text-primary)]">
                  {AUDRA_META.minAndroid} · {AUDRA_META.minWindows}
                </dd>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 py-3.5">
                <dt className="text-[var(--text-tertiary)]">Integrity (SHA-256)</dt>
                <dd className="flex items-center gap-2">
                  {release.sha256Hash ? (
                    <>
                      <code className="max-w-[200px] truncate font-mono text-[11px] text-[var(--text-primary)] sm:max-w-[260px]">
                        {release.sha256Hash}
                      </code>
                      <button
                        type="button"
                        onClick={handleCopySha}
                        className="inline-flex items-center gap-1 text-[11px] font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                      >
                        {copiedSha ? (
                          <>
                            <Check className="h-3 w-3 text-[var(--accent)]" />
                            Copied
                          </>
                        ) : (
                          <>
                            <Copy className="h-3 w-3" />
                            Copy
                          </>
                        )}
                      </button>
                    </>
                  ) : (
                    <a
                      href={release.sha256Url || AUDRA_LINKS.releasesLatest}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="font-mono text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4 hover:decoration-[var(--text-primary)]"
                    >
                      Verify via .sha256 on GitHub
                    </a>
                  )}
                </dd>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 py-3.5">
                <dt className="text-[var(--text-tertiary)]">GitHub Packages</dt>
                <dd>
                  <a
                    href={AUDRA_LINKS.packages}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="font-mono text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4 hover:decoration-[var(--text-primary)]"
                  >
                    {AUDRA_META.mavenCoordinates}
                  </a>
                </dd>
              </div>
            </dl>
          </div>
        </div>

        {/* Step-by-Step Android Installation Walkthrough */}
        <div
          id="install"
          className="mt-16 scroll-mt-20 border-t border-[var(--border-subtle)] pt-14 sm:mt-20 sm:pt-16"
        >
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
            <div className="max-w-xl">
              <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
                Step-by-Step Guide
              </p>
              <h3 className="mt-2.5 text-2xl font-extrabold tracking-[-0.025em] text-[var(--text-primary)] sm:text-3xl">
                How to install Audra on Android.
              </h3>
            </div>
            <p className="text-xs text-[var(--text-tertiary)]">
              No root or Play Store required · Takes ~60 seconds
            </p>
          </div>

          {/* 6-Step Editorial Grid (Hairline-separated, calm monochrome) */}
          <ol className="mt-10 grid gap-x-12 gap-y-0 border-t border-[var(--border-subtle)] md:grid-cols-2">
            {installSteps.map((step) => (
              <li
                key={step.num}
                className="flex gap-5 border-b border-[var(--border-subtle)] py-7"
              >
                <span className="mt-0.5 font-mono text-xs text-[var(--text-tertiary)]">
                  {step.num}
                </span>
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1">
                    <h4 className="text-[15px] font-bold tracking-tight text-[var(--text-primary)]">
                      {step.title}
                    </h4>
                  </div>
                  <p className="mt-1 font-mono text-[11px] text-[var(--text-tertiary)]">
                    {step.cue}
                  </p>
                  <p className="mt-2.5 text-sm leading-[1.7] text-[var(--text-secondary)]">
                    {step.content}
                  </p>
                </div>
              </li>
            ))}
          </ol>

          {/* Device-Specific Settings Path Helper */}
          <div className="mt-10">
            <div className="flex flex-col justify-between gap-4 md:flex-row md:items-end">
              <div>
                <div className="font-mono text-[11px] uppercase tracking-[0.12em] text-[var(--text-tertiary)]">
                  Where to find &ldquo;Install unknown apps&rdquo; by phone brand
                </div>
              </div>

              <div
                className="flex flex-wrap gap-x-5 gap-y-2 border-b border-[var(--border-subtle)]"
                role="tablist"
                aria-label="Android device brand settings paths"
              >
                {BRAND_GUIDES.map((brand) => {
                  const active = brand.id === brandId;
                  return (
                    <button
                      key={brand.id}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      onClick={() => setBrandId(brand.id)}
                      className={`relative pb-2 text-xs font-medium transition-colors ${
                        active
                          ? "text-[var(--text-primary)]"
                          : "text-[var(--text-tertiary)] hover:text-[var(--text-secondary)]"
                      }`}
                    >
                      {brand.label}
                      {active && (
                        <span className="absolute inset-x-0 bottom-[-1px] h-[1.5px] bg-[var(--text-primary)]" />
                      )}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="mt-5 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] px-5 py-4">
              <p className="font-mono text-xs leading-relaxed text-[var(--text-primary)]">
                {activeBrand.path}
              </p>
              <p className="mt-2 text-xs leading-relaxed text-[var(--text-secondary)]">
                {activeBrand.note}
              </p>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
