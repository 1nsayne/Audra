"use client";

import React, { useState } from "react";
import Link from "next/link";
import Image from "next/image";
import { Contrast, Download, Menu, Moon, Sun, X } from "lucide-react";
import { AUDRA_LINKS } from "@/lib/audra-data";
import type { AudraReleaseInfo } from "@/lib/releases";
import { useAudraTheme, type AudraThemeMode } from "./ThemeProvider";

interface NavbarProps {
  release: AudraReleaseInfo;
}

const NAV_LINKS = [
  { href: "/#player", label: "Player" },
  { href: "/#sound", label: "Sound" },
  { href: "/#screens", label: "Screens" },
  { href: "/#install", label: "Install" },
  { href: "/changelog", label: "Changelog" },
  { href: "/#faq", label: "FAQ" },
];

const THEME_CYCLE: AudraThemeMode[] = ["dark", "amoled", "light"];

const THEME_LABELS: Record<AudraThemeMode, string> = {
  dark: "Dark",
  amoled: "AMOLED",
  light: "Light",
};

export function Navbar({ release }: NavbarProps) {
  const { theme, setTheme } = useAudraTheme();
  const [mobileOpen, setMobileOpen] = useState(false);

  const cycleTheme = () => {
    const nextIdx = (THEME_CYCLE.indexOf(theme) + 1) % THEME_CYCLE.length;
    setTheme(THEME_CYCLE[nextIdx]);
  };

  const ThemeIcon =
    theme === "light" ? Sun : theme === "amoled" ? Contrast : Moon;

  return (
    <header className="sticky top-0 z-50 w-full border-b border-[var(--border-subtle)] bg-[var(--bg-header)] backdrop-blur-md">
      <div className="mx-auto flex h-14 max-w-6xl items-center justify-between px-5 sm:px-8">
        {/* Brand */}
        <div className="flex items-center gap-3">
          <Link href="/" className="flex items-center gap-2.5">
            <div className="relative h-7 w-7 overflow-hidden rounded-lg bg-black ring-1 ring-[var(--border-strong)]">
              <Image
                src="/brand/audra-logo.jpg"
                alt="Audra"
                fill
                sizes="28px"
                className="object-cover"
                priority
              />
            </div>
            <span className="text-[15px] font-bold tracking-tight text-[var(--text-primary)]">
              Audra
            </span>
          </Link>
          <Link
            href="/changelog"
            className="hidden font-mono text-[11px] text-[var(--text-tertiary)] transition-colors hover:text-[var(--text-primary)] sm:inline"
          >
            {release.tagName}
          </Link>
        </div>

        {/* Center Navigation */}
        <nav className="hidden items-center gap-6 md:flex" aria-label="Primary">
          {NAV_LINKS.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className="text-[13px] font-medium text-[var(--text-secondary)] transition-colors hover:text-[var(--text-primary)]"
            >
              {item.label}
            </Link>
          ))}
        </nav>

        {/* Right Controls */}
        <div className="hidden items-center gap-2.5 md:flex">
          <button
            type="button"
            onClick={cycleTheme}
            title={`Theme: ${THEME_LABELS[theme]} (click to switch)`}
            aria-label={`Current theme ${THEME_LABELS[theme]}, click to switch theme`}
            className="inline-flex h-8 items-center gap-1.5 rounded-full px-2.5 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:bg-[var(--bg-elevated)] hover:text-[var(--text-primary)]"
          >
            <ThemeIcon className="h-3.5 w-3.5" />
            <span>{THEME_LABELS[theme]}</span>
          </button>

          <a
            href={AUDRA_LINKS.repo}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex h-8 items-center rounded-full px-2.5 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:bg-[var(--bg-elevated)] hover:text-[var(--text-primary)]"
          >
            GitHub
          </a>

          <Link
            href="/#download"
            className="inline-flex h-8 items-center gap-1.5 rounded-full bg-[var(--cta-bg)] px-3.5 text-xs font-semibold text-[var(--cta-text)] transition-colors hover:bg-[var(--cta-hover)]"
          >
            <Download className="h-3.5 w-3.5" />
            Download
          </Link>
        </div>

        {/* Mobile Controls */}
        <div className="flex items-center gap-2 md:hidden">
          <Link
            href="/#download"
            className="inline-flex h-8 items-center gap-1.5 rounded-full bg-[var(--cta-bg)] px-3 text-xs font-semibold text-[var(--cta-text)]"
          >
            <Download className="h-3.5 w-3.5" />
            APK
          </Link>
          <button
            type="button"
            onClick={() => setMobileOpen((prev) => !prev)}
            aria-label="Toggle menu"
            aria-expanded={mobileOpen}
            className="flex h-8 w-8 items-center justify-center rounded-lg text-[var(--text-primary)] hover:bg-[var(--bg-elevated)]"
          >
            {mobileOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
          </button>
        </div>
      </div>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="border-t border-[var(--border-subtle)] bg-[var(--bg-base)] px-5 pb-5 pt-3 md:hidden">
          <nav className="flex flex-col">
            {NAV_LINKS.map((item) => (
              <Link
                key={item.href}
                href={item.href}
                onClick={() => setMobileOpen(false)}
                className="border-b border-[var(--border-subtle)] py-3 text-sm font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
              >
                {item.label}
              </Link>
            ))}
          </nav>

          <div className="mt-4 flex items-center justify-between">
            <span className="text-xs text-[var(--text-tertiary)]">Theme</span>
            <div className="flex items-center gap-1">
              {THEME_CYCLE.map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => setTheme(mode)}
                  className={`rounded-full px-2.5 py-1 text-xs font-medium ${
                    theme === mode
                      ? "bg-[var(--cta-bg)] text-[var(--cta-text)]"
                      : "text-[var(--text-secondary)] hover:bg-[var(--bg-elevated)]"
                  }`}
                >
                  {THEME_LABELS[mode]}
                </button>
              ))}
            </div>
          </div>
        </div>
      )}
    </header>
  );
}
