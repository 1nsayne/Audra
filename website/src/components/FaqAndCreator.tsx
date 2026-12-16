"use client";

import React, { useState } from "react";
import { ArrowUpRight, Plus } from "lucide-react";
import { AUDRA_LINKS, AUDRA_META, FAQ_ITEMS } from "@/lib/audra-data";

export function FaqAndCreator() {
  const [openIndex, setOpenIndex] = useState<number | null>(0);

  return (
    <section id="faq" className="scroll-mt-16 py-20 sm:py-28">
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        {/* FAQ Grid: Left Sticky Heading, Right Hairline Accordion */}
        <div className="grid gap-10 lg:grid-cols-[0.75fr_1.25fr] lg:gap-16">
          <div className="lg:sticky lg:top-24 lg:self-start">
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Questions
            </p>
            <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Frequently asked.
            </h2>
            <p className="mt-3 text-sm leading-relaxed text-[var(--text-secondary)]">
              Still running into an issue or have a feature idea? Open a thread on{" "}
              <a
                href={AUDRA_LINKS.issues}
                target="_blank"
                rel="noopener noreferrer"
                className="text-[var(--text-primary)] underline decoration-[var(--border-strong)] underline-offset-4 hover:decoration-[var(--text-primary)]"
              >
                GitHub Issues
              </a>
              .
            </p>
          </div>

          <div className="divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)]">
            {FAQ_ITEMS.map((item, index) => {
              const isOpen = openIndex === index;
              return (
                <div key={item.question}>
                  <button
                    type="button"
                    onClick={() => setOpenIndex(isOpen ? null : index)}
                    aria-expanded={isOpen}
                    className="flex w-full items-center justify-between gap-6 py-5 text-left"
                  >
                    <span className="text-[15px] font-semibold text-[var(--text-primary)]">
                      {item.question}
                    </span>
                    <Plus
                      className={`h-4 w-4 shrink-0 text-[var(--text-tertiary)] transition-transform duration-200 ${
                        isOpen ? "rotate-45 text-[var(--text-primary)]" : ""
                      }`}
                    />
                  </button>
                  {isOpen && (
                    <p className="max-w-2xl pb-5 pr-8 text-sm leading-relaxed text-[var(--text-secondary)]">
                      {item.answer}
                    </p>
                  )}
                </div>
              );
            })}
          </div>
        </div>

        {/* Minimal Creator & Support Colophon */}
        <div className="mt-20 border-t border-[var(--border-subtle)] pt-12">
          <div className="flex flex-col justify-between gap-8 lg:flex-row lg:items-end">
            <div className="max-w-xl">
              <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
                Independent &amp; Open Source
              </p>
              <h3 className="mt-2.5 text-xl font-bold tracking-tight text-[var(--text-primary)]">
                Built by {AUDRA_META.developer} ({AUDRA_META.handle})
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[var(--text-secondary)]">
                No ads, no subscriptions, no trackers. If Audra earns a place on your home screen,
                consider supporting development on Ko-fi (GCash QR is also available in-app under
                Settings → About).
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-3">
              <a
                href={AUDRA_LINKS.kofi}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex h-10 items-center gap-1.5 rounded-full bg-[var(--cta-bg)] px-5 text-xs font-semibold text-[var(--cta-text)] transition-colors hover:bg-[var(--cta-hover)]"
              >
                Support on Ko-fi
                <ArrowUpRight className="h-3.5 w-3.5" />
              </a>

              {[
                { label: "GitHub", href: AUDRA_LINKS.githubProfile },
                { label: "Instagram", href: AUDRA_LINKS.instagram },
                { label: "Facebook", href: AUDRA_LINKS.facebook },
                { label: "Email", href: AUDRA_LINKS.email },
              ].map((link) => (
                <a
                  key={link.label}
                  href={link.href}
                  target={link.href.startsWith("mailto:") ? undefined : "_blank"}
                  rel={link.href.startsWith("mailto:") ? undefined : "noopener noreferrer"}
                  className="inline-flex h-10 items-center rounded-full border border-[var(--border-subtle)] px-4 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:border-[var(--border-strong)] hover:text-[var(--text-primary)]"
                >
                  {link.label}
                </a>
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
