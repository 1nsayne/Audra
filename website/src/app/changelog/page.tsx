import React from "react";
import type { Metadata } from "next";
import Link from "next/link";
import { ArrowLeft, ArrowUpRight, Download } from "lucide-react";
import { getLatestAudraRelease, getRecentAudraReleases } from "@/lib/releases";
import { AUDRA_LINKS, PATCH_NOTES } from "@/lib/audra-data";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";

export const revalidate = 300;

export const metadata: Metadata = {
  title: "Changelog",
  description:
    "Full release history, feature updates, UI improvements, and bugfixes for Audra — the native Android audiophile music player.",
};

export default async function ChangelogPage() {
  const [latestRelease, githubReleases] = await Promise.all([
    getLatestAudraRelease(),
    getRecentAudraReleases(10),
  ]);

  return (
    <div className="flex min-h-screen flex-col">
      <Navbar release={latestRelease} />

      <main className="flex-1 py-14 sm:py-20">
        <div className="mx-auto max-w-4xl px-5 sm:px-8">
          <Link
            href="/"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:text-[var(--text-primary)]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Audra
          </Link>

          <div className="mt-8 flex flex-col justify-between gap-6 border-b border-[var(--border-subtle)] pb-10 sm:flex-row sm:items-end">
            <div>
              <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
                Release History
              </p>
              <h1 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
                Changelog
              </h1>
              <p className="mt-2.5 text-sm text-[var(--text-secondary)] sm:text-base">
                Every signed Android release, audio refinement, and visual update.
              </p>
            </div>

            <div className="flex flex-wrap gap-2.5">
              <a
                href={latestRelease.apkUrl}
                target={latestRelease.isLive ? undefined : "_blank"}
                rel={latestRelease.isLive ? undefined : "noopener noreferrer"}
                className="inline-flex h-10 items-center gap-2 rounded-full bg-[var(--cta-bg)] px-4 text-xs font-semibold text-[var(--cta-text)] hover:bg-[var(--cta-hover)]"
              >
                <Download className="h-3.5 w-3.5" />
                Download {latestRelease.tagName}
              </a>
              <a
                href={AUDRA_LINKS.releasesAll}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex h-10 items-center gap-1.5 rounded-full border border-[var(--border-strong)] px-4 text-xs font-medium text-[var(--text-primary)] hover:bg-[var(--bg-elevated)]"
              >
                GitHub Releases
                <ArrowUpRight className="h-3.5 w-3.5 text-[var(--text-tertiary)]" />
              </a>
            </div>
          </div>

          {/* Live GitHub Release APKs (when live fetch returns releases) */}
          {githubReleases.length > 0 && (
            <section className="border-b border-[var(--border-subtle)] py-10">
              <div className="mb-4 flex items-center justify-between">
                <h2 className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
                  Direct APK Builds
                </h2>
                <span className="font-mono text-[11px] text-[var(--text-tertiary)]">
                  github.com/1nsayne/Audra
                </span>
              </div>
              <div className="divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)]">
                {githubReleases.slice(0, 6).map((rel, idx) => (
                  <a
                    key={rel.tagName}
                    href={rel.apkUrl}
                    className="flex items-center justify-between gap-4 py-3.5 text-sm transition-colors hover:text-[var(--text-primary)]"
                  >
                    <div className="flex items-center gap-3">
                      <span className="font-mono font-semibold text-[var(--text-primary)]">
                        {rel.tagName}
                      </span>
                      {idx === 0 && (
                        <span className="font-mono text-[11px] text-[var(--accent)]">
                          latest
                        </span>
                      )}
                      <span className="text-xs text-[var(--text-tertiary)]">
                        {rel.publishedDateFormatted}
                        {rel.apkSizeLabel ? ` · ${rel.apkSizeLabel}` : ""}
                      </span>
                    </div>
                    <span className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--text-secondary)]">
                      <Download className="h-3.5 w-3.5" />
                      APK
                    </span>
                  </a>
                ))}
              </div>
            </section>
          )}

          {/* Editorial Patch Timeline */}
          <div className="divide-y divide-[var(--border-subtle)]">
            {PATCH_NOTES.map((patch, index) => (
              <article
                key={patch.version}
                className="grid gap-5 py-10 md:grid-cols-[180px_1fr] md:gap-10"
              >
                <div>
                  <div className="flex items-center gap-2">
                    {index === 0 && (
                      <span className="h-1.5 w-1.5 rounded-full bg-[var(--accent)]" />
                    )}
                    <span className="font-mono text-sm font-bold text-[var(--text-primary)]">
                      v{patch.version}
                    </span>
                  </div>
                  <time className="mt-1 block text-xs text-[var(--text-tertiary)]">
                    {patch.date}
                  </time>
                </div>

                <div>
                  <h2 className="text-lg font-bold tracking-tight text-[var(--text-primary)]">
                    {patch.title}
                  </h2>
                  <p className="mt-2 text-sm leading-relaxed text-[var(--text-secondary)]">
                    {patch.highlight}
                  </p>

                  <ul className="mt-5 space-y-3.5 border-t border-[var(--border-subtle)] pt-5">
                    {patch.items.map((item) => (
                      <li key={item.label} className="text-sm">
                        <div className="flex items-baseline gap-2.5">
                          <span className="font-mono text-[10px] uppercase tracking-wider text-[var(--text-tertiary)]">
                            {item.tag}
                          </span>
                          <span className="font-semibold text-[var(--text-primary)]">
                            {item.label}
                          </span>
                        </div>
                        <p className="mt-1 text-xs leading-relaxed text-[var(--text-secondary)]">
                          {item.detail}
                        </p>
                      </li>
                    ))}
                  </ul>
                </div>
              </article>
            ))}
          </div>

          <div className="border-t border-[var(--border-subtle)] pt-8">
            <a
              href={AUDRA_LINKS.patchNotes}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:text-[var(--text-primary)]"
            >
              View full PATCH_NOTES.md on GitHub
              <ArrowUpRight className="h-3.5 w-3.5" />
            </a>
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
}
