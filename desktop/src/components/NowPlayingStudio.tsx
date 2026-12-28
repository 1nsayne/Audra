import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  AudioWaveform,
  CassetteTape,
  ChevronDown,
  Disc,
  Disc3,
  Download,
  Heart,
  Image as ImageIcon,
  Laptop2,
  Sliders,
} from "lucide-react";
import type { DesktopLyricLine, DesktopTrack, VisualMode } from "../types";
import type { AudraDesktopAudioEngine } from "../audio/audioEngine";
import { ArtworkImg } from "./UiPrimitives";
import { romanizeLyricsLine, tr } from "../utils/i18n";

interface NowPlayingStudioProps {
  track: DesktopTrack;
  isPlaying: boolean;
  positionSec: number;
  durationSec?: number;
  isFavorite?: boolean;
  lyrics: DesktopLyricLine[];
  visualMode: VisualMode;
  accentHex: string;
  onChangeVisualMode: (mode: VisualMode) => void;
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
  onSeek: (sec: number) => void;
}

/**
 * Photorealistic machined aluminum turntable tonearm.
 * - Fixed dark anodized gimbal housing with recessed brushed-silver swivel cup & hex bolts
 * - Rotating tubular aluminum wand, knurled rear counterweight, headshell & stylus
 * - Smoothly parks off-disc when paused and tracks from outer to inner groove as playback progresses
 */
const RealisticTonearm: React.FC<{
  isPlaying: boolean;
  progress: number;
  accentHex: string;
  reduceAnimation: boolean;
}> = ({ isPlaying, progress, accentHex, reduceAnimation }) => {
  const clampedProgress = Math.max(0, Math.min(1, Number.isFinite(progress) ? progress : 0));
  // Parked cleanly outside the record rim (-14deg); playing tracks outer groove (+7deg) -> inner groove (+23deg)
  const armAngleDeg = isPlaying ? 7 + clampedProgress * 16 : -14;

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
          {/* Dark anodized gimbal base */}
          <linearGradient id="audraGimbalHousing" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#2A2D35" />
            <stop offset="48%" stopColor="#14161B" />
            <stop offset="100%" stopColor="#08090C" />
          </linearGradient>
          {/* Brushed aluminum swivel well */}
          <radialGradient id="audraSwivelWell" cx="42%" cy="38%" r="60%">
            <stop offset="0%" stopColor="#F4F5F8" />
            <stop offset="42%" stopColor="#C4C8D0" />
            <stop offset="78%" stopColor="#7C818C" />
            <stop offset="100%" stopColor="#3B3F47" />
          </radialGradient>
          {/* Brushed cylindrical aluminum wand */}
          <linearGradient id="audraArmWand" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#7A7F8A" />
            <stop offset="28%" stopColor="#F8FAFC" />
            <stop offset="56%" stopColor="#D4D8E0" />
            <stop offset="84%" stopColor="#8E94A0" />
            <stop offset="100%" stopColor="#4B505A" />
          </linearGradient>
          {/* Rear knurled counterweight */}
          <linearGradient id="audraCounterweight" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#4A4E58" />
            <stop offset="30%" stopColor="#E5E7EB" />
            <stop offset="62%" stopColor="#9CA3AF" />
            <stop offset="100%" stopColor="#2D3038" />
          </linearGradient>
          {/* Matte machined headshell */}
          <linearGradient id="audraHeadshell" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#373A44" />
            <stop offset="50%" stopColor="#181A20" />
            <stop offset="100%" stopColor="#090A0E" />
          </linearGradient>
          {/* Realistic cast shadow onto the spinning record */}
          <filter id="audraArmShadow" x="-40%" y="-20%" width="180%" height="150%">
            <feDropShadow
              dx={isPlaying ? "-6" : "-12"}
              dy={isPlaying ? "9" : "18"}
              stdDeviation={isPlaying ? "5.5" : "10"}
              floodColor="#000000"
              floodOpacity={isPlaying ? "0.72" : "0.52"}
            />
          </filter>
          <filter id="audraBaseShadow" x="-30%" y="-20%" width="160%" height="150%">
            <feDropShadow dx="0" dy="10" stdDeviation="8" floodColor="#000000" floodOpacity="0.82" />
          </filter>
        </defs>

        {/* 1. FIXED OVAL GIMBAL BASE HOUSING (stays mounted to turntable deck) */}
        <g filter="url(#audraBaseShadow)">
          <rect
            x="64"
            y="24"
            width="68"
            height="108"
            rx="34"
            fill="url(#audraGimbalHousing)"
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
          {/* Top & bottom subtle hex mounting screws */}
          <circle cx="98" cy="39" r="3" fill="#464A54" stroke="#18191E" strokeWidth="1" />
          <circle cx="98" cy="117" r="3" fill="#464A54" stroke="#18191E" strokeWidth="1" />
          {/* Recessed brushed-silver turntable bearing cup */}
          <circle
            cx="98"
            cy="78"
            r="23"
            fill="url(#audraSwivelWell)"
            stroke="#15171C"
            strokeWidth="2.5"
          />
          <circle
            cx="98"
            cy="78"
            r="16"
            fill="none"
            stroke="rgba(20,22,28,0.45)"
            strokeWidth="1.5"
          />
          {/* Subtle anti-skate calibration ticks */}
          <path
            d="M 80 78 A 18 18 0 0 1 86 64"
            fill="none"
            stroke="rgba(15,17,22,0.55)"
            strokeWidth="1.2"
            strokeDasharray="2 2.5"
          />
          {/* Arm rest clip */}
          <rect
            x="114"
            y="108"
            width="10"
            height="6"
            rx="2"
            fill="#525763"
            stroke="#14161B"
            strokeWidth="1"
          />
        </g>

        {/* 2. ROTATING PRECISION TONEARM ASSEMBLY (pivots cleanly at cx=98, cy=78) */}
        <g
          filter="url(#audraArmShadow)"
          style={{
            transformOrigin: "98px 78px",
            transform: `rotate(${armAngleDeg}deg)`,
            transition: reduceAnimation
              ? "none"
              : "transform 850ms cubic-bezier(0.22, 1, 0.36, 1)",
          }}
        >
          {/* Rear knurled counterweight */}
          <rect
            x="90"
            y="26"
            width="16"
            height="24"
            rx="4"
            fill="url(#audraCounterweight)"
            stroke="rgba(255,255,255,0.22)"
            strokeWidth="1"
          />
          <line x1="91" y1="32" x2="105" y2="32" stroke="rgba(0,0,0,0.4)" strokeWidth="1" />
          <line x1="91" y1="38" x2="105" y2="38" stroke="rgba(0,0,0,0.4)" strokeWidth="1" />
          <line x1="91" y1="44" x2="105" y2="44" stroke="rgba(0,0,0,0.4)" strokeWidth="1" />

          {/* Rear counterweight shaft */}
          <rect x="94.5" y="48" width="7" height="20" fill="url(#audraArmWand)" />

          {/* Precision gimbal pivot yoke & center jewel screw */}
          <rect
            x="87"
            y="66"
            width="22"
            height="24"
            rx="6"
            fill="#2B2E36"
            stroke="rgba(255,255,255,0.25)"
            strokeWidth="1.2"
          />
          <circle cx="98" cy="78" r="7.5" fill="url(#audraSwivelWell)" stroke="#181A20" strokeWidth="1.5" />
          <circle cx="98" cy="78" r="2.6" fill="#181A20" />

          {/* Main brushed aluminum S-bend arm wand */}
          <path
            d="M 98 88 L 98 258 Q 98 286 82 312 L 66 338"
            fill="none"
            stroke="url(#audraArmWand)"
            strokeWidth="7.5"
            strokeLinecap="round"
          />
          {/* Crisp top metallic specular line along the tube */}
          <path
            d="M 96.5 90 L 96.5 258 Q 96.5 285 81 311 L 65.5 336"
            fill="none"
            stroke="rgba(255,255,255,0.72)"
            strokeWidth="1.6"
            strokeLinecap="round"
          />

          {/* Locking bayonet collar between wand and headshell */}
          <g transform="translate(66, 338) rotate(32)">
            <rect
              x="-6"
              y="-6"
              width="12"
              height="10"
              rx="2"
              fill="#B4BAC6"
              stroke="#1E2028"
              strokeWidth="1"
            />
            {/* Headshell finger lift hook */}
            <path
              d="M 8 10 Q 19 11 21 20"
              fill="none"
              stroke="#D1D5DB"
              strokeWidth="2.2"
              strokeLinecap="round"
            />
            {/* Machined headshell body */}
            <path
              d="M -9 4 L 9 4 L 11 32 Q 11 38 5 40 L -5 40 Q -11 38 -11 32 Z"
              fill="url(#audraHeadshell)"
              stroke="rgba(255,255,255,0.22)"
              strokeWidth="1.2"
            />
            {/* Mounting screw slots on headshell */}
            <rect x="-5.5" y="12" width="2.2" height="9" rx="1" fill="#8B92A0" />
            <rect x="3.3" y="12" width="2.2" height="9" rx="1" fill="#8B92A0" />
            {/* Phono cartridge tip & tiny accent LED/stylus glint */}
            <rect x="-5" y="34" width="10" height="8" rx="1.5" fill="#2A2D36" stroke="#0C0D11" strokeWidth="1" />
            <circle
              cx="0"
              cy="41"
              r="2.4"
              fill={isPlaying ? accentHex : "#A1A1AA"}
            />
          </g>
        </g>
      </svg>
    </div>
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
  accentHex,
  onChangeVisualMode,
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
  onSeek,
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const peaksRef = useRef<number[]>(new Array(64).fill(0));
  const activeLyricRef = useRef<HTMLButtonElement | null>(null);
  const [lyricsVisible, setLyricsVisible] = useState(true);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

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
  }, [visualMode, isPlaying, reduceAnimation, highPerformanceMode, audioEngine, accentHex]);

  const activeLyricIdx = syncedLyricsEnabled
    ? lyrics.reduce((acc, line, idx) => (line.timeSec <= positionSec ? idx : acc), -1)
    : -1;

  useEffect(() => {
    if (lyricsVisible && syncedLyricsEnabled && activeLyricIdx >= 0 && activeLyricRef.current) {
      activeLyricRef.current.scrollIntoView({
        behavior: reduceAnimation ? "auto" : "smooth",
        block: "center",
      });
    }
  }, [activeLyricIdx, track.id, syncedLyricsEnabled, reduceAnimation, lyricsVisible]);

  const totalDuration = durationSec && durationSec > 0 ? durationSec : track.durationSec || 0;
  const playbackProgress = totalDuration > 0 ? Math.max(0, Math.min(1, positionSec / totalDuration)) : 0.25;

  const spinClass = isPlaying && !reduceAnimation ? "animate-vinyl" : "animate-vinyl-paused";
  const videoWide = Boolean(track.isVideo && !squareVideoThumbnails);

  // Split codec spec into crisp studio pills matching the reference layout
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

  // Oversize responsive diameter: fills ~70vh on split screen and expands even larger when lyrics are hidden!
  const oversizeDiscStyle: React.CSSProperties = {
    width: lyricsVisible
      ? "clamp(350px, min(70vh, 47vw), 670px)"
      : "clamp(410px, min(76vh, 62vw), 740px)",
    height: lyricsVisible
      ? "clamp(350px, min(70vh, 47vw), 670px)"
      : "clamp(410px, min(76vh, 62vw), 740px)",
  };

  return (
    <div className="absolute inset-0 z-40 rounded-xl bg-[#050507] text-white overflow-hidden flex flex-col">
      {/* Subtle studio ambient backdrop (keeps rich pitch-black contrast like the reference) */}
      {track.artworkUrl && artworkMeshBackground && !disableBlendEffects && (
        <div
          className={`absolute inset-0 bg-cover bg-center pointer-events-none ${
            reduceDynamicBlur ? "opacity-10 scale-105" : "opacity-20 blur-[110px] scale-125"
          }`}
          style={{ backgroundImage: `url("${track.artworkUrl.replace(/"/g, "%22")}")` }}
        />
      )}
      {!disableBlendEffects && (
        <div
          className="absolute inset-0 pointer-events-none"
          style={{
            background: artworkMeshBackground
              ? `radial-gradient(circle at 68% 52%, ${accentHex}18 0%, rgba(5,5,7,0.72) 48%, rgba(4,4,6,0.96) 100%)`
              : "radial-gradient(circle at 68% 52%, rgba(255,255,255,0.04) 0%, rgba(4,4,6,0.96) 80%)",
          }}
        />
      )}

      {/* Minimal Studio Top Bar */}
      <div className="relative z-20 flex items-center justify-between px-7 pt-4 pb-1.5 gap-3 shrink-0">
        <div className="flex items-center gap-2.5 text-xs font-semibold text-zinc-400">
          <span
            className={`w-2 h-2 rounded-full ${isPlaying && !reduceAnimation ? "animate-pulse" : ""}`}
            style={{ backgroundColor: accentHex }}
          />
          <span className="tracking-wide text-zinc-300">Now Playing</span>
        </div>

        {/* Visualizer / Disc Style Switcher */}
        <div className="flex items-center gap-1 p-1 rounded-full bg-white/[0.05] backdrop-blur-md border border-white/[0.09] overflow-x-auto no-scrollbar">
          {(
            [
              { id: "VINYL", label: "Picture Vinyl", icon: <Disc3 className="w-3.5 h-3.5" /> },
              { id: "CLASSIC_VINYL", label: "Black LP", icon: <Disc3 className="w-3.5 h-3.5" /> },
              { id: "CD", label: "Oversize CD", icon: <Disc className="w-3.5 h-3.5" /> },
              { id: "CASSETTE", label: "Cassette", icon: <CassetteTape className="w-3.5 h-3.5" /> },
              { id: "SPECTRUM", label: "FFT", icon: <AudioWaveform className="w-3.5 h-3.5" /> },
              { id: "ARTWORK", label: "Art", icon: <ImageIcon className="w-3.5 h-3.5" /> },
            ] as { id: VisualMode; label: string; icon: React.ReactNode }[]
          ).map((m) => (
            <button
              key={m.id}
              onClick={() => onChangeVisualMode(m.id)}
              className="flex items-center gap-1.5 px-3 py-1 rounded-full text-[11.5px] font-semibold transition cursor-pointer whitespace-nowrap"
              style={
                visualMode === m.id
                  ? { backgroundColor: accentHex, color: "#000000" }
                  : { color: "#A1A1AA" }
              }
            >
              {m.icon}
              {m.label}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={onOpenConnect}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-full text-[11.5px] font-semibold transition cursor-pointer bg-white/[0.06] hover:bg-white/[0.12] border border-white/[0.08]"
            style={{ color: remoteDeviceName ? accentHex : "#E4E4E7" }}
          >
            <Laptop2 className="w-3.5 h-3.5" />
            <span className="hidden sm:inline">
              {remoteDeviceName ? remoteDeviceName : "Devices"}
            </span>
          </button>
          <button
            onClick={onClose}
            className="flex items-center gap-1 px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] border border-white/[0.09] text-[11.5px] font-bold text-white transition cursor-pointer"
          >
            <ChevronDown className="w-3.5 h-3.5" />
            Back
          </button>
        </div>
      </div>

      {/* Main Split-Screen Studio Stage */}
      <div
        className={`relative z-10 flex-1 min-h-0 grid items-center px-7 lg:px-11 pb-5 gap-6 overflow-hidden ${
          lyricsVisible
            ? "grid-cols-1 md:grid-cols-[minmax(300px,0.78fr)_minmax(420px,1.22fr)]"
            : "grid-cols-1"
        }`}
      >
        {/* LEFT COLUMN: Editorial Metadata + Spec Pills + Full-Height Synced Lyrics */}
        <div
          className={`flex flex-col min-h-0 ${
            lyricsVisible
              ? "h-full pt-2 pb-1 justify-between max-w-xl"
              : "absolute left-8 top-4 z-20 max-w-md pointer-events-auto"
          }`}
        >
          {/* Track Header & Pills */}
          <div className="shrink-0 space-y-2.5">
            <div>
              <h1 className="text-2xl lg:text-[32px] font-extrabold text-white tracking-tight leading-tight line-clamp-2">
                {track.title}
              </h1>
              <p className="text-sm text-zinc-400 mt-1 truncate">
                {track.artist}
                {track.album ? <span className="text-zinc-500"> · {track.album}</span> : null}
              </p>
            </div>

            {/* Crisp Audio Spec Pills (like STREAM · FLAC · 160k · 48 kHz) */}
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

            {/* Quick Action Pills Row (Liked | EQ | Download) */}
            <div className="flex flex-wrap items-center gap-2 pt-0.5">
              {onToggleFavorite && (
                <button
                  onClick={onToggleFavorite}
                  className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-[11px] font-bold border transition cursor-pointer"
                  style={
                    isFavorite
                      ? {
                          backgroundColor: `${accentHex}22`,
                          borderColor: `${accentHex}66`,
                          color: accentHex,
                        }
                      : {
                          backgroundColor: "rgba(255,255,255,0.04)",
                          borderColor: "rgba(255,255,255,0.12)",
                          color: "#D4D4D8",
                        }
                  }
                >
                  <Heart className={`w-3 h-3 ${isFavorite ? "fill-current" : ""}`} />
                  {isFavorite ? "Liked" : "Like"}
                </button>
              )}
              {onOpenEq && (
                <button
                  onClick={onOpenEq}
                  className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-[11px] font-semibold bg-white/[0.04] hover:bg-white/[0.1] border border-white/[0.12] text-zinc-300 transition cursor-pointer"
                >
                  <Sliders className="w-3 h-3" />
                  DSP / EQ
                </button>
              )}
              {onDownloadTrack && (track.youtubeVideoId || (track.streamUrl && !track.id.startsWith("rp_flac_"))) && (
                <button
                  onClick={onDownloadTrack}
                  className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md text-[11px] font-semibold bg-white/[0.04] hover:bg-white/[0.1] border border-white/[0.12] text-zinc-300 transition cursor-pointer"
                >
                  <Download className="w-3 h-3" />
                  Save
                </button>
              )}
            </div>

            {/* Hide / Show Lyrics Bar (just like reference!) */}
            <button
              onClick={() => setLyricsVisible((v) => !v)}
              className="w-full max-w-md text-left px-3 py-1.5 rounded-md bg-white/[0.03] hover:bg-white/[0.07] border border-white/[0.08] text-[11.5px] font-medium text-zinc-400 hover:text-zinc-200 transition cursor-pointer"
            >
              {lyricsVisible ? `Hide ${tr(appLanguage, "lyrics")}` : `Show ${tr(appLanguage, "lyrics")}`}
            </button>
          </div>

          {/* Seamless Edge-Faded Synced Lyrics Stream */}
          {lyricsVisible && (
            <>
              <div className="flex-1 min-h-0 overflow-y-auto no-scrollbar lyrics-fade-mask py-8 pr-3 flex flex-col gap-3.5">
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
                            ? "text-xl lg:text-[22px] font-extrabold tracking-tight"
                            : syncedLyricsEnabled
                              ? `text-zinc-500 hover:text-zinc-200 text-[15px] lg:text-base font-medium ${
                                  blurUnfocusedLyrics && activeLyricIdx >= 0
                                    ? "opacity-55 hover:opacity-100"
                                    : ""
                                }`
                              : "text-zinc-300 hover:text-white text-[15px] font-medium"
                        }`}
                        style={
                          active
                            ? {
                                color: "#FFFFFF",
                                textShadow: `0 0 24px ${accentHex}66`,
                              }
                            : undefined
                        }
                      >
                        <div>
                          {active ? (
                            <span
                              className="bg-clip-text"
                              style={{ color: "#FFFFFF" }}
                            >
                              <span style={{ color: accentHex }}>{line.text.split(" ").slice(0, 2).join(" ")}</span>
                              {line.text.split(" ").length > 2
                                ? ` ${line.text.split(" ").slice(2).join(" ")}`
                                : ""}
                            </span>
                          ) : (
                            line.text
                          )}
                        </div>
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

              {/* Compact Bottom Lyrics Pills */}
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
                            borderColor: "rgba(255,255,255,0.12)",
                            color: "#71717A",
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
                            borderColor: "rgba(255,255,255,0.12)",
                            color: "#71717A",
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

        {/* RIGHT STAGE: MASSIVE OVERSIZE PHOTOREALISTIC DISC / TURNTABLE */}
        <div className="flex flex-col items-center justify-center min-h-0 h-full relative">
          {/* 1. OVERSIZE PICTURE-DISC VINYL (Matches reference image!) */}
          {visualMode === "VINYL" && (
            <div
              className="relative flex items-center justify-center shrink-0 transition-all duration-500"
              style={oversizeDiscStyle}
            >
              {/* Subtle warm ambient platter under-glow */}
              <div
                className="absolute inset-[6%] rounded-full blur-3xl opacity-35 pointer-events-none"
                style={{
                  background: `radial-gradient(circle, ${accentHex}55 0%, transparent 70%)`,
                }}
              />

              {/* Physical Platter Rim Shadow */}
              <div
                className="relative w-full h-full rounded-full flex items-center justify-center"
                style={{
                  boxShadow:
                    "0 40px 95px rgba(0, 0, 0, 0.92), 0 14px 32px rgba(0, 0, 0, 0.8), 0 0 0 1.5px rgba(255,255,255,0.12)",
                  background: "#0B0B0E",
                }}
              >
                {/* SPINNING PICTURE-DISC RECORD */}
                <div
                  className={`relative w-full h-full rounded-full overflow-hidden ${spinClass}`}
                  style={{
                    boxShadow: "inset 0 0 0 5px #0B0C10, inset 0 0 14px rgba(0,0,0,0.85)",
                  }}
                >
                  {/* Full-bleed Album Art printed across entire vinyl disc */}
                  <ArtworkImg
                    src={track.artworkUrl}
                    alt={track.title}
                    className="w-full h-full object-cover scale-[1.02]"
                  />

                  {/* Micro-pressed concentric vinyl grooves etched across the picture disc */}
                  <div
                    className="absolute inset-0 rounded-full pointer-events-none"
                    style={{
                      backgroundImage:
                        "repeating-radial-gradient(circle at center, rgba(0,0,0,0.30) 0px, rgba(0,0,0,0.30) 1px, rgba(255,255,255,0.06) 1.6px, transparent 2.4px, transparent 3.4px)",
                      mixBlendMode: "multiply",
                    }}
                  />
                  {/* Subtle bright micro-groove highlights */}
                  <div
                    className="absolute inset-0 rounded-full pointer-events-none opacity-45"
                    style={{
                      backgroundImage:
                        "repeating-radial-gradient(circle at center, transparent 0px, transparent 2px, rgba(255,255,255,0.11) 2.6px, transparent 3.6px)",
                    }}
                  />

                  {/* Realistic track-separator lead bands & deadwax ring */}
                  <div
                    className="absolute inset-0 rounded-full pointer-events-none"
                    style={{
                      background:
                        "radial-gradient(circle, transparent 31.2%, rgba(0,0,0,0.42) 31.8%, rgba(255,255,255,0.12) 32.3%, transparent 33.2%, transparent 56%, rgba(0,0,0,0.22) 56.5%, transparent 57.3%, transparent 78%, rgba(0,0,0,0.22) 78.5%, transparent 79.3%, transparent 96.5%, rgba(0,0,0,0.68) 98.8%, rgba(255,255,255,0.16) 100%)",
                    }}
                  />

                  {/* Recessed subtle inner pressing ring (like real picture vinyl) */}
                  <div
                    className="absolute inset-[34%] rounded-full pointer-events-none"
                    style={{
                      boxShadow:
                        "inset 0 1px 2px rgba(255,255,255,0.22), 0 0 0 1px rgba(0,0,0,0.45)",
                    }}
                  />
                </div>

                {/* STATIC OVERHEAD STUDIO LIGHT SHEEN (does NOT rotate — true optical vinyl physics!) */}
                <div
                  className="absolute inset-0 rounded-full pointer-events-none"
                  style={{
                    background:
                      "conic-gradient(from -32deg at 50% 50%, rgba(255,255,255,0.0) 0deg, rgba(255,255,255,0.22) 24deg, rgba(255,255,255,0.06) 44deg, rgba(255,255,255,0.0) 76deg, rgba(255,255,255,0.0) 156deg, rgba(255,255,255,0.18) 196deg, rgba(255,255,255,0.04) 222deg, rgba(255,255,255,0.0) 265deg, rgba(255,255,255,0.0) 360deg)",
                    mixBlendMode: "screen",
                  }}
                />
                {/* Beveled glossy outer edge catch-light */}
                <div
                  className="absolute inset-0 rounded-full pointer-events-none"
                  style={{
                    boxShadow:
                      "inset 1px 1.5px 2px rgba(255,255,255,0.28), inset -2px -3px 6px rgba(0,0,0,0.75)",
                  }}
                />

                {/* Machined Center Spindle & Recessed Hole */}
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

              {/* Precision Machined Aluminum Tonearm */}
              <RealisticTonearm
                isPlaying={isPlaying}
                progress={playbackProgress}
                accentHex={accentHex}
                reduceAnimation={reduceAnimation}
              />
            </div>
          )}

          {/* 2. OVERSIZE CLASSIC 180G BLACK VINYL LP */}
          {visualMode === "CLASSIC_VINYL" && (
            <div
              className="relative flex items-center justify-center shrink-0 transition-all duration-500"
              style={oversizeDiscStyle}
            >
              <div
                className="relative w-full h-full rounded-full flex items-center justify-center"
                style={{
                  boxShadow:
                    "0 40px 95px rgba(0, 0, 0, 0.94), 0 14px 32px rgba(0, 0, 0, 0.85), 0 0 0 1.5px rgba(255,255,255,0.14)",
                  background: "#070709",
                }}
              >
                {/* Spinning 180g black pressed vinyl */}
                <div
                  className={`relative w-full h-full rounded-full overflow-hidden flex items-center justify-center ${spinClass}`}
                  style={{
                    background:
                      "radial-gradient(circle, #0D0E12 0%, #090A0D 33%, #14151B 35%, #07080A 52%, #13151B 53.5%, #08090C 73%, #15171F 74.5%, #08090C 95%, #1D2029 98.5%, #090A0D 100%)",
                  }}
                >
                  {/* Dense audiophile micro-grooves */}
                  <div
                    className="absolute inset-0 rounded-full pointer-events-none"
                    style={{
                      backgroundImage:
                        "repeating-radial-gradient(circle at center, rgba(255,255,255,0.055) 0px, rgba(0,0,0,0.45) 1px, rgba(255,255,255,0.03) 2px, transparent 3px)",
                    }}
                  />
                  {/* Printed Center Album Label (36% diameter) */}
                  <div
                    className="relative w-[37%] h-[37%] rounded-full overflow-hidden border-[3px] border-black/80 shadow-[0_0_0_2px_rgba(255,255,255,0.14),inset_0_0_12px_rgba(0,0,0,0.65)]"
                  >
                    <ArtworkImg
                      src={track.artworkUrl}
                      alt={track.title}
                      className="w-full h-full object-cover"
                    />
                  </div>
                </div>

                {/* Static anisotropic studio bowtie specular reflection */}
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

                {/* Center Spindle */}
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
                reduceAnimation={reduceAnimation}
              />
            </div>
          )}

          {/* 3. OVERSIZE PHOTOREALISTIC CD / SACD */}
          {visualMode === "CD" && (
            <div
              className="relative flex items-center justify-center shrink-0 transition-all duration-500"
              style={oversizeDiscStyle}
            >
              <div
                className="relative w-full h-full rounded-full flex items-center justify-center"
                style={{
                  boxShadow:
                    "0 40px 95px rgba(0, 0, 0, 0.92), 0 0 0 2px rgba(255,255,255,0.22)",
                }}
              >
                {/* Spinning full-bleed optical CD */}
                <div className={`relative w-full h-full rounded-full overflow-hidden ${spinClass}`}>
                  <ArtworkImg
                    src={track.artworkUrl}
                    alt={track.title}
                    className="w-full h-full object-cover scale-[1.02]"
                  />
                  {/* Subtle optical data track shimmer */}
                  <div
                    className="absolute inset-0 rounded-full pointer-events-none opacity-35"
                    style={{
                      backgroundImage:
                        "repeating-radial-gradient(circle at center, rgba(255,255,255,0.08) 0px, transparent 1.5px, transparent 4px)",
                    }}
                  />
                </div>

                {/* Static iridescent prism diffraction sheen (CD rainbow glint!) */}
                <div
                  className="absolute inset-0 rounded-full pointer-events-none"
                  style={{
                    background:
                      "conic-gradient(from -35deg at 50% 50%, rgba(255,255,255,0) 0deg, rgba(56,189,248,0.22) 18deg, rgba(255,255,255,0.34) 30deg, rgba(244,114,182,0.22) 44deg, rgba(250,204,21,0.16) 56deg, rgba(255,255,255,0) 82deg, rgba(255,255,255,0) 168deg, rgba(168,85,247,0.20) 194deg, rgba(255,255,255,0.28) 210deg, rgba(45,212,191,0.20) 226deg, rgba(255,255,255,0) 260deg)",
                    mixBlendMode: "screen",
                  }}
                />
                {/* Clear polycarbonate outer bevel */}
                <div
                  className="absolute inset-0 rounded-full pointer-events-none"
                  style={{
                    boxShadow:
                      "inset 0 0 0 4px rgba(255,255,255,0.22), inset 0 0 12px rgba(255,255,255,0.16)",
                  }}
                />

                {/* Reflective silver clamping mirror ring + frosted polycarbonate hub + hollow center */}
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
                  <div className="w-[46%] h-[46%] rounded-full bg-[#050507] border-[3px] border-white/30 shadow-[inset_0_4px_12px_rgba(0,0,0,0.95)]" />
                </div>
              </div>
            </div>
          )}

          {/* 4. CASSETTE DECK */}
          {visualMode === "CASSETTE" && (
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
          )}

          {/* 5. 512-PT FFT SPECTRUM */}
          {visualMode === "SPECTRUM" && (
            <div className="w-full max-w-2xl flex flex-col items-center gap-7 px-4">
              <div
                className={`${
                  videoWide ? "w-[420px] aspect-video" : "w-64 h-64"
                } rounded-2xl overflow-hidden shadow-[0_28px_70px_rgba(0,0,0,0.85)] border border-white/15`}
              >
                <ArtworkImg src={track.artworkUrl} alt={track.title} className="w-full h-full object-cover" />
              </div>
              <canvas ref={canvasRef} width={640} height={180} className="w-full h-[180px]" />
            </div>
          )}

          {/* 6. OVERSIZE ARTWORK */}
          {visualMode === "ARTWORK" && (
            <div
              className="rounded-2xl overflow-hidden shadow-[0_38px_90px_rgba(0,0,0,0.9)] border border-white/15"
              style={
                videoWide
                  ? { width: "clamp(380px, 50vw, 680px)", aspectRatio: "16 / 9" }
                  : oversizeDiscStyle
              }
            >
              <ArtworkImg src={track.artworkUrl} alt={track.title} className="w-full h-full object-cover" />
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
