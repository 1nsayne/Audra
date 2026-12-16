import React from "react";
import Link from "next/link";
import { ArrowLeft } from "lucide-react";

export default function NotFound() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center px-5 text-center">
      <p className="font-mono text-xs uppercase tracking-[0.18em] text-[var(--text-tertiary)]">
        404 · Not Found
      </p>
      <h1 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)]">
        This page doesn&apos;t exist.
      </h1>
      <p className="mt-2.5 max-w-sm text-sm text-[var(--text-secondary)]">
        Return to the Audra homepage to explore the player or download the latest Android APK.
      </p>
      <Link
        href="/"
        className="mt-8 inline-flex h-10 items-center gap-2 rounded-full bg-[var(--cta-bg)] px-5 text-xs font-semibold text-[var(--cta-text)] transition-colors hover:bg-[var(--cta-hover)]"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        Back to Audra
      </Link>
    </div>
  );
}
