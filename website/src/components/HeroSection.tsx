"use client";

import React, { useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { ArrowUpRight, Download, Monitor } from "lucide-react";
import { AUDRA_LINKS, HERO_SHOWCASE_SCREENS } from "@/lib/audra-data";
import type { AudraReleaseInfo } from "@/lib/releases";
import { PhoneFrame } from "./PhoneFrame";

interface HeroSectionProps {
  release: AudraReleaseInfo;
}

export function HeroSection({ release }: HeroSectionProps) {
  const [activeIndex, setActiveIndex] = useState(0);
  const currentScreen = HERO_SHOWCASE_SCREENS[activeIndex];

  return (
    <section className="relative border-b border-[var(--border-subtle)] pb-20 pt-14 sm:pb-24 sm:pt-20 lg:pb-28 lg:pt-24">
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="grid items-center gap-14 lg:grid-cols-[1.12fr_0.88fr] lg:gap-12">
          {/* Editorial Copy */}
          <div className="flex flex-col items-start">
            <Link
              href="/changelog"
              className="group inline-flex items-center gap-2 font-mono text-xs text-[var(--text-secondary)] transition-colors hover:text-[var(--text-primary)]"
            >
              <span className="h-1.5 w-1.5 rounded-full bg-[var(--accent)]" />
              <span>{release.tagName}</span>
              <span className="text-[var(--text-tertiary)]">/</span>
              <span>Android 8.0+</span>
              {release.apkSizeLabel && (
                <>
                  <span className="text-[var(--text-tertiary)]">/</span>
                  <span>{release.apkSizeLabel}</span>
                </>
              )}
              <ArrowUpRight className="h-3.5 w-3.5 text-[var(--text-tertiary)] transition-transform group-hover:-translate-y-0.5 group-hover:translate-x-0.5 group-hover:text-[var(--text-primary)]" />
            </Link>

            <h1 className="mt-6 text-[40px] font-extrabold leading-[1.03] tracking-[-0.04em] text-[var(--text-primary)] sm:text-[54px] lg:text-[64px]">
              Audiophile sound,
              <br />
              built for Android.
            </h1>

            <p className="mt-6 max-w-lg text-[16px] leading-[1.65] text-[var(--text-secondary)] sm:text-[17px]">
              Audra is a free, open-source Android music player combining local Hi-Res{" "}
              <span className="text-[var(--text-primary)]">FLAC, WAV &amp; LHDCv5</span> playback
              with instant YouTube Music streaming, EBU R128 loudness normalization, Clear CD &amp;
              Vinyl visualizers, resilient offline downloads, a 10-band DSP equalizer, and synced
              lyrics.
            </p>

            {/* Focused Primary & Secondary Actions */}
            <div className="mt-9 flex flex-wrap items-center gap-3">
              <a
                href={release.apkUrl}
                target={release.isLive ? undefined : "_blank"}
                rel={release.isLive ? undefined : "noopener noreferrer"}
                className="inline-flex h-11 items-center gap-2.5 rounded-full bg-[var(--cta-bg)] px-6 text-sm font-semibold text-[var(--cta-text)] transition-colors hover:bg-[var(--cta-hover)]"
              >
                <Download className="h-4 w-4" />
                <span>Android APK</span>
                <span className="font-mono text-xs opacity-65">{release.tagName}</span>
              </a>

              {release.winSetupUrl && (
                <a
                  href={release.winSetupUrl}
                  className="inline-flex h-11 items-center gap-2 rounded-full border border-[var(--border-strong)] bg-[var(--bg-elevated)] px-5 text-sm font-semibold text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-subtle)]"
                >
                  <Monitor className="h-4 w-4 text-[var(--accent)]" />
                  <span>Windows (.exe)</span>
                </a>
              )}

              <a
                href={AUDRA_LINKS.repo}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex h-11 items-center gap-1.5 rounded-full border border-[var(--border-strong)] px-5 text-sm font-medium text-[var(--text-primary)] transition-colors hover:bg-[var(--bg-elevated)]"
              >
                <span>GitHub</span>
                <ArrowUpRight className="h-3.5 w-3.5 text-[var(--text-tertiary)]" />
              </a>
            </div>

            <Link
              href="/#install"
              className="mt-4 inline-flex items-center gap-1 text-xs text-[var(--text-tertiary)] transition-colors hover:text-[var(--text-primary)]"
            >
              First time installing an APK?{" "}
              <span className="underline decoration-[var(--border-strong)] underline-offset-4">
                Read the step-by-step Android guide
              </span>
            </Link>

            {/* Quiet Technical Spec Strip (Hairline-only, no boxes) */}
            <dl className="mt-12 grid w-full max-w-lg grid-cols-2 gap-x-8 gap-y-5 border-t border-[var(--border-subtle)] pt-6 sm:grid-cols-4">
              {[
                { term: "Loudness", value: "EBU R128" },
                { term: "Audio", value: "LHDCv5 + DSP" },
                { term: "Offline", value: "5-slot + .lrc" },
                { term: "Updates", value: "In-place APK" },
              ].map((spec) => (
                <div key={spec.term}>
                  <dt className="text-[11px] font-medium uppercase tracking-[0.08em] text-[var(--text-tertiary)]">
                    {spec.term}
                  </dt>
                  <dd className="mt-1 font-mono text-[13px] font-medium text-[var(--text-primary)]">
                    {spec.value}
                  </dd>
                </div>
              ))}
            </dl>
          </div>

          {/* Unobstructed Product Showcase */}
          <div className="flex flex-col items-center">
            <div className="relative flex justify-center">
              {/* Subtle, natural backdrop separation behind hardware */}
              <div
                className="pointer-events-none absolute inset-x-4 top-10 bottom-10 -z-10 rounded-full opacity-55 blur-[72px] transition-colors duration-700"
                style={{ background: currentScreen.glow }}
              />

              <PhoneFrame size="lg" className="w-[266px] sm:w-[288px]">
                {HERO_SHOWCASE_SCREENS.map((screen, index) => (
                  <div
                    key={screen.id}
                    className={`absolute inset-0 transition-opacity duration-300 ${
                      index === activeIndex
                        ? "opacity-100"
                        : "pointer-events-none opacity-0"
                    }`}
                  >
                    <Image
                      src={screen.src}
                      alt={`Audra ${screen.label}`}
                      fill
                      sizes="(max-width: 640px) 266px, 288px"
                      className="object-cover"
                      priority={index === 0}
                    />
                  </div>
                ))}
              </PhoneFrame>
            </div>

            {/* Clean Hairline Tab Selector */}
            <div
              className="mt-7 flex flex-wrap items-center justify-center gap-x-5 gap-y-2 border-b border-[var(--border-subtle)]"
              role="tablist"
              aria-label="Preview Audra screens"
            >
              {HERO_SHOWCASE_SCREENS.map((screen, index) => {
                const active = index === activeIndex;
                return (
                  <button
                    key={screen.id}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    onClick={() => setActiveIndex(index)}
                    className={`relative pb-2.5 text-xs font-medium transition-colors ${
                      active
                        ? "text-[var(--text-primary)]"
                        : "text-[var(--text-tertiary)] hover:text-[var(--text-secondary)]"
                    }`}
                  >
                    {screen.label}
                    {active && (
                      <span className="absolute inset-x-0 bottom-[-1px] h-[1.5px] bg-[var(--text-primary)]" />
                    )}
                  </button>
                );
              })}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
