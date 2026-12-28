import React, { useEffect, useRef, useState } from "react";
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
  Moon,
} from "lucide-react";
import type { ArtworkCornerStyle, AudraConnectSnapshot, DesktopTrack, RepeatMode, RightPanelTab } from "../types";
import { ArtworkImg } from "./UiPrimitives";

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
  rightPanelTab: RightPanelTab;
  studioOpen: boolean;
  studioFocus?: "VISUAL" | "LYRICS";
  eqOpen: boolean;
  sleepTimerRemainingSec?: number | null;
  connectState: AudraConnectSnapshot | null;
  isControllingRemote: boolean;
  showTotalDuration?: boolean;
  artworkCornerStyle?: ArtworkCornerStyle;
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
  onCycleSleepTimer?: () => void;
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
  rightPanelTab,
  studioOpen,
  studioFocus = "VISUAL",
  eqOpen,
  sleepTimerRemainingSec = null,
  connectState,
  isControllingRemote,
  showTotalDuration = true,
  artworkCornerStyle = "ROUNDED",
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
  onCycleSleepTimer,
  onToggleRightPanel,
  onPullToPc,
  onSwitchToPhone,
}) => {
  const maxDur = Math.max(1, durationSec || track?.durationSec || 1);
  const [scrubSec, setScrubSec] = useState<number | null>(null);
  const lastNonZeroVolRef = useRef<number>(75);

  const effectiveVolume = isControllingRemote ? connectState?.remoteVolume ?? volume : volume;
  useEffect(() => {
    if (effectiveVolume > 0) lastNonZeroVolRef.current = effectiveVolume;
  }, [effectiveVolume]);

  useEffect(() => {
    setScrubSec(null);
  }, [track?.id]);

  const displayedPos = scrubSec !== null ? scrubSec : positionSec;
  const pct = Math.min(100, (displayedPos / maxDur) * 100);
  const connectedPeer = connectState?.devices[0] || null;
  const queueActive = rightPanelOpen && rightPanelTab === "QUEUE";
  const devicesActive = rightPanelOpen && rightPanelTab === "DEVICES";

  const commitScrub = () => {
    if (scrubSec !== null) {
      const target = scrubSec;
      setScrubSec(null);
      onSeek(target);
    }
  };

  return (
    <footer className="shrink-0 bg-black flex flex-col select-none">
      <div className="h-[80px] px-4 grid grid-cols-[minmax(190px,1fr)_minmax(300px,1.4fr)_auto] items-center gap-3">
        {/* Left: 56px Artwork + Title/Artist + Favorite */}
        <div className="flex items-center gap-3 min-w-0">
          {track ? (
            <>
              <button
                onClick={onOpenStudio}
                className={`relative group w-14 h-14 ${
                  artworkCornerStyle === "SQUARE"
                    ? "rounded-none"
                    : artworkCornerStyle === "CIRCULAR"
                      ? "rounded-full"
                      : "rounded-md"
                } overflow-hidden bg-[#242424] shrink-0 cursor-pointer`}
                title="Open Audra Now Playing Studio"
              >
                <ArtworkImg src={track.artworkUrl} alt={track.title} className="w-full h-full object-cover" />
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
                className="w-6 h-6 rounded-full flex items-center justify-center shrink-0 transition hover:scale-110 cursor-pointer"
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
              <div className="text-xs text-[#A7A7A7] truncate">Audra Desktop Studio</div>
            </div>
          )}
        </div>

        {/* Center: Clean Transport + Smooth Scrubber */}
        <div className="flex flex-col items-center gap-1.5 max-w-[580px] w-full mx-auto">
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
            <span className="w-9 text-right">{fmtTime(displayedPos)}</span>
            <div className="flex-1 flex items-center py-1.5">
              <input
                type="range"
                min={0}
                max={maxDur}
                value={Math.min(displayedPos, maxDur)}
                disabled={!track}
                onChange={(e) => setScrubSec(Number(e.target.value))}
                onPointerUp={commitScrub}
                onKeyUp={commitScrub}
                onBlur={commitScrub}
                className="audra-slider w-full cursor-pointer"
                style={{
                  background: `linear-gradient(to right, ${accentHex} ${pct}%, var(--audra-slider-track) ${pct}%)`,
                }}
              />
            </div>
            <span className="w-10">
              {showTotalDuration
                ? fmtTime(durationSec || track?.durationSec || 0)
                : `-${fmtTime(Math.max(0, (durationSec || track?.durationSec || 0) - displayedPos))}`}
            </span>
          </div>
        </div>

        {/* Right: Studio, Lyrics, Queue, Sleep Timer, EQ, Devices, Volume, Side Panel Toggle */}
        <div className="flex items-center justify-end gap-1.5 shrink-0">
          <button
            onClick={onOpenStudio}
            disabled={!track}
            className="p-1.5 hover:text-white disabled:opacity-30 transition cursor-pointer"
            style={{ color: studioOpen && studioFocus === "VISUAL" ? accentHex : "#B3B3B3" }}
            title="Audra Visualizers (Vinyl / Clear CD / Cassette / 512-pt FFT)"
          >
            <Disc3 className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenLyrics}
            className="p-1.5 hover:text-white transition cursor-pointer"
            style={{ color: studioOpen && studioFocus === "LYRICS" ? accentHex : "#B3B3B3" }}
            title="Synced Lyrics"
          >
            <Mic2 className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenQueue}
            className="p-1.5 hover:text-white transition cursor-pointer"
            style={{ color: queueActive ? accentHex : "#B3B3B3" }}
            title="Queue"
          >
            <ListMusic className="w-4 h-4" />
          </button>
          {onCycleSleepTimer && (
            <button
              onClick={onCycleSleepTimer}
              className="px-1.5 py-1 rounded-full hover:text-white transition cursor-pointer flex items-center gap-1 text-[10px] font-bold tabular-nums"
              style={{ color: sleepTimerRemainingSec ? accentHex : "#B3B3B3" }}
              title={
                sleepTimerRemainingSec
                  ? `Sleep Timer: ${Math.ceil(sleepTimerRemainingSec / 60)}m remaining (click to change)`
                  : "Sleep Timer (Off — click to set 15m / 30m / 45m / 60m)"
              }
            >
              <Moon className="w-3.5 h-3.5" />
              {sleepTimerRemainingSec ? <span>{Math.ceil(sleepTimerRemainingSec / 60)}m</span> : null}
            </button>
          )}
          <button
            onClick={onOpenEq}
            className="p-1.5 hover:text-white transition cursor-pointer"
            style={{ color: eqOpen ? accentHex : "#B3B3B3" }}
            title="10-Band DSP Equalizer"
          >
            <SlidersHorizontal className="w-4 h-4" />
          </button>
          <button
            onClick={onOpenDevices}
            className="p-1.5 transition cursor-pointer relative hover:text-white"
            style={{
              color: isControllingRemote || devicesActive ? accentHex : "#B3B3B3",
            }}
            title="Audra Connect — Switch Device (Phone ↔ PC)"
          >
            <Laptop2 className="w-4 h-4" />
            {!isControllingRemote && connectedPeer && (
              <span
                className="absolute top-1 right-1 w-1.5 h-1.5 rounded-full"
                style={{ backgroundColor: accentHex }}
              />
            )}
          </button>

          <div className="flex items-center gap-1.5 w-20 xl:w-28">
            <button
              onClick={() => onVolumeChange(effectiveVolume > 0 ? 0 : lastNonZeroVolRef.current || 75)}
              className="text-[#B3B3B3] hover:text-white cursor-pointer shrink-0"
              title={effectiveVolume === 0 ? "Unmute" : "Mute"}
            >
              {effectiveVolume === 0 ? <VolumeX className="w-4 h-4" /> : <Volume2 className="w-4 h-4" />}
            </button>
            <div className="flex-1 flex items-center py-1.5">
              <input
                type="range"
                min={0}
                max={100}
                value={effectiveVolume}
                onChange={(e) => onVolumeChange(Number(e.target.value))}
                className="audra-slider w-full cursor-pointer"
                style={{
                  background: `linear-gradient(to right, ${accentHex} ${effectiveVolume}%, var(--audra-slider-track) ${effectiveVolume}%)`,
                }}
              />
            </div>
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

      {/* Spotify Connect Accent Footer Strip when Controlling Phone Remotely */}
      {isControllingRemote && (
        <div
          className="px-4 py-1 flex items-center justify-end gap-3 text-xs font-bold text-black"
          style={{ backgroundColor: accentHex }}
        >
          <div className="flex items-center gap-1.5">
            <Smartphone className="w-3.5 h-3.5" />
            <span>Listening on {connectState?.activeDeviceName || "Mobile"}</span>
          </div>
          <button
            onClick={onPullToPc}
            className="px-2.5 py-0.5 rounded-full bg-black/20 hover:bg-black/35 text-black text-[11px] font-bold transition cursor-pointer"
          >
            Output to PC
          </button>
        </div>
      )}

      {/* Subtle 1-Click Sound Switch Strip when PC is Actively Playing and Phone is Online */}
      {!isControllingRemote && isPlaying && track && connectedPeer && onSwitchToPhone && (
        <div className="px-4 py-0.5 bg-[#121212] border-t border-white/[0.06] flex items-center justify-end gap-2.5 text-[11px] text-[#A7A7A7]">
          <span className="flex items-center gap-1.5">
            <span className="w-1.5 h-1.5 rounded-full" style={{ backgroundColor: accentHex }} />
            Playing on This PC · {connectedPeer.name} online
          </span>
          <button
            onClick={() => onSwitchToPhone(connectedPeer.deviceId)}
            className="px-2.5 py-0.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] text-white font-semibold transition cursor-pointer"
          >
            Output to {connectedPeer.name}
          </button>
        </div>
      )}
    </footer>
  );
};
