"use client";

import React, { useEffect, useState } from "react";
import Image from "next/image";
import { ChevronLeft, ChevronRight, X } from "lucide-react";
import { GALLERY_SCREENSHOTS, type ScreenshotItem } from "@/lib/audra-data";
import { PhoneFrame } from "./PhoneFrame";

const CATEGORIES: ("All" | ScreenshotItem["category"])[] = [
  "All",
  "Player",
  "Discovery",
  "Customization",
  "Audio",
  "System",
];

export function ScreenshotGallery() {
  const [selectedCategory, setSelectedCategory] =
    useState<(typeof CATEGORIES)[number]>("All");
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);

  const filtered =
    selectedCategory === "All"
      ? GALLERY_SCREENSHOTS
      : GALLERY_SCREENSHOTS.filter((item) => item.category === selectedCategory);

  useEffect(() => {
    if (lightboxIndex === null) return;

    const handleKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setLightboxIndex(null);
      } else if (e.key === "ArrowRight") {
        setLightboxIndex((prev) =>
          prev === null ? null : (prev + 1) % filtered.length
        );
      } else if (e.key === "ArrowLeft") {
        setLightboxIndex((prev) =>
          prev === null ? null : (prev - 1 + filtered.length) % filtered.length
        );
      }
    };

    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [lightboxIndex, filtered.length]);

  const activeItem =
    lightboxIndex !== null && filtered[lightboxIndex]
      ? filtered[lightboxIndex]
      : null;

  return (
    <section
      id="screens"
      className="scroll-mt-16 border-b border-[var(--border-subtle)] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="flex flex-col justify-between gap-6 md:flex-row md:items-end">
          <div className="max-w-xl">
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Interface Gallery
            </p>
            <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Every screen, uncropped.
            </h2>
            <p className="mt-3 text-base text-[var(--text-secondary)]">
              Real Android screenshots from Audra. Click any screen to view full size.
            </p>
          </div>

          {/* Minimal Hairline Filter Tabs */}
          <div
            className="flex flex-wrap gap-x-5 gap-y-2 border-b border-[var(--border-subtle)]"
            role="tablist"
            aria-label="Filter screenshots by category"
          >
            {CATEGORIES.map((category) => {
              const active = selectedCategory === category;
              return (
                <button
                  key={category}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => {
                    setSelectedCategory(category);
                    setLightboxIndex(null);
                  }}
                  className={`relative pb-2 text-xs font-medium transition-colors ${
                    active
                      ? "text-[var(--text-primary)]"
                      : "text-[var(--text-tertiary)] hover:text-[var(--text-secondary)]"
                  }`}
                >
                  {category}
                  {active && (
                    <span className="absolute inset-x-0 bottom-[-1px] h-[1.5px] bg-[var(--text-primary)]" />
                  )}
                </button>
              );
            })}
          </div>
        </div>

        {/* Full-Height Uncropped Screenshot Grid */}
        <div className="mt-14 grid grid-cols-1 gap-x-8 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
          {filtered.map((item, idx) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setLightboxIndex(idx)}
              className="group flex flex-col items-center text-left focus:outline-none"
            >
              <PhoneFrame
                size="md"
                className="w-[220px] transition-transform duration-300 group-hover:-translate-y-1 sm:w-[236px]"
              >
                <Image
                  src={item.src}
                  alt={item.title}
                  fill
                  sizes="(max-width: 640px) 220px, 236px"
                  className="object-cover"
                />
              </PhoneFrame>

              <div className="mt-5 w-full max-w-[236px]">
                <h3 className="text-sm font-bold tracking-tight text-[var(--text-primary)]">
                  {item.title}
                </h3>
                <p className="mt-1 text-xs leading-relaxed text-[var(--text-secondary)]">
                  {item.subtitle}
                </p>
              </div>
            </button>
          ))}
        </div>
      </div>

      {/* Minimal Full-Screen Lightbox */}
      {activeItem && lightboxIndex !== null && (
        <div
          className="fixed inset-0 z-[100] flex flex-col items-center justify-center bg-black/92 p-4 backdrop-blur-sm sm:p-8"
          role="dialog"
          aria-modal="true"
          aria-label={activeItem.title}
          onClick={() => setLightboxIndex(null)}
        >
          {/* Top Bar */}
          <div
            className="flex w-full max-w-4xl items-center justify-between pb-4 text-white"
            onClick={(e) => e.stopPropagation()}
          >
            <div>
              <div className="text-sm font-semibold">{activeItem.title}</div>
              <div className="text-xs text-white/60">{activeItem.subtitle}</div>
            </div>
            <div className="flex items-center gap-4">
              <span className="font-mono text-xs text-white/50">
                {lightboxIndex + 1} / {filtered.length}
              </span>
              <button
                type="button"
                onClick={() => setLightboxIndex(null)}
                aria-label="Close"
                className="flex h-9 w-9 items-center justify-center rounded-full border border-white/15 text-white transition-colors hover:bg-white/10"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>

          {/* Center Image + Arrows */}
          <div
            className="relative flex w-full max-w-4xl flex-1 items-center justify-center"
            onClick={(e) => e.stopPropagation()}
          >
            <button
              type="button"
              onClick={() =>
                setLightboxIndex(
                  (lightboxIndex - 1 + filtered.length) % filtered.length
                )
              }
              aria-label="Previous screenshot"
              className="absolute left-0 z-10 flex h-10 w-10 items-center justify-center rounded-full border border-white/15 bg-black/60 text-white transition-colors hover:bg-white/15"
            >
              <ChevronLeft className="h-5 w-5" />
            </button>

            <div className="relative h-[76vh] aspect-[460/1024] max-w-[78vw] overflow-hidden rounded-[28px] bg-black ring-1 ring-white/15">
              <Image
                src={activeItem.src}
                alt={activeItem.title}
                fill
                sizes="380px"
                className="object-cover"
              />
            </div>

            <button
              type="button"
              onClick={() =>
                setLightboxIndex((lightboxIndex + 1) % filtered.length)
              }
              aria-label="Next screenshot"
              className="absolute right-0 z-10 flex h-10 w-10 items-center justify-center rounded-full border border-white/15 bg-black/60 text-white transition-colors hover:bg-white/15"
            >
              <ChevronRight className="h-5 w-5" />
            </button>
          </div>
        </div>
      )}
    </section>
  );
}
