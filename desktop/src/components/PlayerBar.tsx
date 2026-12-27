import React from "react";
import {
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Shuffle,
  Repeat,
  Repeat1,
  Volume2,
  VolumeX,
  ListMusic,
  Mic2,
  SlidersHorizontal,
  Laptop2,
  Heart,
  Maximize2,
  Smartphone,
} from "lucide-react";
import type { AudraConnectSnapshot, DesktopTrack, RepeatMode } from "../types";

interface PlayerBarProps {
  track: DesktopTrack | null;
  isPlaying: boolean;
  isLoading: boolean;
  positionSec: number;
  durationSec: number;
  volume: number;
  shuffle: boolean;
  repeatMode: RepeatMode;
  isFavorite: boolean;
  connectState: AudraConnectSnapshot | null;
  isControllingRemote: boolean;
  onTogglePlay: () => void;
  onPrev: () => void;
  onNext: () => void;
  onSeek: (sec: number) => void;
  onVolumeChange: (vol: number) => void;
  onToggleShuffle: () => void;
  onCycleRepeat: () => void;
  onToggleFavorite: () => void;
  onOpenQueue: () => void;
  onOpenLyrics: () => void;
  onOpenEq: () => void;
  onOpenConnect: () => void;
  onOpenStudio: () => void;
  onPullToPc: () => void;
}

function fmtTime(sec: number): string {
  const s = Math.max(0, Math.floor(sec || 0));
  const m = Math.floor(s / 60);
  const rem = s % 60;
  return `${m}:${rem.toString().padStart(2, "0")}`;
}

export const PlayerBar: React.FC<PlayerBarProps> = ({
  track,
  isPlaying,
  isLoading,
  positionSec,
  durationSec,
  volume,
  shuffle,
  repeatMode,
  isFavorite,
  connectState,
  isControllingRemote,
  onTogglePlay,
  onPrev,
  onNext,
  onSeek,
  onVolumeChange,
  onToggleShuffle,
  onCycleRepeat,
  onToggleFavorite,
  onOpenQueue,
  onOpenLyrics,
  onOpenEq,
  onOpenConnect,
  onOpenStudio,
  onPullToPc,
}) => {
  const maxDur = Math.max(1, durationSec || track?.durationSec || 1);
  const effectiveVolume = isControllingRemote ? connectState?.remoteVolume ?? volume : volume;

  return (
    <footer className="shrink-0 bg-[#0A0B0F] border-t border-white/[0.07] flex flex-col">
      {/* Spotify Connect–style green status banner when playing on paired Phone */}
      {isControllingRemote && (
        <div className="bg-emerald-500/15 border-b border-emerald-500/25 px-4 py-1.5 flex items-center justify-between text-xs">
          <div className="flex items-center gap-2 text-emerald-300 font-medium">
            <Smartphone className="w-3.5 h-3.5" />
            <span>
              Listening on <strong>{connectState?.activeDeviceName || "Android Phone"}</strong> · Controls sync live
            </span>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={onPullToPc}
              className="px-2.5 py-0.5 rounded-full bg-emerald-400 text-black font-semibold text-[11px] hover:bg-emerald-300 transition cursor-pointer"
            >
              Switch to This PC
            </button>
            <button
              onClick={onOpenConnect}
              className="text-emerald-300/80 hover:text-emerald-200 underline text-[11px] cursor-pointer"
            >
              Devices
            </button>
          </div>
        </div>
      )}

      <div className="h-[82px] px-4 grid grid-cols-[1fr_1.4fr_1fr] items-center gap-4">
        {/* Left: Track Info */}
        <div className="flex items-center gap-3 min-w-0">
          {track ? (
            <>
              <button
                onClick={onOpenStudio}
                className="relative group w-13 h-13 rounded-xl overflow-hidden bg-zinc-800 shrink-0 cursor-pointer border border-white/10"
                title="Open Now Playing Studio"
              >
                {track.artworkUrl ? (
                  <img src={track.artworkUrl} alt={track.title} className="w-full h-full object-cover" />
                ) : (
                  <div className="w-full h-full bg-gradient-to-br from-emerald-500/30 to-zinc-900 flex items-center justify-center text-sm font-bold text-white">
                    {track.title.slice(0, 2).toUpperCase()}
                  </div>
                )}
                <div className="absolute inset-0 bg-black/50 opacity-0 group-hover:opacity-100 flex items-center justify-center transition">
                  <Maximize2 className="w-4 h-4 text-white" />
                </div>
              </button>
              <div className="min-w-0 flex-1">
                <div className="text-[13.5px] font-semibold text-white truncate">{track.title}</div>
                <div className="text-[12px] text-zinc-400 truncate flex items-center gap-1.5">
                  <span className="truncate">{track.artist}</span>
                  <span className="text-[10px] px-1.5 py-0.5 rounded bg-white/[0.06] text-zinc-300 shrink-0">
                    {track.codecLabel}
                  </span>
                </div>
              </div>
              <button
                onClick={onToggleFavorite}
                className={`p-1.5 rounded-full transition cursor-pointer ${
                  isFavorite ? "text-rose-400" : "text-zinc-500 hover:text-white"
                }`}
                title="Like song"
              >
                <Heart className="w-4 h-4" fill={isFavorite ? "currentColor" : "none"} />
              </button>
            </>
          ) : (
            <div className="text-xs text-zinc-500">Pick any song or switch playback from your phone</div>
          )}
        </div>

        {/* Center: Transport Controls + Scrubber */}
        <div className="flex flex-col items-center gap-1.5 max-w-[540px] w-full mx-auto">
          <div className="flex items-center gap-3">
            <button
              onClick={onToggleShuffle}
              className={`p-1.5 rounded-full transition cursor-pointer ${
                shuffle ? "text-emerald-400" : "text-zinc-500 hover:text-white"
              }`}
              title="Shuffle"
            >
              <Shuffle className="w-4 h-4" />
            </button>
            <button
              onClick={onPrev}
              disabled={!track}
              className="p-1.5 text-zinc-200 hover:text-white disabled:opacity-30 transition cursor-pointer"
              title="Previous"
            >
              <SkipBack className="w-4 h-4" fill="currentColor" />
            </button>
            <button
              onClick={onTogglePlay}
              disabled={!track}
              className="w-9 h-9 rounded-full bg-white text-black flex items-center justify-center hover:scale-105 active:scale-95 disabled:opacity-30 transition cursor-pointer shadow-md"
              title="Play / Pause (Space)"
            >
              {isLoading ? (
                <div className="w-4 h-4 border-2 border-black/30 border-t-black rounded-full animate-spin" />
              ) : isPlaying ? (
                <Pause className="w-4 h-4" fill="currentColor" />
              ) : (
                <Play className="w-4 h-4 ml-0.5" fill="currentColor" />
              )}
            </button>
            <button
              onClick={onNext}
              disabled={!track}
              className="p-1.5 text-zinc-200 hover:text-white disabled:opacity-30 transition cursor-pointer"
              title="Next"
            >
              <SkipForward className="w-4 h-4" fill="currentColor" />
            </button>
            <button
              onClick={onCycleRepeat}
              className={`p-1.5 rounded-full transition cursor-pointer ${
                repeatMode !== "OFF" ? "text-emerald-400" : "text-zinc-500 hover:text-white"
              }`}
              title={`Repeat: ${repeatMode}`}
            >
              {repeatMode === "ONE" ? <Repeat1 className="w-4 h-4" /> : <Repeat className="w-4 h-4" />}
            </button>
          </div>

          <div className="w-full flex items-center gap-2.5 text-[11px] tabular-nums text-zinc-400">
            <span className="w-9 text-right">{fmtTime(positionSec)}</span>
            <input
              type="range"
              min={0}
              max={maxDur}
              value={Math.min(positionSec, maxDur)}
              disabled={!track}
              onChange={(e) => onSeek(Number(e.target.value))}
              className="flex-1 h-1 bg-white/15 rounded-full cursor-pointer"
            />
            <span className="w-9">{fmtTime(durationSec || track?.durationSec || 0)}</span>
          </div>
        </div>

        {/* Right: Lyrics, Queue, EQ, Audra Connect Devices, Volume */}
        <div className="flex items-center justify-end gap-2">
          <button
            onClick={onOpenLyrics}
            className="p-2 rounded-lg text-zinc-400 hover:text-white hover:bg-white/[0.06] transition cursor-pointer"
            title="Synced Lyrics"
          >
            <Mic2 className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenQueue}
            className="p-2 rounded-lg text-zinc-400 hover:text-white hover:bg-white/[0.06] transition cursor-pointer"
            title="Up Next Queue"
          >
            <ListMusic className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenEq}
            className="p-2 rounded-lg text-zinc-400 hover:text-white hover:bg-white/[0.06] transition cursor-pointer"
            title="10-Band DSP Equalizer"
          >
            <SlidersHorizontal className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenConnect}
            className={`p-2 rounded-lg transition cursor-pointer relative ${
              isControllingRemote || (connectState && connectState.devices.length > 0)
                ? "text-emerald-400 bg-emerald-500/15 hover:bg-emerald-500/25"
                : "text-zinc-400 hover:text-white hover:bg-white/[0.06]"
            }`}
            title="Audra Connect — Switch Device (Phone ↔ PC)"
          >
            <Laptop2 className="w-4 h-4" />
            {connectState && connectState.devices.length > 0 && (
              <span className="absolute top-1.5 right-1.5 w-1.5 h-1.5 rounded-full bg-emerald-400" />
            )}
          </button>

          <div className="flex items-center gap-1.5 pl-1 w-28">
            <button
              onClick={() => onVolumeChange(effectiveVolume > 0 ? 0 : 75)}
              className="text-zinc-400 hover:text-white cursor-pointer"
              title="Mute / Unmute"
            >
              {effectiveVolume === 0 ? <VolumeX className="w-4 h-4" /> : <Volume2 className="w-4 h-4" />}
            </button>
            <input
              type="range"
              min={0}
              max={100}
              value={effectiveVolume}
              onChange={(e) => onVolumeChange(Number(e.target.value))}
              className="w-full h-1 bg-white/15 rounded-full cursor-pointer"
            />
          </div>
        </div>
      </div>
    </footer>
  );
};
