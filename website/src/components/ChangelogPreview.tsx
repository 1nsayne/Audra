import React from "react";
import Link from "next/link";
import { ArrowRight } from "lucide-react";
import { PATCH_NOTES } from "@/lib/audra-data";

export function ChangelogPreview() {
  const recent = PATCH_NOTES.slice(0, 4);

  return (
    <section
      id="changelog"
      className="scroll-mt-16 border-b border-[var(--border-subtle)] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
          <div>
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Changelog
            </p>
            <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Recent updates.
            </h2>
          </div>

          <Link
            href="/changelog"
            className="inline-flex items-center gap-1.5 text-sm font-medium text-[var(--text-secondary)] transition-colors hover:text-[var(--text-primary)]"
          >
            All release notes
            <ArrowRight className="h-4 w-4" />
          </Link>
        </div>

        <div className="mt-12 divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)]">
          {recent.map((patch, index) => (
            <article
              key={patch.version}
              className="grid gap-4 py-7 md:grid-cols-[200px_1fr] md:gap-10"
            >
              <div className="flex items-baseline gap-3 md:flex-col md:gap-1">
                <div className="flex items-center gap-2">
                  {index === 0 && (
                    <span className="h-1.5 w-1.5 rounded-full bg-[var(--accent)]" />
                  )}
                  <span className="font-mono text-sm font-semibold text-[var(--text-primary)]">
                    v{patch.version}
                  </span>
                </div>
                <time className="text-xs text-[var(--text-tertiary)]">
                  {patch.date}
                </time>
              </div>

              <div>
                <h3 className="text-base font-bold tracking-tight text-[var(--text-primary)]">
                  {patch.title}
                </h3>
                <p className="mt-2 max-w-2xl text-sm leading-relaxed text-[var(--text-secondary)]">
                  {patch.highlight}
                </p>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}
