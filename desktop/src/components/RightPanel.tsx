import React from "react";
import {
  X,
  Check,
  Heart,
  Maximize2,
  Trash2,
  Laptop2,
  Smartphone,
  Volume2,
  BadgeCheck,
  ListMusic,
  Sparkles,
} from "lucide-react";
import type {
  ArtworkCornerStyle,
  AudraConnectSnapshot,
  DesktopArtistSpotlight,
  DesktopLyricLine,
  DesktopTrack,
  RightPanelTab,
} from "../types";
import type { AudraDesktopAudioEngine } from "../audio/audioEngine";
import { ArtistLinks, ArtworkImg } from "./UiPrimitives";
import { romanizeLyricsLine, tr } from "../utils/i18n";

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
  hideLyricsPreview?: boolean;
  hideSongStatus?: boolean;
  showStatsForNerds?: boolean;
  showQueueHistory?: boolean;
  syncedLyricsEnabled?: boolean;
  autoRomanizeLyrics?: boolean;
  reduceAnimation?: boolean;
  highPerformanceMode?: boolean;
  artworkCornerStyle?: ArtworkCornerStyle;
  appLanguage?: string;
  backStack?: DesktopTrack[];
  onToggleFavorite: () => void;
  onPlayTrack: (track: DesktopTrack, list?: DesktopTrack[], label?: string) => void;
  onRemoveFromQueue: (trackId: string) => void;
  onSeek: (sec: number) => void;
  onOpenStudio: () => void;
  onOpenLyrics?: () => void;
  onSearchArtist?: (artistName: string) => void;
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
  hideLyricsPreview = false,
  hideSongStatus = false,
  showStatsForNerds = true,
  showQueueHistory = false,
  syncedLyricsEnabled = true,
  autoRomanizeLyrics = true,
  reduceAnimation = false,
  highPerformanceMode = false,
  artworkCornerStyle = "ROUNDED",
  appLanguage = "English",
  backStack = [],
  onToggleFavorite,
  onPlayTrack,
  onRemoveFromQueue,
  onSeek,
  onOpenStudio,
  onOpenLyrics,
  onSearchArtist,
  onOpenConnectFull,
  onTransferToDevice,
  onPullToPc,
  onSetRemoteVolume,
}) => {
  const activeLyricIdx = syncedLyricsEnabled
    ? lyrics.reduce((acc, l, idx) => (l.timeSec <= positionSec ? idx : acc), -1)
    : 0;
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
            ? hideSongStatus
              ? tr(appLanguage, "nowPlaying")
              : queueLabel || tr(appLanguage, "nowPlaying")
            : tab === "QUEUE"
              ? tr(appLanguage, "queue")
              : tr(appLanguage, "devices")}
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
              {/* Clean Gallery-Grade Hero Album Artwork (click to open Audra Visualizers) */}
              <button
                type="button"
                onClick={onOpenStudio}
                className={`relative group w-full ${
                  artworkCornerStyle === "SQUARE"
                    ? "rounded-md"
                    : artworkCornerStyle === "CIRCULAR"
                      ? "rounded-full"
                      : "rounded-xl"
                } overflow-hidden bg-[#1D1D1D] aspect-square flex items-center justify-center cursor-pointer`}
                title="Open Audra Visualizers"
              >
                <ArtworkImg
                  src={currentTrack.artworkUrl}
                  alt={currentTrack.title}
                  className="w-full h-full object-cover transition duration-300 group-hover:scale-[1.02]"
                />
                <div className="absolute top-2.5 right-2.5 opacity-0 group-hover:opacity-100 transition bg-black/75 backdrop-blur-md p-2 rounded-full border border-white/15 text-white">
                  <Maximize2 className="w-3.5 h-3.5" />
                </div>
              </button>

              {/* Title + Artist + Green Checkmark Like Button */}
              <div className="flex items-start justify-between gap-2.5">
                <div className="min-w-0 flex-1">
                  <button
                    onClick={onOpenStudio}
                    className="text-[20px] font-extrabold text-white leading-tight hover:underline text-left block truncate w-full cursor-pointer"
                  >
                    {currentTrack.title}
                  </button>
                  <div className="text-[13.5px] text-[#B3B3B3] truncate mt-0.5">
                    <ArtistLinks artist={currentTrack.artist} onOpenArtist={onSearchArtist} />
                  </div>
                  {showStatsForNerds && (
                    <div className="mt-1.5 inline-flex items-center gap-1.5 px-2 py-0.5 rounded bg-white/[0.08] text-[10px] font-bold tracking-wide text-zinc-300">
                      <span>{currentTrack.codecLabel}</span>
                      {currentTrack.sampleRateHz ? <span>· {(currentTrack.sampleRateHz / 1000).toFixed(1)} kHz</span> : null}
                    </div>
                  )}
                </div>

                <button
                  onClick={onToggleFavorite}
                  className="w-7 h-7 rounded-full flex items-center justify-center shrink-0 mt-1 transition hover:scale-105 cursor-pointer"
                  style={{
                    backgroundColor: isFavorite ? accentHex : "rgba(255,255,255,0.1)",
                    color: isFavorite ? "#000000" : "var(--audra-icon)",
                  }}
                  title={isFavorite ? "Remove from Liked Songs" : "Save to Liked Songs"}
                >
                  {isFavorite ? <Check className="w-4 h-4" strokeWidth={3} /> : <Heart className="w-3.5 h-3.5" />}
                </button>
              </div>

              {/* Lyrics Preview Card (respects Hide Lyrics Preview, Synced Lyrics, Auto-romanize & Dynamic Accent!) */}
              {!hideLyricsPreview && (
              <div
                className="rounded-xl p-4 space-y-2.5 border border-white/[0.08]"
                style={{
                  background: `linear-gradient(180deg, ${accentHex}29 0%, ${accentHex}10 100%)`,
                }}
              >
                <div className="flex items-center justify-between">
                  <button
                    type="button"
                    onClick={onOpenLyrics || onOpenStudio}
                    className="text-xs font-bold text-white/90 hover:text-white transition cursor-pointer"
                  >
                    {tr(appLanguage, "lyrics")}
                  </button>
                  <button
                    onClick={onOpenLyrics || onOpenStudio}
                    className="text-[11px] font-bold text-white/85 hover:text-white px-2.5 py-0.5 rounded-full bg-black/25 hover:bg-black/40 transition cursor-pointer"
                  >
                    Expand
                  </button>
                </div>

                {previewLyrics.length === 0 ? (
                  <div className="text-xs text-zinc-400 py-2">
                    Lyrics will appear automatically when available.
                  </div>
                ) : (
                  <div className="space-y-1.5">
                    {previewLyrics.map((line, i) => {
                      const rom = autoRomanizeLyrics ? romanizeLyricsLine(line.text) : "";
                      return (
                        <button
                          key={`${line.timeSec}-${i}`}
                          onClick={() => onSeek(line.timeSec)}
                          className={`block w-full text-left leading-snug transition cursor-pointer ${
                            i === 0 && syncedLyricsEnabled
                              ? "text-[16px] font-extrabold text-white"
                              : i === 1
                                ? "text-[14.5px] font-bold text-zinc-200"
                                : "text-[13.5px] font-semibold text-zinc-400 hover:text-zinc-200"
                          }`}
                        >
                          <div>{line.text}</div>
                          {rom && (
                            <div className="text-[11px] font-medium opacity-75" style={{ color: i === 0 ? accentHex : undefined }}>
                              {rom}
                            </div>
                          )}
                        </button>
                      );
                    })}
                  </div>
                )}
              </div>
              )}

              {/* About the Artist Card */}
              <div className="rounded-xl overflow-hidden bg-[#1F1F1F] border border-white/[0.06]">
                <div
                  role="button"
                  tabIndex={0}
                  onClick={() => onSearchArtist?.(artistSpotlight?.name || currentTrack.artist.split(/,|&|feat\./i)[0].trim())}
                  onKeyDown={(e) => {
                    if (e.key === "Enter" || e.key === " ") {
                      e.preventDefault();
                      onSearchArtist?.(artistSpotlight?.name || currentTrack.artist.split(/,|&|feat\./i)[0].trim());
                    }
                  }}
                  className="relative h-44 bg-[#282828] cursor-pointer group/artistcard"
                  title={`Open ${artistSpotlight?.name || currentTrack.artist} artist page`}
                >
                  <ArtworkImg
                    src={artistSpotlight?.avatarUrl || currentTrack.artworkUrl}
                    alt={artistSpotlight?.name || currentTrack.artist}
                    className="w-full h-full object-cover object-top transition duration-300 group-hover/artistcard:scale-[1.03]"
                  />
                  <div
                    className="absolute inset-0"
                    style={{
                      background:
                        "linear-gradient(180deg, rgba(0,0,0,0.48) 0%, transparent 45%, var(--audra-elevated) 100%)",
                    }}
                  />
                  <div className="audra-keep-white absolute top-3 left-3.5 text-xs font-bold text-white drop-shadow">
                    About the artist
                  </div>
                </div>
                <div className="px-3.5 pb-3.5 pt-1 space-y-1.5">
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() =>
                        onSearchArtist?.(
                          artistSpotlight?.name || currentTrack.artist.split(/,|&|feat\./i)[0].trim()
                        )
                      }
                      className="text-[15px] font-bold text-white hover:underline truncate cursor-pointer text-left"
                      title={`Open ${artistSpotlight?.name || currentTrack.artist}`}
                    >
                      {artistSpotlight?.name || currentTrack.artist}
                    </button>
                    <BadgeCheck className="w-4 h-4 shrink-0" style={{ color: accentHex }} />
                  </div>
                  <div className="text-xs text-[#A7A7A7]">
                    {artistSpotlight?.subtitle || "Featured Artist on Audra"}
                  </div>
                  <p className="text-xs text-[#B3B3B3] line-clamp-3 leading-relaxed pt-0.5">
                    {artistSpotlight?.description ||
                      `Streaming ${currentTrack.artist} in high-efficiency studio audio with 10-band DSP EQ and Audra Connect.`}
                  </p>

                  {/* MusicBrainz Genre Tags */}
                  {artistSpotlight?.genres && artistSpotlight.genres.length > 0 && (
                    <div className="flex flex-wrap gap-1.5 pt-1.5">
                      {artistSpotlight.genres.slice(0, 4).map((g) => (
                        <span
                          key={g}
                          className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-white/[0.08] text-zinc-300 capitalize"
                        >
                          {g}
                        </span>
                      ))}
                    </div>
                  )}

                  {/* Similar Artists (Last.fm + Deezer) */}
                  {artistSpotlight?.similarArtists && artistSpotlight.similarArtists.length > 0 && (
                    <div className="pt-2.5 border-t border-white/[0.06] space-y-2">
                      <div className="text-[10.5px] font-bold uppercase tracking-wider text-zinc-400">
                        Similar artists
                      </div>
                      <div className="flex flex-wrap gap-1.5">
                        {artistSpotlight.similarArtists.slice(0, 5).map((sim) => (
                          <button
                            key={sim.name}
                            type="button"
                            onClick={() => onSearchArtist?.(sim.name)}
                            className="inline-flex items-center gap-1.5 pl-1 pr-2.5 py-1 rounded-full bg-white/[0.06] hover:bg-white/[0.14] text-[11px] font-semibold text-white transition cursor-pointer"
                            title={`Explore ${sim.name} (${sim.source})`}
                          >
                            {sim.artworkUrl ? (
                              <ArtworkImg
                                src={sim.artworkUrl}
                                alt={sim.name}
                                className="w-4 h-4 rounded-full object-cover"
                              />
                            ) : (
                              <span
                                className="w-4 h-4 rounded-full text-[9px] font-bold flex items-center justify-center text-black"
                                style={{ backgroundColor: accentHex }}
                              >
                                {sim.name.slice(0, 1).toUpperCase()}
                              </span>
                            )}
                            <span className="max-w-[110px] truncate">{sim.name}</span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  {artistSpotlight?.sourceLabel && (
                    <div className="text-[10px] text-zinc-500 pt-1">
                      Info: {artistSpotlight.sourceLabel}
                    </div>
                  )}
                </div>
              </div>
            </>
          )}
        </div>
      )}

      {/* Mode 2: UP NEXT QUEUE */}
      {tab === "QUEUE" && (
        <div className="flex-1 overflow-y-auto px-3 pb-4 space-y-4">
          {showQueueHistory && backStack.length > 0 && (
            <div>
              <div className="text-xs font-bold text-[#B3B3B3] px-2 mb-2">Previously played</div>
              <div className="space-y-0.5 opacity-80">
                {backStack.slice(0, 10).map((t) => (
                  <div
                    key={`hist_${t.id}`}
                    role="button"
                    tabIndex={0}
                    onClick={() => onPlayTrack(t, undefined, queueLabel)}
                    onKeyDown={(e) => {
                      if (e.key === "Enter" || e.key === " ") {
                        e.preventDefault();
                        onPlayTrack(t, undefined, queueLabel);
                      }
                    }}
                    className="w-full flex items-center gap-2.5 p-2 rounded-lg hover:bg-white/[0.06] text-left cursor-pointer"
                  >
                    <ArtworkImg src={t.artworkUrl} alt="" className="w-9 h-9 rounded object-cover shrink-0" />
                    <div className="min-w-0 flex-1">
                      <div className="text-[12.5px] font-medium text-zinc-200 truncate">{t.title}</div>
                      <div className="text-[11px] text-[#A7A7A7] truncate">
                        <ArtistLinks artist={t.artist} onOpenArtist={onSearchArtist} />
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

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
                  <div className="text-xs text-[#A7A7A7] truncate">
                    <ArtistLinks artist={currentTrack.artist} onOpenArtist={onSearchArtist} />
                  </div>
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
                    <div
                      role="button"
                      tabIndex={0}
                      onClick={() => onPlayTrack(t, queue, queueLabel)}
                      onKeyDown={(e) => {
                        if (e.key === "Enter" || e.key === " ") {
                          e.preventDefault();
                          onPlayTrack(t, queue, queueLabel);
                        }
                      }}
                      className="flex items-center gap-2.5 min-w-0 flex-1 text-left cursor-pointer"
                    >
                      <img
                        src={t.artworkUrl || "./audra-logo.jpg"}
                        alt=""
                        className="w-10 h-10 rounded object-cover shrink-0"
                      />
                      <div className="min-w-0 flex-1">
                        <div className="text-[13px] font-medium text-white truncate">{t.title}</div>
                        <div className="text-xs text-[#A7A7A7] truncate">
                          <ArtistLinks artist={t.artist} onOpenArtist={onSearchArtist} />
                        </div>
                      </div>
                    </div>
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
              style={{ color: !isControllingRemote ? accentHex : "var(--audra-icon)" }}
            />
            <div className="min-w-0 flex-1">
              <div
                className="text-[13.5px] font-bold truncate"
                style={{ color: !isControllingRemote ? accentHex : "var(--audra-text)" }}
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
              const isMobilePeer = peer.type === "ANDROID";
              return (
                <div
                  key={peer.deviceId}
                  role="button"
                  tabIndex={0}
                  onClick={() => {
                    if (!active) onTransferToDevice(peer.deviceId);
                  }}
                  onKeyDown={(e) => {
                    if ((e.key === "Enter" || e.key === " ") && !active) {
                      e.preventDefault();
                      onTransferToDevice(peer.deviceId);
                    }
                  }}
                  className={`p-3 rounded-xl transition ${
                    active ? "bg-white/[0.1] cursor-default" : "bg-white/[0.03] hover:bg-white/[0.07] cursor-pointer"
                  }`}
                >
                  <div className="flex items-center gap-3">
                    {isMobilePeer ? (
                      <Smartphone
                        className="w-5 h-5 shrink-0"
                        style={{ color: active ? accentHex : "var(--audra-icon)" }}
                      />
                    ) : (
                      <Laptop2
                        className="w-5 h-5 shrink-0"
                        style={{ color: active ? accentHex : "var(--audra-icon)" }}
                      />
                    )}
                    <div className="min-w-0 flex-1">
                      <div
                        className="text-[13.5px] font-bold truncate"
                        style={{ color: active ? accentHex : "var(--audra-text)" }}
                      >
                        {peer.name}
                      </div>
                      <div className="text-[11px] text-[#A7A7A7]">
                        {active ? "Active device · Live Sync" : "Click to switch audio here · Online"}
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
                        className="audra-slider flex-1 cursor-pointer"
                        style={{
                          background: `linear-gradient(to right, ${accentHex} ${connectState.remoteVolume}%, rgba(255,255,255,0.22) ${connectState.remoteVolume}%)`,
                        }}
                      />
                      <span className="text-[11px] tabular-nums text-zinc-300 w-8 text-right">
                        {connectState.remoteVolume}%
                      </span>
                    </div>
                  )}
                </div>
              );
            })
          ) : (
            <div className="rounded-xl bg-[#1C1C1C] p-3.5 text-xs text-[#A7A7A7] space-y-2 leading-relaxed">
              <div className="font-semibold text-white">
                {connectState?.isPaired ? "No other devices online" : "Connect your phone"}
              </div>
              <div>
                {connectState?.isPaired
                  ? `Open Audra on your phone and sign in with the same Google account (${connectState.formattedPairCode}) — it connects automatically.`
                  : "Sign in with Google on both your Android phone and Windows PC to switch sound seamlessly."}
              </div>
            </div>
          )}

          <button
            onClick={onOpenConnectFull}
            className="w-full py-2.5 rounded-full bg-white text-black text-xs font-bold hover:scale-[1.01] transition cursor-pointer"
          >
            Open Audra Connect
          </button>
        </div>
      )}
    </aside>
  );
};
