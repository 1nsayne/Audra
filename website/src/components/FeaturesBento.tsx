"use client";

import React, { useState } from "react";
import { RotateCcw } from "lucide-react";
import { EQ_BAND_LABELS, EQ_PRESETS } from "@/lib/audra-data";

const CORE_CAPABILITIES = [
  {
    title: "~240ms Start & 5-Song Offline Queue",
    body: "Pre-warmed InnerTube streaming with automatic NewPipeExtractor fallback starts playback almost instantly, while up to 5 upcoming queued songs silently pre-cache on disk for tunnels and weak reception.",
  },
  {
    title: "Complete Offline Downloads",
    body: "Saves real playable .m4a tracks directly into your phone's Music/Audra folder with bundled cover artwork, full artist/album metadata, and synced .lrc lyrics — manageable from a dedicated Downloads screen.",
  },
  {
    title: "Spotify + YouTube Music Hybrid",
    body: "Pull-to-refresh Home, inline live mood filters, clickable Artist profiles with full discographies, country-localized Top 20 charts, real Song Radio autoplay, and one-tap Spotify playlist import via Share → Audra.",
  },
  {
    title: "Wi-Fi & Mobile Data Bitrates",
    body: "Configure Lossless, High, Medium, or Low audio quality independently for Wi-Fi and cellular networks, alongside a floating connection status pill and a quick Sleep Timer in the player header.",
  },
  {
    title: "Discord RPC & Native Scrobbling",
    body: "One-tap Discord Remote Auth v2 Rich Presence with live track timestamps, native Last.fm and ListenBrainz scrobbling with an offline retry queue, and encrypted Listen Together rooms.",
  },
  {
    title: "Keystore Encryption & Privacy",
    body: "Google and YouTube Music session tokens stay strictly on your device encrypted with Android Keystore AES-256-GCM, enforced by an HTTPS-only network policy and allowBackup=\"false\".",
  },
];

export function FeaturesBento() {
  const [presetId, setPresetId] = useState<string>(EQ_PRESETS[0].id);
  const [customBands, setCustomBands] = useState<number[]>([
    ...EQ_PRESETS[0].bands,
  ]);
  const [isCustom, setIsCustom] = useState(false);

  const activePreset =
    EQ_PRESETS.find((p) => p.id === presetId) ?? EQ_PRESETS[0];

  const selectPreset = (id: string) => {
    const found = EQ_PRESETS.find((p) => p.id === id);
    if (!found) return;
    setPresetId(id);
    setCustomBands([...found.bands]);
    setIsCustom(false);
  };

  const updateBand = (index: number, value: number) => {
    setCustomBands((prev) => {
      const next = [...prev];
      next[index] = value;
      return next;
    });
    setIsCustom(true);
  };

  const resetFlat = () => {
    selectPreset("flat");
  };

  return (
    <section
      id="sound"
      className="scroll-mt-16 border-b border-[var(--border-subtle)] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        {/* Top Row: Audio Engine + Interactive 10-Band Hardware EQ */}
        <div className="grid items-start gap-12 lg:grid-cols-[0.9fr_1.1fr] lg:gap-14">
          <div>
            <p className="font-mono text-xs uppercase tracking-[0.14em] text-[var(--text-tertiary)]">
              Audio Engine &amp; DSP
            </p>
            <h2 className="mt-3 text-3xl font-extrabold tracking-[-0.03em] text-[var(--text-primary)] sm:text-4xl">
              Tuned for IEMs, headphones, and USB DACs.
            </h2>
            <p className="mt-4 text-base leading-relaxed text-[var(--text-secondary)]">
              Built on AndroidX Media3 ExoPlayer with local MediaStore scanning for{" "}
              <span className="text-[var(--text-primary)]">FLAC, WAV, ALAC &amp; MP3</span>.
              Dial in Bass, Vocals, and Treble quickly, or fine-tune all 10 frequency bands with
              gapless playback, crossfade, peak limiting, and loudness normalization.
            </p>

            {/* Quiet Audio Spec List */}
            <dl className="mt-8 divide-y divide-[var(--border-subtle)] border-y border-[var(--border-subtle)] text-sm">
              {[
                ["Local Hi-Res", "FLAC, WAV, ALAC, MP3 via MediaStore"],
                ["Graphic EQ", "10 bands (31 Hz – 16 kHz) + preamp & limiter"],
                ["Playback", "Gapless, adjustable crossfade, volume normalization"],
                ["Output", "Phone speaker, Bluetooth & USB DAC detection"],
              ].map(([label, detail]) => (
                <div
                  key={label}
                  className="flex flex-col justify-between gap-1 py-3 sm:flex-row sm:items-center sm:gap-4"
                >
                  <dt className="font-medium text-[var(--text-primary)]">{label}</dt>
                  <dd className="text-xs text-[var(--text-secondary)] sm:text-right">
                    {detail}
                  </dd>
                </div>
              ))}
            </dl>
          </div>

          {/* Interactive Matte 10-Band EQ Console */}
          <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-surface)] p-5 sm:p-7">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <div className="flex items-center gap-2">
                  <span className="h-2 w-2 rounded-full bg-[var(--accent)]" />
                  <span className="text-sm font-bold text-[var(--text-primary)]">
                    10-Band Equalizer
                  </span>
                  <span className="font-mono text-xs text-[var(--text-tertiary)]">
                    {isCustom ? "Custom" : activePreset.name}
                  </span>
                </div>
                <p className="mt-1 text-xs text-[var(--text-tertiary)]">
                  Pick a preset or click any band to adjust gain (−6 dB to +6 dB).
                </p>
              </div>

              <button
                type="button"
                onClick={resetFlat}
                className="inline-flex items-center gap-1.5 rounded-full border border-[var(--border-subtle)] px-3 py-1 text-xs font-medium text-[var(--text-secondary)] transition-colors hover:border-[var(--border-strong)] hover:text-[var(--text-primary)]"
              >
                <RotateCcw className="h-3 w-3" />
                Reset
              </button>
            </div>

            {/* Preset Tabs */}
            <div className="mt-5 flex flex-wrap gap-1.5">
              {EQ_PRESETS.map((preset) => {
                const active = !isCustom && preset.id === presetId;
                return (
                  <button
                    key={preset.id}
                    type="button"
                    onClick={() => selectPreset(preset.id)}
                    className={`rounded-full px-3 py-1 text-xs font-medium transition-colors ${
                      active
                        ? "bg-[var(--cta-bg)] text-[var(--cta-text)]"
                        : "bg-[var(--bg-elevated)] text-[var(--text-secondary)] hover:bg-[var(--bg-hover)] hover:text-[var(--text-primary)]"
                    }`}
                  >
                    {preset.name}
                  </button>
                );
              })}
            </div>

            {/* Interactive 10-Band Sliders */}
            <div className="mt-7 grid grid-cols-10 gap-1 sm:gap-2">
              {customBands.map((db, idx) => {
                const pct = ((db + 6) / 12) * 100;
                return (
                  <div
                    key={EQ_BAND_LABELS[idx]}
                    className="flex flex-col items-center select-none"
                  >
                    <span className="mb-2.5 font-mono text-[10px] tabular-nums text-[var(--text-secondary)]">
                      {db > 0 ? `+${db}` : db}
                    </span>

                    <div className="relative flex h-36 w-full items-center justify-center">
                      {/* Visual vertical track */}
                      <div className="h-full w-[3px] rounded-full bg-[var(--bg-elevated)]" />
                      {/* Zero midpoint marker */}
                      <div className="pointer-events-none absolute top-1/2 h-[1px] w-3 -translate-y-1/2 bg-[var(--border-strong)]" />
                      {/* Active bar from center */}
                      <div
                        className="pointer-events-none absolute w-[3px] rounded-full bg-[var(--accent)] transition-all duration-150"
                        style={{
                          bottom: db >= 0 ? "50%" : `${pct}%`,
                          height: `${Math.abs(pct - 50)}%`,
                        }}
                      />
                      {/* Tactile thumb */}
                      <div
                        className="pointer-events-none absolute h-3.5 w-3.5 -translate-y-1/2 rounded-full border-2 border-[var(--bg-surface)] bg-[var(--text-primary)] shadow transition-all duration-150"
                        style={{ bottom: `calc(${pct}% - 7px)` }}
                      />

                      {/* Accessible transparent vertical range input */}
                      <input
                        type="range"
                        min={-6}
                        max={6}
                        step={1}
                        value={db}
                        aria-label={`${EQ_BAND_LABELS[idx]} Hz gain`}
                        onChange={(e) => updateBand(idx, Number(e.target.value))}
                        className="absolute inset-0 h-full w-full cursor-pointer opacity-0"
                        style={{
                          writingMode: "vertical-lr",
                          direction: "rtl",
                        }}
                      />
                    </div>

                    <span className="mt-3 font-mono text-[10px] text-[var(--text-tertiary)]">
                      {EQ_BAND_LABELS[idx]}
                    </span>
                  </div>
                );
              })}
            </div>
          </div>
        </div>

        {/* Bottom Architectural 3x2 Capability Grid (Pure hairlines, zero boxed cards) */}
        <div className="mt-20 border-t border-[var(--border-subtle)] pt-14">
          <div className="grid gap-x-10 gap-y-12 md:grid-cols-2 lg:grid-cols-3">
            {CORE_CAPABILITIES.map((item) => (
              <div key={item.title}>
                <h3 className="text-[15px] font-bold tracking-tight text-[var(--text-primary)]">
                  {item.title}
                </h3>
                <p className="mt-2.5 text-sm leading-relaxed text-[var(--text-secondary)]">
                  {item.body}
                </p>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
