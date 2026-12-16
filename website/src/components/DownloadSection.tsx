"use client";

import React, { useState } from "react";
import { ArrowUpRight, Check, Copy, Download } from "lucide-react";
import { AUDRA_LINKS, AUDRA_META } from "@/lib/audra-data";
import type { AudraReleaseInfo } from "@/lib/releases";

interface DownloadSectionProps {
  release: AudraReleaseInfo;
}

export function DownloadSection({ release }: DownloadSectionProps) {
  const [copiedSha, setCopiedSha] = useState(false);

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

  return (
    <section
      id="download"
      className="scroll-mt-16 border-b border-[var(--border-subtle)] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="grid gap-14 lg:grid-cols-[1.08fr_0.92fr] lg:gap-16">
          {/* Left: Direct APK Download */}
          <div>
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Download for Android
            </p>
            <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Get Audra {release.tagName}
            </h2>
            <p className="mt-4 max-w-lg text-base leading-relaxed text-[var(--text-secondary)]">
              Official permanently signed release APK for {AUDRA_META.minAndroid}. Once installed,
              future versions update cleanly in-place through{" "}
              <span className="text-[var(--text-primary)]">
                Settings → About → Check for Updates
              </span>{" "}
              without erasing your library or downloads.
            </p>

            {/* Action Buttons */}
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

            {/* Clean Release Spec Table */}
            <dl className="mt-10 divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)] text-xs">
              <div className="flex items-center justify-between py-3">
                <dt className="text-[var(--text-tertiary)]">Version</dt>
                <dd className="font-mono text-[var(--text-primary)]">
                  {release.tagName} · {release.publishedDateFormatted}
                  {release.apkSizeLabel ? ` · ${release.apkSizeLabel}` : ""}
                </dd>
              </div>

              <div className="flex items-center justify-between py-3">
                <dt className="text-[var(--text-tertiary)]">Requirements</dt>
                <dd className="font-mono text-[var(--text-primary)]">
                  {AUDRA_META.minAndroid}
                </dd>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 py-3">
                <dt className="text-[var(--text-tertiary)]">Integrity (SHA-256)</dt>
                <dd className="flex items-center gap-2">
                  {release.sha256Hash ? (
                    <>
                      <code className="max-w-[210px] truncate font-mono text-[11px] text-[var(--text-primary)] sm:max-w-[280px]">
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

              <div className="flex flex-wrap items-center justify-between gap-2 py-3">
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

          {/* Right: Minimal 3-Step Installation Guide */}
          <div className="lg:pt-8">
            <h3 className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              How to install
            </h3>

            <ol className="mt-5 divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)]">
              {[
                {
                  num: "01",
                  title: "Download the signed APK",
                  body: "Tap Download on your Android phone to fetch the latest signed Audra APK directly from GitHub Releases.",
                },
                {
                  num: "02",
                  title: "Open the file & allow install",
                  body: "Open the downloaded APK from your notifications or Files app. If prompted, allow your browser to install apps from unknown sources.",
                },
                {
                  num: "03",
                  title: "Keep updating in-place",
                  body: "Every official release shares a permanent signing certificate (V1/V2/V3), so future updates install right inside Settings → About without uninstalling.",
                },
              ].map((step) => (
                <li key={step.num} className="flex gap-5 py-6">
                  <span className="font-mono text-xs text-[var(--text-tertiary)]">
                    {step.num}
                  </span>
                  <div>
                    <div className="text-sm font-bold text-[var(--text-primary)]">
                      {step.title}
                    </div>
                    <p className="mt-1.5 text-sm leading-relaxed text-[var(--text-secondary)]">
                      {step.body}
                    </p>
                  </div>
                </li>
              ))}
            </ol>
          </div>
        </div>
      </div>
    </section>
  );
}
