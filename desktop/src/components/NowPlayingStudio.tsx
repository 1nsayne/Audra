import React, { useEffect, useMemo, useRef, useState } from "react";
import { Download, X } from "lucide-react";
import type {
  ArtworkCornerStyle,
  DesktopLyricLine,
  DesktopTrack,
  LyricsHighlightStyle,
  LyricsTextSize,
  PlayerBgStyle,
  PlayerParticleEffect,
  TonearmColorStyle,
  TonearmStyle,
  VisualMode,
} from "../types";
import type { AudraDesktopAudioEngine } from "../audio/audioEngine";
import { ArtistLinks, ArtworkImg } from "./UiPrimitives";
import { romanizeLyricsLine, tr } from "../utils/i18n";

interface NowPlayingStudioProps {
  track: DesktopTrack;
  isPlaying: boolean;
  positionSec: number;
  durationSec?: number;
  isFavorite?: boolean;
  lyrics: DesktopLyricLine[];
  visualMode: VisualMode;
  focus?: "VISUAL" | "LYRICS";
  isLightTheme?: boolean;
  accentHex: string;
  secondaryHex?: string;
  deepBgHex?: string;
  playerBgStyle?: PlayerBgStyle;
  tonearmStyle?: TonearmStyle;
  tonearmColor?: TonearmColorStyle;
  playerParticles?: PlayerParticleEffect;
  artworkCornerStyle?: ArtworkCornerStyle;
  lyricsTextSize?: LyricsTextSize;
  lyricsHighlightStyle?: LyricsHighlightStyle;
  onChangeFocus?: (focus: "VISUAL" | "LYRICS") => void;
  audioEngine: AudraDesktopAudioEngine;
  remoteDeviceName: string | null;
  syncedLyricsEnabled?: boolean;
  blurUnfocusedLyrics?: boolean;
  autoRomanizeLyrics?: boolean;
  reduceAnimation?: boolean;
  reduceDynamicBlur?: boolean;
  disableBlendEffects?: boolean;
  artworkMeshBackground?: boolean;
  squareVideoThumbnails?: boolean;
  highPerformanceMode?: boolean;
  showStatsForNerds?: boolean;
  appLanguage?: string;
  onToggleFavorite?: () => void;
  onOpenEq?: () => void;
  onDownloadTrack?: () => void;
  onToggleSyncedLyrics?: (enabled: boolean) => void;
  onToggleRomanize?: (enabled: boolean) => void;
  onClose: () => void;
  onOpenConnect: () => void;
  onOpenArtist?: (artistName: string) => void;
  onSeek: (sec: number) => void;
}

const TONEARM_METAL_PALETTES: Record<
  Exclude<TonearmColorStyle, "ACCENT">,
  {
    housingTop: string;
    housingMid: string;
    housingBot: string;
    swivelHi: string;
    swivelMid: string;
    swivelDark: string;
    wandDark: string;
    wandHi: string;
    wandMid: string;
    wandEdge: string;
    headTop: string;
    headMid: string;
  }
> = {
  SILVER: {
    housingTop: "#2A2D35",
    housingMid: "#14161B",
    housingBot: "#08090C",
    swivelHi: "#F4F5F8",
    swivelMid: "#C4C8D0",
    swivelDark: "#3B3F47",
    wandDark: "#7A7F8A",
    wandHi: "#F8FAFC",
    wandMid: "#D4D8E0",
    wandEdge: "#4B505A",
    headTop: "#373A44",
    headMid: "#181A20",
  },
  STEALTH: {
    housingTop: "#1D1F26",
    housingMid: "#0E1014",
    housingBot: "#050608",
    swivelHi: "#646975",
    swivelMid: "#3A3E47",
    swivelDark: "#14161B",
    wandDark: "#1D2028",
    wandHi: "#5B6170",
    wandMid: "#343842",
    wandEdge: "#111318",
    headTop: "#262932",
    headMid: "#101217",
  },
  GOLD: {
    housingTop: "#30291D",
    housingMid: "#1A150E",
    housingBot: "#0B0906",
    swivelHi: "#FEF3C7",
    swivelMid: "#E5B95B",
    swivelDark: "#6E4C12",
    wandDark: "#8B641E",
    wandHi: "#FFF4CC",
    wandMid: "#E3B85B",
    wandEdge: "#5B3E0E",
    headTop: "#42341C",
    headMid: "#1E170D",
  },
  COPPER: {
    housingTop: "#33221D",
    housingMid: "#1C120F",
    housingBot: "#0C0706",
    swivelHi: "#FFE4D6",
    swivelMid: "#E19A7C",
    swivelDark: "#6E3A26",
    wandDark: "#8A4D36",
    wandHi: "#FFD8C7",
    wandMid: "#D88E70",
    wandEdge: "#5A2F20",
    headTop: "#442A22",
    headMid: "#1E130F",
  },
};

/**
 * Photorealistic turntable tonearm supporting 4 styles (Realistic, Classic, Minimal, Hidden)
 * and 5 metallic finishes (Silver, Stealth, Warm Gold, Copper, Accent).
 */
const RealisticTonearm: React.FC<{
  isPlaying: boolean;
  progress: number;
  accentHex: string;
  tonearmStyle: TonearmStyle;
  tonearmColor: TonearmColorStyle;
  reduceAnimation: boolean;
}> = ({ isPlaying, progress, accentHex, tonearmStyle, tonearmColor, reduceAnimation }) => {
  if (tonearmStyle === "NONE") return null;

  const clampedProgress = Math.max(0, Math.min(1, Number.isFinite(progress) ? progress : 0));
  const armAngleDeg = isPlaying ? 7 + clampedProgress * 16 : -14;

  const metal =
    tonearmColor === "ACCENT"
      ? {
          housingTop: "#252832",
          housingMid: "#12141A",
          housingBot: "#07080B",
          swivelHi: "#FFFFFF",
          swivelMid: accentHex,
          swivelDark: "#242830",
          wandDark: "#3F4452",
          wandHi: "#FFFFFF",
          wandMid: accentHex,
          wandEdge: "#1F232C",
          headTop: "#2E323D",
          headMid: "#121419",
        }
      : TONEARM_METAL_PALETTES[tonearmColor];

  const gradId = `audraArm_${tonearmStyle}_${tonearmColor}`;

  return (
    <div
      className="pointer-events-none select-none absolute z-30"
      style={{
        top: "5%",
        right: "-11%",
        width: "34%",
        height: "84%",
      }}
    >
      <svg
        viewBox="0 0 180 420"
        className="w-full h-full overflow-visible"
        aria-hidden="true"
      >
        <defs>
          <linearGradient id={`${gradId}_housing`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={metal.housingTop} />
            <stop offset="48%" stopColor={metal.housingMid} />
            <stop offset="100%" stopColor={metal.housingBot} />
          </linearGradient>
          <radialGradient id={`${gradId}_swivel`} cx="42%" cy="38%" r="60%">
            <stop offset="0%" stopColor={metal.swivelHi} />
            <stop offset="45%" stopColor={metal.swivelMid} />
            <stop offset="100%" stopColor={metal.swivelDark} />
          </radialGradient>
          <linearGradient id={`${gradId}_wand`} x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor={metal.wandDark} />
            <stop offset="28%" stopColor={metal.wandHi} />
            <stop offset="56%" stopColor={metal.wandMid} />
            <stop offset="100%" stopColor={metal.wandEdge} />
          </linearGradient>
          <linearGradient id={`${gradId}_head`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor={metal.headTop} />
            <stop offset="55%" stopColor={metal.headMid} />
            <stop offset="100%" stopColor="#08090C" />
          </linearGradient>
          <filter id={`${gradId}_armShadow`} x="-40%" y="-20%" width="180%" height="150%">
            <feDropShadow
              dx={isPlaying ? "-6" : "-12"}
              dy={isPlaying ? "9" : "18"}
              stdDeviation={isPlaying ? "5.5" : "10"}
              floodColor="#000000"
              floodOpacity={isPlaying ? "0.72" : "0.52"}
            />
          </filter>
          <filter id={`${gradId}_baseShadow`} x="-30%" y="-20%" width="160%" height="150%">
            <feDropShadow dx="0" dy="10" stdDeviation="8" floodColor="#000000" floodOpacity="0.82" />
          </filter>
        </defs>

        {/* 1. FIXED BASE HOUSING */}
        {tonearmStyle === "REALISTIC" && (
          <g filter={`url(#${gradId}_baseShadow)`}>
            <rect
              x="64"
              y="24"
              width="68"
              height="108"
              rx="34"
              fill={`url(#${gradId}_housing)`}
              stroke="rgba(255,255,255,0.16)"
              strokeWidth="1.5"
            />
            <rect
              x="70"
              y="30"
              width="56"
              height="96"
              rx="28"
              fill="none"
              stroke="rgba(0,0,0,0.65)"
              strokeWidth="2"
            />
            <circle cx="98" cy="39" r="3" fill={metal.wandDark} stroke="#18191E" strokeWidth="1" />
            <circle cx="98" cy="117" r="3" fill={metal.wandDark} stroke="#18191E" strokeWidth="1" />
            <circle
              cx="98"
              cy="78"
              r="23"
              fill={`url(#${gradId}_swivel)`}
              stroke="#15171C"
              strokeWidth="2.5"
            />
            <circle cx="98" cy="78" r="16" fill="none" stroke="rgba(20,22,28,0.45)" strokeWidth="1.5" />
            <path
              d="M 80 78 A 18 18 0 0 1 86 64"
              fill="none"
              stroke="rgba(15,17,22,0.55)"
              strokeWidth="1.2"
              strokeDasharray="2 2.5"
            />
            <rect
              x="114"
              y="108"
              width="10"
              height="6"
              rx="2"
              fill={metal.wandDark}
              stroke="#14161B"
              strokeWidth="1"
            />
          </g>
        )}

        {tonearmStyle === "CLASSIC" && (
          <g filter={`url(#${gradId}_baseShadow)`}>
            <circle
              cx="98"
              cy="78"
              r="30"
              fill={`url(#${gradId}_housing)`}
              stroke="rgba(255,255,255,0.18)"
              strokeWidth="1.5"
            />
            <circle
              cx="98"
              cy="78"
              r="18"
              fill={`url(#${gradId}_swivel)`}
              stroke="#12141A"
              strokeWidth="2"
            />
          </g>
        )}

        {tonearmStyle === "MINIMAL" && (
          <g filter={`url(#${gradId}_baseShadow)`}>
            <circle
              cx="98"
              cy="78"
              r="14"
              fill={`url(#${gradId}_housing)`}
              stroke={metal.wandMid}
              strokeWidth="1.6"
            />
            <circle cx="98" cy="78" r="5" fill={metal.swivelHi} />
          </g>
        )}

        {/* 2. ROTATING TONEARM ASSEMBLY */}
        <g
          filter={`url(#${gradId}_armShadow)`}
          style={{
            transformOrigin: "98px 78px",
            transform: `rotate(${armAngleDeg}deg)`,
            transition: reduceAnimation
              ? "none"
              : "transform 850ms cubic-bezier(0.22, 1, 0.36, 1)",
          }}
        >
          {tonearmStyle === "REALISTIC" && (
            <>
              <rect
                x="90"
                y="26"
                width="16"
                height="24"
                rx="4"
                fill={`url(#${gradId}_wand)`}
                stroke="rgba(255,255,255,0.22)"
                strokeWidth="1"
              />
              <line x1="91" y1="32" x2="105" y2="32" stroke="rgba(0,0,0,0.4)" strokeWidth="1" />
              <line x1="91" y1="38" x2="105" y2="38" stroke="rgba(0,0,0,0.4)" strokeWidth="1" />
              <line x1="91" y1="44" x2="105" y2="44" stroke="rgba(0,0,0,0.4)" strokeWidth="1" />
              <rect x="94.5" y="48" width="7" height="20" fill={`url(#${gradId}_wand)`} />
              <rect
                x="87"
                y="66"
                width="22"
                height="24"
                rx="6"
                fill={metal.housingTop}
                stroke="rgba(255,255,255,0.25)"
                strokeWidth="1.2"
              />
              <circle cx="98" cy="78" r="7.5" fill={`url(#${gradId}_swivel)`} stroke="#181A20" strokeWidth="1.5" />
              <circle cx="98" cy="78" r="2.6" fill="#181A20" />
              <path
                d="M 98 88 L 98 258 Q 98 286 82 312 L 66 338"
                fill="none"
                stroke={`url(#${gradId}_wand)`}
                strokeWidth="7.5"
                strokeLinecap="round"
              />
              <path
                d="M 96.5 90 L 96.5 258 Q 96.5 285 81 311 L 65.5 336"
                fill="none"
                stroke="rgba(255,255,255,0.72)"
                strokeWidth="1.6"
                strokeLinecap="round"
              />
              <g transform="translate(66, 338) rotate(32)">
                <rect x="-6" y="-6" width="12" height="10" rx="2" fill={metal.wandMid} stroke="#1E2028" strokeWidth="1" />
                <path d="M 8 10 Q 19 11 21 20" fill="none" stroke={metal.wandHi} strokeWidth="2.2" strokeLinecap="round" />
                <path
                  d="M -9 4 L 9 4 L 11 32 Q 11 38 5 40 L -5 40 Q -11 38 -11 32 Z"
                  fill={`url(#${gradId}_head)`}
                  stroke="rgba(255,255,255,0.22)"
                  strokeWidth="1.2"
                />
                <rect x="-5.5" y="12" width="2.2" height="9" rx="1" fill={metal.wandMid} />
                <rect x="3.3" y="12" width="2.2" height="9" rx="1" fill={metal.wandMid} />
                <rect x="-5" y="34" width="10" height="8" rx="1.5" fill="#2A2D36" stroke="#0C0D11" strokeWidth="1" />
                <circle cx="0" cy="41" r="2.4" fill={isPlaying ? accentHex : "#A1A1AA"} />
              </g>
            </>
          )}

          {tonearmStyle === "CLASSIC" && (
            <>
              <rect x="92" y="42" width="12" height="18" rx="5" fill={`url(#${gradId}_wand)`} />
              <line
                x1="98"
                y1="56"
                x2="68"
                y2="340"
                stroke={`url(#${gradId}_wand)`}
                strokeWidth="6.5"
                strokeLinecap="round"
              />
              <circle cx="98" cy="78" r="8" fill={`url(#${gradId}_swivel)`} stroke="#14161B" strokeWidth="1.5" />
              <g transform="translate(68, 340) rotate(24)">
                <rect
                  x="-8"
                  y="0"
                  width="16"
                  height="32"
                  rx="5"
                  fill={`url(#${gradId}_head)`}
                  stroke="rgba(255,255,255,0.2)"
                  strokeWidth="1.2"
                />
                <circle cx="0" cy="30" r="2.5" fill={isPlaying ? accentHex : "#A1A1AA"} />
              </g>
            </>
          )}

          {tonearmStyle === "MINIMAL" && (
            <>
              <path
                d="M 98 78 L 98 256 Q 98 286 78 318 L 62 346"
                fill="none"
                stroke={`url(#${gradId}_wand)`}
                strokeWidth="3.2"
                strokeLinecap="round"
              />
              <circle cx="62" cy="346" r="5" fill={metal.headTop} stroke={metal.wandHi} strokeWidth="1.2" />
              <circle cx="62" cy="346" r="2.2" fill={isPlaying ? accentHex : "#A1A1AA"} />
            </>
          )}
        </g>
      </svg>
    </div>
  );
};

/** Lightweight ambient particle canvas (Sparkles, Embers, Cosmic, Petals) for NowPlayingStudio. */
const StudioParticlesCanvas: React.FC<{
  effect: PlayerParticleEffect;
  accentHex: string;
  secondaryHex: string;
  isPlaying: boolean;
  reduceAnimation: boolean;
  highPerformanceMode: boolean;
}> = ({ effect, accentHex, secondaryHex, isPlaying, reduceAnimation, highPerformanceMode }) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    if (effect === "NONE" || reduceAnimation) return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const resize = () => {
      const parent = canvas.parentElement;
      if (!parent) return;
      canvas.width = Math.max(320, parent.clientWidth);
      canvas.height = Math.max(240, parent.clientHeight);
    };
    resize();
    const ro = new ResizeObserver(resize);
    if (canvas.parentElement) ro.observe(canvas.parentElement);

    const count = highPerformanceMode ? 48 : 30;
    const particles = Array.from({ length: count }, () => ({
      x: Math.random() * canvas.width,
      y: Math.random() * canvas.height,
      r: effect === "PETALS" ? 2.5 + Math.random() * 3.8 : 1.1 + Math.random() * 2.6,
      vx: effect === "PETALS" ? -0.35 + Math.random() * 0.9 : (Math.random() - 0.5) * 0.4,
      vy:
        effect === "EMBERS"
          ? -(0.35 + Math.random() * 0.95)
          : effect === "PETALS"
            ? 0.35 + Math.random() * 0.75
            : (Math.random() - 0.5) * 0.32,
      phase: Math.random() * Math.PI * 2,
      speed: 0.015 + Math.random() * 0.03,
      alt: Math.random() > 0.5,
      rot: Math.random() * Math.PI * 2,
    }));

    let raf = 0;
    let lastMs = 0;
    const minFrameMs = highPerformanceMode ? 16 : 33;

    const tick = (now: number) => {
      if (now - lastMs >= minFrameMs) {
        lastMs = now;
        const w = canvas.width;
        const h = canvas.height;
        ctx.clearRect(0, 0, w, h);
        const speedMul = isPlaying ? 1 : 0.25;

        for (const pt of particles) {
          pt.phase += pt.speed * speedMul;
          pt.x += (pt.vx + (effect === "PETALS" ? Math.sin(pt.phase) * 0.35 : 0)) * speedMul;
          pt.y += pt.vy * speedMul;
          pt.rot += 0.015 * speedMul;

          if (pt.x < -12) pt.x = w + 12;
          if (pt.x > w + 12) pt.x = -12;
          if (pt.y < -12) pt.y = h + 12;
          if (pt.y > h + 12) pt.y = -12;

          const twinkle = 0.22 + 0.55 * (0.5 + 0.5 * Math.sin(pt.phase));
          ctx.save();
          ctx.globalAlpha = twinkle;
          ctx.fillStyle =
            effect === "EMBERS"
              ? pt.alt
                ? "#FF7A38"
                : "#FFD166"
              : pt.alt
                ? accentHex
                : secondaryHex;

          if (effect === "PETALS") {
            ctx.translate(pt.x, pt.y);
            ctx.rotate(pt.rot);
            ctx.beginPath();
            ctx.ellipse(0, 0, pt.r * 1.6, pt.r * 0.75, 0, 0, Math.PI * 2);
            ctx.fill();
          } else {
            ctx.beginPath();
            ctx.arc(pt.x, pt.y, pt.r, 0, Math.PI * 2);
            ctx.fill();
            if (effect === "SPARKLES" || effect === "COSMIC") {
              ctx.globalAlpha = twinkle * 0.35;
              ctx.beginPath();
              ctx.arc(pt.x, pt.y, pt.r * 2.5, 0, Math.PI * 2);
              ctx.fill();
            }
          }
          ctx.restore();
        }
      }
      raf = requestAnimationFrame(tick);
    };

    raf = requestAnimationFrame(tick);
    return () => {
      cancelAnimationFrame(raf);
      ro.disconnect();
    };
  }, [effect, accentHex, secondaryHex, isPlaying, reduceAnimation, highPerformanceMode]);

  if (effect === "NONE" || reduceAnimation) return null;
  return (
    <canvas
      ref={canvasRef}
      className="absolute inset-0 w-full h-full pointer-events-none z-[5]"
      aria-hidden="true"
    />
  );
};

export const NowPlayingStudio: React.FC<NowPlayingStudioProps> = ({
  track,
  isPlaying,
  positionSec,
  durationSec,
  isFavorite = false,
  lyrics,
  visualMode,
  focus = "VISUAL",
  isLightTheme = false,
  accentHex,
  secondaryHex = "#0EA5E9",
  deepBgHex = "#0B1418",
  playerBgStyle = "GRADIENT",
  tonearmStyle = "REALISTIC",
  tonearmColor = "SILVER",
  playerParticles = "NONE",
  artworkCornerStyle = "ROUNDED",
  lyricsTextSize = "MEDIUM",
  lyricsHighlightStyle = "BRIGHT",
  onChangeFocus,
  audioEngine,
  remoteDeviceName,
  syncedLyricsEnabled = true,
  blurUnfocusedLyrics = true,
  autoRomanizeLyrics = true,
  reduceAnimation = false,
  reduceDynamicBlur = false,
  disableBlendEffects = false,
  artworkMeshBackground = true,
  squareVideoThumbnails = false,
  highPerformanceMode = false,
  showStatsForNerds = true,
  appLanguage = "English",
  onToggleFavorite,
  onOpenEq,
  onDownloadTrack,
  onToggleSyncedLyrics,
  onToggleRomanize,
  onClose,
  onOpenConnect,
  onOpenArtist,
  onSeek,
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const reactiveGlowRef = useRef<HTMLDivElement | null>(null);
  const peaksRef = useRef<number[]>(new Array(64).fill(0));
  const lyricsScrollRef = useRef<HTMLDivElement | null>(null);
  const activeLyricRef = useRef<HTMLButtonElement | null>(null);
  const prevTrackOrFocusRef = useRef<string>("");
  const [lyricsVisible, setLyricsVisible] = useState(true);

  const isFullLyrics = focus === "LYRICS";

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  // Music-reactive live bass/mid energy background pulse (direct DOM transform for 0 React re-renders!)
  useEffect(() => {
    if (playerBgStyle !== "REACTIVE" || disableBlendEffects || reduceAnimation) return;
    let raf = 0;
    let smoothEnergy = 0.15;
    let lastMs = 0;
    const minFrameMs = highPerformanceMode ? 20 : 40;

    const tick = (now: number) => {
      if (now - lastMs >= minFrameMs) {
        lastMs = now;
        const bars = isPlaying ? audioEngine.sampleSpectrum64() : null;
        let bass = 0.12;
        if (bars) {
          let sum = 0;
          for (let i = 0; i < 12; i++) sum += bars[i] || 0;
          bass = sum / 12;
        }
        smoothEnergy = smoothEnergy * 0.8 + bass * 0.2;
        const el = reactiveGlowRef.current;
        if (el) {
          const scale = 1 + smoothEnergy * 0.42;
          const opacity = Math.min(0.85, 0.28 + smoothEnergy * 0.72);
          el.style.transform = `scale(${scale.toFixed(3)})`;
          el.style.opacity = opacity.toFixed(3);
        }
      }
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [playerBgStyle, disableBlendEffects, reduceAnimation, isPlaying, highPerformanceMode, audioEngine]);

  useEffect(() => {
    if (visualMode !== "SPECTRUM") return;
    const drawFrame = () => {
      const canvas = canvasRef.current;
      if (!canvas) return;
      const ctx = canvas.getContext("2d");
      if (!ctx) return;
      const w = canvas.width;
      const h = canvas.height;
      ctx.clearRect(0, 0, w, h);

      const bars = isPlaying && !reduceAnimation ? audioEngine.sampleSpectrum64() : new Array(64).fill(0.03);
      const barW = w / 64;
      for (let i = 0; i < 64; i++) {
        const val = isPlaying && !reduceAnimation ? Math.max(0.03, bars[i]) : 0.03;
        peaksRef.current[i] = Math.max(val, peaksRef.current[i] - 0.014);
        const barH = val * (h * 0.78);
        const peakY = h - peaksRef.current[i] * (h * 0.78) - 8;

        const grad = ctx.createLinearGradient(0, h - barH, 0, h);
        grad.addColorStop(0, accentHex);
        grad.addColorStop(1, "rgba(255, 255, 255, 0.14)");
        ctx.fillStyle = grad;

        const x = i * barW + 2;
        const bw = Math.max(2, barW - 4);
        ctx.beginPath();
        ctx.roundRect(x, h - barH, bw, barH, 3);
        ctx.fill();

        ctx.fillStyle = "rgba(255,255,255,0.85)";
        ctx.fillRect(x, Math.max(4, peakY), bw, 2.5);
      }
    };

    drawFrame();
    if (!isPlaying || reduceAnimation) return;

    let raf = 0;
    let lastMs = 0;
    const minFrameMs = highPerformanceMode ? 16 : 33;
    const loop = (now: number) => {
      if (now - lastMs >= minFrameMs) {
        lastMs = now;
        drawFrame();
      }
      raf = requestAnimationFrame(loop);
    };
    raf = requestAnimationFrame(loop);
    return () => cancelAnimationFrame(raf);
  }, [visualMode, isPlaying, reduceAnimation, highPerformanceMode, audioEngine, accentHex, isFullLyrics]);

  const activeLyricIdx = syncedLyricsEnabled
    ? lyrics.reduce((acc, line, idx) => (line.timeSec <= positionSec ? idx : acc), -1)
    : -1;

  // Container-scoped scrolling ONLY (never scrollIntoView!) so the Vinyl/Visualizer NEVER shifts when lyrics advance
  useEffect(() => {
    const canScroll = isFullLyrics || lyricsVisible;
    if (!canScroll || !syncedLyricsEnabled || activeLyricIdx < 0) return;
    const container = lyricsScrollRef.current;
    const el = activeLyricRef.current;
    if (!container || !el) return;

    const ctxKey = `${track.id}:${focus}`;
    const instant = reduceAnimation || prevTrackOrFocusRef.current !== ctxKey;
    prevTrackOrFocusRef.current = ctxKey;

    const cRect = container.getBoundingClientRect();
    const eRect = el.getBoundingClientRect();
    const targetTop =
      container.scrollTop + (eRect.top - cRect.top) - (container.clientHeight / 2 - eRect.height / 2);

    container.scrollTo({
      top: Math.max(0, targetTop),
      behavior: instant ? "auto" : "smooth",
    });
  }, [activeLyricIdx, track.id, syncedLyricsEnabled, reduceAnimation, lyricsVisible, isFullLyrics, focus]);

  const totalDuration = durationSec && durationSec > 0 ? durationSec : track.durationSec || 0;
  const playbackProgress = totalDuration > 0 ? Math.max(0, Math.min(1, positionSec / totalDuration)) : 0.25;

  const spinClass = isPlaying && !reduceAnimation ? "animate-vinyl" : "animate-vinyl-paused";
  const videoWide = Boolean(track.isVideo && !squareVideoThumbnails);
  const artRadiusClass =
    artworkCornerStyle === "SQUARE"
      ? "rounded-md"
      : artworkCornerStyle === "CIRCULAR"
        ? "rounded-full"
        : "rounded-2xl";

  const fullLyricsActiveSize =
    lyricsTextSize === "SMALL"
      ? "text-2xl sm:text-3xl lg:text-[36px]"
      : lyricsTextSize === "LARGE"
        ? "text-4xl sm:text-5xl lg:text-[56px]"
        : "text-3xl sm:text-4xl lg:text-[46px]";
  const fullLyricsIdleSize =
    lyricsTextSize === "SMALL"
      ? "text-lg sm:text-xl lg:text-[22px]"
      : lyricsTextSize === "LARGE"
        ? "text-2xl sm:text-3xl lg:text-[34px]"
        : "text-xl sm:text-2xl lg:text-[28px]";

  const splitLyricsActiveSize =
    lyricsTextSize === "SMALL"
      ? "text-lg lg:text-[19px]"
      : lyricsTextSize === "LARGE"
        ? "text-2xl lg:text-[26px]"
        : "text-xl lg:text-[22px]";
  const splitLyricsIdleSize =
    lyricsTextSize === "SMALL"
      ? "text-[13.5px] lg:text-sm"
      : lyricsTextSize === "LARGE"
        ? "text-[17px] lg:text-lg"
        : "text-[15px] lg:text-base";

  const specPills = useMemo(() => {
    const pills: string[] = [];
    pills.push(track.source === "LOCAL" ? "LOCAL" : track.isHiRes ? "LOSSLESS" : "STREAM");
    const parts = (track.codecLabel || "")
      .split("·")
      .map((p) => p.trim())
      .filter(Boolean);
    for (const p of parts) {
      if (!pills.includes(p.toUpperCase())) pills.push(p);
    }
    if (track.sampleRateHz && !parts.some((p) => /khz/i.test(p))) {
      pills.push(`${(track.sampleRateHz / 1000).toFixed(1)} kHz`);
    }
    return pills.slice(0, 5);
  }, [track]);

  const splitDiscStyle: React.CSSProperties = {
    width: lyricsVisible
      ? "clamp(350px, min(70vh, 47vw), 670px)"
      : "clamp(410px, min(76vh, 62vw), 740px)",
    height: lyricsVisible
      ? "clamp(350px, min(70vh, 47vw), 670px)"
      : "clamp(410px, min(76vh, 62vw), 740px)",
  };

  const backgroundDiscStyle: React.CSSProperties = {
    width: "clamp(440px, min(78vh, 68vw), 760px)",
    height: "clamp(440px, min(78vh, 68vw), 760px)",
  };

  const renderPlayerBackground = () => {
    if (disableBlendEffects || playerBgStyle === "SOLID") {
      return null;
    }

    const safeArtUrl = track.artworkUrl ? track.artworkUrl.replace(/"/g, "%22") : "";

    if (isLightTheme) {
      if (playerBgStyle === "BLURRED_ART" && safeArtUrl) {
        return (
          <>
            <div
              className={`absolute inset-0 bg-cover bg-center pointer-events-none transition-all duration-700 ${
                reduceDynamicBlur
                  ? "opacity-20 scale-105"
                  : "opacity-40 blur-[70px] saturate-150 brightness-110 scale-125"
              }`}
              style={{ backgroundImage: `url("${safeArtUrl}")` }}
            />
            <div
              className="absolute inset-0 pointer-events-none"
              style={{
                background:
                  "radial-gradient(circle at 50% 50%, rgba(255,255,255,0.48) 0%, rgba(246,247,251,0.82) 66%, rgba(242,243,248,0.94) 100%)",
              }}
            />
          </>
        );
      }

      if (playerBgStyle === "GRADIENT") {
        return (
          <>
            {safeArtUrl && artworkMeshBackground && (
              <div
                className={`absolute inset-0 bg-cover bg-center pointer-events-none ${
                  reduceDynamicBlur ? "opacity-10 scale-105" : "opacity-22 blur-[100px] saturate-150 scale-125"
                }`}
                style={{ backgroundImage: `url("${safeArtUrl}")` }}
              />
            )}
            <div
              className="absolute inset-0 pointer-events-none transition-all duration-700"
              style={{
                background: `radial-gradient(circle at ${isFullLyrics ? "50% 38%" : "72% 46%"}, ${accentHex}2A 0%, transparent 52%), radial-gradient(circle at 18% 82%, ${secondaryHex}24 0%, transparent 56%), linear-gradient(145deg, rgba(255,255,255,0.84) 0%, rgba(244,245,250,0.9) 56%, rgba(235,237,245,0.95) 100%)`,
              }}
            />
          </>
        );
      }

      if (playerBgStyle === "REACTIVE") {
        return (
          <>
            <div
              ref={reactiveGlowRef}
              className="absolute inset-[-15%] pointer-events-none transition-opacity duration-150"
              style={{
                background: `radial-gradient(circle at ${isFullLyrics ? "50% 50%" : "68% 50%"}, ${accentHex}44 0%, ${secondaryHex}28 34%, transparent 66%)`,
                opacity: 0.42,
                willChange: "transform, opacity",
              }}
            />
            <div
              className="absolute inset-0 pointer-events-none"
              style={{
                background:
                  "linear-gradient(180deg, rgba(255,255,255,0.52) 0%, rgba(244,245,250,0.78) 55%, rgba(238,240,247,0.95) 100%)",
              }}
            />
          </>
        );
      }

      if (playerBgStyle === "SPOTLIGHT") {
        return (
          <div
            className="absolute inset-0 pointer-events-none transition-all duration-700"
            style={{
              background: `conic-gradient(from 156deg at ${isFullLyrics ? "50% -10%" : "68% -10%"}, transparent 0deg, ${accentHex}22 16deg, rgba(255,255,255,0.65) 24deg, ${accentHex}1C 32deg, transparent 50deg), radial-gradient(circle at ${isFullLyrics ? "50% 48%" : "68% 50%"}, rgba(255,255,255,0.55) 0%, rgba(240,242,248,0.92) 58%, #EAEBF2 100%)`,
            }}
          />
        );
      }

      return (
        <div
          className="absolute inset-0 pointer-events-none transition-all duration-700"
          style={{
            background: `radial-gradient(circle at ${isFullLyrics ? "50% 50%" : "68% 52%"}, ${accentHex}18 0%, rgba(245,246,250,0.88) 50%, #F2F3F8 100%)`,
          }}
        />
      );
    }

    if (playerBgStyle === "BLURRED_ART" && safeArtUrl) {
      return (
        <>
          <div
            className={`absolute inset-0 bg-cover bg-center pointer-events-none transition-all duration-700 ${
              reduceDynamicBlur
                ? "opacity-25 scale-105"
                : "opacity-55 blur-[64px] saturate-150 brightness-[0.62] scale-125"
            }`}
            style={{ backgroundImage: `url("${safeArtUrl}")` }}
          />
          <div
            className="absolute inset-0 pointer-events-none"
            style={{
              background:
                "radial-gradient(circle at 50% 50%, rgba(5,5,7,0.28) 0%, rgba(5,5,7,0.68) 65%, rgba(4,4,6,0.92) 100%)",
            }}
          />
        </>
      );
    }

    if (playerBgStyle === "GRADIENT") {
      return (
        <>
          {safeArtUrl && artworkMeshBackground && (
            <div
              className={`absolute inset-0 bg-cover bg-center pointer-events-none ${
                reduceDynamicBlur ? "opacity-10 scale-105" : "opacity-22 blur-[110px] scale-125"
              }`}
              style={{ backgroundImage: `url("${safeArtUrl}")` }}
            />
          )}
          <div
            className="absolute inset-0 pointer-events-none transition-all duration-700"
            style={{
              background: `radial-gradient(circle at ${isFullLyrics ? "50% 38%" : "72% 46%"}, ${accentHex}40 0%, transparent 52%), radial-gradient(circle at 18% 82%, ${secondaryHex}36 0%, transparent 56%), linear-gradient(145deg, ${deepBgHex} 0%, #07070B 56%, #040406 100%)`,
            }}
          />
        </>
      );
    }

    if (playerBgStyle === "REACTIVE") {
      return (
        <>
          <div
            ref={reactiveGlowRef}
            className="absolute inset-[-15%] pointer-events-none transition-opacity duration-150"
            style={{
              background: `radial-gradient(circle at ${isFullLyrics ? "50% 50%" : "68% 50%"}, ${accentHex}58 0%, ${secondaryHex}30 34%, transparent 66%)`,
              opacity: 0.42,
              willChange: "transform, opacity",
            }}
          />
          <div
            className="absolute inset-0 pointer-events-none"
            style={{
              background: `linear-gradient(180deg, ${deepBgHex}AA 0%, rgba(5,5,7,0.72) 55%, rgba(4,4,6,0.96) 100%)`,
            }}
          />
        </>
      );
    }

    if (playerBgStyle === "SPOTLIGHT") {
      return (
        <div
          className="absolute inset-0 pointer-events-none transition-all duration-700"
          style={{
            background: `conic-gradient(from 156deg at ${isFullLyrics ? "50% -10%" : "68% -10%"}, transparent 0deg, ${accentHex}30 16deg, rgba(255,255,255,0.14) 24deg, ${accentHex}24 32deg, transparent 50deg), radial-gradient(circle at ${isFullLyrics ? "50% 48%" : "68% 50%"}, ${accentHex}28 0%, rgba(5,5,7,0.88) 54%, #030305 100%)`,
          }}
        />
      );
    }

    // SUBTLE
    return (
      <div
        className="absolute inset-0 pointer-events-none transition-all duration-700"
        style={{
          background: `radial-gradient(circle at ${isFullLyrics ? "50% 50%" : "68% 52%"}, ${accentHex}1A 0%, rgba(5,5,7,0.82) 48%, rgba(4,4,6,0.98) 100%)`,
        }}
      />
    );
  };

  const renderVisualizerDeck = (discStyle: React.CSSProperties, modeOverride?: VisualMode) => {
    const activeMode = modeOverride || visualMode;

    if (activeMode === "VINYL") {
      return (
        <div
          className="relative flex items-center justify-center shrink-0 transition-all duration-500"
          style={discStyle}
        >
          <div
            className="absolute inset-[6%] rounded-full blur-3xl opacity-35 pointer-events-none"
            style={{
              background: `radial-gradient(circle, ${accentHex}55 0%, transparent 70%)`,
            }}
          />
          <div
            className="relative w-full h-full rounded-full flex items-center justify-center"
            style={{
              boxShadow: isLightTheme
                ? "0 30px 72px rgba(17, 18, 24, 0.24), 0 12px 28px rgba(17, 18, 24, 0.14), 0 0 0 1.5px rgba(17,18,24,0.12)"
                : "0 40px 95px rgba(0, 0, 0, 0.92), 0 14px 32px rgba(0, 0, 0, 0.8), 0 0 0 1.5px rgba(255,255,255,0.12)",
              background: "#0B0B0E",
            }}
          >
            <div
              className={`relative w-full h-full rounded-full overflow-hidden ${spinClass}`}
              style={{
                boxShadow: "inset 0 0 0 5px #0B0C10, inset 0 0 14px rgba(0,0,0,0.85)",
              }}
            >
              <ArtworkImg
                src={track.artworkUrl}
                alt={track.title}
                className="w-full h-full object-cover scale-[1.02]"
              />
              <div
                className="absolute inset-0 rounded-full pointer-events-none"
                style={{
                  backgroundImage:
                    "repeating-radial-gradient(circle at center, rgba(0,0,0,0.30) 0px, rgba(0,0,0,0.30) 1px, rgba(255,255,255,0.06) 1.6px, transparent 2.4px, transparent 3.4px)",
                  mixBlendMode: "multiply",
                }}
              />
              <div
                className="absolute inset-0 rounded-full pointer-events-none opacity-45"
                style={{
                  backgroundImage:
                    "repeating-radial-gradient(circle at center, transparent 0px, transparent 2px, rgba(255,255,255,0.11) 2.6px, transparent 3.6px)",
                }}
              />
              <div
                className="absolute inset-0 rounded-full pointer-events-none"
                style={{
                  background:
                    "radial-gradient(circle, transparent 31.2%, rgba(0,0,0,0.42) 31.8%, rgba(255,255,255,0.12) 32.3%, transparent 33.2%, transparent 56%, rgba(0,0,0,0.22) 56.5%, transparent 57.3%, transparent 78%, rgba(0,0,0,0.22) 78.5%, transparent 79.3%, transparent 96.5%, rgba(0,0,0,0.68) 98.8%, rgba(255,255,255,0.16) 100%)",
                }}
              />
              <div
                className="absolute inset-[34%] rounded-full pointer-events-none"
                style={{
                  boxShadow:
                    "inset 0 1px 2px rgba(255,255,255,0.22), 0 0 0 1px rgba(0,0,0,0.45)",
                }}
              />
            </div>

            <div
              className="absolute inset-0 rounded-full pointer-events-none"
              style={{
                background:
                  "conic-gradient(from -32deg at 50% 50%, rgba(255,255,255,0.0) 0deg, rgba(255,255,255,0.22) 24deg, rgba(255,255,255,0.06) 44deg, rgba(255,255,255,0.0) 76deg, rgba(255,255,255,0.0) 156deg, rgba(255,255,255,0.18) 196deg, rgba(255,255,255,0.04) 222deg, rgba(255,255,255,0.0) 265deg, rgba(255,255,255,0.0) 360deg)",
                mixBlendMode: "screen",
              }}
            />
            <div
              className="absolute inset-0 rounded-full pointer-events-none"
              style={{
                boxShadow:
                  "inset 1px 1.5px 2px rgba(255,255,255,0.28), inset -2px -3px 6px rgba(0,0,0,0.75)",
              }}
            />

            <div className="absolute inset-0 m-auto w-[6.2%] h-[6.2%] rounded-full bg-[#090A0D] border-[2.5px] border-white/25 shadow-[inset_0_2px_6px_rgba(0,0,0,0.95),0_2px_8px_rgba(0,0,0,0.85)] flex items-center justify-center pointer-events-none">
              <div
                className="w-[46%] h-[46%] rounded-full"
                style={{
                  background:
                    "radial-gradient(circle at 32% 30%, #FFFFFF 0%, #CBD5E1 42%, #475569 85%, #1E293B 100%)",
                }}
              />
            </div>
          </div>

          <RealisticTonearm
            isPlaying={isPlaying}
            progress={playbackProgress}
            accentHex={accentHex}
            tonearmStyle={tonearmStyle}
            tonearmColor={tonearmColor}
            reduceAnimation={reduceAnimation}
          />
        </div>
      );
    }

    if (activeMode === "CLASSIC_VINYL") {
      return (
        <div
          className="relative flex items-center justify-center shrink-0 transition-all duration-500"
          style={discStyle}
        >
          <div
            className="relative w-full h-full rounded-full flex items-center justify-center"
            style={{
              boxShadow: isLightTheme
                ? "0 30px 72px rgba(17, 18, 24, 0.26), 0 12px 28px rgba(17, 18, 24, 0.15), 0 0 0 1.5px rgba(17,18,24,0.14)"
                : "0 40px 95px rgba(0, 0, 0, 0.94), 0 14px 32px rgba(0, 0, 0, 0.85), 0 0 0 1.5px rgba(255,255,255,0.14)",
              background: "#070709",
            }}
          >
            <div
              className={`relative w-full h-full rounded-full overflow-hidden flex items-center justify-center ${spinClass}`}
              style={{
                background:
                  "radial-gradient(circle, #0D0E12 0%, #090A0D 33%, #14151B 35%, #07080A 52%, #13151B 53.5%, #08090C 73%, #15171F 74.5%, #08090C 95%, #1D2029 98.5%, #090A0D 100%)",
              }}
            >
              <div
                className="absolute inset-0 rounded-full pointer-events-none"
                style={{
                  backgroundImage:
                    "repeating-radial-gradient(circle at center, rgba(255,255,255,0.055) 0px, rgba(0,0,0,0.45) 1px, rgba(255,255,255,0.03) 2px, transparent 3px)",
                }}
              />
              <div className="relative w-[37%] h-[37%] rounded-full overflow-hidden border-[3px] border-black/80 shadow-[0_0_0_2px_rgba(255,255,255,0.14),inset_0_0_12px_rgba(0,0,0,0.65)]">
                <ArtworkImg
                  src={track.artworkUrl}
                  alt={track.title}
                  className="w-full h-full object-cover"
                />
              </div>
            </div>

            <div
              className="absolute inset-0 rounded-full pointer-events-none"
              style={{
                background:
                  "conic-gradient(from -28deg at 50% 50%, rgba(255,255,255,0) 0deg, rgba(255,255,255,0.20) 22deg, rgba(255,255,255,0.04) 45deg, rgba(255,255,255,0) 80deg, rgba(255,255,255,0) 158deg, rgba(255,255,255,0.16) 198deg, rgba(255,255,255,0.03) 225deg, rgba(255,255,255,0) 268deg)",
              }}
            />
            <div
              className="absolute inset-0 rounded-full pointer-events-none"
              style={{
                boxShadow:
                  "inset 1.5px 1.5px 3px rgba(255,255,255,0.24), inset -2px -3px 6px rgba(0,0,0,0.8)",
              }}
            />

            <div className="absolute inset-0 m-auto w-[6.2%] h-[6.2%] rounded-full bg-[#090A0D] border-[2.5px] border-zinc-400/50 shadow-[inset_0_2px_6px_rgba(0,0,0,0.95)] flex items-center justify-center pointer-events-none">
              <div
                className="w-[48%] h-[48%] rounded-full"
                style={{
                  background:
                    "radial-gradient(circle at 32% 30%, #FFFFFF 0%, #CBD5E1 45%, #475569 85%, #1E293B 100%)",
                }}
              />
            </div>
          </div>

          <RealisticTonearm
            isPlaying={isPlaying}
            progress={playbackProgress}
            accentHex={accentHex}
            tonearmStyle={tonearmStyle}
            tonearmColor={tonearmColor}
            reduceAnimation={reduceAnimation}
          />
        </div>
      );
    }

    if (activeMode === "CD") {
      return (
        <div
          className="relative flex items-center justify-center shrink-0 transition-all duration-500"
          style={discStyle}
        >
          <div
            className="relative w-full h-full rounded-full flex items-center justify-center"
            style={{
              boxShadow: isLightTheme
                ? "0 30px 72px rgba(17, 18, 24, 0.22), 0 0 0 2px rgba(17,18,24,0.14)"
                : "0 40px 95px rgba(0, 0, 0, 0.92), 0 0 0 2px rgba(255,255,255,0.22)",
            }}
          >
            <div className={`relative w-full h-full rounded-full overflow-hidden ${spinClass}`}>
              <ArtworkImg
                src={track.artworkUrl}
                alt={track.title}
                className="w-full h-full object-cover scale-[1.02]"
              />
              <div
                className="absolute inset-0 rounded-full pointer-events-none opacity-35"
                style={{
                  backgroundImage:
                    "repeating-radial-gradient(circle at center, rgba(255,255,255,0.08) 0px, transparent 1.5px, transparent 4px)",
                }}
              />
            </div>

            <div
              className="absolute inset-0 rounded-full pointer-events-none"
              style={{
                background:
                  "conic-gradient(from -35deg at 50% 50%, rgba(255,255,255,0) 0deg, rgba(56,189,248,0.22) 18deg, rgba(255,255,255,0.34) 30deg, rgba(244,114,182,0.22) 44deg, rgba(250,204,21,0.16) 56deg, rgba(255,255,255,0) 82deg, rgba(255,255,255,0) 168deg, rgba(168,85,247,0.20) 194deg, rgba(255,255,255,0.28) 210deg, rgba(45,212,191,0.20) 226deg, rgba(255,255,255,0) 260deg)",
                mixBlendMode: "screen",
              }}
            />
            <div
              className="absolute inset-0 rounded-full pointer-events-none"
              style={{
                boxShadow:
                  "inset 0 0 0 4px rgba(255,255,255,0.22), inset 0 0 12px rgba(255,255,255,0.16)",
              }}
            />

            <div
              className="absolute inset-0 m-auto w-[31%] h-[31%] rounded-full pointer-events-none flex items-center justify-center"
              style={{
                background:
                  "radial-gradient(circle, transparent 48%, rgba(226,232,240,0.45) 52%, rgba(255,255,255,0.75) 66%, rgba(148,163,184,0.5) 86%, rgba(15,23,42,0.7) 100%)",
                boxShadow:
                  "inset 0 0 10px rgba(0,0,0,0.55), 0 0 0 1.5px rgba(255,255,255,0.38)",
                backdropFilter: "blur(6px)",
              }}
            >
              <div
                className={`w-[46%] h-[46%] rounded-full border-[3px] ${
                  isLightTheme
                    ? "bg-[#F3F4F8] border-black/15 shadow-[inset_0_3px_8px_rgba(17,18,24,0.22)]"
                    : "bg-[#050507] border-white/30 shadow-[inset_0_4px_12px_rgba(0,0,0,0.95)]"
                }`}
              />
            </div>
          </div>
        </div>
      );
    }

    if (activeMode === "CASSETTE") {
      return (
        <div className="w-[440px] max-w-[92%] h-72 rounded-2xl bg-gradient-to-b from-[#23242B] to-[#121318] border border-white/15 shadow-[0_32px_80px_rgba(0,0,0,0.85)] p-6 flex flex-col justify-between relative">
          <div className="h-16 rounded-lg bg-[#F5F2EB] text-black px-4 py-2.5 flex items-center justify-between">
            <div className="min-w-0">
              <div className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">
                AUDRA TYPE IV · METAL MASTER
              </div>
              <div className="text-base font-extrabold truncate">{track.title}</div>
            </div>
            <ArtworkImg src={track.artworkUrl} alt="" className="w-10 h-10 rounded-md object-cover shrink-0" />
          </div>
          <div className="flex items-center justify-around bg-black/75 rounded-xl py-5 px-8 border border-white/10">
            {[0, 1].map((reel) => (
              <div
                key={reel}
                className={`w-20 h-20 rounded-full border-4 border-zinc-500 bg-zinc-900 flex items-center justify-center ${spinClass}`}
              >
                <div className="w-6 h-6 rounded-full border-2 border-dashed border-white/75" />
              </div>
            ))}
          </div>
          <div className="flex items-center justify-between text-[10px] font-mono text-zinc-400 px-2">
            <span>{showStatsForNerds ? `SIDE A · ${track.codecLabel}` : "SIDE A"}</span>
            <span>AUDRA STUDIO</span>
          </div>
        </div>
      );
    }

    if (activeMode === "SPECTRUM") {
      return (
        <div className="w-full max-w-2xl flex flex-col items-center gap-7 px-4">
          <div
            className={`${
              videoWide ? "w-[420px] aspect-video" : "w-64 h-64"
            } ${artRadiusClass} overflow-hidden shadow-[0_28px_70px_rgba(0,0,0,0.85)] border border-white/15`}
          >
            <ArtworkImg src={track.artworkUrl} alt={track.title} className="w-full h-full object-cover" />
          </div>
          <canvas ref={canvasRef} width={640} height={180} className="w-full h-[180px]" />
        </div>
      );
    }

    return (
      <div
        className={`${artRadiusClass} overflow-hidden shadow-[0_38px_90px_rgba(0,0,0,0.9)] border border-white/15`}
        style={
          videoWide
            ? { width: "clamp(380px, 50vw, 680px)", aspectRatio: "16 / 9" }
            : discStyle
        }
      >
        <ArtworkImg src={track.artworkUrl} alt={track.title} className="w-full h-full object-cover" />
      </div>
    );
  };

  const activeLyricStyle = (isFull: boolean): React.CSSProperties => {
    const primaryInk = isLightTheme ? "#111218" : "#FFFFFF";
    if (lyricsHighlightStyle === "ACCENT_GLOW") {
      return {
        color: accentHex,
        textShadow: isLightTheme
          ? `0 2px 18px ${accentHex}44`
          : isFull
            ? `0 0 38px ${accentHex}85, 0 2px 18px rgba(0,0,0,0.85)`
            : `0 0 24px ${accentHex}75`,
      };
    }
    if (lyricsHighlightStyle === "PILL") {
      return {
        color: primaryInk,
        backgroundColor: `${accentHex}24`,
        border: `1px solid ${accentHex}55`,
        borderRadius: "14px",
        padding: isFull ? "12px 24px" : "8px 14px",
        textShadow: isLightTheme ? "none" : `0 0 24px ${accentHex}55`,
      };
    }
    return {
      color: primaryInk,
      textShadow: isLightTheme
        ? `0 2px 16px ${accentHex}33`
        : isFull
          ? `0 0 38px ${accentHex}75, 0 2px 18px rgba(0,0,0,0.85)`
          : `0 0 24px ${accentHex}66`,
    };
  };

  return (
    <div
      className={`audra-studio-stage absolute inset-0 z-40 rounded-xl overflow-hidden flex flex-col ${
        isLightTheme ? "bg-[#F5F6FA] text-[#111218]" : "bg-[#050507] text-white"
      }`}
    >
      {/* Dynamic Player Background (Gradient, Blurred Art, Music Reactive, Spotlight, Subtle, Solid) */}
      {renderPlayerBackground()}

      {/* Optional Ambient Particles Layer */}
      <StudioParticlesCanvas
        effect={playerParticles}
        accentHex={accentHex}
        secondaryHex={secondaryHex}
        isPlaying={isPlaying}
        reduceAnimation={reduceAnimation}
        highPerformanceMode={highPerformanceMode}
      />

      {/* Minimal Studio Top Bar — single clean (X) close button; bottom PlayerBar handles Visualizer/Lyrics/EQ/Like */}
      <div className="relative z-30 flex items-center justify-between px-7 pt-4 pb-2 gap-3 shrink-0">
        {isFullLyrics ? (
          <div className="flex items-center gap-3 min-w-0">
            <ArtworkImg
              src={track.artworkUrl}
              alt={track.title}
              className={`w-10 h-10 ${
                artworkCornerStyle === "CIRCULAR"
                  ? "rounded-full"
                  : artworkCornerStyle === "SQUARE"
                    ? "rounded-sm"
                    : "rounded-lg"
              } object-cover border border-white/15 shadow-lg shrink-0`}
            />
            <div className="min-w-0">
              <div className="text-sm font-bold text-white truncate">{track.title}</div>
              <div className="text-xs text-zinc-400 truncate">
                <ArtistLinks artist={track.artist} onOpenArtist={onOpenArtist} />
                {track.album ? <span className="text-zinc-500"> · {track.album}</span> : null}
              </div>
            </div>
          </div>
        ) : (
          <div className="flex items-center gap-2.5 text-xs font-semibold text-zinc-400">
            <span
              className={`w-2 h-2 rounded-full ${isPlaying && !reduceAnimation ? "animate-pulse" : ""}`}
              style={{ backgroundColor: accentHex }}
            />
            <span className="tracking-wide text-zinc-300">Now Playing</span>
          </div>
        )}

        <button
          onClick={onClose}
          className="w-9 h-9 rounded-full flex items-center justify-center bg-white/[0.08] hover:bg-white/[0.16] border border-white/[0.1] text-zinc-200 hover:text-white transition cursor-pointer shrink-0"
          title="Close (Esc)"
          aria-label="Close Studio"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      {/* ===================================================================== */}
      {/* MODE A: FULL-SCREEN CENTERED LYRICS + LOW-OPACITY CENTERED VINYL BG   */}
      {/* ===================================================================== */}
      {isFullLyrics ? (
        <div className="relative z-10 flex-1 min-h-0 flex flex-col items-center overflow-hidden">
          <div className="absolute inset-0 flex items-center justify-center pointer-events-none select-none overflow-hidden">
            <div className={isLightTheme ? "opacity-[0.16] scale-100 transition-opacity duration-500" : "opacity-[0.20] scale-100 transition-opacity duration-500"}>
              {renderVisualizerDeck(
                backgroundDiscStyle,
                visualMode === "CLASSIC_VINYL" || visualMode === "CD" ? visualMode : "VINYL"
              )}
            </div>
            <div
              className="absolute inset-0 pointer-events-none"
              style={{
                background: isLightTheme
                  ? "radial-gradient(circle at 50% 50%, rgba(245,246,250,0.28) 0%, rgba(245,246,250,0.64) 58%, rgba(245,246,250,0.92) 100%)"
                  : "radial-gradient(circle at 50% 50%, rgba(5,5,7,0.22) 0%, rgba(5,5,7,0.58) 58%, rgba(5,5,7,0.92) 100%)",
              }}
            />
          </div>

          <div
            ref={lyricsScrollRef}
            className="relative z-10 w-full max-w-4xl flex-1 min-h-0 overflow-y-auto no-scrollbar overscroll-contain lyrics-fade-mask px-6 sm:px-12 py-[34vh] flex flex-col items-center gap-6"
          >
            {lyrics.length === 0 ? (
              <div className="my-auto text-center space-y-2">
                <p className="text-2xl font-bold text-zinc-300">No synced lyrics found</p>
                <p className="text-sm text-zinc-500">
                  Play a track with available LRCLIB or sidecar `.lrc` lyrics to sing along.
                </p>
              </div>
            ) : (
              lyrics.map((line, i) => {
                const active = syncedLyricsEnabled && i === activeLyricIdx;
                const distance = activeLyricIdx >= 0 ? Math.abs(i - activeLyricIdx) : 0;
                const romanized = autoRomanizeLyrics ? romanizeLyricsLine(line.text) : "";
                return (
                  <button
                    key={`${line.timeSec}-${i}`}
                    ref={active ? activeLyricRef : undefined}
                    onClick={() => onSeek(line.timeSec)}
                    className={`w-full text-center transition-all duration-300 cursor-pointer px-4 ${
                      active
                        ? `${fullLyricsActiveSize} font-black tracking-tight leading-[1.16] scale-[1.03]`
                        : syncedLyricsEnabled
                          ? `${fullLyricsIdleSize} font-bold leading-snug ${
                              isLightTheme
                                ? "text-[#111218]/35 hover:text-[#111218]/80"
                                : "text-white/35 hover:text-white/85"
                            } ${
                              blurUnfocusedLyrics && activeLyricIdx >= 0 && distance >= 2
                                ? "blur-[0.7px] hover:blur-none opacity-65 hover:opacity-100"
                                : ""
                            }`
                          : `${fullLyricsIdleSize} font-bold leading-snug text-zinc-200 hover:text-white`
                    }`}
                    style={active ? activeLyricStyle(true) : undefined}
                  >
                    <div>{line.text}</div>
                    {romanized && (
                      <div
                        className={`text-sm sm:text-base font-medium mt-1.5 ${
                          active ? "opacity-95" : "opacity-55"
                        }`}
                        style={{ color: active ? accentHex : undefined }}
                      >
                        {romanized}
                      </div>
                    )}
                  </button>
                );
              })
            )}
          </div>

          {lyrics.length > 0 && (onToggleSyncedLyrics || onToggleRomanize) && (
            <div className="relative z-20 shrink-0 flex items-center justify-center gap-2 pb-4 pt-2">
              {onToggleSyncedLyrics && (
                <button
                  onClick={() => onToggleSyncedLyrics(!syncedLyricsEnabled)}
                  className="px-3 py-1 rounded-full text-[11px] font-semibold border transition cursor-pointer backdrop-blur-md"
                  style={
                    syncedLyricsEnabled
                      ? {
                          backgroundColor: `${accentHex}24`,
                          borderColor: `${accentHex}66`,
                          color: accentHex,
                        }
                      : {
                          backgroundColor: isLightTheme ? "rgba(17,18,24,0.05)" : "rgba(255,255,255,0.04)",
                          borderColor: isLightTheme ? "rgba(17,18,24,0.12)" : "rgba(255,255,255,0.12)",
                          color: isLightTheme ? "#585A6A" : "#A1A1AA",
                        }
                  }
                >
                  Synced
                </button>
              )}
              {onToggleRomanize && (
                <button
                  onClick={() => onToggleRomanize(!autoRomanizeLyrics)}
                  className="px-3 py-1 rounded-full text-[11px] font-semibold border transition cursor-pointer backdrop-blur-md"
                  style={
                    autoRomanizeLyrics
                      ? {
                          backgroundColor: `${accentHex}24`,
                          borderColor: `${accentHex}66`,
                          color: accentHex,
                        }
                      : {
                          backgroundColor: isLightTheme ? "rgba(17,18,24,0.05)" : "rgba(255,255,255,0.04)",
                          borderColor: isLightTheme ? "rgba(17,18,24,0.12)" : "rgba(255,255,255,0.12)",
                          color: isLightTheme ? "#585A6A" : "#A1A1AA",
                        }
                  }
                >
                  Romanized
                </button>
              )}
            </div>
          )}
        </div>
      ) : (
        /* ===================================================================== */
        /* MODE B: SPLIT-SCREEN OVERSIZE VINYL STUDIO + LOCKED SIDE LYRICS       */
        /* ===================================================================== */
        <div
          className={`relative z-10 flex-1 min-h-0 grid items-center px-7 lg:px-11 pb-5 gap-6 overflow-hidden ${
            lyricsVisible
              ? "grid-cols-1 md:grid-cols-[minmax(300px,0.78fr)_minmax(420px,1.22fr)]"
              : "grid-cols-1"
          }`}
        >
          <div
            className={`flex flex-col min-h-0 overflow-hidden ${
              lyricsVisible
                ? "h-full pt-2 pb-1 justify-between max-w-xl"
                : "absolute left-8 top-4 z-20 max-w-md pointer-events-auto"
            }`}
          >
            <div className="shrink-0 space-y-2.5">
              <div>
                <h1 className="text-2xl lg:text-[32px] font-extrabold text-white tracking-tight leading-tight line-clamp-2">
                  {track.title}
                </h1>
                <p className="text-sm text-zinc-400 mt-1 truncate">
                  <ArtistLinks artist={track.artist} onOpenArtist={onOpenArtist} />
                  {track.album ? <span className="text-zinc-500"> · {track.album}</span> : null}
                </p>
              </div>

              {showStatsForNerds && (
                <div className="flex flex-wrap items-center gap-1.5 pt-0.5">
                  {specPills.map((pill, idx) => (
                    <span
                      key={`${pill}-${idx}`}
                      className="px-2 py-0.5 rounded-md text-[10px] font-bold uppercase tracking-wider border"
                      style={{
                        backgroundColor: `${accentHex}18`,
                        borderColor: `${accentHex}45`,
                        color: accentHex,
                      }}
                    >
                      {pill}
                    </span>
                  ))}
                </div>
              )}

              {onDownloadTrack &&
                (track.youtubeVideoId || (track.streamUrl && !track.id.startsWith("rp_flac_"))) && (
                  <div className="flex flex-wrap items-center gap-2 pt-0.5">
                    <button
                      onClick={onDownloadTrack}
                      className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-[11px] font-semibold bg-white/[0.04] hover:bg-white/[0.1] border border-white/[0.12] text-zinc-300 transition cursor-pointer"
                    >
                      <Download className="w-3 h-3" />
                      Save offline
                    </button>
                  </div>
                )}

              <div className="max-w-md">
                <button
                  onClick={() => setLyricsVisible((v) => !v)}
                  className="w-full text-left px-3 py-1.5 rounded-md bg-white/[0.03] hover:bg-white/[0.07] border border-white/[0.08] text-[11.5px] font-medium text-zinc-400 hover:text-zinc-200 transition cursor-pointer"
                >
                  {lyricsVisible ? `Hide ${tr(appLanguage, "lyrics")}` : `Show ${tr(appLanguage, "lyrics")}`}
                </button>
              </div>
            </div>

            {lyricsVisible && (
              <>
                <div
                  ref={lyricsScrollRef}
                  className="flex-1 min-h-0 overflow-y-auto no-scrollbar overscroll-contain lyrics-fade-mask py-10 pr-3 flex flex-col gap-3.5"
                >
                  {lyrics.length === 0 ? (
                    <div className="my-auto text-sm text-zinc-500">
                      No synced lyrics found for this track yet.
                    </div>
                  ) : (
                    lyrics.map((line, i) => {
                      const active = syncedLyricsEnabled && i === activeLyricIdx;
                      const romanized = autoRomanizeLyrics ? romanizeLyricsLine(line.text) : "";
                      return (
                        <button
                          key={`${line.timeSec}-${i}`}
                          ref={active ? activeLyricRef : undefined}
                          onClick={() => onSeek(line.timeSec)}
                          className={`text-left transition-all duration-300 cursor-pointer leading-snug ${
                            active
                              ? `${splitLyricsActiveSize} font-extrabold tracking-tight`
                              : syncedLyricsEnabled
                                ? `text-zinc-500 hover:text-zinc-200 ${splitLyricsIdleSize} font-medium ${
                                    blurUnfocusedLyrics && activeLyricIdx >= 0
                                      ? "opacity-55 hover:opacity-100"
                                      : ""
                                  }`
                                : `text-zinc-300 hover:text-white ${splitLyricsIdleSize} font-medium`
                          }`}
                          style={active ? activeLyricStyle(false) : undefined}
                        >
                          <div>{line.text}</div>
                          {romanized && (
                            <div
                              className={`text-xs font-medium mt-0.5 ${active ? "opacity-90" : "opacity-55"}`}
                              style={{ color: active ? accentHex : undefined }}
                            >
                              {romanized}
                            </div>
                          )}
                        </button>
                      );
                    })
                  )}
                </div>

                <div className="shrink-0 flex items-center gap-2 pt-2 border-t border-white/[0.06]">
                  {onToggleSyncedLyrics && (
                    <button
                      onClick={() => onToggleSyncedLyrics(!syncedLyricsEnabled)}
                      className="px-2.5 py-0.5 rounded text-[10.5px] font-semibold border transition cursor-pointer"
                      style={
                        syncedLyricsEnabled
                          ? {
                              backgroundColor: `${accentHex}1F`,
                              borderColor: `${accentHex}55`,
                              color: accentHex,
                            }
                          : {
                              backgroundColor: "transparent",
                              borderColor: isLightTheme ? "rgba(17,18,24,0.14)" : "rgba(255,255,255,0.12)",
                              color: isLightTheme ? "#585A6A" : "#71717A",
                            }
                      }
                    >
                      Synced
                    </button>
                  )}
                  {onToggleRomanize && (
                    <button
                      onClick={() => onToggleRomanize(!autoRomanizeLyrics)}
                      className="px-2.5 py-0.5 rounded text-[10.5px] font-semibold border transition cursor-pointer"
                      style={
                        autoRomanizeLyrics
                          ? {
                              backgroundColor: `${accentHex}1F`,
                              borderColor: `${accentHex}55`,
                              color: accentHex,
                            }
                          : {
                              backgroundColor: "transparent",
                              borderColor: isLightTheme ? "rgba(17,18,24,0.14)" : "rgba(255,255,255,0.12)",
                              color: isLightTheme ? "#585A6A" : "#71717A",
                            }
                      }
                    >
                      Romanized
                    </button>
                  )}
                </div>
              </>
            )}
          </div>

          <div className="flex flex-col items-center justify-center min-h-0 h-full relative overflow-visible">
            {renderVisualizerDeck(splitDiscStyle)}
          </div>
        </div>
      )}
    </div>
  );
};
