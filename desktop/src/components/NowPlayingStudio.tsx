import React, { useEffect, useRef } from "react";
import { ChevronDown, Disc, Disc3, AudioWaveform, Image as ImageIcon, Laptop2, CassetteTape } from "lucide-react";
import type { DesktopLyricLine, DesktopTrack, VisualMode } from "../types";
import type { AudraDesktopAudioEngine } from "../audio/audioEngine";

interface NowPlayingStudioProps {
  track: DesktopTrack;
  isPlaying: boolean;
  positionSec: number;
  lyrics: DesktopLyricLine[];
  visualMode: VisualMode;
  accentHex: string;
  onChangeVisualMode: (mode: VisualMode) => void;
  audioEngine: AudraDesktopAudioEngine;
  remoteDeviceName: string | null;
  onClose: () => void;
  onOpenConnect: () => void;
  onSeek: (sec: number) => void;
}

export const NowPlayingStudio: React.FC<NowPlayingStudioProps> = ({
  track,
  isPlaying,
  positionSec,
  lyrics,
  visualMode,
  accentHex,
  onChangeVisualMode,
  audioEngine,
  remoteDeviceName,
  onClose,
  onOpenConnect,
  onSeek,
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const peaksRef = useRef<number[]>(new Array(64).fill(0));

  useEffect(() => {
    if (visualMode !== "SPECTRUM") return;
    let raf = 0;
    const render = () => {
      const canvas = canvasRef.current;
      if (canvas) {
        const ctx = canvas.getContext("2d");
        if (ctx) {
          const w = canvas.width;
          const h = canvas.height;
          ctx.clearRect(0, 0, w, h);

          const bars = audioEngine.sampleSpectrum64();
          const barW = w / 64;
          for (let i = 0; i < 64; i++) {
            const val = isPlaying ? Math.max(0.03, bars[i]) : 0.03;
            peaksRef.current[i] = Math.max(val, peaksRef.current[i] - 0.012);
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
        }
      }
      raf = requestAnimationFrame(render);
    };
    raf = requestAnimationFrame(render);
    return () => cancelAnimationFrame(raf);
  }, [visualMode, isPlaying, audioEngine, accentHex]);

  const activeLyricIdx = lyrics.reduce((acc, line, idx) => (line.timeSec <= positionSec ? idx : acc), -1);

  return (
    <div className="fixed inset-0 top-14 bottom-[80px] z-40 bg-[#0A0A0D] overflow-hidden flex flex-col">
      {/* Dynamic blurred artwork backdrop */}
      {track.artworkUrl && (
        <div
          className="absolute inset-0 bg-cover bg-center opacity-28 blur-[85px] scale-125 pointer-events-none"
          style={{ backgroundImage: `url(${track.artworkUrl})` }}
        />
      )}
      <div className="absolute inset-0 bg-gradient-to-b from-black/55 via-black/72 to-[#09090B] pointer-events-none" />

      {/* Top Studio Controls */}
      <div className="relative z-10 flex items-center justify-between px-8 pt-5 pb-2 gap-3">
        <button
          onClick={onClose}
          className="flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-white/[0.1] hover:bg-white/[0.16] text-xs font-bold text-white transition cursor-pointer"
        >
          <ChevronDown className="w-4 h-4" />
          Back
        </button>

        <div className="flex items-center gap-1 p-1 rounded-full bg-black/50 backdrop-blur-md border border-white/10">
          {(
            [
              { id: "VINYL", label: "Vinyl", icon: <Disc3 className="w-3.5 h-3.5" /> },
              { id: "CD", label: "Clear CD", icon: <Disc className="w-3.5 h-3.5" /> },
              { id: "CASSETTE", label: "Cassette", icon: <CassetteTape className="w-3.5 h-3.5" /> },
              { id: "SPECTRUM", label: "512-pt FFT", icon: <AudioWaveform className="w-3.5 h-3.5" /> },
              { id: "ARTWORK", label: "Artwork", icon: <ImageIcon className="w-3.5 h-3.5" /> },
            ] as { id: VisualMode; label: string; icon: React.ReactNode }[]
          ).map((m) => (
            <button
              key={m.id}
              onClick={() => onChangeVisualMode(m.id)}
              className={`flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold transition cursor-pointer ${
                visualMode === m.id ? "bg-white text-black" : "text-zinc-300 hover:text-white"
              }`}
            >
              {m.icon}
              {m.label}
            </button>
          ))}
        </div>

        <button
          onClick={onOpenConnect}
          className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-xs font-bold transition cursor-pointer bg-white/[0.1] hover:bg-white/[0.16]"
          style={{ color: remoteDeviceName ? accentHex : "#FFFFFF" }}
        >
          <Laptop2 className="w-3.5 h-3.5" />
          {remoteDeviceName ? `Playing on ${remoteDeviceName}` : "Switch Device"}
        </button>
      </div>

      {/* Main Studio Body */}
      <div className="relative z-10 flex-1 grid grid-cols-1 lg:grid-cols-[1.1fr_0.9fr] gap-8 items-center px-10 pb-6 overflow-hidden">
        {/* Left: Visualizer Deck */}
        <div className="flex flex-col items-center justify-center">
          {visualMode === "VINYL" && (
            <div className="relative w-80 h-80 flex items-center justify-center">
              <div
                className={`w-76 h-76 rounded-full bg-[radial-gradient(circle,#1e2026_0%,#0b0c10_34%,#14161b_36%,#0a0b0e_54%,#16181f_56%,#090a0d_74%,#1b1d24_100%)] border border-white/15 shadow-2xl flex items-center justify-center ${
                  isPlaying ? "animate-vinyl" : "animate-vinyl-paused"
                }`}
              >
                <div className="w-32 h-32 rounded-full overflow-hidden border-4 border-zinc-900 shadow-inner relative">
                  <img
                    src={track.artworkUrl || "./audra-logo.jpg"}
                    alt={track.title}
                    className="w-full h-full object-cover"
                  />
                  <div className="absolute inset-0 m-auto w-5 h-5 rounded-full bg-[#090a0d] border-2 border-zinc-400" />
                </div>
              </div>
              <div
                className={`absolute top-2 right-2 origin-top-right transition-transform duration-700 ${
                  isPlaying ? "rotate-[22deg]" : "rotate-[2deg]"
                }`}
              >
                <div className="w-7 h-7 rounded-full bg-gradient-to-br from-amber-200 to-amber-600 border border-white/30 shadow-lg" />
                <div className="w-1.5 h-44 bg-gradient-to-b from-amber-200 via-amber-400 to-amber-300 mx-auto -mt-2 rounded-full shadow-lg" />
                <div className="w-4 h-7 bg-zinc-200 mx-auto -mt-1 rounded-sm border border-zinc-500 shadow" />
              </div>
            </div>
          )}

          {visualMode === "CD" && (
            <div className="relative w-[370px] h-72 flex items-center">
              <div className="w-60 h-60 rounded-2xl overflow-hidden shadow-2xl border border-white/15 z-10 bg-zinc-900 shrink-0">
                <img
                  src={track.artworkUrl || "./audra-logo.jpg"}
                  alt={track.title}
                  className="w-full h-full object-cover"
                />
              </div>
              <div
                className={`w-56 h-56 -ml-24 rounded-full bg-[conic-gradient(from_0deg,rgba(255,255,255,0.24),rgba(30,215,96,0.2),rgba(56,189,248,0.22),rgba(244,114,182,0.2),rgba(255,255,255,0.24))] backdrop-blur-md border border-white/25 shadow-2xl flex items-center justify-center ${
                  isPlaying ? "animate-vinyl" : "animate-vinyl-paused"
                }`}
              >
                <div className="w-20 h-20 rounded-full bg-[#090b0f]/90 border-4 border-white/25 flex items-center justify-center">
                  <div className="w-6 h-6 rounded-full bg-[#06070A] border border-white/30" />
                </div>
              </div>
            </div>
          )}

          {visualMode === "CASSETTE" && (
            <div className="w-[380px] h-60 rounded-2xl bg-gradient-to-b from-[#23242B] to-[#14151A] border border-white/15 shadow-2xl p-5 flex flex-col justify-between relative">
              <div className="h-14 rounded-lg bg-[#F5F2EB] text-black px-3.5 py-2 flex items-center justify-between">
                <div className="min-w-0">
                  <div className="text-[10px] font-bold uppercase tracking-widest text-zinc-500">AUDRA TYPE IV · METAL</div>
                  <div className="text-sm font-extrabold truncate">{track.title}</div>
                </div>
                <img src="./audra-logo.jpg" alt="" className="w-8 h-8 rounded-md object-cover shrink-0" />
              </div>
              <div className="flex items-center justify-around bg-black/70 rounded-xl py-4 px-6 border border-white/10">
                {[0, 1].map((reel) => (
                  <div
                    key={reel}
                    className={`w-16 h-16 rounded-full border-4 border-zinc-500 bg-zinc-900 flex items-center justify-center ${
                      isPlaying ? "animate-vinyl" : "animate-vinyl-paused"
                    }`}
                  >
                    <div className="w-5 h-5 rounded-full border-2 border-dashed border-white/70" />
                  </div>
                ))}
              </div>
              <div className="flex items-center justify-between text-[10px] font-mono text-zinc-400 px-2">
                <span>SIDE A · {track.codecLabel}</span>
                <span>HI-RES STUDIO</span>
              </div>
            </div>
          )}

          {visualMode === "SPECTRUM" && (
            <div className="w-full max-w-xl flex flex-col items-center gap-6">
              <div className="w-48 h-48 rounded-2xl overflow-hidden shadow-2xl border border-white/15">
                <img
                  src={track.artworkUrl || "./audra-logo.jpg"}
                  alt={track.title}
                  className="w-full h-full object-cover"
                />
              </div>
              <canvas ref={canvasRef} width={560} height={150} className="w-full h-[150px]" />
            </div>
          )}

          {visualMode === "ARTWORK" && (
            <div className="w-80 h-80 rounded-2xl overflow-hidden shadow-2xl border border-white/15">
              <img
                src={track.artworkUrl || "./audra-logo.jpg"}
                alt={track.title}
                className="w-full h-full object-cover"
              />
            </div>
          )}

          <div className="mt-7 text-center max-w-md">
            <h1 className="text-2xl font-extrabold text-white tracking-tight truncate">{track.title}</h1>
            <p className="text-sm text-zinc-300 mt-1 truncate">
              {track.artist} · <span className="text-zinc-400">{track.album}</span>
            </p>
            <div
              className="mt-2.5 inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/[0.08] border border-white/10 text-[11px] font-bold"
              style={{ color: accentHex }}
            >
              <span>{track.codecLabel}</span>
              {track.sampleRateHz ? <span>· {(track.sampleRateHz / 1000).toFixed(1)} kHz</span> : null}
            </div>
          </div>
        </div>

        {/* Right: Synced Lyrics */}
        <div className="h-[470px] rounded-2xl bg-black/35 backdrop-blur-md border border-white/[0.08] p-6 overflow-y-auto flex flex-col gap-3">
          <div className="text-[11px] font-bold uppercase tracking-widest text-zinc-400 mb-1">
            Synced Lyrics
          </div>
          {lyrics.length === 0 ? (
            <div className="flex-1 flex items-center justify-center text-sm text-zinc-500">
              No time-synced lyrics found for this track yet.
            </div>
          ) : (
            lyrics.map((line, i) => {
              const active = i === activeLyricIdx;
              return (
                <button
                  key={`${line.timeSec}-${i}`}
                  onClick={() => onSeek(line.timeSec)}
                  className={`text-left transition-all cursor-pointer leading-snug ${
                    active
                      ? "text-white text-2xl font-extrabold"
                      : "text-zinc-400/70 hover:text-zinc-200 text-lg font-semibold"
                  }`}
                >
                  {line.text}
                </button>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
};
