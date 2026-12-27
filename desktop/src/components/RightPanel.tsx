import React, { useEffect, useRef, useState } from "react";
import {
  X,
  Check,
  Heart,
  Maximize2,
  Trash2,
  Disc3,
  AudioWaveform,
  Image as ImageIcon,
  Laptop2,
  Smartphone,
  Volume2,
  BadgeCheck,
  ListMusic,
  Sparkles,
} from "lucide-react";
import type {
  AudraConnectSnapshot,
  DesktopArtistSpotlight,
  DesktopLyricLine,
  DesktopTrack,
  RightPanelTab,
} from "../types";
import type { AudraDesktopAudioEngine } from "../audio/audioEngine";

interface RightPanelProps {
  tab: RightPanelTab;
  onSelectTab: (tab: RightPanelTab) => void;
  onClose: () => void;
  currentTrack: DesktopTrack | null;
  queue: DesktopTrack[];
  queueLabel: string;
  lyrics: DesktopLyricLine[];
  artistSpotlight: DesktopArtistSpotlight | null;
  positionSec: number;
  isPlaying: boolean;
  isFavorite: boolean;
  accentHex: string;
  audioEngine: AudraDesktopAudioEngine;
  connectState: AudraConnectSnapshot | null;
  isControllingRemote: boolean;
  onToggleFavorite: () => void;
  onPlayTrack: (track: DesktopTrack, list?: DesktopTrack[], label?: string) => void;
  onRemoveFromQueue: (trackId: string) => void;
  onSeek: (sec: number) => void;
  onOpenStudio: () => void;
  onOpenConnectFull: () => void;
  onTransferToDevice: (deviceId: string) => void;
  onPullToPc: () => void;
  onSetRemoteVolume: (vol: number) => void;
}

export const RightPanel: React.FC<RightPanelProps> = ({
  tab,
  onSelectTab,
  onClose,
  currentTrack,
  queue,
  queueLabel,
  lyrics,
  artistSpotlight,
  positionSec,
  isPlaying,
  isFavorite,
  accentHex,
  audioEngine,
  connectState,
  isControllingRemote,
  onToggleFavorite,
  onPlayTrack,
  onRemoveFromQueue,
  onSeek,
  onOpenStudio,
  onOpenConnectFull,
  onTransferToDevice,
  onPullToPc,
  onSetRemoteVolume,
}) => {
  const [deckMode, setDeckMode] = useState<"ART" | "VINYL" | "FFT">("ART");
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    if (tab !== "NOW_PLAYING" || deckMode !== "FFT") return;
    let raf = 0;
    const draw = () => {
      const c = canvasRef.current;
      if (c) {
        const ctx = c.getContext("2d");
        if (ctx) {
          ctx.clearRect(0, 0, c.width, c.height);
          const bars = audioEngine.sampleSpectrum64();
          const bw = c.width / 32;
          for (let i = 0; i < 32; i++) {
            const val = isPlaying ? Math.max(0.05, bars[i * 2]) : 0.05;
            const h = val * (c.height * 0.85);
            ctx.fillStyle = accentHex;
            ctx.beginPath();
            ctx.roundRect(i * bw + 1.5, c.height - h, Math.max(2, bw - 3), h, 2);
            ctx.fill();
          }
        }
      }
      raf = requestAnimationFrame(draw);
    };
    raf = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(raf);
  }, [tab, deckMode, isPlaying, audioEngine, accentHex]);

  const activeLyricIdx = lyrics.reduce((acc, l, idx) => (l.timeSec <= positionSec ? idx : acc), -1);
  const previewLyrics =
    lyrics.length === 0
      ? []
      : lyrics.slice(Math.max(0, activeLyricIdx), Math.max(0, activeLyricIdx) + 4);

  return (
    <aside className="w-[316px] bg-[#121212] rounded-xl flex flex-col shrink-0 overflow-hidden">
      {/* Top Panel Header */}
      <div className="px-4 py-3 flex items-center justify-between gap-2 shrink-0">
        <span className="text-[14px] font-bold text-white truncate">
          {tab === "NOW_PLAYING"
            ? queueLabel || "Now Playing"
            : tab === "QUEUE"
              ? "Queue"
              : "Connect to a device"}
        </span>

        <div className="flex items-center gap-0.5">
          <button
            onClick={() => onSelectTab("NOW_PLAYING")}
            className={`p-1.5 rounded-full transition cursor-pointer ${
              tab === "NOW_PLAYING" ? "bg-white/12 text-white" : "text-zinc-400 hover:text-white"
            }`}
            title="Now Playing"
          >
            <Sparkles className="w-3.5 h-3.5" />
          </button>
          <button
            onClick={() => onSelectTab("QUEUE")}
            className={`p-1.5 rounded-full transition cursor-pointer ${
              tab === "QUEUE" ? "bg-white/12 text-white" : "text-zinc-400 hover:text-white"
            }`}
            title="Queue"
          >
            <ListMusic className="w-3.5 h-3.5" />
          </button>
          <button
            onClick={() => onSelectTab("DEVICES")}
            className={`p-1.5 rounded-full transition cursor-pointer ${
              tab === "DEVICES" ? "bg-white/12 text-white" : "text-zinc-400 hover:text-white"
            }`}
            title="Devices"
          >
            <Laptop2 className="w-3.5 h-3.5" />
          </button>
          <button
            onClick={onClose}
            className="p-1.5 rounded-full text-zinc-400 hover:text-white hover:bg-white/[0.08] transition cursor-pointer"
            title="Hide side panel"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Mode 1: NOW PLAYING VIEW (Spotify's signature Hero Art + Lyrics preview + About the artist!) */}
      {tab === "NOW_PLAYING" && (
        <div className="flex-1 overflow-y-auto px-4 pb-5 space-y-4">
          {!currentTrack ? (
            <div className="h-full flex flex-col items-center justify-center text-center px-4 py-16 gap-3">
              <img
                src="./audra-logo.jpg"
                alt="Audra"
                className="w-16 h-16 rounded-2xl object-cover ring-1 ring-white/15 opacity-90"
              />
              <div className="text-sm font-bold text-white">Ready to listen</div>
              <div className="text-xs text-[#A7A7A7]">
                Play any track or switch playback from your Android phone via Audra Connect.
              </div>
            </div>
          ) : (
            <>
              {/* Interactive Artwork / Audra Vinyl / 512-pt FFT Deck */}
              <div className="relative group rounded-xl overflow-hidden bg-[#1D1D1D] aspect-square flex items-center justify-center">
                {deckMode === "ART" &&
                  (currentTrack.artworkUrl ? (
                    <img
                      src={currentTrack.artworkUrl}
                      alt={currentTrack.title}
                      className="w-full h-full object-cover"
                    />
                  ) : (
                    <img src="./audra-logo.jpg" alt="Audra" className="w-full h-full object-cover opacity-80" />
                  ))}

                {deckMode === "VINYL" && (
                  <div className="w-full h-full bg-gradient-to-br from-[#1B1D24] to-[#0B0C0F] flex items-center justify-center p-5 relative">
                    <div
                      className={`w-56 h-56 rounded-full bg-[radial-gradient(circle,#20232b_0%,#090a0d_35%,#15171e_37%,#090a0d_58%,#171a22_60%,#08090c_80%,#1f222a_100%)] border border-white/15 shadow-2xl flex items-center justify-center ${
                        isPlaying ? "animate-vinyl" : "animate-vinyl-paused"
                      }`}
                    >
                      <div className="w-24 h-24 rounded-full overflow-hidden border-2 border-zinc-900 relative">
                        {currentTrack.artworkUrl ? (
                          <img src={currentTrack.artworkUrl} alt="" className="w-full h-full object-cover" />
                        ) : (
                          <img src="./audra-logo.jpg" alt="" className="w-full h-full object-cover" />
                        )}
                        <div className="absolute inset-0 m-auto w-3.5 h-3.5 rounded-full bg-black border border-zinc-400" />
                      </div>
                    </div>
                  </div>
                )}

                {deckMode === "FFT" && (
                  <div className="w-full h-full bg-gradient-to-b from-[#161922] to-[#0A0B0F] p-4 flex flex-col items-center justify-between">
                    <div className="w-32 h-32 rounded-xl overflow-hidden shadow-lg mt-2 border border-white/10">
                      {currentTrack.artworkUrl ? (
                        <img src={currentTrack.artworkUrl} alt="" className="w-full h-full object-cover" />
                      ) : (
                        <img src="./audra-logo.jpg" alt="" className="w-full h-full object-cover" />
                      )}
                    </div>
                    <canvas ref={canvasRef} width={250} height={88} className="w-full h-[88px]" />
                  </div>
                )}

                {/* Quick Audra Visualizer Mode Switcher on Hover */}
                <div className="absolute top-2.5 right-2.5 flex items-center gap-1 opacity-0 group-hover:opacity-100 transition bg-black/75 backdrop-blur-md p-1 rounded-full border border-white/15">
                  <button
                    onClick={() => setDeckMode("ART")}
                    className={`p-1.5 rounded-full cursor-pointer ${deckMode === "ART" ? "bg-white text-black" : "text-zinc-300"}`}
                    title="Album Artwork"
                  >
                    <ImageIcon className="w-3 h-3" />
                  </button>
                  <button
                    onClick={() => setDeckMode("VINYL")}
                    className={`p-1.5 rounded-full cursor-pointer ${deckMode === "VINYL" ? "bg-white text-black" : "text-zinc-300"}`}
                    title="Audra Vinyl Deck"
                  >
                    <Disc3 className="w-3 h-3" />
                  </button>
                  <button
                    onClick={() => setDeckMode("FFT")}
                    className={`p-1.5 rounded-full cursor-pointer ${deckMode === "FFT" ? "bg-white text-black" : "text-zinc-300"}`}
                    title="Live 512-pt FFT"
                  >
                    <AudioWaveform className="w-3 h-3" />
                  </button>
                  <button
                    onClick={onOpenStudio}
                    className="p-1.5 rounded-full text-zinc-300 hover:text-white cursor-pointer"
                    title="Open Full-Screen Audra Studio"
                  >
                    <Maximize2 className="w-3 h-3" />
                  </button>
                </div>
              </div>

              {/* Title + Artist + Green Checkmark Like Button */}
              <div className="flex items-start justify-between gap-2.5">
                <div className="min-w-0 flex-1">
                  <button
                    onClick={onOpenStudio}
                    className="text-[20px] font-extrabold text-white leading-tight hover:underline text-left block truncate w-full cursor-pointer"
                  >
                    {currentTrack.title}
                  </button>
                  <div className="text-[13.5px] text-[#B3B3B3] truncate mt-0.5">{currentTrack.artist}</div>
                  <div className="mt-1.5 inline-flex items-center gap-1.5 px-2 py-0.5 rounded bg-white/[0.08] text-[10px] font-bold tracking-wide text-zinc-300">
                    <span>{currentTrack.codecLabel}</span>
                    {currentTrack.sampleRateHz ? <span>· {(currentTrack.sampleRateHz / 1000).toFixed(1)} kHz</span> : null}
                  </div>
                </div>

                <button
                  onClick={onToggleFavorite}
                  className="w-7 h-7 rounded-full flex items-center justify-center shrink-0 mt-1 transition hover:scale-105 cursor-pointer"
                  style={{
                    backgroundColor: isFavorite ? accentHex : "rgba(255,255,255,0.1)",
                    color: isFavorite ? "#000000" : "#B3B3B3",
                  }}
                  title={isFavorite ? "Remove from Liked Songs" : "Save to Liked Songs"}
                >
                  {isFavorite ? <Check className="w-4 h-4" strokeWidth={3} /> : <Heart className="w-3.5 h-3.5" />}
                </button>
              </div>

              {/* Lyrics Preview Card (exact Spotify warm wine-red card aesthetic!) */}
              <div className="rounded-xl bg-gradient-to-b from-[#512224] to-[#3B1719] p-4 space-y-2.5 border border-white/[0.06]">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-white/90">Lyrics preview</span>
                  <button
                    onClick={onOpenStudio}
                    className="text-[11px] font-bold text-white/80 hover:text-white px-2 py-0.5 rounded-full bg-black/25 hover:bg-black/40 transition cursor-pointer"
                  >
                    Expand
                  </button>
                </div>

                {previewLyrics.length === 0 ? (
                  <div className="text-xs text-white/60 py-2">
                    Synced lyrics will appear automatically when available on LRCLIB.
                  </div>
                ) : (
                  <div className="space-y-1.5">
                    {previewLyrics.map((line, i) => (
                      <button
                        key={`${line.timeSec}-${i}`}
                        onClick={() => onSeek(line.timeSec)}
                        className={`block w-full text-left leading-snug transition cursor-pointer ${
                          i === 0
                            ? "text-[16px] font-extrabold text-white"
                            : i === 1
                              ? "text-[15px] font-bold text-white/85"
                              : "text-[14px] font-semibold text-white/45 hover:text-white/75"
                        }`}
                      >
                        {line.text}
                      </button>
                    ))}
                  </div>
                )}
              </div>

              {/* About the Artist Card (exact Spotify right-sidebar artist spotlight!) */}
              <div className="rounded-xl overflow-hidden bg-[#1F1F1F] border border-white/[0.06]">
                <div className="relative h-44 bg-[#282828]">
                  {artistSpotlight?.avatarUrl || currentTrack.artworkUrl ? (
                    <img
                      src={artistSpotlight?.avatarUrl || currentTrack.artworkUrl || ""}
                      alt={artistSpotlight?.name || currentTrack.artist}
                      className="w-full h-full object-cover object-top"
                    />
                  ) : (
                    <img src="./audra-logo.jpg" alt="" className="w-full h-full object-cover opacity-60" />
                  )}
                  <div className="absolute inset-0 bg-gradient-to-b from-black/55 via-transparent to-[#1F1F1F]" />
                  <div className="absolute top-3 left-3.5 text-xs font-bold text-white drop-shadow">
                    About the artist
                  </div>
                </div>
                <div className="px-3.5 pb-3.5 pt-1 space-y-1.5">
                  <div className="flex items-center gap-1.5">
                    <span className="text-[15px] font-bold text-white truncate">
                      {artistSpotlight?.name || currentTrack.artist}
                    </span>
                    <BadgeCheck className="w-4 h-4 shrink-0" style={{ color: accentHex }} />
                  </div>
                  <div className="text-xs text-[#A7A7A7]">
                    {artistSpotlight?.subtitle || "Featured Artist on Audra"}
                  </div>
                  <p className="text-xs text-[#B3B3B3] line-clamp-3 leading-relaxed pt-0.5">
                    {artistSpotlight?.description ||
                      `Streaming ${currentTrack.artist} in high-efficiency studio audio with 10-band DSP EQ and Audra Connect.`}
                  </p>
                </div>
              </div>
            </>
          )}
        </div>
      )}

      {/* Mode 2: UP NEXT QUEUE */}
      {tab === "QUEUE" && (
        <div className="flex-1 overflow-y-auto px-3 pb-4 space-y-4">
          {currentTrack && (
            <div>
              <div className="text-xs font-bold text-[#B3B3B3] px-2 mb-2">Now playing</div>
              <div className="flex items-center gap-2.5 p-2 rounded-lg bg-white/[0.06]">
                <img
                  src={currentTrack.artworkUrl || "./audra-logo.jpg"}
                  alt=""
                  className="w-10 h-10 rounded object-cover shrink-0"
                />
                <div className="min-w-0 flex-1">
                  <div className="text-[13px] font-semibold truncate" style={{ color: accentHex }}>
                    {currentTrack.title}
                  </div>
                  <div className="text-xs text-[#A7A7A7] truncate">{currentTrack.artist}</div>
                </div>
              </div>
            </div>
          )}

          <div>
            <div className="text-xs font-bold text-[#B3B3B3] px-2 mb-2">Next from: {queueLabel}</div>
            {queue.length === 0 ? (
              <div className="text-xs text-[#A7A7A7] px-2 py-4">Queue is empty.</div>
            ) : (
              <div className="space-y-0.5">
                {queue.map((t) => (
                  <div key={t.id} className="group flex items-center gap-2.5 p-2 rounded-lg hover:bg-white/[0.06]">
                    <button
                      onClick={() => onPlayTrack(t, queue, queueLabel)}
                      className="flex items-center gap-2.5 min-w-0 flex-1 text-left cursor-pointer"
                    >
                      <img
                        src={t.artworkUrl || "./audra-logo.jpg"}
                        alt=""
                        className="w-10 h-10 rounded object-cover shrink-0"
                      />
                      <div className="min-w-0 flex-1">
                        <div className="text-[13px] font-medium text-white truncate">{t.title}</div>
                        <div className="text-xs text-[#A7A7A7] truncate">{t.artist}</div>
                      </div>
                    </button>
                    <button
                      onClick={() => onRemoveFromQueue(t.id)}
                      className="opacity-0 group-hover:opacity-100 p-1.5 text-zinc-400 hover:text-red-400 cursor-pointer"
                      title="Remove"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Mode 3: QUICK AUDRA CONNECT DEVICES DRAWER */}
      {tab === "DEVICES" && (
        <div className="flex-1 overflow-y-auto px-3.5 pb-4 space-y-3">
          {/* Current Device: This Windows PC */}
          <button
            onClick={() => {
              if (isControllingRemote) onPullToPc();
            }}
            className={`w-full flex items-center gap-3 p-3 rounded-xl text-left transition cursor-pointer ${
              !isControllingRemote ? "bg-white/[0.09]" : "bg-white/[0.03] hover:bg-white/[0.07]"
            }`}
          >
            <Laptop2
              className="w-5 h-5 shrink-0"
              style={{ color: !isControllingRemote ? accentHex : "#B3B3B3" }}
            />
            <div className="min-w-0 flex-1">
              <div
                className="text-[13.5px] font-bold truncate"
                style={{ color: !isControllingRemote ? accentHex : "#FFFFFF" }}
              >
                {connectState?.myDeviceName || "This Windows PC"}
              </div>
              <div className="text-[11px] text-[#A7A7A7]">
                {!isControllingRemote ? "Current device" : "Click to switch playback here"}
              </div>
            </div>
          </button>

          <div className="text-[11px] font-bold uppercase tracking-wider text-[#A7A7A7] px-1 pt-1">
            Select another device
          </div>

          {connectState && connectState.devices.length > 0 ? (
            connectState.devices.map((peer) => {
              const active = connectState.activeDeviceId === peer.deviceId;
              return (
                <div
                  key={peer.deviceId}
                  onClick={() => onTransferToDevice(peer.deviceId)}
                  className={`p-3 rounded-xl transition cursor-pointer ${
                    active ? "bg-white/[0.1]" : "bg-white/[0.03] hover:bg-white/[0.07]"
                  }`}
                >
                  <div className="flex items-center gap-3">
                    <Smartphone
                      className="w-5 h-5 shrink-0"
                      style={{ color: active ? accentHex : "#B3B3B3" }}
                    />
                    <div className="min-w-0 flex-1">
                      <div
                        className="text-[13.5px] font-bold truncate"
                        style={{ color: active ? accentHex : "#FFFFFF" }}
                      >
                        {peer.name}
                      </div>
                      <div className="text-[11px] text-[#A7A7A7]">
                        {active ? "Playing now" : "Click to transfer playback"} ·{" "}
                        {peer.transport === "LAN_WIFI" ? "Wi-Fi" : "Relay"}
                      </div>
                    </div>
                  </div>
                  {active && (
                    <div
                      className="mt-2.5 pt-2.5 border-t border-white/10 flex items-center gap-2"
                      onClick={(e) => e.stopPropagation()}
                    >
                      <Volume2 className="w-3.5 h-3.5 shrink-0" style={{ color: accentHex }} />
                      <input
                        type="range"
                        min={0}
                        max={100}
                        value={connectState.remoteVolume}
                        onChange={(e) => onSetRemoteVolume(Number(e.target.value))}
                        className="audra-slider flex-1"
                      />
                    </div>
                  )}
                </div>
              );
            })
          ) : (
            <div className="rounded-xl bg-[#1C1C1C] p-3.5 text-xs text-[#A7A7A7] space-y-2">
              <div className="font-semibold text-white">Pair your Android phone</div>
              <div>
                Open Audra Mobile → Now Playing → Output → Pair PC and enter code{" "}
                <strong className="font-mono text-white">{connectState?.formattedPairCode || "----"}</strong>.
              </div>
            </div>
          )}

          <button
            onClick={onOpenConnectFull}
            className="w-full py-2.5 rounded-full bg-white text-black text-xs font-bold hover:scale-[1.01] transition cursor-pointer"
          >
            Open Audra Connect & QR Code
          </button>
        </div>
      )}
    </aside>
  );
};
