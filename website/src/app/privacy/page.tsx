import React from "react";
import type { Metadata } from "next";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";
import { getLatestAudraRelease } from "@/lib/releases";
import { AUDRA_LINKS, AUDRA_META } from "@/lib/audra-data";
import { Navbar } from "@/components/Navbar";
import { Footer } from "@/components/Footer";

export const revalidate = 3600;

export const metadata: Metadata = {
  title: "Privacy Policy — Audra",
  description:
    "Privacy Policy for Audra (Android & Windows Desktop), including Google Account OAuth data usage, local encrypted storage, and Audra Connect.",
};

export default async function PrivacyPage() {
  const latestRelease = await getLatestAudraRelease();

  return (
    <div className="flex min-h-screen flex-col">
      <Navbar release={latestRelease} />

      <main className="flex-1 py-14 sm:py-20">
        <div className="mx-auto max-w-3xl px-5 sm:px-8">
          <Link
            href="/"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:text-[var(--text-primary)]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Audra
          </Link>

          <div className="mt-8 border-b border-[var(--border-subtle)] pb-8">
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Legal &amp; Data Protection
            </p>
            <h1 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Privacy Policy
            </h1>
            <p className="mt-2.5 text-sm text-[var(--text-secondary)]">
              Effective Date: December 27, 2026 · Applies to Audra for Android and Audra Desktop
              for Windows.
            </p>
          </div>

          <div className="mt-10 space-y-8 text-sm leading-relaxed text-[var(--text-secondary)] sm:text-[15px]">
            <section className="space-y-2.5">
              <h2 className="text-lg font-bold text-[var(--text-primary)]">
                1. Overview — Local-First, Zero Tracking
              </h2>
              <p>
                Audra is a free, open-source music player developed by {AUDRA_META.developer}. Audra
                does not run backend analytics servers, advertising SDKs, or user-tracking databases.
                Your playlists, listening history, local music library, EQ presets, and optional
                connected account tokens stay directly on your own devices.
              </p>
            </section>

            <section className="space-y-2.5">
              <h2 className="text-lg font-bold text-[var(--text-primary)]">
                2. Google Account &amp; YouTube Data Usage
              </h2>
              <p>
                When you choose to sign in with your Google Account in Audra Desktop, Audra uses
                official Google OAuth 2.0 (PKCE) in your system web browser and requests only
                read-only permissions:
              </p>
              <ul className="list-disc space-y-1.5 pl-5">
                <li>
                  <span className="font-mono text-xs text-[var(--text-primary)]">
                    openid, email, profile
                  </span>{" "}
                  — used solely to display your account name, email, and profile picture inside the
                  app.
                </li>
                <li>
                  <span className="font-mono text-xs text-[var(--text-primary)]">
                    https://www.googleapis.com/auth/youtube.readonly
                  </span>{" "}
                  — used strictly in read-only mode to load your YouTube / YouTube Music playlists,
                  liked music, and subscriptions directly onto your device so Audra can build
                  personalized mixes for your account.
                </li>
              </ul>
              <p>
                Audra never modifies, uploads, or deletes anything on your YouTube or Google
                account. Audra&apos;s use and transfer of information received from Google APIs
                adheres strictly to the{" "}
                <a
                  href="https://developers.google.com/terms/api-services-user-data-policy"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4"
                >
                  Google API Services User Data Policy
                </a>
                , including the Limited Use requirements. No Google user data is ever sent to,
                stored on, or shared with any developer server or third party.
              </p>
            </section>

            <section className="space-y-2.5">
              <h2 className="text-lg font-bold text-[var(--text-primary)]">
                3. Local Encrypted Storage
              </h2>
              <p>
                On Windows, OAuth access and refresh tokens are encrypted at rest using Windows
                DPAPI via Electron&apos;s <span className="font-mono text-xs">safeStorage</span>{" "}
                API. On Android, preferences and session credentials are stored locally in private
                app storage.
              </p>
            </section>

            <section className="space-y-2.5">
              <h2 className="text-lg font-bold text-[var(--text-primary)]">
                4. Audra Connect (Phone ↔ PC Sync)
              </h2>
              <p>
                When you pair your own Android phone and Windows PC using Audra Connect, playback
                state and control commands are end-to-end encrypted with AES-256-GCM using a key
                derived from your private 6-character pairing code and transmitted over your local
                Wi-Fi network (or encrypted HTTPS relay fallback when on different networks).
              </p>
            </section>

            <section className="space-y-2.5">
              <h2 className="text-lg font-bold text-[var(--text-primary)]">
                5. Signing Out &amp; Revoking Access
              </h2>
              <p>
                You can sign out at any time inside Audra under{" "}
                <span className="text-[var(--text-primary)]">Settings → Accounts</span>, which
                immediately deletes all stored tokens from your device. You may also revoke
                Audra&apos;s Google access directly from your{" "}
                <a
                  href="https://myaccount.google.com/permissions"
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4"
                >
                  Google Account Permissions
                </a>{" "}
                page at any time.
              </p>
            </section>

            <section className="space-y-2.5">
              <h2 className="text-lg font-bold text-[var(--text-primary)]">6. Contact</h2>
              <p>
                Audra is fully open source at{" "}
                <a
                  href={AUDRA_LINKS.repo}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4"
                >
                  github.com/1nsayne/Audra
                </a>
                . For any privacy questions, contact{" "}
                <a
                  href={AUDRA_LINKS.email}
                  className="text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4"
                >
                  {AUDRA_LINKS.emailAddress}
                </a>
                .
              </p>
            </section>
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
}
