import React from "react";
import Link from "next/link";
import Image from "next/image";
import { AUDRA_LINKS, AUDRA_META } from "@/lib/audra-data";

export function Footer() {
  return (
    <footer className="border-t border-[var(--border-subtle)] py-10">
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="flex flex-col justify-between gap-6 sm:flex-row sm:items-center">
          <div className="flex items-center gap-3">
            <Link href="/" className="flex items-center gap-2">
              <div className="relative h-6 w-6 overflow-hidden rounded-md bg-black ring-1 ring-[var(--border-strong)]">
                <Image
                  src="/brand/audra-logo.jpg"
                  alt="Audra"
                  fill
                  sizes="24px"
                  className="object-cover"
                />
              </div>
              <span className="text-sm font-bold tracking-tight text-[var(--text-primary)]">
                Audra
              </span>
            </Link>
            <span className="text-xs text-[var(--text-tertiary)]">
              · Kotlin · Jetpack Compose · Media3
            </span>
          </div>

          <nav className="flex flex-wrap gap-x-5 gap-y-2 text-xs text-[var(--text-secondary)]">
            <Link href="/#player" className="hover:text-[var(--text-primary)]">
              Player
            </Link>
            <Link href="/#sound" className="hover:text-[var(--text-primary)]">
              Sound
            </Link>
            <Link href="/#screens" className="hover:text-[var(--text-primary)]">
              Screens
            </Link>
            <Link href="/#download" className="hover:text-[var(--text-primary)]">
              Download
            </Link>
            <Link href="/#install" className="hover:text-[var(--text-primary)]">
              Install Guide
            </Link>
            <Link href="/changelog" className="hover:text-[var(--text-primary)]">
              Changelog
            </Link>
            <Link href="/privacy" className="hover:text-[var(--text-primary)]">
              Privacy
            </Link>
            <a
              href={AUDRA_LINKS.repo}
              target="_blank"
              rel="noopener noreferrer"
              className="hover:text-[var(--text-primary)]"
            >
              GitHub
            </a>
          </nav>
        </div>

        <div className="mt-6 flex flex-col justify-between gap-2 border-t border-[var(--border-subtle)] pt-6 text-[11px] text-[var(--text-tertiary)] sm:flex-row sm:items-center">
          <span>
            © {new Date().getFullYear()} {AUDRA_META.name} · {AUDRA_META.developer} ·{" "}
            <a
              href={AUDRA_LINKS.license}
              target="_blank"
              rel="noopener noreferrer"
              className="underline decoration-[var(--border-strong)] underline-offset-4 hover:text-[var(--text-primary)]"
            >
              MIT License
            </a>
          </span>
          <span className="font-mono">Android 8.0+ (API 26)</span>
        </div>

        <p className="mt-4 max-w-4xl text-[11px] leading-relaxed text-[var(--text-tertiary)]">
          Disclaimer: Audra is an independent, open-source project and is not affiliated with,
          endorsed by, or connected to Google, YouTube, Spotify, Discord, or Last.fm. All product
          names, logos, and trademarks belong to their respective owners. Audra does not host or
          distribute copyrighted music; users are solely responsible for complying with applicable
          copyright laws and third-party terms of service.
        </p>
      </div>
    </footer>
  );
}
