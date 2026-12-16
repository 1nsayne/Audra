"use client";

import React, { useState } from "react";
import Image from "next/image";
import {
  useAudraTheme,
  type AudraFontMode,
  type AudraThemeMode,
} from "./ThemeProvider";
import { PhoneFrame } from "./PhoneFrame";

interface ShowcaseMode {
  id: string;
  index: string;
  title: string;
  summary: string;
  detail: string;
  src: string;
}

const SHOWCASE_MODES: ShowcaseMode[] = [
  {
    id: "cd",
    index: "01",
    title: "Clear CD / SACD Disc",
    summary: "Translucent optical disc emerging from the album sleeve with a moving gold tonearm.",
    detail: "Live current lyric sits directly above the title with dynamic album backdrop tinting.",
    src: "/screenshots/now_playing_cd.jpg",
  },
  {
    id: "reactive",
    index: "02",
    title: "Real-Time Audio-Reactive",
    summary: "64 symmetrical frequency bars driven by a bit-transparent 512-point FFT engine.",
    detail: "Reads directly from ExoPlayer's decoded audio stream — works on speakers, Bluetooth, and USB DACs with zero microphone permission.",
    src: "/screenshots/now_playing_visualizer.jpg",
  },
  {
    id: "vinyl",
    index: "03",
    title: "Vinyl Turntable Deck",
    summary: "Spinning grooved record with center artwork label and progress-tracking metallic tonearm.",
    detail: "Switch deck hardware between Studio Silver, Stealth Black, Walnut Wood, and Obsidian Gold — plus Retro Cassette, Classic Card, and Full-Bleed styles.",
    src: "/screenshots/now_playing_vinyl.png",
  },
  {
    id: "lyrics",
    index: "04",
    title: "Synced LRCLIB Lyrics",
    summary: "Line-by-line synchronized lyrics cached right alongside your offline downloads.",
    detail: "Tap the live inline lyric in Now Playing to jump into full lyrics, and return straight back to the player with a single back swipe.",
    src: "/screenshots/lyrics.jpg",
  },
  {
    id: "appearance",
    index: "05",
    title: "Appearance Studio",
    summary: "Full System, Light, Dark, and AMOLED parity with bundled fonts and seek bar styles.",
    detail: "Live interactive preview inside Settings → Appearance for themes, typography, Keep Screen On, MiniPlayer styles, and Hi-Fi badges.",
    src: "/screenshots/appearance_studio.jpg",
  },
];

const THEME_MODES: { id: AudraThemeMode; label: string }[] = [
  { id: "dark", label: "Dark" },
  { id: "amoled", label: "AMOLED" },
  { id: "light", label: "Light" },
];

const FONT_MODES: { id: AudraFontMode; label: string }[] = [
  { id: "jakarta", label: "Plus Jakarta Sans" },
  { id: "inter", label: "Inter" },
  { id: "dmsans", label: "DM Sans" },
];

export function VisualizerStudio() {
  const { theme, setTheme, font, setFont } = useAudraTheme();
  const [activeId, setActiveId] = useState<string>(SHOWCASE_MODES[0].id);

  return (
    <section
      id="player"
      className="scroll-mt-16 border-b border-[var(--border-subtle)] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        {/* Section Header */}
        <div className="max-w-2xl">
          <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
            Now Playing &amp; Appearance
          </p>
          <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
            Six player styles. Full theme parity.
          </h2>
          <p className="mt-3 text-base leading-relaxed text-[var(--text-secondary)]">
            Every screen below is captured directly from Audra on Android. Select a view to inspect
            how Now Playing, synced lyrics, and Appearance Studio behave.
          </p>
        </div>

        {/* Editorial Split: Index List + Full Uncropped Phone */}
        <div className="mt-14 grid items-start gap-12 lg:grid-cols-[1.05fr_0.95fr] lg:gap-16">
          <div>
            <div className="divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)]">
              {SHOWCASE_MODES.map((mode) => {
                const active = mode.id === activeId;
                return (
                  <button
                    key={mode.id}
                    type="button"
                    onClick={() => setActiveId(mode.id)}
                    aria-expanded={active}
                    className="group flex w-full items-start gap-5 py-5 text-left transition-colors"
                  >
                    <span
                      className={`mt-0.5 font-mono text-xs transition-colors ${
                        active
                          ? "text-[var(--text-primary)]"
                          : "text-[var(--text-tertiary)] group-hover:text-[var(--text-secondary)]"
                      }`}
                    >
                      {mode.index}
                    </span>

                    <div className="flex-1">
                      <div className="flex items-center justify-between gap-4">
                        <h3
                          className={`text-base font-bold tracking-tight transition-colors ${
                            active
                              ? "text-[var(--text-primary)]"
                              : "text-[var(--text-secondary)] group-hover:text-[var(--text-primary)]"
                          }`}
                        >
                          {mode.title}
                        </h3>
                        <span
                          className={`h-1.5 w-1.5 shrink-0 rounded-full transition-opacity ${
                            active ? "bg-[var(--accent)] opacity-100" : "opacity-0"
                          }`}
                        />
                      </div>

                      <p className="mt-1.5 text-sm leading-relaxed text-[var(--text-secondary)]">
                        {mode.summary}
                      </p>

                      {active && (
                        <p className="mt-2 text-xs leading-relaxed text-[var(--text-tertiary)]">
                          {mode.detail}
                        </p>
                      )}
                    </div>
                  </button>
                );
              })}
            </div>

            {/* Live Page Theme & Bundled Font Controls (Quiet, understated strip) */}
            <div className="mt-8 flex flex-col gap-5 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <div className="text-[11px] font-medium uppercase tracking-[0.1em] text-[var(--text-tertiary)]">
                  Try Audra&apos;s Themes Live
                </div>
                <div className="mt-2 inline-flex rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-0.5">
                  {THEME_MODES.map((item) => {
                    const active = theme === item.id;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => setTheme(item.id)}
                        className={`rounded-full px-3 py-1 text-xs font-medium transition-colors ${
                          active
                            ? "bg-[var(--cta-bg)] text-[var(--cta-text)]"
                            : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                        }`}
                      >
                        {item.label}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <div className="text-[11px] font-medium uppercase tracking-[0.1em] text-[var(--text-tertiary)]">
                  Bundled App Fonts
                </div>
                <div className="mt-2 inline-flex rounded-full border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-0.5">
                  {FONT_MODES.map((item) => {
                    const active = font === item.id;
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => setFont(item.id)}
                        className={`rounded-full px-3 py-1 text-xs font-medium transition-colors ${
                          active
                            ? "bg-[var(--cta-bg)] text-[var(--cta-text)]"
                            : "text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                        }`}
                      >
                        {item.label}
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          </div>

          {/* Right: Sticky Full-Frame Real Android Capture */}
          <div className="flex justify-center lg:sticky lg:top-24">
            <PhoneFrame size="lg" className="w-[266px] sm:w-[292px]">
              {SHOWCASE_MODES.map((mode) => (
                <div
                  key={mode.id}
                  className={`absolute inset-0 transition-opacity duration-300 ${
                    mode.id === activeId
                      ? "opacity-100"
                      : "pointer-events-none opacity-0"
                  }`}
                >
                  <Image
                    src={mode.src}
                    alt={mode.title}
                    fill
                    sizes="(max-width: 640px) 266px, 292px"
                    className="object-cover"
                  />
                </div>
              ))}
            </PhoneFrame>
          </div>
        </div>
      </div>
    </section>
  );
}
