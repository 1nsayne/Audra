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
  Check,
  Maximize2,
  Smartphone,
  PanelRight,
  Disc3,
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
  accentHex: string;
  rightPanelOpen: boolean;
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
  onOpenDevices: () => void;
  onOpenStudio: () => void;
  onToggleRightPanel: () => void;
  onPullToPc: () => void;
  onSwitchToPhone?: (deviceId: string) => void;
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
  accentHex,
  rightPanelOpen,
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
  onOpenDevices,
  onOpenStudio,
  onToggleRightPanel,
  onPullToPc,
  onSwitchToPhone,
}) => {
  const maxDur = Math.max(1, durationSec || track?.durationSec || 1);
  const pct = Math.min(100, (positionSec / maxDur) * 100);
  const effectiveVolume = isControllingRemote ? connectState?.remoteVolume ?? volume : volume;
  const connectedPhone = connectState?.devices[0] || null;

  return (
    <footer className="shrink-0 bg-black flex flex-col select-none">
      <div className="h-[80px] px-4 grid grid-cols-[1fr_1.45fr_1fr] items-center gap-4">
        {/* Left: 56px Artwork + Title/Artist + Green Checkmark */}
        <div className="flex items-center gap-3 min-w-0">
          {track ? (
            <>
              <button
                onClick={onOpenStudio}
                className="relative group w-14 h-14 rounded-md overflow-hidden bg-[#242424] shrink-0 cursor-pointer"
                title="Open Audra Now Playing Studio"
              >
                <img
                  src={track.artworkUrl || "./audra-logo.jpg"}
                  alt={track.title}
                  className="w-full h-full object-cover"
                />
                <div className="absolute inset-0 bg-black/55 opacity-0 group-hover:opacity-100 flex items-center justify-center transition">
                  <Maximize2 className="w-4 h-4 text-white" />
                </div>
              </button>
              <div className="min-w-0 flex-1">
                <button
                  onClick={onOpenStudio}
                  className="text-[13.5px] font-semibold text-white hover:underline truncate block text-left max-w-full cursor-pointer"
                >
                  {track.title}
                </button>
                <div className="text-[11.5px] text-[#B3B3B3] truncate mt-0.5">{track.artist}</div>
              </div>
              <button
                onClick={onToggleFavorite}
                className="w-5 h-5 rounded-full flex items-center justify-center shrink-0 transition hover:scale-110 cursor-pointer"
                style={{
                  backgroundColor: isFavorite ? accentHex : "transparent",
                  color: isFavorite ? "#000000" : "#B3B3B3",
                }}
                title={isFavorite ? "Saved to Liked Songs" : "Add to Liked Songs"}
              >
                {isFavorite ? <Check className="w-3.5 h-3.5" strokeWidth={3} /> : <Heart className="w-4 h-4" />}
              </button>
            </>
          ) : (
            <div className="flex items-center gap-3">
              <img src="./audra-logo.jpg" alt="Audra" className="w-12 h-12 rounded-md object-cover opacity-70" />
              <div className="text-xs text-[#A7A7A7]">Audra Desktop Studio</div>
            </div>
          )}
        </div>

        {/* Center: Clean Spotify Transport + Sleek Thin Progress Scrubber */}
        <div className="flex flex-col items-center gap-1.5 max-w-[600px] w-full mx-auto">
          <div className="flex items-center gap-4">
            <button
              onClick={onToggleShuffle}
              className="p-1 transition cursor-pointer hover:text-white"
              style={{ color: shuffle ? accentHex : "#B3B3B3" }}
              title="Shuffle"
            >
              <Shuffle className="w-4 h-4" />
            </button>
            <button
              onClick={onPrev}
              disabled={!track}
              className="p-1 text-[#B3B3B3] hover:text-white disabled:opacity-30 transition cursor-pointer"
              title="Previous"
            >
              <SkipBack className="w-4.5 h-4.5" fill="currentColor" />
            </button>
            <button
              onClick={onTogglePlay}
              disabled={!track}
              className="w-8.5 h-8.5 rounded-full bg-white text-black flex items-center justify-center hover:scale-105 active:scale-95 disabled:opacity-30 transition cursor-pointer"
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
              className="p-1 text-[#B3B3B3] hover:text-white disabled:opacity-30 transition cursor-pointer"
              title="Next"
            >
              <SkipForward className="w-4.5 h-4.5" fill="currentColor" />
            </button>
            <button
              onClick={onCycleRepeat}
              className="p-1 transition cursor-pointer hover:text-white"
              style={{ color: repeatMode !== "OFF" ? accentHex : "#B3B3B3" }}
              title={`Repeat: ${repeatMode}`}
            >
              {repeatMode === "ONE" ? <Repeat1 className="w-4 h-4" /> : <Repeat className="w-4 h-4" />}
            </button>
          </div>

          <div className="w-full flex items-center gap-2 text-[11px] tabular-nums text-[#A7A7A7]">
            <span className="w-9 text-right">{fmtTime(positionSec)}</span>
            <input
              type="range"
              min={0}
              max={maxDur}
              value={Math.min(positionSec, maxDur)}
              disabled={!track}
              onChange={(e) => onSeek(Number(e.target.value))}
              className="audra-slider flex-1 cursor-pointer"
              style={{
                background: `linear-gradient(to right, #ffffff ${pct}%, rgba(255,255,255,0.22) ${pct}%)`,
              }}
            />
            <span className="w-9">{fmtTime(durationSec || track?.durationSec || 0)}</span>
          </div>
        </div>

        {/* Right: Studio, Lyrics, Queue, EQ, Audra Connect Devices, Volume, Side Panel Toggle */}
        <div className="flex items-center justify-end gap-2">
          <button
            onClick={onOpenStudio}
            disabled={!track}
            className="p-1.5 text-[#B3B3B3] hover:text-white disabled:opacity-30 transition cursor-pointer"
            title="Audra Visualizers (Vinyl / Clear CD / Cassette / 512-pt FFT)"
          >
            <Disc3 className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenLyrics}
            className="p-1.5 text-[#B3B3B3] hover:text-white transition cursor-pointer"
            title="Lyrics"
          >
            <Mic2 className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenQueue}
            className="p-1.5 text-[#B3B3B3] hover:text-white transition cursor-pointer"
            title="Queue"
          >
            <ListMusic className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenEq}
            className="p-1.5 text-[#B3B3B3] hover:text-white transition cursor-pointer"
            title="10-Band DSP Equalizer"
          >
            <SlidersHorizontal className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenDevices}
            className="p-1.5 transition cursor-pointer relative hover:text-white"
            style={{
              color:
                isControllingRemote || (connectState && connectState.devices.length > 0)
                  ? accentHex
                  : "#B3B3B3",
            }}
            title="Audra Connect — Switch Device (Phone ↔ PC)"
          >
            <Laptop2 className="w-4 h-4" />
          </button>

          <div className="flex items-center gap-1.5 w-28">
            <button
              onClick={() => onVolumeChange(effectiveVolume > 0 ? 0 : 75)}
              className="text-[#B3B3B3] hover:text-white cursor-pointer"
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
              className="audra-slider w-full cursor-pointer"
              style={{
                background: `linear-gradient(to right, #ffffff ${effectiveVolume}%, rgba(255,255,255,0.22) ${effectiveVolume}%)`,
              }}
            />
          </div>

          <button
            onClick={onToggleRightPanel}
            className="p-1.5 transition cursor-pointer hover:text-white"
            style={{ color: rightPanelOpen ? accentHex : "#B3B3B3" }}
            title="Toggle Now Playing Panel"
          >
            <PanelRight className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Exact Spotify Connect Green Footer Strip when Controlling Phone Remotely */}
      {isControllingRemote && (
        <div
          className="px-4 py-1 flex items-center justify-end gap-3 text-xs font-bold text-black"
          style={{ backgroundColor: accentHex }}
        >
          <div className="flex items-center gap-1.5">
            <Smartphone className="w-3.5 h-3.5" />
            <span>Listening on {connectState?.activeDeviceName || "Android Phone"}</span>
          </div>
          <button
            onClick={onPullToPc}
            className="px-2.5 py-0.5 rounded-full bg-black/20 hover:bg-black/35 text-black text-[11px] font-bold transition cursor-pointer"
          >
            Switch sound to This PC
          </button>
        </div>
      )}

      {/* Subtle 1-Click Sound Switch Strip when PC is Playing and Phone is Paired */}
      {!isControllingRemote && track && connectedPhone && onSwitchToPhone && (
        <div className="px-4 py-0.5 bg-[#121212] border-t border-white/[0.06] flex items-center justify-end gap-2.5 text-[11px] text-[#A7A7A7]">
          <span className="flex items-center gap-1.5">
            <span
              className="w-1.5 h-1.5 rounded-full"
              style={{ backgroundColor: accentHex }}
            />
            Playing on This PC · {connectedPhone.name} connected
          </span>
          <button
            onClick={() => onSwitchToPhone(connectedPhone.deviceId)}
            className="px-2.5 py-0.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] text-white font-semibold transition cursor-pointer"
          >
            Switch sound to {connectedPhone.name}
          </button>
        </div>
      )}
    </footer>
  );
};
