import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  Play,
  Heart,
  Check,
  Plus,
  FolderPlus,
  RefreshCw,
  Clock,
  Shuffle,
  SlidersHorizontal,
  Smartphone,
  Disc3,
  Trash2,
  Download,
  LogIn,
  LogOut,
  Link2,
  X,
} from "lucide-react";
import { AudraDesktopAudioEngine } from "./audio/audioEngine";
import { AppUpdateModal, MinimizedUpdatePill } from "./components/AppUpdateOverlays";
import { ArtistView, type ActiveArtistPage } from "./components/ArtistView";
import { ConnectPanel } from "./components/ConnectPanel";
import { EditProfileModal } from "./components/EditProfileModal";
import { EqualizerModal } from "./components/EqualizerModal";
import { NowPlayingStudio } from "./components/NowPlayingStudio";
import { PlayerBar } from "./components/PlayerBar";
import { RightPanel } from "./components/RightPanel";
import { SettingsPanel } from "./components/SettingsPanel";
import { Sidebar } from "./components/Sidebar";
import { SignInModal } from "./components/SignInModal";
import { TitleBar } from "./components/TitleBar";
import { ArtistLinks, ArtworkImg, HorizontalShelf } from "./components/UiPrimitives";
import { extractArtworkPalette, hexToRgba, type ExtractedPalette } from "./utils/artworkPalette";
import {
  AUDRA_MOODS,
  DEFAULT_DESKTOP_SETTINGS,
  DESKTOP_ACCENTS,
  type ActiveCollectionView,
  type AudraConnectSnapshot,
  type ChartSection,
  type CustomPlaylist,
  type DeezerDiscoveryBundle,
  type DesktopAccentKey,
  type DesktopAccountsState,
  type DesktopArtistSpotlight,
  type DesktopLyricLine,
  type DesktopReleaseCard,
  type DesktopSettings,
  type DesktopTrack,
  type DesktopUpdateState,
  type NavTab,
  type RepeatMode,
  type RightPanelTab,
  type SpotifyPlaylistSummary,
  type VisualMode,
} from "./types";

const STORAGE_LIKED_KEY = "audra_desktop_liked_v1";
const STORAGE_FOLDERS_KEY = "audra_desktop_folders_v1";
const STORAGE_PLAYLISTS_KEY = "audra_desktop_playlists_v1";
const STORAGE_RECENTS_KEY = "audra_desktop_recents_v1";
const STORAGE_ACCENT_KEY = "audra_desktop_accent_v1";
const STORAGE_SETTINGS_KEY = "audra_desktop_settings_v1";
const STORAGE_AUDIO_KEY = "audra_desktop_audio_v1";

function streamingMaxBitrate(q: DesktopSettings["streamingQuality"]): number {
  if (q === "LOW") return 96;
  if (q === "MEDIUM") return 160;
  if (q === "HIGH") return 256;
  return 99999;
}

const MIX_PALETTES = [
  { bg: "#22D3EE", text: "#000000" },
  { bg: "#FACC15", text: "#000000" },
  { bg: "#FB7185", text: "#000000" },
  { bg: "#E879F9", text: "#000000" },
  { bg: "#A3E635", text: "#000000" },
  { bg: "#60A5FA", text: "#000000" },
];

const RADIO_PALETTES = [
  "#7DD3C8",
  "#93C5FD",
  "#FDBA74",
  "#86EFAC",
  "#A5F3FC",
  "#F9A8D4",
];

function toWireTrack(t: DesktopTrack) {
  return {
    id: t.id,
    title: t.title,
    artist: t.artist,
    album: t.album,
    durationSec: t.durationSec || 210,
    youtubeVideoId: t.youtubeVideoId || null,
    artworkUrl: t.artworkUrl || null,
  };
}

function fromWireTrack(w: any): DesktopTrack | null {
  if (!w || !w.title) return null;
  const vid = w.youtubeVideoId || null;
  return {
    id: w.id || (vid ? `yt_${vid}` : `cn_${w.title}`),
    title: w.title,
    artist: w.artist || "Unknown Artist",
    album: w.album || "Audra Connect",
    durationSec: Number(w.durationSec) || 210,
    source: "YOUTUBE_MUSIC",
    youtubeVideoId: vid,
    artworkUrl: w.artworkUrl || (vid ? `https://i.ytimg.com/vi/${vid}/hqdefault.jpg` : null),
    codecLabel: "OPUS · 160k",
    bitrateKbps: 160,
    sampleRateHz: 48000,
  };
}

function formatDuration(sec: number): string {
  if (!sec || sec <= 0) return "--:--";
  const m = Math.floor(sec / 60);
  const s = Math.floor(sec % 60);
  return `${m}:${s.toString().padStart(2, "0")}`;
}

/** Ensures every local audio track always points to the live localhost `/local-art` proxy port (even across restarts). */
function withLiveLocalArt(track: DesktopTrack, base: string): DesktopTrack {
  if (track.source !== "LOCAL" || !track.localPath || !base) return track;
  const needsRewrite =
    !track.artworkUrl || /^http:\/\/127\.0\.0\.1:\d+\/local-art\?/i.test(track.artworkUrl);
  if (!needsRewrite) return track;
  let versionTag = "";
  if (track.artworkUrl) {
    try {
      versionTag = new URL(track.artworkUrl).searchParams.get("v") || "";
    } catch {
      // ignore
    }
  }
  const qs = new URLSearchParams({
    path: track.localPath,
    title: track.title || "",
    artist: track.artist || "",
  });
  if (versionTag) qs.set("v", versionTag);
  return {
    ...track,
    artworkUrl: `${base}/local-art?${qs.toString()}`,
  };
}

export default function App() {
  const audioRef = useRef<AudraDesktopAudioEngine | null>(null);
  if (!audioRef.current) {
    audioRef.current = new AudraDesktopAudioEngine();
  }
  const engine = audioRef.current;

  const [proxyBase, setProxyBase] = useState("");
  type NavEntry = {
    tab: NavTab;
    collection?: ActiveCollectionView | null;
    artistPage?: ActiveArtistPage | null;
  };
  const [navState, setNavState] = useState<{ stack: NavEntry[]; idx: number }>({
    stack: [{ tab: "HOME" }],
    idx: 0,
  });
  const activeEntry = navState.stack[navState.idx] || { tab: "HOME" as NavTab };
  const activeTab = activeEntry.tab;

  const navigateTo = useCallback(
    (tab: NavTab, collection?: ActiveCollectionView | null, artistPage?: ActiveArtistPage | null) => {
      setStudioOpen(false);
      setConfirmDeletePlaylistId(null);
      if (collection !== undefined) {
        setActiveCollection(collection);
      }
      if (artistPage !== undefined) {
        setActiveArtistPage(artistPage);
      }
      setNavState((prev) => {
        const cur = prev.stack[prev.idx];
        if (tab === "COLLECTION") {
          if (cur?.tab === "COLLECTION" && cur.collection?.id === collection?.id) {
            return prev;
          }
        } else if (tab === "ARTIST") {
          if (
            cur?.tab === "ARTIST" &&
            cur.artistPage?.name.toLowerCase() === artistPage?.name.toLowerCase()
          ) {
            return prev;
          }
        } else if (cur?.tab === tab) {
          return prev;
        }
        const entry: NavEntry = {
          tab,
          collection: tab === "COLLECTION" ? collection ?? null : undefined,
          artistPage: tab === "ARTIST" ? artistPage ?? null : undefined,
        };
        const nextStack = [...prev.stack.slice(0, prev.idx + 1), entry].slice(-30);
        return { stack: nextStack, idx: nextStack.length - 1 };
      });
    },
    []
  );

  const goBack = () => {
    setStudioOpen(false);
    setConfirmDeletePlaylistId(null);
    setNavState((prev) => {
      if (prev.idx <= 0) return prev;
      const nextIdx = prev.idx - 1;
      const target = prev.stack[nextIdx];
      if (target?.tab === "COLLECTION") setActiveCollection(target.collection || null);
      if (target?.tab === "ARTIST") setActiveArtistPage(target.artistPage || null);
      return { ...prev, idx: nextIdx };
    });
  };
  const goForward = () => {
    setStudioOpen(false);
    setConfirmDeletePlaylistId(null);
    setNavState((prev) => {
      if (prev.idx >= prev.stack.length - 1) return prev;
      const nextIdx = prev.idx + 1;
      const target = prev.stack[nextIdx];
      if (target?.tab === "COLLECTION") setActiveCollection(target.collection || null);
      if (target?.tab === "ARTIST") setActiveArtistPage(target.artistPage || null);
      return { ...prev, idx: nextIdx };
    });
  };

  // Layout & Personalization
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const [rightPanelOpen, setRightPanelOpen] = useState(() =>
    typeof window !== "undefined" ? window.innerWidth >= 1160 : true
  );
  const [rightPanelTab, setRightPanelTab] = useState<RightPanelTab>("NOW_PLAYING");
  const [homeChip, setHomeChip] = useState<"ALL" | "MUSIC" | "LOCAL" | "CHARTS">("ALL");
  const [confirmDeletePlaylistId, setConfirmDeletePlaylistId] = useState<string | null>(null);
  const [importingSpotify, setImportingSpotify] = useState(false);
  const [hasSearchedOnce, setHasSearchedOnce] = useState(false);
  const [accentKey, setAccentKey] = useState<DesktopAccentKey>(() => {
    const saved = localStorage.getItem(STORAGE_ACCENT_KEY) as DesktopAccentKey | null;
    return saved && saved in DESKTOP_ACCENTS ? saved : "DYNAMIC";
  });
  const [dynamicPalette, setDynamicPalette] = useState<ExtractedPalette>({
    accentHex: "#1ED760",
    secondaryHex: "#0EA5E9",
    deepBgHex: "#0B1612",
    glowRgba: "rgba(30, 215, 96, 0.24)",
  });

  // Catalog & Collections
  const [charts, setCharts] = useState<ChartSection[]>([]);
  const [newReleases, setNewReleases] = useState<DesktopReleaseCard[]>([]);
  const [deezerDiscovery, setDeezerDiscovery] = useState<DeezerDiscoveryBundle>({
    trendingTracks: [],
    topAlbums: [],
    genres: [],
  });
  const [loadingCharts, setLoadingCharts] = useState(true);
  const [activeCollection, setActiveCollection] = useState<ActiveCollectionView | null>(null);
  const [activeArtistPage, setActiveArtistPage] = useState<ActiveArtistPage | null>(null);
  const artistLoadSeqRef = useRef(0);

  // In-App Software Updater (GitHub Releases 1nsayne/Audra, matching Audra Mobile)
  const [updateState, setUpdateState] = useState<DesktopUpdateState | null>(null);
  const [updateModalVisible, setUpdateModalVisible] = useState(false);
  const [updateMinimized, setUpdateMinimized] = useState(false);

  // Per-User Accounts & Personalized Recommendations (Spotify-Style Audra Cloud Account + Optional Spotify)
  const [accounts, setAccounts] = useState<DesktopAccountsState>({
    audra: null,
    youtube: null,
    spotify: null,
    localProfiles: [],
    activeLocalProfile: null,
  });
  const [signInModalOpen, setSignInModalOpen] = useState(false);
  const [editProfileOpen, setEditProfileOpen] = useState(false);
  const [desktopSettings, setDesktopSettings] = useState<DesktopSettings>(() => {
    try {
      const parsed = JSON.parse(localStorage.getItem(STORAGE_SETTINGS_KEY) || "{}");
      return { ...DEFAULT_DESKTOP_SETTINGS, ...parsed };
    } catch {
      return DEFAULT_DESKTOP_SETTINGS;
    }
  });
  const updateDesktopSettings = useCallback((patch: Partial<DesktopSettings>) => {
    setDesktopSettings((prev) => ({ ...prev, ...patch }));
  }, []);
  const accent = useMemo(() => {
    if (accentKey === "DYNAMIC") {
      return {
        label: "Dynamic (Album)",
        hex: dynamicPalette.accentHex,
        glow: dynamicPalette.glowRgba,
      };
    }
    if (accentKey === "CUSTOM") {
      const hex = /^#[0-9A-Fa-f]{6}$/.test(desktopSettings.customAccentHex || "")
        ? desktopSettings.customAccentHex.toUpperCase()
        : "#1ED760";
      return {
        label: "Custom",
        hex,
        glow: hexToRgba(hex, 0.24),
      };
    }
    return DESKTOP_ACCENTS[accentKey] || DESKTOP_ACCENTS.EMERALD;
  }, [accentKey, dynamicPalette, desktopSettings.customAccentHex]);
  const [ytQuickPicks, setYtQuickPicks] = useState<DesktopTrack[]>([]);
  const [ytPersonalMixes, setYtPersonalMixes] = useState<DesktopReleaseCard[]>([]);
  const [ytPlaylists, setYtPlaylists] = useState<DesktopReleaseCard[]>([]);
  const [ytLikedSongs, setYtLikedSongs] = useState<DesktopTrack[]>([]);
  const [spotifyPlaylists, setSpotifyPlaylists] = useState<SpotifyPlaylistSummary[]>([]);
  const [importedSpotifyTracks, setImportedSpotifyTracks] = useState<Record<string, DesktopTrack[]>>({});
  const [signingInProvider, setSigningInProvider] = useState<"YTM" | "SPOTIFY" | null>(null);
  const [spotifyLinkInput, setSpotifyLinkInput] = useState("");

  const [searchQuery, setSearchQuery] = useState("");
  const [searchResults, setSearchResults] = useState<DesktopTrack[]>([]);
  const [searching, setSearching] = useState(false);

  const [localFolders, setLocalFolders] = useState<string[]>(() => {
    try {
      return JSON.parse(localStorage.getItem(STORAGE_FOLDERS_KEY) || "[]");
    } catch {
      return [];
    }
  });
  const [localTracks, setLocalTracks] = useState<DesktopTrack[]>([]);

  const [likedTracks, setLikedTracks] = useState<DesktopTrack[]>(() => {
    try {
      return JSON.parse(localStorage.getItem(STORAGE_LIKED_KEY) || "[]");
    } catch {
      return [];
    }
  });

  const [customPlaylists, setCustomPlaylists] = useState<CustomPlaylist[]>(() => {
    try {
      return JSON.parse(localStorage.getItem(STORAGE_PLAYLISTS_KEY) || "[]");
    } catch {
      return [];
    }
  });

  const [recentTracks, setRecentTracks] = useState<DesktopTrack[]>(() => {
    try {
      return JSON.parse(localStorage.getItem(STORAGE_RECENTS_KEY) || "[]");
    } catch {
      return [];
    }
  });

  // Playback State
  const [currentTrack, setCurrentTrack] = useState<DesktopTrack | null>(null);
  const [queue, setQueue] = useState<DesktopTrack[]>([]);
  const [backStack, setBackStack] = useState<DesktopTrack[]>([]);
  const [queueLabel, setQueueLabel] = useState("Audra Studio");
  const [isPlaying, setIsPlaying] = useState(false);
  const [isLoadingStream, setIsLoadingStream] = useState(false);
  const [positionSec, setPositionSec] = useState(0);
  const [durationSec, setDurationSec] = useState(0);
  const [volume, setVolume] = useState(80);
  const [shuffle, setShuffle] = useState(false);
  const [repeatMode, setRepeatMode] = useState<RepeatMode>("OFF");
  const [lyrics, setLyrics] = useState<DesktopLyricLine[]>([]);
  const [artistSpotlight, setArtistSpotlight] = useState<DesktopArtistSpotlight | null>(null);

  // Studio, EQ, Sleep Timer, Downloads, Cache & Toast
  const [appVersion, setAppVersion] = useState(__APP_VERSION__);
  const [studioOpen, setStudioOpen] = useState(false);
  const [studioFocus, setStudioFocus] = useState<"VISUAL" | "LYRICS">("VISUAL");
  const [savedAudioPrefs] = useState<{
    visualMode?: VisualMode;
    eqEnabled?: boolean;
    eqBands?: number[];
    normalizationEnabled?: boolean;
  }>(() => {
    try {
      return JSON.parse(localStorage.getItem(STORAGE_AUDIO_KEY) || "{}");
    } catch {
      return {};
    }
  });
  const [visualMode, setVisualMode] = useState<VisualMode>(savedAudioPrefs.visualMode || "VINYL");
  const [eqOpen, setEqOpen] = useState(false);
  const [eqEnabled, setEqEnabled] = useState(savedAudioPrefs.eqEnabled ?? true);
  const [eqBands, setEqBands] = useState<number[]>(
    Array.isArray(savedAudioPrefs.eqBands) && savedAudioPrefs.eqBands.length === 10
      ? savedAudioPrefs.eqBands
      : [1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6]
  );
  const [normalizationEnabled, setNormalizationEnabled] = useState(savedAudioPrefs.normalizationEnabled ?? true);
  const [sleepTimerRemainingSec, setSleepTimerRemainingSec] = useState<number | null>(null);
  const [downloadedTracks, setDownloadedTracks] = useState<DesktopTrack[]>([]);
  const [cachedSongsInfo, setCachedSongsInfo] = useState<{ count: number; totalMb: number }>({
    count: 0,
    totalMb: 0,
  });
  const sessionPlayedIdsRef = useRef<Set<string>>(new Set());
  const preloadedNextVidRef = useRef<string | null>(null);
  const crossfadeFiredForTrackRef = useRef<string | null>(null);
  const desktopSettingsRef = useRef(desktopSettings);
  desktopSettingsRef.current = desktopSettings;
  const [toast, setToast] = useState<string | null>(null);
  const [addToPlaylistTrack, setAddToPlaylistTrack] = useState<DesktopTrack | null>(null);

  // Audra Connect
  const [connectState, setConnectState] = useState<AudraConnectSnapshot | null>(null);
  const isControllingRemote = Boolean(
    connectState?.isPaired &&
      connectState.activeDeviceId &&
      connectState.activeDeviceId !== connectState.myDeviceId
  );

  const stateRef = useRef({
    currentTrack,
    queue,
    backStack,
    queueLabel,
    isPlaying,
    positionSec,
    durationSec,
    volume,
    shuffle,
    repeatMode,
    proxyBase,
    connectState,
    isControllingRemote,
    likedTracks,
    customPlaylists,
    recentTracks,
    localTracks,
  });
  stateRef.current = {
    currentTrack,
    queue,
    backStack,
    queueLabel,
    isPlaying,
    positionSec,
    durationSec,
    volume,
    shuffle,
    repeatMode,
    proxyBase,
    connectState,
    isControllingRemote,
    likedTracks,
    customPlaylists,
    recentTracks,
    localTracks,
  };
  const playSeqRef = useRef(0);
  const localTakeoverGraceUntilRef = useRef(0);
  const lastAutoSyncAtRef = useRef(0);
  const lastVolBroadcastAtRef = useRef(0);
  const lastRemoteVolThrottleRef = useRef(0);
  const remoteVolTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const pullFallbackTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const searchDebounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 3200);
  }, []);

  const sendRemoteVolumeThrottled = useCallback((vol: number) => {
    const clamped = Math.max(0, Math.min(100, Math.round(vol)));
    const targetId = stateRef.current.connectState?.activeDeviceId;
    if (!targetId || targetId === stateRef.current.connectState?.myDeviceId) return;
    // Update UI optimistically right away
    setConnectState((prev) => (prev ? { ...prev, remoteVolume: clamped } : prev));
    const now = Date.now();
    if (now - lastRemoteVolThrottleRef.current >= 120) {
      lastRemoteVolThrottleRef.current = now;
      void window.audra.sendRemoteCommand(targetId, "SET_VOLUME", { volume: clamped });
    } else {
      if (remoteVolTimerRef.current) clearTimeout(remoteVolTimerRef.current);
      remoteVolTimerRef.current = setTimeout(() => {
        lastRemoteVolThrottleRef.current = Date.now();
        const latestId = stateRef.current.connectState?.activeDeviceId;
        if (latestId && latestId !== stateRef.current.connectState?.myDeviceId) {
          void window.audra.sendRemoteCommand(latestId, "SET_VOLUME", { volume: clamped });
        }
      }, 120);
    }
  }, []);

  const buildLocalWireState = useCallback(
    (forceActive = false) => {
      const s = stateRef.current;
      const active = forceActive || !s.isControllingRemote;
      const posMs = active
        ? Math.max(0, Math.round(engine.audio.currentTime * 1000))
        : Math.round(s.positionSec * 1000);
      return {
        isActivePlayer: active && Boolean(s.currentTrack),
        track: s.currentTrack ? toWireTrack(s.currentTrack) : null,
        isPlaying: active ? !engine.audio.paused : false,
        positionMs: posMs,
        volume: s.volume,
        shuffle: s.shuffle,
        repeatMode: s.repeatMode,
        queueLabel: s.queueLabel,
        queue: s.queue.slice(0, 35).map(toWireTrack),
      };
    },
    [engine]
  );

  const broadcastState = useCallback(
    (forceRelay = false) => {
      if (stateRef.current.isControllingRemote) return;
      void window.audra.updateLocalConnectState(buildLocalWireState(true), true, forceRelay);
    },
    [buildLocalWireState]
  );

  const hydrateTrackExtras = useCallback((track: DesktopTrack) => {
    setLyrics([]);
    setArtistSpotlight(null);
    void window.audra
      .fetchLyrics(
        track.title,
        track.artist,
        track.durationSec || 0,
        track.youtubeVideoId || null,
        track.localPath || null
      )
      .then((lines) => {
        if (stateRef.current.currentTrack?.id === track.id) setLyrics(lines);
      });
    void window.audra
      .fetchArtistSpotlight(track.artist, desktopSettingsRef.current.lastFmApiKey)
      .then((spot) => {
        if (stateRef.current.currentTrack?.id === track.id) setArtistSpotlight(spot);
      });
  }, []);

  const playTrack = useCallback(
    async (
      track: DesktopTrack,
      upcomingList?: DesktopTrack[],
      label?: string,
      opts?: { startPosSec?: number; autoPlay?: boolean; bypassRemoteForward?: boolean }
    ) => {
      const s = stateRef.current;
      const bypass = opts?.bypassRemoteForward ?? false;
      const trackWithArt = withLiveLocalArt(track, s.proxyBase);

      // Record in Recents & session played set (for "Don't repeat songs in current session")
      sessionPlayedIdsRef.current.add(trackWithArt.id);
      if (trackWithArt.youtubeVideoId) sessionPlayedIdsRef.current.add(trackWithArt.youtubeVideoId);
      setRecentTracks((prev) => [trackWithArt, ...prev.filter((x) => x.id !== trackWithArt.id)].slice(0, 50));

      const remoteSelectedAndOnline = Boolean(
        s.isControllingRemote &&
          s.connectState?.activeDeviceId &&
          s.connectState.devices.some((d) => d.deviceId === s.connectState?.activeDeviceId)
      );
      if (!bypass && remoteSelectedAndOnline && s.connectState?.activeDeviceId && track.youtubeVideoId) {
        const up = (upcomingList || [])
          .filter((x) => x.id !== track.id)
          .slice(0, 35)
          .map(toWireTrack);
        void window.audra.sendRemoteCommand(s.connectState.activeDeviceId, "PLAY_TRACK", {
          track: toWireTrack(track),
          queue: up,
          queueLabel: label || track.album || "Audra Connect",
        });
        setCurrentTrack(track);
        setIsPlaying(true);
        setPositionSec(0);
        hydrateTrackExtras(track);
        return;
      }

      if (!bypass) await window.audra.setLocalActiveDevice();
      const myPlaySeq = ++playSeqRef.current;
      localTakeoverGraceUntilRef.current = Date.now() + 8_000;

      if (s.currentTrack && s.currentTrack.id !== track.id) {
        setBackStack((prev) => [s.currentTrack!, ...prev.filter((p) => p.id !== s.currentTrack!.id)].slice(0, 40));
      }

      let nextQueue = s.queue;
      if (upcomingList) {
        const idx = upcomingList.findIndex((x) => x.id === track.id);
        nextQueue = idx >= 0 ? upcomingList.slice(idx + 1) : upcomingList.filter((x) => x.id !== track.id);
        setQueue(nextQueue);
      } else {
        nextQueue = s.queue.filter((x) => x.id !== track.id);
        setQueue(nextQueue);
      }
      if (label) setQueueLabel(label);

      setCurrentTrack(trackWithArt);
      setPositionSec(opts?.startPosSec || 0);
      setDurationSec(trackWithArt.durationSec || 0);
      setIsLoadingStream(true);
      hydrateTrackExtras(trackWithArt);

      const base = s.proxyBase || (await window.audra.getProxyBaseUrl());
      let resolvedTrack = withLiveLocalArt(trackWithArt, base);
      if (resolvedTrack.artworkUrl !== trackWithArt.artworkUrl) {
        setCurrentTrack(resolvedTrack);
        setRecentTracks((prev) =>
          prev.map((x) => (x.id === resolvedTrack.id ? resolvedTrack : x))
        );
      }
      let playUrl = "";
      let loudnessDb: number | null = null;

      if (resolvedTrack.source === "LOCAL" && resolvedTrack.localPath) {
        playUrl = `${base}/local?path=${encodeURIComponent(resolvedTrack.localPath)}`;
      } else if (resolvedTrack.streamUrl && /^https?:\/\//i.test(resolvedTrack.streamUrl)) {
        playUrl = `${base}/lossless-stream?url=${encodeURIComponent(resolvedTrack.streamUrl)}`;
      } else {
        const cfgNow = desktopSettingsRef.current;
        const maxBitrate = streamingMaxBitrate(cfgNow.streamingQuality);
        let losslessUpgrade: DesktopTrack | null = null;
        if (cfgNow.losslessAudioEnabled && cfgNow.streamingQuality === "LOSSLESS") {
          if (cfgNow.jellyfinEnabled && cfgNow.jellyfinServerUrl && cfgNow.jellyfinAccessToken && cfgNow.jellyfinUserId) {
            try {
              losslessUpgrade = await window.audra.findJellyfinMatch(
                {
                  serverUrl: cfgNow.jellyfinServerUrl,
                  userId: cfgNow.jellyfinUserId,
                  accessToken: cfgNow.jellyfinAccessToken,
                },
                track.title,
                track.artist
              );
            } catch {
              losslessUpgrade = null;
            }
          }
          if (!losslessUpgrade && cfgNow.subsonicEnabled && cfgNow.subsonicServerUrl && cfgNow.subsonicUsername) {
            try {
              losslessUpgrade = await window.audra.findSubsonicMatch(
                {
                  serverUrl: cfgNow.subsonicServerUrl,
                  username: cfgNow.subsonicUsername,
                  password: cfgNow.subsonicPassword,
                },
                track.title,
                track.artist
              );
            } catch {
              losslessUpgrade = null;
            }
          }
        }

        if (losslessUpgrade?.streamUrl) {
          resolvedTrack = {
            ...track,
            streamUrl: losslessUpgrade.streamUrl,
            codecLabel: losslessUpgrade.codecLabel,
            bitrateKbps: losslessUpgrade.bitrateKbps,
            sampleRateHz: losslessUpgrade.sampleRateHz,
            isHiRes: true,
          };
          setCurrentTrack(resolvedTrack);
          playUrl = `${base}/lossless-stream?url=${encodeURIComponent(losslessUpgrade.streamUrl)}`;
        } else {
          let vid = resolvedTrack.youtubeVideoId;
          // If transferred from phone without a YouTube ID (e.g. phone local file), check PC's local Hi-Res library first!
          if (!vid) {
            const norm = (str: string) =>
              String(str || "")
                .toLowerCase()
                .replace(/\([^)]*\)|\[[^\]]*\]/g, " ")
                .replace(/[^a-z0-9\s]/g, " ")
                .replace(/\s+/g, " ")
                .trim();
            const wantT = norm(resolvedTrack.title);
            const wantA = norm(resolvedTrack.artist);
            const localMatch = (stateRef.current.localTracks || []).find((lt) => {
              if (!lt.localPath) return false;
              const ltT = norm(lt.title);
              const ltA = norm(lt.artist);
              return (
                wantT.length >= 2 &&
                (ltT === wantT || ltT.includes(wantT) || wantT.includes(ltT)) &&
                (!wantA || wantA === "unknown artist" || ltA.includes(wantA) || wantA.includes(ltA))
              );
            });
            if (localMatch?.localPath) {
              resolvedTrack = withLiveLocalArt(localMatch, base);
              setCurrentTrack(resolvedTrack);
              setDurationSec(resolvedTrack.durationSec || 0);
              playUrl = `${base}/local?path=${encodeURIComponent(localMatch.localPath)}`;
            }
          }

          if (!playUrl) {
            if (!vid) {
              const verified = await window.audra.findVerifiedTrack(
                resolvedTrack.title,
                resolvedTrack.artist,
                resolvedTrack.durationSec || 0
              );
              vid = verified?.youtubeVideoId || null;
              if (!vid) {
                const found = await window.audra.searchMusic(`${resolvedTrack.title} ${resolvedTrack.artist}`);
                vid = found[0]?.youtubeVideoId || null;
              }
            }
            if (playSeqRef.current !== myPlaySeq) return;
            if (!vid) {
              setIsLoadingStream(false);
              showToast(`Could not find stream for "${resolvedTrack.title}"`);
              return;
            }
            let info = await window.audra.resolveStream(vid, false, maxBitrate);
            if (!info) {
              info = await window.audra.resolveStream(vid, true, maxBitrate);
            }
            if (playSeqRef.current !== myPlaySeq) return;
            if (!info) {
              setIsLoadingStream(false);
              showToast(`Stream unavailable for "${resolvedTrack.title}"`);
              return;
            }
            loudnessDb = info.loudnessDb ?? null;
            resolvedTrack = {
              ...resolvedTrack,
              youtubeVideoId: vid,
              durationSec: info.durationSec || resolvedTrack.durationSec,
              codecLabel: `${info.codec} · ${info.bitrateKbps}k · YouTube`,
              bitrateKbps: info.bitrateKbps,
              sampleRateHz: info.sampleRateHz,
            };
            setCurrentTrack(resolvedTrack);
            setDurationSec(resolvedTrack.durationSec || 0);
            playUrl = `${base}/stream?videoId=${encodeURIComponent(vid)}&maxBitrate=${maxBitrate}`;
          }
        }
      }

      if (playSeqRef.current !== myPlaySeq) return;
      const curSettings = desktopSettingsRef.current;
      const effectiveCrossfade = curSettings.automixEnabled ? 5 : curSettings.crossfadeSec;
      crossfadeFiredForTrackRef.current = null;
      preloadedNextVidRef.current = null;

      const startEnginePlayback = async (targetUrl: string) => {
        await engine.loadAndPlay(targetUrl, opts?.startPosSec || 0, opts?.autoPlay !== false, loudnessDb, {
          crossfadeSec: effectiveCrossfade,
          replayGainTrackDb: resolvedTrack.replayGainTrackDb ?? null,
          replayGainAlbumDb: resolvedTrack.replayGainAlbumDb ?? null,
          isAlbumContext: Boolean(label && !/radio|search|liked/i.test(label)),
        });
      };

      try {
        await startEnginePlayback(playUrl);
        if (playSeqRef.current !== myPlaySeq) return;
        setIsPlaying(opts?.autoPlay !== false);
        void window.audra.getCachedSongs?.().then((c) => {
          if (c) setCachedSongsInfo({ count: c.items.length, totalMb: c.totalMb });
        });
      } catch (firstErr: any) {
        if (playSeqRef.current !== myPlaySeq) return;
        if (firstErr?.name === "AbortError") {
          setIsLoadingStream(false);
          return;
        }
        // Auto-retry once with a freshly resolved YouTube URL (handles expired CDN signatures / stale cache)
        let recovered = false;
        if (resolvedTrack.youtubeVideoId) {
          try {
            const maxBitrate = streamingMaxBitrate(desktopSettingsRef.current.streamingQuality);
            const freshInfo = await window.audra.resolveStream(resolvedTrack.youtubeVideoId, true, maxBitrate);
            if (playSeqRef.current !== myPlaySeq) return;
            if (freshInfo) {
              const freshUrl = `${base}/stream?videoId=${encodeURIComponent(resolvedTrack.youtubeVideoId)}&maxBitrate=${maxBitrate}&refresh=1`;
              await startEnginePlayback(freshUrl);
              if (playSeqRef.current !== myPlaySeq) return;
              recovered = true;
              setIsPlaying(opts?.autoPlay !== false);
            }
          } catch {
            recovered = false;
          }
        }
        if (!recovered) {
          setIsPlaying(false);
          const reason = firstErr?.name === "NotAllowedError" ? " (audio permission blocked)" : "";
          showToast(`Playback failed for "${resolvedTrack.title}"${reason}`);
        }
      } finally {
        if (playSeqRef.current === myPlaySeq) {
          setIsLoadingStream(false);
        }
      }

      if (nextQueue.length === 0) {
        const fillRadio = async () => {
          const radio = resolvedTrack.youtubeVideoId
            ? await window.audra.fetchSongRadio(resolvedTrack.youtubeVideoId).catch(() => [])
            : [];
          const recs =
            radio.length < 4
              ? await window.audra
                  .fetchTrackRecommendations?.(
                    resolvedTrack.title,
                    resolvedTrack.artist,
                    desktopSettingsRef.current.lastFmApiKey
                  )
                  .catch(() => [])
              : [];
          const combined = [...radio, ...(recs || [])];
          if (combined.length > 0 && stateRef.current.currentTrack?.id === resolvedTrack.id) {
            const filtered = desktopSettingsRef.current.dontRepeatSession
              ? combined.filter(
                  (r) =>
                    !sessionPlayedIdsRef.current.has(r.id) &&
                    (!r.youtubeVideoId || !sessionPlayedIdsRef.current.has(r.youtubeVideoId))
                )
              : combined;
            setQueue(filtered.length > 0 ? filtered : combined);
            setQueueLabel(`${resolvedTrack.title} Radio`);
          }
        };
        void fillRadio();
      }

      if ("mediaSession" in navigator) {
        navigator.mediaSession.metadata = new MediaMetadata({
          title: resolvedTrack.title,
          artist: resolvedTrack.artist,
          album: resolvedTrack.album,
          artwork: resolvedTrack.artworkUrl
            ? [{ src: resolvedTrack.artworkUrl, sizes: "512x512", type: "image/jpeg" }]
            : [],
        });
      }

      setTimeout(() => broadcastState(true), 350);
      if (stateRef.current.connectState?.isPaired && resolvedTrack.youtubeVideoId) {
        void window.audra.sendRecentTrack(toWireTrack(resolvedTrack));
      }
    },
    [engine, broadcastState, hydrateTrackExtras, showToast]
  );

  const togglePlayPause = useCallback(
    (bypassRemote = false) => {
      const s = stateRef.current;
      if (!s.currentTrack) return;
      if (!bypassRemote && s.isControllingRemote && s.connectState?.activeDeviceId) {
        const next = !s.isPlaying;
        void window.audra.sendRemoteCommand(s.connectState.activeDeviceId, next ? "PLAY" : "PAUSE");
        setIsPlaying(next);
        return;
      }
      if (engine.audio.paused) {
        void window.audra.setLocalActiveDevice().then(() =>
          engine.play().then(() => {
            setIsPlaying(true);
            broadcastState(true);
          })
        );
      } else {
        engine.pause();
        setIsPlaying(false);
        broadcastState(true);
      }
    },
    [engine, broadcastState]
  );

  const handleSeek = useCallback(
    (sec: number, bypassRemote = false) => {
      const s = stateRef.current;
      if (!bypassRemote && s.isControllingRemote && s.connectState?.activeDeviceId) {
        void window.audra.sendRemoteCommand(s.connectState.activeDeviceId, "SEEK", {
          positionMs: Math.round(sec * 1000),
        });
        setPositionSec(sec);
        return;
      }
      engine.seekTo(sec);
      setPositionSec(sec);
      broadcastState(false);
    },
    [engine, broadcastState]
  );

  const skipNext = useCallback(
    (bypassRemote = false) => {
      const s = stateRef.current;
      if (!bypassRemote && s.isControllingRemote && s.connectState?.activeDeviceId) {
        void window.audra.sendRemoteCommand(s.connectState.activeDeviceId, "NEXT");
        return;
      }
      if (s.queue.length === 0) {
        // Honor "Continue to next album" before falling back to silence/radio
        if (desktopSettingsRef.current.continueToNextAlbum && s.customPlaylists.length > 0) {
          const curIdx = s.customPlaylists.findIndex((p) => p.name === s.queueLabel);
          const nextPl = s.customPlaylists[(curIdx + 1) % s.customPlaylists.length];
          if (nextPl && nextPl.tracks.length > 0) {
            void playTrack(nextPl.tracks[0], nextPl.tracks, nextPl.name, { bypassRemoteForward: bypassRemote });
            showToast(`Continuing to "${nextPl.name}"`);
          }
        }
        return;
      }
      const eligibleQueue = desktopSettingsRef.current.dontRepeatSession
        ? s.queue.filter(
            (q) =>
              !sessionPlayedIdsRef.current.has(q.id) &&
              (!q.youtubeVideoId || !sessionPlayedIdsRef.current.has(q.youtubeVideoId))
          )
        : s.queue;
      const pool = eligibleQueue.length > 0 ? eligibleQueue : s.queue;
      const pickIdx = s.shuffle ? Math.floor(Math.random() * pool.length) : 0;
      const next = pool[pickIdx];
      const rest = s.queue.filter((item) => item.id !== next.id);
      void playTrack(next, [next, ...rest], s.queueLabel, { bypassRemoteForward: bypassRemote });
    },
    [playTrack]
  );

  const skipPrev = useCallback(
    (bypassRemote = false) => {
      const s = stateRef.current;
      if (!bypassRemote && s.isControllingRemote && s.connectState?.activeDeviceId) {
        void window.audra.sendRemoteCommand(s.connectState.activeDeviceId, "PREVIOUS");
        return;
      }
      if (engine.audio.currentTime > 4) {
        handleSeek(0, bypassRemote);
        return;
      }
      const prev = s.backStack[0];
      if (!prev) {
        handleSeek(0, bypassRemote);
        return;
      }
      setBackStack((bs) => bs.slice(1));
      const restoredQueue = s.currentTrack
        ? [s.currentTrack, ...s.queue.filter((x) => x.id !== s.currentTrack!.id && x.id !== prev.id)]
        : s.queue;
      void playTrack(prev, [prev, ...restoredQueue], s.queueLabel, { bypassRemoteForward: bypassRemote });
    },
    [engine, handleSeek, playTrack]
  );

  const handleVolumeChange = useCallback(
    (vol: number) => {
      const clamped = Math.max(0, Math.min(100, Math.round(vol)));
      const s = stateRef.current;
      if (s.isControllingRemote && s.connectState?.activeDeviceId) {
        sendRemoteVolumeThrottled(clamped);
        return;
      }
      setVolume(clamped);
      engine.setVolumePercent(clamped);
      const now = Date.now();
      if (s.connectState?.isPaired && now - lastVolBroadcastAtRef.current > 350) {
        lastVolBroadcastAtRef.current = now;
        setTimeout(() => broadcastState(false), 80);
      }
    },
    [engine, broadcastState, sendRemoteVolumeThrottled]
  );

  const syncPersonalizedFeeds = useCallback(async (acctState: DesktopAccountsState) => {
    if (acctState.audra || acctState.activeLocalProfile || acctState.youtube?.signedIn) {
      const ytm = await window.audra.fetchPersonalizedYtm();
      if (ytm) {
        setYtQuickPicks(ytm.quickPicks || []);
        setYtPersonalMixes(ytm.mixes || []);
        setYtPlaylists(ytm.playlists || []);
        setYtLikedSongs(ytm.likedSongs || []);
      }
    } else {
      setYtQuickPicks([]);
      setYtPersonalMixes([]);
      setYtPlaylists([]);
      setYtLikedSongs([]);
    }

    if (acctState.spotify?.signedIn) {
      const sp = await window.audra.fetchSpotifyPlaylists();
      setSpotifyPlaylists((prev) => {
        const importedOnly = prev.filter((p) => p.id.startsWith("sp_album_") || p.id.startsWith("sp_playlist_"));
        const seen = new Set(sp.map((x) => x.spotifyPlaylistId));
        return [...sp, ...importedOnly.filter((x) => !seen.has(x.spotifyPlaylistId))];
      });
    } else {
      setSpotifyPlaylists((prev) =>
        prev.filter((p) => p.id.startsWith("sp_album_") || p.id.startsWith("sp_playlist_"))
      );
    }
  }, []);

  const handleOpenSignIn = async () => {
    setSignInModalOpen(true);
  };

  const pushLocalLibraryToCloud = useCallback(() => {
    const s = stateRef.current;
    const onlineLikes = s.likedTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
    const wirePlaylists = s.customPlaylists.map((pl) => ({
      id: pl.id,
      name: pl.name,
      description: pl.description,
      createdAtMs: pl.createdAt,
      tracks: pl.tracks.filter((t) => t.youtubeVideoId).map(toWireTrack),
    }));
    const wireRecents = s.recentTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
    if (onlineLikes.length > 0 || wirePlaylists.length > 0 || wireRecents.length > 0) {
      void window.audra.syncFullLibrary(onlineLikes, wirePlaylists, wireRecents);
    }
  }, []);

  const handleCloudSignIn = async (email: string, password: string) => {
    const res = await window.audra.cloudSignIn(email, password);
    if (res.ok && res.accounts) {
      setAccounts(res.accounts);
      showToast(`Signed in as ${res.accounts.audra?.displayName || email} — syncing library!`);
      void syncPersonalizedFeeds(res.accounts);
      setTimeout(() => pushLocalLibraryToCloud(), 800);
    }
    return res;
  };

  const handleCloudSignInGoogle = async () => {
    const res = await window.audra.cloudSignInGoogle();
    if (res.ok && res.accounts) {
      setAccounts(res.accounts);
      showToast(`Signed in as ${res.accounts.audra?.displayName || "Google User"} — syncing library!`);
      void syncPersonalizedFeeds(res.accounts);
      setTimeout(() => pushLocalLibraryToCloud(), 800);
    }
    return res;
  };

  const handleCloudSignUp = async (
    email: string,
    password: string,
    displayName: string,
    favoriteArtists: string[]
  ) => {
    const res = await window.audra.cloudSignUp(email, password, displayName, favoriteArtists);
    if (res.ok && !res.needsEmailConfirm && res.accounts) {
      setAccounts(res.accounts);
      showToast(`Welcome to Audra, ${res.accounts.audra?.displayName || displayName}!`);
      void syncPersonalizedFeeds(res.accounts);
      setTimeout(() => pushLocalLibraryToCloud(), 800);
    }
    return res;
  };

  const handleCloudSignOut = async () => {
    const next = await window.audra.cloudSignOut();
    setAccounts(next);
    await syncPersonalizedFeeds(next);
    showToast("Signed out of Audra");
  };

  const handleSignOutLocalProfile = async () => {
    const next = await window.audra.signOutLocalProfile();
    setAccounts(next);
    await syncPersonalizedFeeds(next);
    showToast("Switched out of local profile");
  };

  const handleSignOutYouTube = async () => {
    const next = await window.audra.signOutYouTubeMusic();
    setAccounts(next);
    await syncPersonalizedFeeds(next);
    showToast("Signed out of YouTube Music");
  };

  const handleSignInSpotify = async () => {
    setSigningInProvider("SPOTIFY");
    try {
      const res = await window.audra.signInSpotify();
      if (res.ok && res.accounts) {
        setAccounts(res.accounts);
        showToast(`Signed in to Spotify as ${res.accounts.spotify?.name || "Spotify User"}!`);
        await syncPersonalizedFeeds(res.accounts);
      }
    } finally {
      setSigningInProvider(null);
    }
  };

  const handleSignOutSpotify = async () => {
    const next = await window.audra.signOutSpotify();
    setAccounts(next);
    await syncPersonalizedFeeds(next);
    showToast("Signed out of Spotify");
  };

  const handleImportSpotifyLink = async () => {
    const url = spotifyLinkInput.trim();
    if (!url || importingSpotify) return;
    setImportingSpotify(true);
    try {
      const imported = await window.audra.importSpotifyLink(url);
      if (!imported) {
        showToast("Paste a valid public Spotify playlist or album link");
        return;
      }
      setSpotifyLinkInput("");
      setImportedSpotifyTracks((prev) => ({ ...prev, [imported.summary.id]: imported.tracks }));
      setSpotifyPlaylists((prev) => [
        imported.summary,
        ...prev.filter((x) => x.spotifyPlaylistId !== imported.summary.spotifyPlaylistId),
      ]);
      const col: ActiveCollectionView = {
        id: imported.summary.id,
        title: imported.summary.title,
        subtitle: imported.summary.subtitle,
        type: "PLAYLIST",
        artworkUrl: imported.summary.artworkUrl,
        tracks: imported.tracks,
      };
      navigateTo("COLLECTION", col);
      showToast(`Imported "${imported.summary.title}" (${imported.tracks.length} songs)`);
    } finally {
      setImportingSpotify(false);
    }
  };

  const openSpotifyPlaylistCollection = async (pl: SpotifyPlaylistSummary) => {
    const preloaded = importedSpotifyTracks[pl.id];
    const col: ActiveCollectionView = {
      id: pl.id,
      title: pl.title,
      subtitle: `${pl.subtitle} · Audio matched via Audra`,
      type: "PLAYLIST",
      artworkUrl: pl.artworkUrl,
      tracks: preloaded || [],
      loading: !preloaded,
    };
    navigateTo("COLLECTION", col);
    if (preloaded) return;
    const tracks = await window.audra.fetchSpotifyPlaylistTracks(pl.spotifyPlaylistId);
    setActiveCollection((cur) => (cur && cur.id === pl.id ? { ...cur, tracks, loading: false } : cur));
  };

  // Initial Data Load
  useEffect(() => {
    void window.audra.getProxyBaseUrl().then((base) => {
      setProxyBase(base);
      if (!base) return;
      const fixList = (list: DesktopTrack[]) => list.map((t) => withLiveLocalArt(t, base));
      setLikedTracks((prev) => fixList(prev));
      setRecentTracks((prev) => fixList(prev));
      setLocalTracks((prev) => fixList(prev));
      setDownloadedTracks((prev) => fixList(prev));
      setQueue((prev) => fixList(prev));
      setCustomPlaylists((prev) => prev.map((pl) => ({ ...pl, tracks: fixList(pl.tracks) })));
      setCurrentTrack((prev) => (prev ? withLiveLocalArt(prev, base) : prev));
    });
    void window.audra.getConnectState().then(setConnectState);
    void window.audra.getAccountsState().then((st) => {
      setAccounts(st);
      void syncPersonalizedFeeds(st);
    });
    void Promise.all([
      window.audra.fetchTopCharts(),
      window.audra.fetchNewReleases(),
      window.audra.fetchDeezerDiscovery?.().catch(() => ({ trendingTracks: [], topAlbums: [], genres: [] })),
    ])
      .then(([c, r, dz]) => {
        setCharts(c);
        setNewReleases(r);
        if (dz) setDeezerDiscovery(dz);
      })
      .finally(() => setLoadingCharts(false));

    void window.audra.getAppVersion?.().then((v) => v && setAppVersion(v)).catch(() => {});
    void window.audra.listDownloads?.().then((d) => Array.isArray(d) && setDownloadedTracks(d)).catch(() => {});
    void window.audra.getCachedSongs?.().then((c) => {
      if (c) setCachedSongsInfo({ count: c.items.length, totalMb: c.totalMb });
    }).catch(() => {});

    // Apply persisted EQ & Normalization on startup
    engine.setEq(eqEnabled, eqBands);
    engine.setNormalization(normalizationEnabled);

    // Subscribe to live In-App Updater events & silently check for new GitHub Releases after launch
    const unsubUpdate = window.audra.onUpdateState?.((st) => {
      setUpdateState(st);
    });
    const updateTimer = setTimeout(() => {
      void window.audra.checkForUpdates?.().then((st) => {
        if (st) {
          setUpdateState(st);
          if (st.info && (st.status === "AVAILABLE" || st.status === "READY_TO_INSTALL")) {
            setUpdateModalVisible(true);
            setUpdateMinimized(false);
          }
        }
      });
    }, 3500);

    void window.audra
      .scanLocalFolders(localFolders, {
        filterNonMusicAudio: desktopSettingsRef.current.filterNonMusicAudio,
        ignoreShortAudioSec: desktopSettingsRef.current.ignoreShortAudioSec,
        skipNomediaFolders: desktopSettingsRef.current.skipNomediaFolders,
      })
      .then((scanned) => {
        setLocalTracks(scanned);
        if (desktopSettingsRef.current.pcLanServerEnabled) {
          void window.audra.startPcLosslessServer?.();
        }
      });

    return () => {
      clearTimeout(updateTimer);
      unsubUpdate?.();
    };
  }, [syncPersonalizedFeeds]);

  // Persistence (including EQ, Normalization & Visualizer!)
  useEffect(() => localStorage.setItem(STORAGE_LIKED_KEY, JSON.stringify(likedTracks)), [likedTracks]);
  useEffect(() => localStorage.setItem(STORAGE_FOLDERS_KEY, JSON.stringify(localFolders)), [localFolders]);
  useEffect(() => localStorage.setItem(STORAGE_PLAYLISTS_KEY, JSON.stringify(customPlaylists)), [customPlaylists]);
  useEffect(() => localStorage.setItem(STORAGE_RECENTS_KEY, JSON.stringify(recentTracks)), [recentTracks]);
  useEffect(() => {
    localStorage.setItem(
      STORAGE_AUDIO_KEY,
      JSON.stringify({ visualMode, eqEnabled, eqBands, normalizationEnabled })
    );
  }, [visualMode, eqEnabled, eqBands, normalizationEnabled]);
  // Extract live 3-tone album artwork palette whenever active track artwork changes
  useEffect(() => {
    let cancelled = false;
    void extractArtworkPalette(currentTrack?.artworkUrl, proxyBase).then((pal) => {
      if (!cancelled) setDynamicPalette(pal);
    });
    return () => {
      cancelled = true;
    };
  }, [currentTrack?.artworkUrl, proxyBase]);

  useEffect(() => {
    localStorage.setItem(STORAGE_ACCENT_KEY, accentKey);
    document.documentElement.style.setProperty("--audra-accent", accent.hex);
  }, [accentKey, accent.hex]);
  useEffect(() => {
    localStorage.setItem(STORAGE_SETTINGS_KEY, JSON.stringify(desktopSettings));
    // Theme surface tokens + font + UI density + native Electron window background
    document.documentElement.dataset.theme = desktopSettings.themeMode.toLowerCase();
    document.documentElement.dataset.font = (desktopSettings.appFont || "SYSTEM").toLowerCase();
    document.documentElement.dataset.density = (desktopSettings.uiDensity || "COMFORTABLE").toLowerCase();
    document.documentElement.dataset.reduceMotion = String(desktopSettings.reduceAnimation);
    document.documentElement.dataset.reduceBlur = String(desktopSettings.reduceDynamicBlur);
    void window.audra.setTheme?.(desktopSettings.themeMode);
    // Live DSP Engine controls
    engine.setFadeMs(desktopSettings.fadeOnPlayPauseMs);
    engine.setSpatialAudio(desktopSettings.spatialAudio);
    engine.setSkipSilence(desktopSettings.skipSilence);
    engine.setReplayGainMode(desktopSettings.replayGainMode);
    void engine.setOutputDevice(desktopSettings.audioOutputDeviceId);
    void window.audra.setSongCacheLimit?.(desktopSettings.songCacheLimitMb);
  }, [desktopSettings, engine]);

  // Auto-rescan local music (including Music\Audra) whenever folders or filter settings change
  useEffect(() => {
    void window.audra
      .scanLocalFolders(localFolders, {
        filterNonMusicAudio: desktopSettings.filterNonMusicAudio,
        ignoreShortAudioSec: desktopSettings.ignoreShortAudioSec,
        skipNomediaFolders: desktopSettings.skipNomediaFolders,
      })
      .then(setLocalTracks);
  }, [
    localFolders,
    desktopSettings.filterNonMusicAudio,
    desktopSettings.ignoreShortAudioSec,
    desktopSettings.skipNomediaFolders,
  ]);

  // Sleep Timer countdown with smooth 30-second fade-out when fadeOutBeforePausing is ON
  useEffect(() => {
    if (sleepTimerRemainingSec === null) {
      engine.setSleepFadeMultiplier(1.0);
      return;
    }
    const id = setInterval(() => {
      setSleepTimerRemainingSec((prev) => {
        if (prev === null) return null;
        const next = prev - 1;
        if (next <= 0) {
          engine.pause();
          setIsPlaying(false);
          engine.setSleepFadeMultiplier(1.0);
          showToast("Sleep timer ended — playback paused");
          return null;
        }
        if (desktopSettingsRef.current.fadeOutBeforePausing && next <= 30) {
          engine.setSleepFadeMultiplier(Math.max(0.05, next / 30));
        } else {
          engine.setSleepFadeMultiplier(1.0);
        }
        return next;
      });
    }, 1000);
    return () => clearInterval(id);
  }, [sleepTimerRemainingSec !== null, engine, showToast]);

  // Audio Element Listeners (with Gapless pre-resolve & Dual-Deck Crossfade/Automix trigger!)
  useEffect(() => {
    const a = engine.audio;
    const onTime = () => {
      if (stateRef.current.isControllingRemote) return;
      const cur = a.currentTime || 0;
      const dur = Number.isFinite(a.duration) && a.duration > 0 ? a.duration : 0;
      setPositionSec(cur);
      if (dur > 0) setDurationSec(dur);

      const s = stateRef.current;
      const cfg = desktopSettingsRef.current;
      if (dur > 15 && s.queue.length > 0 && s.repeatMode !== "ONE") {
        const remaining = dur - cur;
        const nextTrack = s.queue[0];
        // Gapless: pre-resolve next track stream URL 12s before end for 0ms start
        if (
          cfg.gaplessPlayback &&
          remaining <= 12 &&
          nextTrack?.youtubeVideoId &&
          preloadedNextVidRef.current !== nextTrack.youtubeVideoId
        ) {
          preloadedNextVidRef.current = nextTrack.youtubeVideoId;
          void window.audra.resolveStream(
            nextTrack.youtubeVideoId,
            false,
            streamingMaxBitrate(cfg.streamingQuality)
          );
        }
        // Dual-Deck Crossfade / Automix overlap trigger
        const cfSec = cfg.automixEnabled ? 5 : cfg.crossfadeSec;
        if (
          cfSec > 0 &&
          remaining <= cfSec + 0.35 &&
          remaining > 0.4 &&
          s.currentTrack &&
          crossfadeFiredForTrackRef.current !== s.currentTrack.id
        ) {
          crossfadeFiredForTrackRef.current = s.currentTrack.id;
          skipNext(true);
        }
      }
    };
    const onEnded = () => {
      if (stateRef.current.isControllingRemote) return;
      if (stateRef.current.repeatMode === "ONE") {
        engine.seekTo(0);
        void engine.play();
      } else {
        skipNext(true);
      }
    };
    a.addEventListener("timeupdate", onTime);
    a.addEventListener("ended", onEnded);
    return () => {
      a.removeEventListener("timeupdate", onTime);
      a.removeEventListener("ended", onEnded);
    };
  }, [engine, skipNext]);

  // Heartbeat / Remote Ticker
  useEffect(() => {
    let tickCount = 0;
    const id = setInterval(() => {
      tickCount++;
      const s = stateRef.current;
      if (s.isControllingRemote) {
        if (s.isPlaying && s.currentTrack) {
          setPositionSec((p) => Math.min(p + 1, s.durationSec || s.currentTrack?.durationSec || 86400));
        }
      } else if (s.isPlaying && s.currentTrack && s.connectState?.isPaired && tickCount % 4 === 0) {
        void window.audra.updateLocalConnectState(buildLocalWireState(true), true, false);
      }
    }, 1000);
    return () => clearInterval(id);
  }, [buildLocalWireState]);

  // Audra Connect IPC Events & Media Keys
  useEffect(() => {
    const unsubs = [
      window.audra.onConnectState(setConnectState),
      window.audra.onRemoteStateUpdate((ev) => {
        // Ignore stale in-flight phone STATE_UPDATEs while this PC is actively taking over playback
        if (Date.now() < localTakeoverGraceUntilRef.current) return;
        if (!engine.audio.paused) engine.pause();
        const remoteTrack = fromWireTrack(ev.track);
        const elapsedSec = ev.isPlaying
          ? Math.max(0, Math.min(15, (Date.now() - (ev.sentAtMs || Date.now())) / 1000))
          : 0;
        const pos = Math.max(0, Math.floor((ev.positionMs || 0) / 1000 + elapsedSec));
        if (remoteTrack) {
          const changed = stateRef.current.currentTrack?.id !== remoteTrack.id;
          setCurrentTrack(remoteTrack);
          setDurationSec(remoteTrack.durationSec || 0);
          if (changed) hydrateTrackExtras(remoteTrack);
        }
        setIsPlaying(Boolean(ev.isPlaying));
        setPositionSec(pos);
        setShuffle(Boolean(ev.shuffle));
        if (ev.repeatMode === "OFF" || ev.repeatMode === "ALL" || ev.repeatMode === "ONE") {
          setRepeatMode(ev.repeatMode);
        }
        if (ev.queueLabel) setQueueLabel(ev.queueLabel);
        if (Array.isArray(ev.queue) && ev.queue.length > 0) {
          setQueue(ev.queue.map(fromWireTrack).filter(Boolean) as DesktopTrack[]);
        }
      }),
      window.audra.onTransferReceived((ev) => {
        if (pullFallbackTimerRef.current) {
          clearTimeout(pullFallbackTimerRef.current);
          pullFallbackTimerRef.current = null;
        }
        const myId = stateRef.current.connectState?.myDeviceId;
        const isForMe = Boolean(ev.isTargetMe) || (Boolean(myId) && ev.targetDeviceId === myId);
        if (!isForMe) {
          localTakeoverGraceUntilRef.current = 0;
          engine.pause();
          setIsPlaying(Boolean(ev.isPlaying));
          return;
        }
        localTakeoverGraceUntilRef.current = Date.now() + 8_000;
        const incoming = fromWireTrack(ev.track);
        if (!incoming) return;
        const incomingQueue = (ev.queue || []).map(fromWireTrack).filter(Boolean) as DesktopTrack[];
        const elapsedSec = ev.isPlaying
          ? Math.max(0, Math.min(12, (Date.now() - (ev.sentAtMs || Date.now())) / 1000))
          : 0;
        const resumeSec = Math.max(0, (ev.positionMs || 0) / 1000 + elapsedSec);
        setShuffle(Boolean(ev.shuffle));
        if (ev.repeatMode === "OFF" || ev.repeatMode === "ALL" || ev.repeatMode === "ONE") {
          setRepeatMode(ev.repeatMode);
        }
        showToast(`Resumed from ${ev.fromDeviceName}`);
        void playTrack(incoming, [incoming, ...incomingQueue], ev.queueLabel || "Audra Connect", {
          startPosSec: resumeSec,
          autoPlay: ev.isPlaying !== false,
          bypassRemoteForward: true,
        });
      }),
      window.audra.onPullRequested(({ requesterId, requesterName }) => {
        const snap = buildLocalWireState(true);
        void window.audra.transferPlaybackTo(requesterId, snap);
        engine.pause();
        showToast(`Switched playback to ${requesterName}`);
      }),
      window.audra.onRemoteCommand((cmd) => {
        switch (String(cmd.action || "").toUpperCase()) {
          case "PLAY":
            if (engine.audio.paused) togglePlayPause(true);
            break;
          case "PAUSE":
            if (!engine.audio.paused) togglePlayPause(true);
            break;
          case "TOGGLE_PLAY":
            togglePlayPause(true);
            break;
          case "NEXT":
            skipNext(true);
            break;
          case "PREVIOUS":
            skipPrev(true);
            break;
          case "SEEK":
            if (typeof cmd.positionMs === "number") handleSeek(cmd.positionMs / 1000, true);
            break;
          case "SET_VOLUME":
            if (typeof cmd.volume === "number") {
              const v = Math.max(0, Math.min(100, Math.round(cmd.volume)));
              setVolume(v);
              engine.setVolumePercent(v);
              broadcastState(false);
            }
            break;
          case "PLAY_TRACK": {
            const t = fromWireTrack(cmd.track);
            if (t) {
              const q = (cmd.queue || []).map(fromWireTrack).filter(Boolean) as DesktopTrack[];
              void window.audra.setLocalActiveDevice();
              void playTrack(t, q.length ? [t, ...q] : undefined, cmd.queueLabel || "Audra Connect", {
                bypassRemoteForward: true,
              });
            }
            break;
          }
          case "ADD_TO_QUEUE": {
            const t = fromWireTrack(cmd.track);
            if (t) setQueue((prev) => (prev.some((x) => x.id === t.id) ? prev : [...prev, t]));
            break;
          }
        }
      }),
      window.audra.onFavoritesSynced((tracks) => {
        const imported = tracks.map(fromWireTrack).filter(Boolean) as DesktopTrack[];
        if (imported.length === 0) return;
        setLikedTracks((prev) => {
          const map = new Map(prev.map((t) => [t.youtubeVideoId || t.id, t]));
          imported.forEach((t) => map.set(t.youtubeVideoId || t.id, t));
          return Array.from(map.values());
        });
      }),
      window.audra.onLikeDelta(({ track: rawTrack, isLiked }) => {
        const mapped = fromWireTrack(rawTrack);
        if (!mapped) return;
        const key = mapped.youtubeVideoId || mapped.id;
        setLikedTracks((prev) => {
          const filtered = prev.filter((t) => (t.youtubeVideoId || t.id) !== key);
          return isLiked ? [mapped, ...filtered] : filtered;
        });
      }),
      window.audra.onPlaylistSynced(({ playlist, replaceTracks }) => {
        if (!playlist?.id || !playlist?.name) return;
        const incomingTracks = (playlist.tracks || [])
          .map(fromWireTrack)
          .filter(Boolean) as DesktopTrack[];
        setCustomPlaylists((prev) => {
          const idx = prev.findIndex(
            (p) => p.id === playlist.id || p.name.toLowerCase() === String(playlist.name).toLowerCase()
          );
          if (idx >= 0) {
            const cur = prev[idx];
            const combined = replaceTracks
              ? incomingTracks
              : Array.from(
                  new Map([...cur.tracks, ...incomingTracks].map((t) => [t.youtubeVideoId || t.id, t])).values()
                );
            const updated: CustomPlaylist = {
              ...cur,
              name: String(playlist.name),
              description: String(playlist.description || cur.description || "Synced from Audra Mobile"),
              tracks: combined,
            };
            return prev.map((p, i) => (i === idx ? updated : p));
          }
          const created: CustomPlaylist = {
            id: String(playlist.id),
            name: String(playlist.name),
            description: String(playlist.description || "Synced from Audra Mobile"),
            tracks: incomingTracks,
            createdAt: Number(playlist.createdAtMs) || Date.now(),
          };
          return [created, ...prev];
        });
      }),
      window.audra.onPlaylistDeleted((playlistId) => {
        if (!playlistId) return;
        setCustomPlaylists((prev) => prev.filter((p) => p.id !== playlistId));
      }),
      window.audra.onRecentsSynced((tracks) => {
        const incoming = tracks.map(fromWireTrack).filter(Boolean) as DesktopTrack[];
        if (incoming.length === 0) return;
        setRecentTracks((prev) => {
          const merged = [...incoming, ...prev];
          const seen = new Set<string>();
          const out: DesktopTrack[] = [];
          for (const t of merged) {
            const k = t.youtubeVideoId || t.id;
            if (!k || seen.has(k)) continue;
            seen.add(k);
            out.push(t);
            if (out.length >= 30) break;
          }
          return out;
        });
      }),
      window.audra.onLibrarySyncRequested(() => {
        const now = Date.now();
        if (now - lastAutoSyncAtRef.current < 12_000) return;
        lastAutoSyncAtRef.current = now;
        const s = stateRef.current;
        const onlineLikes = s.likedTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
        const wirePlaylists = s.customPlaylists.map((pl) => ({
          id: pl.id,
          name: pl.name,
          description: pl.description,
          createdAtMs: pl.createdAt,
          tracks: pl.tracks.filter((t) => t.youtubeVideoId).map(toWireTrack),
        }));
        const wireRecents = s.recentTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
        void window.audra.syncFullLibrary(onlineLikes, wirePlaylists, wireRecents);
      }),
      window.audra.onCloudAccountChanged((nextAccounts) => {
        setAccounts(nextAccounts);
        void syncPersonalizedFeeds(nextAccounts);
      }),
      window.audra.onCloudLibraryLoaded((bundle) => {
        if (!bundle) return;
        const incomingLikes = (bundle.liked || []).map(fromWireTrack).filter(Boolean) as DesktopTrack[];
        if (incomingLikes.length > 0) {
          setLikedTracks((prev) => {
            const seen = new Set(prev.map((t) => t.youtubeVideoId || t.id));
            const merged = [...incomingLikes.filter((t) => !seen.has(t.youtubeVideoId || t.id)), ...prev];
            return merged;
          });
        }
        const incomingPlaylists = bundle.playlists || [];
        if (incomingPlaylists.length > 0) {
          setCustomPlaylists((prev) => {
            const next = [...prev];
            for (const pl of incomingPlaylists) {
              const tracks = (pl.tracks || []).map(fromWireTrack).filter(Boolean) as DesktopTrack[];
              const idx = next.findIndex(
                (p) => p.id === pl.id || p.name.toLowerCase() === String(pl.name).toLowerCase()
              );
              if (idx >= 0) {
                const cur = next[idx];
                const mergedTracks = Array.from(
                  new Map([...cur.tracks, ...tracks].map((t) => [t.youtubeVideoId || t.id, t])).values()
                );
                next[idx] = { ...cur, name: String(pl.name), description: String(pl.description || cur.description), tracks: mergedTracks };
              } else {
                next.unshift({
                  id: String(pl.id),
                  name: String(pl.name),
                  description: String(pl.description || "Synced via Audra Cloud"),
                  tracks,
                  createdAt: Number(pl.createdAtMs) || Date.now(),
                });
              }
            }
            return next;
          });
        }
        const incomingRecents = (bundle.recents || []).map(fromWireTrack).filter(Boolean) as DesktopTrack[];
        if (incomingRecents.length > 0) {
          setRecentTracks((prev) => {
            const seen = new Set<string>();
            const out: DesktopTrack[] = [];
            for (const t of [...incomingRecents, ...prev]) {
              const k = t.youtubeVideoId || t.id;
              if (!k || seen.has(k)) continue;
              seen.add(k);
              out.push(t);
              if (out.length >= 30) break;
            }
            return out;
          });
        }
      }),
      window.audra.onAccountSynced(({ accounts: nextAccounts, fromDeviceName }) => {
        setSignInModalOpen(false);
        setAccounts(nextAccounts);
        const who = nextAccounts.youtube?.name || nextAccounts.spotify?.name || "your account";
        showToast(`Signed in as ${who} via ${fromDeviceName} — loading your mixes!`);
        void syncPersonalizedFeeds(nextAccounts);
      }),
      window.audra.onAccountLoginDenied(({ fromDeviceName }) => {
        showToast(`Sign-in request declined on ${fromDeviceName}`);
      }),
      window.audra.onMediaKey((key) => {
        if (key === "MediaPlayPause") togglePlayPause();
        else if (key === "MediaNextTrack") skipNext();
        else if (key === "MediaPreviousTrack") skipPrev();
      }),
    ];
    return () => unsubs.forEach((u) => u());
  }, [
    engine,
    buildLocalWireState,
    playTrack,
    togglePlayPause,
    skipNext,
    skipPrev,
    handleSeek,
    broadcastState,
    hydrateTrackExtras,
    syncPersonalizedFeeds,
    showToast,
  ]);

  // Global Space shortcut (ignored inside modals/inputs/buttons) + Escape for modals
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setAddToPlaylistTrack(null);
        setConfirmDeletePlaylistId(null);
        if (updateModalVisible) {
          setUpdateModalVisible(false);
          if (
            updateState &&
            ["DOWNLOADING", "VERIFYING", "READY_TO_INSTALL", "INSTALLING"].includes(updateState.status)
          ) {
            setUpdateMinimized(true);
          }
        }
        return;
      }
      if (signInModalOpen || editProfileOpen || eqOpen || updateModalVisible || Boolean(addToPlaylistTrack)) return;
      const tag = (e.target as HTMLElement)?.tagName;
      if (tag === "INPUT" || tag === "TEXTAREA" || tag === "BUTTON" || tag === "A" || tag === "SELECT") return;
      if (e.code === "Space") {
        e.preventDefault();
        togglePlayPause();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [togglePlayPause, signInModalOpen, editProfileOpen, eqOpen, updateModalVisible, updateState, addToPlaylistTrack]);

  // Auto-collapse RightPanel if user shrinks window near 1020px minimum so center track table stays roomy
  useEffect(() => {
    let wasWide = window.innerWidth >= 1160;
    const onResize = () => {
      const nowWide = window.innerWidth >= 1160;
      if (wasWide && !nowWide) setRightPanelOpen(false);
      wasWide = nowWide;
    };
    window.addEventListener("resize", onResize);
    return () => window.removeEventListener("resize", onResize);
  }, []);

  const isVideoTrack = (t: DesktopTrack) =>
    Boolean(t.isVideo || /youtube video|official video|music video|\bmv\b/i.test(`${t.album} ${t.title}`));

  // Derived Spotify-style Audra Daily Mixes & Popular Radios built from real chart/library tracks!
  const allChartTracks = useMemo(() => {
    const raw = charts.flatMap((c) => c.tracks);
    return desktopSettings.hideVideosFromHome ? raw.filter((t) => !isVideoTrack(t)) : raw;
  }, [charts, desktopSettings.hideVideosFromHome]);
  const signedInDisplayName =
    accounts.audra?.displayName ||
    accounts.activeLocalProfile?.name ||
    accounts.youtube?.name ||
    accounts.spotify?.name ||
    null;

  const dailyMixes = useMemo(() => {
    const rawPool = [...ytQuickPicks, ...ytLikedSongs, ...recentTracks, ...likedTracks, ...allChartTracks];
    const pool = desktopSettings.hideVideosFromHome ? rawPool.filter((t) => !isVideoTrack(t)) : rawPool;
    const unique = Array.from(new Map(pool.map((t) => [t.id, t])).values());
    if (unique.length === 0) return [];
    const mixes: { id: string; num: string; title: string; subtitle: string; tracks: DesktopTrack[]; palette: (typeof MIX_PALETTES)[0] }[] = [];
    const count = Math.min(6, Math.max(1, Math.ceil(unique.length / 5)));
    for (let i = 0; i < count; i++) {
      const slice = unique.filter((_, idx) => idx % count === i).slice(0, 14);
      if (slice.length === 0) continue;
      const artists = Array.from(new Set(slice.map((t) => t.artist.split(/,|&/)[0].trim()))).slice(0, 3);
      mixes.push({
        id: `mix_${i + 1}`,
        num: String(i + 1).padStart(2, "0"),
        title: `Audra Mix ${String(i + 1).padStart(2, "0")}`,
        subtitle: `${artists.join(", ")} and more`,
        tracks: slice,
        palette: MIX_PALETTES[i % MIX_PALETTES.length],
      });
    }
    return mixes;
  }, [ytQuickPicks, ytLikedSongs, recentTracks, likedTracks, allChartTracks]);

  const popularRadios = useMemo(() => {
    const seenArtists = new Set<string>();
    const radios: { artist: string; seed: DesktopTrack; relatedArts: string[]; subtitle: string; bg: string }[] = [];
    const sourcePool = [...ytQuickPicks, ...ytLikedSongs, ...allChartTracks];
    for (const t of sourcePool) {
      if (radios.length >= 6) break;
      const primary = t.artist.split(/,|&|feat\./i)[0].trim();
      if (!primary || seenArtists.has(primary.toLowerCase())) continue;
      seenArtists.add(primary.toLowerCase());
      const companions = sourcePool
        .filter((x) => x.id !== t.id && x.artworkUrl)
        .slice(radios.length * 2, radios.length * 2 + 2);
      const compNames = companions.map((c) => c.artist.split(/,|&/)[0].trim()).slice(0, 2);
      radios.push({
        artist: primary,
        seed: t,
        relatedArts: companions.map((c) => c.artworkUrl || "").filter(Boolean),
        subtitle: compNames.length ? `With ${compNames.join(", ")} and more` : `Radio based on ${primary}`,
        bg: RADIO_PALETTES[radios.length % RADIO_PALETTES.length],
      });
    }
    return radios;
  }, [ytQuickPicks, ytLikedSongs, allChartTracks]);

  const recentArtists = useMemo(() => {
    const seen = new Set<string>();
    const out: { name: string; artworkUrl?: string | null }[] = [];
    for (const t of [...recentTracks, ...likedTracks, ...allChartTracks]) {
      const name = t.artist.split(/,|&/)[0].trim();
      if (!name || seen.has(name.toLowerCase())) continue;
      seen.add(name.toLowerCase());
      out.push({ name, artworkUrl: t.artworkUrl });
      if (out.length >= 10) break;
    }
    return out;
  }, [recentTracks, likedTracks, allChartTracks]);

  const quickAccessItems = useMemo(() => {
    const items: {
      id: string;
      title: string;
      artworkUrl?: string | null;
      isLiked?: boolean;
      isLocal?: boolean;
      onOpen: () => void;
      onPlay: () => void;
    }[] = [
      {
        id: "qa_liked",
        title: "Liked Songs",
        isLiked: true,
        onOpen: () => navigateTo("LIKED"),
        onPlay: () => likedTracks[0] && void playTrack(likedTracks[0], likedTracks, "Liked Songs"),
      },
      {
        id: "qa_local",
        title: "Local Hi-Res",
        isLocal: true,
        onOpen: () => navigateTo("LOCAL"),
        onPlay: () => localTracks[0] && void playTrack(localTracks[0], localTracks, "Local Hi-Res"),
      },
    ];
    for (const c of charts.slice(0, 2)) {
      items.push({
        id: `qa_chart_${c.title}`,
        title: c.title,
        artworkUrl: c.tracks[0]?.artworkUrl,
        onOpen: () => {
          navigateTo("COLLECTION", {
            id: `chart_${c.title}`,
            title: c.title,
            subtitle: `Audra Charts · ${c.tracks.length} songs`,
            type: "CHART",
            artworkUrl: c.tracks[0]?.artworkUrl,
            tracks: c.tracks,
          });
        },
        onPlay: () => c.tracks[0] && void playTrack(c.tracks[0], c.tracks, c.title),
      });
    }
    for (const pl of customPlaylists.slice(0, 2)) {
      if (items.length >= 6) break;
      items.push({
        id: `qa_pl_${pl.id}`,
        title: pl.name,
        artworkUrl: pl.tracks[0]?.artworkUrl,
        onOpen: () => {
          navigateTo("COLLECTION", {
            id: pl.id,
            title: pl.name,
            subtitle: `Playlist · ${pl.tracks.length} songs`,
            type: "PLAYLIST",
            artworkUrl: pl.tracks[0]?.artworkUrl,
            tracks: pl.tracks,
            isEditable: true,
          });
        },
        onPlay: () => pl.tracks[0] && void playTrack(pl.tracks[0], pl.tracks, pl.name),
      });
    }
    for (const r of popularRadios) {
      if (items.length >= 6) break;
      items.push({
        id: `qa_rad_${r.artist}`,
        title: `${r.artist} Radio`,
        artworkUrl: r.seed.artworkUrl,
        onOpen: () => void openRadioCollection(r.artist, r.seed),
        onPlay: () => void playTrack(r.seed, undefined, `${r.artist} Radio`),
      });
    }
    return items.slice(0, 6);
  }, [charts, customPlaylists, likedTracks, localTracks, popularRadios, navigateTo, playTrack]);

  // Actions
  const handleManualCheckUpdates = async () => {
    const st = await window.audra.checkForUpdates?.();
    if (!st) return;
    setUpdateState(st);
    if (st.info && (st.status === "AVAILABLE" || st.status === "READY_TO_INSTALL")) {
      setUpdateModalVisible(true);
      setUpdateMinimized(false);
    } else if (st.status === "UP_TO_DATE") {
      showToast(`You're up to date on Audra v${st.currentVersion}`);
    } else if (st.status === "ERROR") {
      showToast(st.errorMessage || "Could not check for updates");
    }
  };

  const openArtistPage = useCallback(
    async (rawArtistName: string) => {
      const cleanName = String(rawArtistName || "")
        .replace(/\s*-\s*Topic$/i, "")
        .replace(/\s*VEVO$/i, "")
        .trim();
      if (!cleanName || cleanName.length < 2) return;

      const reqSeq = ++artistLoadSeqRef.current;
      const seedMatches = [...likedTracks, ...recentTracks, ...localTracks, ...allChartTracks].filter((t) =>
        t.artist.toLowerCase().includes(cleanName.toLowerCase())
      );
      const uniqueSeeds = Array.from(new Map(seedMatches.map((t) => [t.id, t])).values()).slice(0, 12);

      const initialPage: ActiveArtistPage = {
        name: cleanName,
        spotlight:
          artistSpotlight && artistSpotlight.name.toLowerCase() === cleanName.toLowerCase()
            ? artistSpotlight
            : null,
        tracks: uniqueSeeds,
        loading: true,
      };
      navigateTo("ARTIST", undefined, initialPage);

      try {
        const [spotlight, searched] = await Promise.all([
          window.audra
            .fetchArtistSpotlight(cleanName, desktopSettingsRef.current.lastFmApiKey)
            .catch(() => null),
          window.audra.searchMusic(cleanName, true).catch(() => [] as DesktopTrack[]),
        ]);
        if (artistLoadSeqRef.current !== reqSeq) return;

        const normArtist = cleanName.toLowerCase().replace(/[^a-z0-9]/g, "");
        const artistMatchedSearch = searched.filter((t) => {
          const ta = t.artist.toLowerCase().replace(/[^a-z0-9]/g, "");
          const tt = t.title.toLowerCase().replace(/[^a-z0-9]/g, "");
          return ta.includes(normArtist) || normArtist.includes(ta) || tt.includes(normArtist);
        });
        const mergedRaw = [
          ...(spotlight?.topTracks || []),
          ...artistMatchedSearch,
          ...searched,
          ...uniqueSeeds,
        ];
        const deduped: DesktopTrack[] = [];
        const seenKeys = new Set<string>();
        for (const t of mergedRaw) {
          const k = `${t.title.toLowerCase().replace(/[^a-z0-9]/g, "")}|${t.artist.toLowerCase().split(/,|&|feat\./i)[0].replace(/[^a-z0-9]/g, "")}`;
          if (seenKeys.has(k)) continue;
          seenKeys.add(k);
          deduped.push(t);
          if (deduped.length >= 25) break;
        }

        const resolvedPage: ActiveArtistPage = {
          name: spotlight?.name || cleanName,
          spotlight,
          tracks: deduped,
          loading: false,
        };
        setActiveArtistPage(resolvedPage);
        setNavState((prev) => ({
          ...prev,
          stack: prev.stack.map((entry, idx) =>
            idx === prev.idx && entry.tab === "ARTIST"
              ? { ...entry, artistPage: resolvedPage }
              : entry
          ),
        }));
      } catch {
        if (artistLoadSeqRef.current !== reqSeq) return;
        setActiveArtistPage((cur) => (cur ? { ...cur, loading: false } : cur));
      }
    },
    [likedTracks, recentTracks, localTracks, allChartTracks, artistSpotlight, navigateTo]
  );

  const runSearch = async (q: string) => {
    setSearchQuery(q);
    if (!q.trim()) {
      setSearchResults([]);
      setHasSearchedOnce(false);
      return;
    }
    navigateTo("SEARCH");
    setSearching(true);
    setHasSearchedOnce(true);
    try {
      const cfg = desktopSettingsRef.current;
      const [ytRes, losslessRes] = await Promise.all([
        window.audra.searchMusic(q.trim(), cfg.preferMusicOnly),
        cfg.losslessAudioEnabled &&
        (cfg.losslessInternetArchiveEnabled ||
          (cfg.jellyfinEnabled && cfg.jellyfinAccessToken && cfg.jellyfinServerUrl) ||
          (cfg.subsonicEnabled && cfg.subsonicServerUrl))
          ? window.audra
              .searchLossless(q.trim(), {
                internetArchive: cfg.losslessInternetArchiveEnabled,
                jellyfin:
                  cfg.jellyfinEnabled && cfg.jellyfinAccessToken && cfg.jellyfinServerUrl && cfg.jellyfinUserId
                    ? {
                        serverUrl: cfg.jellyfinServerUrl,
                        userId: cfg.jellyfinUserId,
                        accessToken: cfg.jellyfinAccessToken,
                      }
                    : null,
                subsonic:
                  cfg.subsonicEnabled && cfg.subsonicServerUrl
                    ? {
                        serverUrl: cfg.subsonicServerUrl,
                        username: cfg.subsonicUsername,
                        password: cfg.subsonicPassword,
                      }
                    : null,
              })
              .catch(() => [] as DesktopTrack[])
          : Promise.resolve([] as DesktopTrack[]),
      ]);
      setSearchResults([...ytRes, ...losslessRes]);
    } finally {
      setSearching(false);
    }
  };

  const openReleaseCollection = async (rel: DesktopReleaseCard) => {
    const col: ActiveCollectionView = {
      id: rel.id,
      title: rel.title,
      subtitle: rel.subtitle,
      type: "ALBUM",
      artworkUrl: rel.artworkUrl,
      tracks: [],
      loading: true,
    };
    navigateTo("COLLECTION", col);
    const tracks = await window.audra.fetchCollectionTracks(rel.browseId);
    setActiveCollection((cur) =>
      cur && cur.id === rel.id ? { ...cur, tracks, loading: false } : cur
    );
  };

  const openRadioCollection = async (artist: string, seed: DesktopTrack) => {
    const id = `radio_${artist}`;
    const col: ActiveCollectionView = {
      id,
      title: `${artist} Radio`,
      subtitle: `Made for you by Audra · Based on ${artist}`,
      type: "RADIO",
      artworkUrl: seed.artworkUrl,
      tracks: [seed],
      loading: true,
    };
    navigateTo("COLLECTION", col);
    const radio = seed.youtubeVideoId ? await window.audra.fetchSongRadio(seed.youtubeVideoId) : [];
    const combined = [seed, ...radio.filter((x) => x.id !== seed.id)];
    setActiveCollection((cur) => (cur && cur.id === id ? { ...cur, tracks: combined, loading: false } : cur));
  };

  const openMoodCollection = async (mood: (typeof AUDRA_MOODS)[number]) => {
    const id = `mood_${mood.id}`;
    const col: ActiveCollectionView = {
      id,
      title: mood.label,
      subtitle: "Audra Mood Mix · Curated live",
      type: "MIX",
      accentColor: mood.color,
      tracks: [],
      loading: true,
    };
    navigateTo("COLLECTION", col);
    const found = await window.audra.searchMusic(mood.query);
    setActiveCollection((cur) =>
      cur && cur.id === id
        ? { ...cur, tracks: found, artworkUrl: found[0]?.artworkUrl || null, loading: false }
        : cur
    );
  };

  const createPlaylist = (name: string) => {
    const pl: CustomPlaylist = {
      id: `pl_${Date.now()}`,
      name,
      description: "Created in Audra Desktop",
      tracks: [],
      createdAt: Date.now(),
    };
    setCustomPlaylists((prev) => [pl, ...prev]);
    if (stateRef.current.connectState?.isPaired) {
      void window.audra.sendPlaylistUpsert({
        id: pl.id,
        name: pl.name,
        description: pl.description,
        createdAtMs: pl.createdAt,
        tracks: [],
      });
    }
    showToast(`Created playlist "${name}"`);
  };

  const addTrackToPlaylist = (playlistId: string, track: DesktopTrack) => {
    let updatedPl: CustomPlaylist | null = null;
    setCustomPlaylists((prev) =>
      prev.map((pl) => {
        if (pl.id !== playlistId) return pl;
        if (pl.tracks.some((x) => x.id === track.id)) return pl;
        updatedPl = { ...pl, tracks: [...pl.tracks, track] };
        return updatedPl;
      })
    );
    if (updatedPl && stateRef.current.connectState?.isPaired) {
      const p: CustomPlaylist = updatedPl;
      void window.audra.sendPlaylistUpsert({
        id: p.id,
        name: p.name,
        description: p.description,
        createdAtMs: p.createdAt,
        tracks: p.tracks.filter((t) => t.youtubeVideoId).map(toWireTrack),
      });
    }
    const name = customPlaylists.find((p) => p.id === playlistId)?.name || "playlist";
    showToast(`Added "${track.title}" to ${name}`);
    setAddToPlaylistTrack(null);
  };

  const likedIdSet = useMemo(() => new Set(likedTracks.map((t) => t.id)), [likedTracks]);
  const downloadSingleTrack = async (track: DesktopTrack, playlistName?: string, trackNumber?: number) => {
    if (!track.youtubeVideoId && !track.streamUrl) return;
    const cfg = desktopSettingsRef.current;
    showToast(`Downloading "${track.title}" to Music\\Audra…`);
    const res = await window.audra.downloadTrack(track, {
      quality: cfg.downloadQuality,
      lossyFallbackEnabled: cfg.lossyFallbackEnabled,
      preferOpusDownloads: cfg.losslessAudioEnabled && cfg.losslessPreferOpusDownloads,
      jellyfin:
        cfg.losslessAudioEnabled && cfg.jellyfinEnabled && cfg.jellyfinAccessToken && cfg.jellyfinServerUrl && cfg.jellyfinUserId
          ? {
              serverUrl: cfg.jellyfinServerUrl,
              userId: cfg.jellyfinUserId,
              accessToken: cfg.jellyfinAccessToken,
            }
          : null,
      subsonic:
        cfg.losslessAudioEnabled && cfg.subsonicEnabled && cfg.subsonicServerUrl
          ? {
              serverUrl: cfg.subsonicServerUrl,
              username: cfg.subsonicUsername,
              password: cfg.subsonicPassword,
            }
          : null,
      fileFolderTemplate: cfg.fileFolderTemplate,
      playlistTemplate: cfg.playlistTemplate,
      playlistName,
      trackNumber,
    });
    if (res.ok) {
      const list = await window.audra.listDownloads();
      setDownloadedTracks(list);
      const scanned = await window.audra.scanLocalFolders(localFolders, {
        filterNonMusicAudio: desktopSettingsRef.current.filterNonMusicAudio,
        ignoreShortAudioSec: desktopSettingsRef.current.ignoreShortAudioSec,
        skipNomediaFolders: desktopSettingsRef.current.skipNomediaFolders,
      });
      setLocalTracks(scanned);
      showToast(`Saved "${track.title}" to Music\\Audra`);
    } else {
      showToast(res.error || `Could not download "${track.title}"`);
    }
  };

  const toggleFavorite = (track: DesktopTrack) => {
    const alreadyLiked = likedTracks.some(
      (t) => t.id === track.id || (Boolean(track.youtubeVideoId) && t.youtubeVideoId === track.youtubeVideoId)
    );
    const nextLiked = !alreadyLiked;
    setLikedTracks((prev) =>
      alreadyLiked
        ? prev.filter(
            (t) => t.id !== track.id && (!track.youtubeVideoId || t.youtubeVideoId !== track.youtubeVideoId)
          )
        : [track, ...prev]
    );
    if (stateRef.current.connectState?.isPaired && track.youtubeVideoId) {
      void window.audra.sendLikeDelta(toWireTrack(track), nextLiked);
    }
    if (nextLiked && desktopSettingsRef.current.downloadLikedSongs && track.youtubeVideoId) {
      void downloadSingleTrack(track);
    }
  };

  const removeTrackFromPlaylist = (playlistId: string, trackId: string) => {
    let updatedPl: CustomPlaylist | null = null;
    setCustomPlaylists((prev) =>
      prev.map((pl) => {
        if (pl.id !== playlistId) return pl;
        updatedPl = { ...pl, tracks: pl.tracks.filter((x) => x.id !== trackId) };
        return updatedPl;
      })
    );
    setActiveCollection((cur) =>
      cur && cur.id === playlistId
        ? {
            ...cur,
            tracks: cur.tracks.filter((x) => x.id !== trackId),
            subtitle: `Playlist · ${Math.max(0, cur.tracks.length - 1)} songs`,
          }
        : cur
    );
    if (updatedPl && stateRef.current.connectState?.isPaired) {
      const p: CustomPlaylist = updatedPl;
      void window.audra.sendPlaylistUpsert({
        id: p.id,
        name: p.name,
        description: p.description,
        createdAtMs: p.createdAt,
        tracks: p.tracks.filter((t) => t.youtubeVideoId).map(toWireTrack),
      });
    }
    showToast("Removed from playlist");
  };

  const removeLocalFolder = async (folder: string) => {
    const next = localFolders.filter((f) => f !== folder);
    setLocalFolders(next);
    if (next.length === 0) {
      setLocalTracks([]);
    } else {
      const scanned = await window.audra.scanLocalFolders(next, {
        filterNonMusicAudio: desktopSettingsRef.current.filterNonMusicAudio,
        ignoreShortAudioSec: desktopSettingsRef.current.ignoreShortAudioSec,
        skipNomediaFolders: desktopSettingsRef.current.skipNomediaFolders,
      });
      setLocalTracks(scanned);
    }
    showToast("Removed local folder");
  };

  const addLocalFolder = async () => {
    const folder = await window.audra.pickLocalFolder();
    if (!folder) return;
    const next = localFolders.includes(folder) ? localFolders : [...localFolders, folder];
    setLocalFolders(next);
    const scanned = await window.audra.scanLocalFolders(next, {
      filterNonMusicAudio: desktopSettingsRef.current.filterNonMusicAudio,
      ignoreShortAudioSec: desktopSettingsRef.current.ignoreShortAudioSec,
      skipNomediaFolders: desktopSettingsRef.current.skipNomediaFolders,
    });
    setLocalTracks(scanned);
    showToast(`Imported ${scanned.length} local audio files`);
  };

  const handleTransferToDevice = async (deviceId: string) => {
    const s = stateRef.current;
    if (s.connectState?.activeDeviceId === deviceId) return;
    if (s.currentTrack && s.currentTrack.source === "LOCAL" && !s.currentTrack.youtubeVideoId) {
      showToast("Local PC files can't stream to mobile — play an online track to switch output");
      return;
    }
    const snap = buildLocalWireState(true);
    await window.audra.transferPlaybackTo(deviceId, snap);
    engine.pause();
    const peerName = s.connectState?.devices.find((d) => d.deviceId === deviceId)?.name || "Mobile";
    showToast(snap.track ? `Switched playback to ${peerName}` : `Output set to ${peerName}`);
  };

  const handlePullToPc = async () => {
    const s = stateRef.current;
    if (!s.isControllingRemote) return;
    if (pullFallbackTimerRef.current) clearTimeout(pullFallbackTimerRef.current);

    // If no track is loaded or remote is paused/offline, switch locally immediately instead of getting stuck!
    const peerOnline = Boolean(
      s.connectState?.activeDeviceId &&
        s.connectState.devices.some((d) => d.deviceId === s.connectState?.activeDeviceId)
    );
    if (!s.currentTrack || !peerOnline) {
      await window.audra.setLocalActiveDevice();
      showToast("Output switched to This PC");
      return;
    }

    await window.audra.pullPlaybackToPc();
    showToast("Switching playback to This PC…");

    // Safety fallback: if phone is backgrounded/locked and doesn't answer in 2.5s, take over cleanly on PC!
    pullFallbackTimerRef.current = setTimeout(() => {
      pullFallbackTimerRef.current = null;
      const latest = stateRef.current;
      if (latest.isControllingRemote) {
        void window.audra.setLocalActiveDevice();
        if (latest.currentTrack) {
          void playTrack(latest.currentTrack, [latest.currentTrack, ...latest.queue], latest.queueLabel, {
            startPosSec: latest.positionSec,
            autoPlay: latest.isPlaying,
            bypassRemoteForward: true,
          });
        }
        showToast("Switched playback to This PC");
      }
    }, 2500);
  };

  // Spotify-style Responsive Container-Query Track Row (never crushes titles at 1020px!)
  const renderTableRow = (
    track: DesktopTrack,
    list: DesktopTrack[],
    label: string,
    idx: number,
    removeFromPlaylistId?: string
  ) => {
    const active = currentTrack?.id === track.id;
    const liked = likedIdSet.has(track.id);
    return (
      <div
        key={`${track.id}-${idx}`}
        className={`group grid grid-cols-[32px_minmax(0,1fr)_auto] @md:grid-cols-[32px_minmax(0,1fr)_88px_auto] @lg:grid-cols-[36px_minmax(0,1.6fr)_minmax(0,1fr)_88px_auto] items-center gap-3 px-3 py-2 rounded-md transition ${
          active ? "bg-white/[0.1]" : "hover:bg-white/[0.07]"
        }`}
      >
        <button
          onClick={() => void playTrack(track, list, label)}
          className="flex items-center justify-center text-xs tabular-nums text-[#A7A7A7] cursor-pointer"
        >
          <span className="group-hover:hidden" style={{ color: active ? accent.hex : undefined }}>
            {idx + 1}
          </span>
          <Play className="w-3.5 h-3.5 hidden group-hover:block text-white" fill="currentColor" />
        </button>

        <div
          role="button"
          tabIndex={0}
          onClick={() => void playTrack(track, list, label)}
          onKeyDown={(e) => {
            if (e.key === "Enter" || e.key === " ") {
              e.preventDefault();
              void playTrack(track, list, label);
            }
          }}
          className="flex items-center gap-3 min-w-0 text-left cursor-pointer"
        >
          <ArtworkImg
            src={track.artworkUrl}
            alt=""
            className="w-10 h-10 rounded object-cover shrink-0 bg-[#242424]"
          />
          <div className="min-w-0 flex-1">
            <div
              className="text-[14px] font-medium text-white truncate"
              style={{ color: active ? accent.hex : undefined }}
            >
              {track.title}
            </div>
            <div className="text-xs text-[#B3B3B3] truncate">
              <ArtistLinks artist={track.artist} onOpenArtist={(name) => void openArtistPage(name)} />
            </div>
          </div>
        </div>

        <div className="text-xs text-[#A7A7A7] truncate hidden @lg:block">{track.album}</div>

        {desktopSettings.showStatsForNerds ? (
          <div className="text-[10px] font-bold px-2 py-0.5 rounded bg-white/[0.07] text-zinc-300 text-center truncate hidden @md:block">
            {track.codecLabel}
          </div>
        ) : (
          <div className="hidden @md:block" />
        )}

        <div className="flex items-center justify-end gap-2 shrink-0">
          {(track.youtubeVideoId || (track.streamUrl && !track.id.startsWith("rp_flac_"))) && (
            <button
              onClick={() => void downloadSingleTrack(track)}
              className="opacity-0 group-hover:opacity-100 text-[#A7A7A7] hover:text-white transition cursor-pointer"
              title="Download offline to Music\Audra"
            >
              <Download className="w-3.5 h-3.5" />
            </button>
          )}
          <button
            onClick={() => toggleFavorite(track)}
            className={`transition cursor-pointer ${
              liked ? "" : "opacity-0 group-hover:opacity-100 text-[#A7A7A7] hover:text-white"
            }`}
            style={{ color: liked ? accent.hex : undefined }}
            title={liked ? "Remove from Liked" : "Like"}
          >
            {liked ? <Check className="w-4 h-4" strokeWidth={3} /> : <Heart className="w-4 h-4" />}
          </button>
          {removeFromPlaylistId ? (
            <button
              onClick={() => removeTrackFromPlaylist(removeFromPlaylistId, track.id)}
              className="opacity-0 group-hover:opacity-100 text-[#A7A7A7] hover:text-red-400 transition cursor-pointer"
              title="Remove from playlist"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          ) : (
            <button
              onClick={() => {
                if (customPlaylists.length > 0) {
                  setAddToPlaylistTrack(track);
                } else {
                  const playNext = desktopSettingsRef.current.playNextOnSwipe;
                  setQueue((q) => {
                    const dedup = q.filter((x) => x.id !== track.id);
                    return playNext ? [track, ...dedup] : [...dedup, track];
                  });
                  showToast(playNext ? `Playing "${track.title}" next` : `Added "${track.title}" to queue`);
                }
              }}
              className="opacity-0 group-hover:opacity-100 text-[#A7A7A7] hover:text-white transition cursor-pointer"
              title={
                customPlaylists.length > 0
                  ? "Add to playlist or queue"
                  : desktopSettings.playNextOnSwipe
                    ? "Play next"
                    : "Add to queue"
              }
            >
              <Plus className="w-4 h-4" />
            </button>
          )}
          <span className="text-xs tabular-nums text-[#A7A7A7] w-10 text-right">
            {formatDuration(track.durationSec)}
          </span>
        </div>
      </div>
    );
  };

  return (
    <div className="h-screen w-screen flex flex-col bg-black text-white overflow-hidden">
      {/* Top Global Spotify-Style Title & Search Bar */}
      <TitleBar
        activeTab={activeTab}
        searchQuery={searchQuery}
        canGoBack={navState.idx > 0}
        canGoForward={navState.idx < navState.stack.length - 1}
        connectState={connectState}
        accounts={accounts}
        accentHex={accent.hex}
        appLanguage={desktopSettings.appLanguage}
        updateState={updateState}
        onOpenUpdateModal={() => {
          setUpdateModalVisible(true);
          setUpdateMinimized(false);
        }}
        onGoBack={goBack}
        onGoForward={goForward}
        onGoHome={() => navigateTo("HOME")}
        onGoExplore={() => navigateTo("EXPLORE")}
        onSearchChange={(q) => {
          setSearchQuery(q);
          if (searchDebounceRef.current) clearTimeout(searchDebounceRef.current);
          if (!q.trim()) {
            setSearchResults([]);
            setHasSearchedOnce(false);
            return;
          }
          if (activeTab !== "SEARCH") navigateTo("SEARCH");
          searchDebounceRef.current = setTimeout(() => {
            void runSearch(q);
          }, 380);
        }}
        onSearchSubmit={(q) => {
          if (searchDebounceRef.current) clearTimeout(searchDebounceRef.current);
          void runSearch(q);
        }}
        onOpenConnect={() => navigateTo("CONNECT")}
        onTransferToDevice={(id) => void handleTransferToDevice(id)}
        onPullToPc={() => void handlePullToPc()}
        onSetRemoteVolume={sendRemoteVolumeThrottled}
        onOpenSignIn={() => void handleOpenSignIn()}
        onOpenEditProfile={() => setEditProfileOpen(true)}
        onSignOut={() => void handleCloudSignOut()}
        onOpenSettings={() => navigateTo("SETTINGS")}
      />

      {/* Three Rounded Dark Panes on Pure Black Canvas */}
      <div className="flex-1 flex gap-2 px-2 min-h-0 relative overflow-hidden">
        {/* Left Pane: Your Library */}
        <Sidebar
          collapsed={sidebarCollapsed}
          onToggleCollapse={() => setSidebarCollapsed((v) => !v)}
          activeTab={activeTab}
          activeCollectionId={activeCollection?.id || null}
          likedTracks={likedTracks}
          ytLikedSongs={ytLikedSongs}
          ytPlaylists={ytPlaylists}
          spotifyPlaylists={spotifyPlaylists}
          localTracks={localTracks}
          customPlaylists={customPlaylists}
          charts={charts}
          newReleases={newReleases}
          recentArtists={recentArtists}
          connectState={connectState}
          accounts={accounts}
          accentHex={accent.hex}
          showCachedSongsFolder={desktopSettings.showCachedSongsFolder}
          cachedSongsCount={cachedSongsInfo.count}
          appLanguage={desktopSettings.appLanguage}
          onOpenCachedSongs={() => void window.audra.openCacheFolder()}
          onSelectTab={navigateTo}
          onOpenCollection={(col) => navigateTo("COLLECTION", col)}
          onOpenRelease={(rel) => void openReleaseCollection(rel)}
          onOpenSpotifyPlaylist={(pl) => void openSpotifyPlaylistCollection(pl)}
          onOpenArtistSearch={(artist) => void openArtistPage(artist)}
          onCreatePlaylist={createPlaylist}
          onOpenSignIn={() => void handleOpenSignIn()}
        />

        {/* Center Pane: Dynamic Main Stage (@container enables responsive track rows!) */}
        <main className="@container flex-1 bg-[#121212] rounded-xl overflow-y-auto min-w-0 relative">
          {/* Dynamic Top Gradient Wash (respects artworkMeshBackground & disableBlendEffects + dynamic accent!) */}
          {!desktopSettings.disableBlendEffects && desktopSettings.artworkMeshBackground && (
            <div
              className="absolute inset-x-0 top-0 h-72 pointer-events-none"
              style={{
                background:
                  activeTab === "LIKED"
                    ? "linear-gradient(180deg, rgba(80, 56, 160, 0.45) 0%, transparent 100%)"
                    : `linear-gradient(180deg, ${accent.glow} 0%, transparent 100%)`,
              }}
            />
          )}

          <div className="relative z-10 px-6 py-4 min-h-full">
            {/* ==================== HOME VIEW ==================== */}
            {activeTab === "HOME" && (
              <div className="space-y-7 pb-8">
                {/* Filter Pills (All | Mixes & Radio | Local Hi-Res | Top Charts) */}
                <div className="flex items-center gap-2 flex-wrap">
                  {(
                    [
                      { id: "ALL", label: "All" },
                      { id: "MUSIC", label: "Mixes & Radio" },
                      { id: "CHARTS", label: "Top Charts" },
                      { id: "LOCAL", label: "Local Hi-Res" },
                    ] as const
                  ).map((chip) => {
                    const active = homeChip === chip.id;
                    return (
                      <button
                        key={chip.id}
                        onClick={() => setHomeChip(chip.id)}
                        className={`px-3.5 py-1.5 rounded-full text-xs font-semibold transition cursor-pointer ${
                          active
                            ? "bg-white text-black"
                            : "bg-white/[0.1] text-white hover:bg-white/[0.16]"
                        }`}
                      >
                        {chip.label}
                      </button>
                    );
                  })}
                </div>

                {/* 6-Tile 2x3 Spotify Quick Access Grid */}
                <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-2.5">
                  {quickAccessItems.map((item) => (
                    <div
                      key={item.id}
                      onClick={item.onOpen}
                      className="group h-14 rounded-md bg-white/[0.08] hover:bg-white/[0.16] overflow-hidden flex items-center gap-3 pr-3 transition cursor-pointer relative"
                    >
                      <div className="w-14 h-14 shrink-0 flex items-center justify-center overflow-hidden bg-[#242424]">
                        {item.isLiked ? (
                          <div className="audra-keep-white w-full h-full bg-gradient-to-br from-[#450AF5] via-[#6B3DF5] to-[#C4EFD9] flex items-center justify-center">
                            <Heart className="w-5 h-5 text-white" fill="white" />
                          </div>
                        ) : item.isLocal ? (
                          <div className="audra-keep-white w-full h-full bg-gradient-to-br from-emerald-600 to-zinc-900 flex items-center justify-center">
                            <Disc3 className="w-5 h-5 text-emerald-200" />
                          </div>
                        ) : (
                          <img
                            src={item.artworkUrl || "./audra-logo.jpg"}
                            alt=""
                            className="w-full h-full object-cover"
                          />
                        )}
                      </div>
                      <span className="text-[13.5px] font-bold text-white truncate flex-1">{item.title}</span>
                      <button
                        onClick={(e) => {
                          e.stopPropagation();
                          item.onPlay();
                        }}
                        className="w-10 h-10 rounded-full shadow-xl flex items-center justify-center opacity-0 translate-y-1 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer shrink-0"
                        style={{ backgroundColor: accent.hex, color: "#000000" }}
                        title={`Play ${item.title}`}
                      >
                        <Play className="w-4 h-4 ml-0.5" fill="currentColor" />
                      </button>
                    </div>
                  ))}
                </div>

                {loadingCharts ? (
                  <div className="space-y-6 pt-2">
                    <div className="flex gap-4 overflow-hidden">
                      {[0, 1, 2, 3, 4].map((n) => (
                        <div key={n} className="w-[176px] shrink-0 p-3 rounded-lg bg-white/[0.04] animate-pulse space-y-3">
                          <div className="w-full aspect-square rounded-md bg-white/[0.08]" />
                          <div className="h-3.5 w-3/4 rounded bg-white/[0.08]" />
                          <div className="h-3 w-1/2 rounded bg-white/[0.06]" />
                        </div>
                      ))}
                    </div>
                  </div>
                ) : homeChip === "LOCAL" ? (
                  <section className="space-y-4">
                    <div className="flex items-center justify-between gap-3 flex-wrap">
                      <div>
                        <h2 className="text-2xl font-extrabold tracking-tight text-white">Local Hi-Res Audio</h2>
                        <p className="text-xs text-[#A7A7A7] mt-0.5">{localTracks.length} local files on this PC</p>
                      </div>
                      <button
                        onClick={() => navigateTo("LOCAL")}
                        className="px-3.5 py-1.5 rounded-full bg-white/[0.1] hover:bg-white/[0.18] text-xs font-bold cursor-pointer"
                      >
                        Manage folders
                      </button>
                    </div>
                    {localTracks.length === 0 ? (
                      <div className="rounded-xl border border-dashed border-white/15 bg-white/[0.02] p-10 text-center space-y-3">
                        <div className="text-sm font-bold">No local music folders added yet</div>
                        <button
                          onClick={() => void addLocalFolder()}
                          className="inline-flex items-center gap-1.5 px-4 py-2 rounded-full text-black text-xs font-bold cursor-pointer"
                          style={{ backgroundColor: accent.hex }}
                        >
                          <FolderPlus className="w-4 h-4" />
                          Add Folder
                        </button>
                      </div>
                    ) : (
                      <div className="space-y-0.5">
                        {localTracks.slice(0, 20).map((t, idx) => renderTableRow(t, localTracks, "Local Hi-Res Audio", idx))}
                      </div>
                    )}
                  </section>
                ) : homeChip === "CHARTS" ? (
                  <div className="space-y-7">
                    {/* Deezer Music Discovery: Genres, Top Albums & Global Trending */}
                {deezerDiscovery.genres.length > 0 && (
                  <section className="space-y-3">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">Browse by genre</h2>
                      <span className="text-[11px] font-semibold text-[#A7A7A7]">Powered by Deezer</span>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {deezerDiscovery.genres.map((g) => (
                        <button
                          key={g.id}
                          onClick={() =>
                            void openReleaseCollection({
                              id: `dz_genre_${g.id}`,
                              title: g.name,
                              subtitle: "Deezer Genre Chart",
                              artworkUrl: g.pictureUrl,
                              browseId: `dz_genre:${g.id}:${g.name}`,
                            })
                          }
                          className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] text-xs font-bold text-white transition cursor-pointer"
                        >
                          {g.name}
                        </button>
                      ))}
                    </div>
                  </section>
                )}

                {deezerDiscovery.topAlbums.length > 0 && (
                  <section className="space-y-3">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">Trending Albums</h2>
                      <span className="text-[11px] font-semibold text-[#A7A7A7]">Deezer Discovery</span>
                    </div>
                    <HorizontalShelf>
                      {deezerDiscovery.topAlbums.map((alb) => (
                        <div
                          key={alb.id}
                          onClick={() => void openReleaseCollection(alb)}
                          className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                        >
                          <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                            <ArtworkImg src={alb.artworkUrl} alt={alb.title} className="w-full h-full object-cover" />
                          </div>
                          <div className="text-sm font-bold text-white truncate">{alb.title}</div>
                          <div className="text-xs text-[#A7A7A7] truncate mt-0.5">{alb.subtitle}</div>
                        </div>
                      ))}
                    </HorizontalShelf>
                  </section>
                )}

                {deezerDiscovery.trendingTracks.length > 0 && (
                  <section className="space-y-2">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">Global Discovery</h2>
                      <button
                        onClick={() =>
                          deezerDiscovery.trendingTracks[0] &&
                          void playTrack(
                            deezerDiscovery.trendingTracks[0],
                            deezerDiscovery.trendingTracks,
                            "Deezer Global Discovery"
                          )
                        }
                        className="text-xs font-bold hover:underline cursor-pointer"
                        style={{ color: accent.hex }}
                      >
                        Play all
                      </button>
                    </div>
                    <div className="space-y-0.5">
                      {deezerDiscovery.trendingTracks
                        .slice(0, 10)
                        .map((t, idx) => renderTableRow(t, deezerDiscovery.trendingTracks, "Deezer Global Discovery", idx))}
                    </div>
                  </section>
                )}

                {charts.map((sec) => (
                      <section key={sec.title} className="space-y-2">
                        <div className="flex items-center justify-between">
                          <h2 className="text-xl font-extrabold tracking-tight text-white">{sec.title}</h2>
                          <button
                            onClick={() => sec.tracks[0] && void playTrack(sec.tracks[0], sec.tracks, sec.title)}
                            className="text-xs font-bold hover:underline cursor-pointer"
                            style={{ color: accent.hex }}
                          >
                            Play all
                          </button>
                        </div>
                        <div className="space-y-0.5">
                          {sec.tracks.slice(0, 8).map((t, idx) => renderTableRow(t, sec.tracks, sec.title, idx))}
                        </div>
                      </section>
                    ))}
                  </div>
                ) : (
                  <>
                    {/* Sign-In Personalization Strip when not logged in yet */}
                    {!signedInDisplayName && (
                      <div className="rounded-xl bg-white/[0.06] border border-white/[0.08] px-4 py-3 flex items-center justify-between gap-4 flex-wrap">
                        <div className="flex items-center gap-3 min-w-0">
                          <img src="./audra-logo.jpg" alt="" className="w-9 h-9 rounded-lg object-cover shrink-0" />
                          <div className="min-w-0">
                            <div className="text-sm font-bold text-white">Sync your music across Phone &amp; PC</div>
                            <div className="text-xs text-[#B3B3B3]">
                              Log in to your Audra account to sync Likes, Playlists, mixes, and switch live playback like Spotify.
                            </div>
                          </div>
                        </div>
                        <div className="flex items-center gap-2 shrink-0">
                          <button
                            onClick={() => void handleOpenSignIn()}
                            className="flex items-center gap-1.5 px-4 py-1.5 rounded-full bg-white text-black text-xs font-bold hover:scale-105 transition cursor-pointer"
                          >
                            <LogIn className="w-3.5 h-3.5" />
                            Sign in
                          </button>
                          <button
                            onClick={() => void handleSignInSpotify()}
                            disabled={signingInProvider !== null}
                            className="px-3.5 py-1.5 rounded-full text-black text-xs font-bold hover:scale-105 disabled:opacity-50 transition cursor-pointer"
                            style={{ backgroundColor: "#1ED760" }}
                          >
                            {signingInProvider === "SPOTIFY" ? "Opening..." : "Spotify"}
                          </button>
                        </div>
                      </div>
                    )}

                    {/* Real Per-User Personalized Mixes Shelf (Audra Mobile YT Music OR Local PC Profile!) */}
                    {ytPersonalMixes.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-end justify-between">
                          <div>
                            <div className="text-xs font-medium text-[#A7A7A7]">Made For</div>
                            <h2 className="text-2xl font-extrabold tracking-tight text-white">
                              {accounts.audra?.displayName || accounts.activeLocalProfile?.name || accounts.youtube?.name || "You"}
                            </h2>
                          </div>
                          <button
                            onClick={() => void syncPersonalizedFeeds(accounts)}
                            className="text-xs font-bold text-[#B3B3B3] hover:text-white cursor-pointer"
                          >
                            Refresh mixes
                          </button>
                        </div>
                        <HorizontalShelf>
                          {ytPersonalMixes.slice(0, 10).map((mix, idx) => {
                            const pal = MIX_PALETTES[idx % MIX_PALETTES.length];
                            return (
                              <div
                                key={mix.id}
                                onClick={() => void openReleaseCollection(mix)}
                                className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                              >
                                <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                  <ArtworkImg
                                    src={mix.artworkUrl}
                                    alt={mix.title}
                                    className="w-full h-full object-cover"
                                  />
                                  <img
                                    src="./audra-logo.jpg"
                                    alt=""
                                    className="absolute top-2 left-2 w-5 h-5 rounded-full object-cover ring-1 ring-black/60 shadow"
                                  />
                                  <div
                                    className="absolute inset-x-0 bottom-0 h-1"
                                    style={{ backgroundColor: pal.bg }}
                                  />
                                  <button
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      void openReleaseCollection(mix);
                                    }}
                                    className="absolute bottom-2.5 right-2.5 w-11 h-11 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer"
                                    style={{ backgroundColor: accent.hex, color: "#000000" }}
                                  >
                                    <Play className="w-5 h-5 ml-0.5" fill="currentColor" />
                                  </button>
                                </div>
                                <div className="text-sm font-bold text-white truncate">{mix.title}</div>
                                <div className="text-xs text-[#A7A7A7] line-clamp-2 mt-0.5 leading-snug">
                                  {mix.subtitle}
                                </div>
                              </div>
                            );
                          })}
                        </HorizontalShelf>
                      </section>
                    )}

                    {/* Real Per-User Spotify Playlists Shelf (when signed into Spotify!) */}
                    {spotifyPlaylists.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-end justify-between">
                          <div>
                            <div className="text-xs font-medium text-[#A7A7A7]">Your Spotify Library</div>
                            <h2 className="text-2xl font-extrabold tracking-tight text-white">
                              {accounts.spotify?.name ? `${accounts.spotify.name}'s Playlists` : "Spotify Playlists"}
                            </h2>
                          </div>
                        </div>
                        <HorizontalShelf>
                          {spotifyPlaylists.slice(0, 10).map((pl) => (
                            <div
                              key={pl.id}
                              onClick={() => void openSpotifyPlaylistCollection(pl)}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <ArtworkImg
                                  src={pl.artworkUrl}
                                  alt={pl.title}
                                  className="w-full h-full object-cover"
                                />
                                <button
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    void openSpotifyPlaylistCollection(pl);
                                  }}
                                  className="absolute bottom-2.5 right-2.5 w-11 h-11 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer"
                                  style={{ backgroundColor: accent.hex, color: "#000000" }}
                                >
                                  <Play className="w-5 h-5 ml-0.5" fill="currentColor" />
                                </button>
                              </div>
                              <div className="text-sm font-bold text-white truncate">{pl.title}</div>
                              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">{pl.subtitle}</div>
                            </div>
                          ))}
                        </HorizontalShelf>
                      </section>
                    )}

                    {/* Shelf 1: Made For You — Audra Daily Mixes (EXACTLY like Spotify Daily Mix 01..06 with Audra Logo!) */}
                    {dailyMixes.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-end justify-between">
                          <div>
                            <div className="text-xs font-medium text-[#A7A7A7]">
                              {signedInDisplayName ? `Made For ${signedInDisplayName}` : "Made For You"}
                            </div>
                            <h2 className="text-2xl font-extrabold tracking-tight text-white">Audra Daily Mixes</h2>
                          </div>
                          <button
                            onClick={() => navigateTo("EXPLORE")}
                            className="text-xs font-bold text-[#B3B3B3] hover:underline cursor-pointer"
                          >
                            Show all
                          </button>
                        </div>

                        <HorizontalShelf>
                          {dailyMixes.map((mix) => (
                            <div
                              key={mix.id}
                              onClick={() => {
                                navigateTo("COLLECTION", {
                                  id: mix.id,
                                  title: mix.title,
                                  subtitle: mix.subtitle,
                                  type: "MIX",
                                  artworkUrl: mix.tracks[0]?.artworkUrl,
                                  accentColor: mix.palette.bg,
                                  tracks: mix.tracks,
                                });
                              }}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <ArtworkImg
                                  src={mix.tracks[0]?.artworkUrl}
                                  alt={mix.title}
                                  className="w-full h-full object-cover"
                                />
                                {/* Audra Logo Badge top-left */}
                                <img
                                  src="./audra-logo.jpg"
                                  alt=""
                                  className="absolute top-2 left-2 w-5 h-5 rounded-full object-cover ring-1 ring-black/60 shadow"
                                />
                                {/* Color-coded Spotify Daily Mix style bottom bar */}
                                <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/85 via-black/40 to-transparent pt-6">
                                  <div className="flex items-end justify-between px-2.5 pb-1.5">
                                    <span
                                      className="text-xs font-extrabold tracking-tight drop-shadow"
                                      style={{ color: mix.palette.bg }}
                                    >
                                      Audra Mix
                                    </span>
                                    <span
                                      className="text-lg font-black px-1.5 leading-tight rounded-sm"
                                      style={{ backgroundColor: mix.palette.bg, color: mix.palette.text }}
                                    >
                                      {mix.num}
                                    </span>
                                  </div>
                                  <div className="h-1.5 w-full" style={{ backgroundColor: mix.palette.bg }} />
                                </div>

                                <button
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    if (mix.tracks[0]) void playTrack(mix.tracks[0], mix.tracks, mix.title);
                                  }}
                                  className="absolute bottom-3 right-2.5 w-11 h-11 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer"
                                  style={{ backgroundColor: accent.hex, color: "#000000" }}
                                  title={`Play ${mix.title}`}
                                >
                                  <Play className="w-5 h-5 ml-0.5" fill="currentColor" />
                                </button>
                              </div>
                              <div className="text-[13px] text-[#A7A7A7] line-clamp-2 leading-snug">{mix.subtitle}</div>
                            </div>
                          ))}
                        </HorizontalShelf>
                      </section>
                    )}

                    {/* Shelf 2: Popular Radio (EXACTLY like Spotify's pastel multi-circle Radio cards with Audra logo!) */}
                    {popularRadios.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-end justify-between">
                          <h2 className="text-2xl font-extrabold tracking-tight text-white">Popular radio</h2>
                          <button
                            onClick={() => navigateTo("EXPLORE")}
                            className="text-xs font-bold text-[#B3B3B3] hover:underline cursor-pointer"
                          >
                            Show all
                          </button>
                        </div>

                        <HorizontalShelf>
                          {popularRadios.map((rad) => (
                            <div
                              key={rad.artist}
                              onClick={() => void openRadioCollection(rad.artist, rad.seed)}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div
                                className="relative w-full aspect-square rounded-md overflow-hidden mb-3 shadow-lg p-2.5 flex flex-col justify-between"
                                style={{ backgroundColor: rad.bg }}
                              >
                                <div className="flex items-center justify-between">
                                  <img
                                    src="./audra-logo.jpg"
                                    alt=""
                                    className="w-5 h-5 rounded-full object-cover ring-1 ring-black/40"
                                  />
                                  <span className="text-[9px] font-black tracking-widest text-black/80">RADIO</span>
                                </div>

                                {/* Overlapping circular artist collage */}
                                <div className="relative h-20 flex items-center justify-center my-0.5">
                                  {rad.relatedArts[0] && (
                                    <ArtworkImg
                                      src={rad.relatedArts[0]}
                                      alt=""
                                      className="w-12 h-12 rounded-full object-cover border-2 border-black/15 -mr-3 opacity-90"
                                    />
                                  )}
                                  <ArtworkImg
                                    src={rad.seed.artworkUrl}
                                    alt={rad.artist}
                                    className="w-17 h-17 rounded-full object-cover border-2 border-black/20 z-10 shadow-md"
                                  />
                                  {rad.relatedArts[1] && (
                                    <ArtworkImg
                                      src={rad.relatedArts[1]}
                                      alt=""
                                      className="w-12 h-12 rounded-full object-cover border-2 border-black/15 -ml-3 opacity-90"
                                    />
                                  )}
                                </div>

                                <div className="text-[17px] font-black text-black leading-none truncate">
                                  {rad.artist}
                                </div>

                                <button
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    void playTrack(rad.seed, undefined, `${rad.artist} Radio`);
                                  }}
                                  className="absolute bottom-2.5 right-2.5 w-11 h-11 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer z-20"
                                  style={{ backgroundColor: accent.hex, color: "#000000" }}
                                  title={`Play ${rad.artist} Radio`}
                                >
                                  <Play className="w-5 h-5 ml-0.5" fill="currentColor" />
                                </button>
                              </div>

                              <div className="text-[13px] text-[#A7A7A7] line-clamp-2 leading-snug">{rad.subtitle}</div>
                            </div>
                          ))}
                        </HorizontalShelf>
                      </section>
                    )}

                    {/* Shelf 3: New Releases */}
                    {homeChip === "ALL" && newReleases.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-end justify-between">
                          <h2 className="text-2xl font-extrabold tracking-tight text-white">New releases</h2>
                          <button
                            onClick={() => navigateTo("EXPLORE")}
                            className="text-xs font-bold text-[#B3B3B3] hover:underline cursor-pointer"
                          >
                            Show all
                          </button>
                        </div>

                        <HorizontalShelf>
                          {newReleases.slice(0, 8).map((rel) => (
                            <div
                              key={rel.id}
                              onClick={() => void openReleaseCollection(rel)}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <ArtworkImg
                                  src={rel.artworkUrl}
                                  alt={rel.title}
                                  className="w-full h-full object-cover"
                                />
                                <button
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    void openReleaseCollection(rel);
                                  }}
                                  className="absolute bottom-2.5 right-2.5 w-11 h-11 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer"
                                  style={{ backgroundColor: accent.hex, color: "#000000" }}
                                >
                                  <Play className="w-5 h-5 ml-0.5" fill="currentColor" />
                                </button>
                              </div>
                              <div className="text-sm font-bold text-white truncate">{rel.title}</div>
                              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">{rel.subtitle}</div>
                            </div>
                          ))}
                        </HorizontalShelf>
                      </section>
                    )}

                    {/* Shelf 4: Recents / Listen Again */}
                    {homeChip === "ALL" && recentTracks.length > 0 && (
                      <section className="space-y-3">
                        <h2 className="text-2xl font-extrabold tracking-tight text-white">Recents</h2>
                        <HorizontalShelf>
                          {recentTracks.slice(0, 8).map((t) => (
                            <div
                              key={t.id}
                              onClick={() => void playTrack(t, recentTracks, "Recents")}
                              className="group w-[166px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <ArtworkImg
                                  src={t.artworkUrl}
                                  alt={t.title}
                                  className="w-full h-full object-cover"
                                />
                                <button
                                  className="absolute bottom-2 right-2 w-10 h-10 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer"
                                  style={{ backgroundColor: accent.hex, color: "#000000" }}
                                >
                                  <Play className="w-4 h-4 ml-0.5" fill="currentColor" />
                                </button>
                              </div>
                              <div className="text-sm font-bold text-white truncate">{t.title}</div>
                              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">
                                <ArtistLinks artist={t.artist} onOpenArtist={(name) => void openArtistPage(name)} />
                              </div>
                            </div>
                          ))}
                        </HorizontalShelf>
                      </section>
                    )}
                  </>
                )}
              </div>
            )}

            {/* ==================== EXPLORE VIEW (Audra Moods + Charts + New Releases) ==================== */}
            {activeTab === "EXPLORE" && (
              <div className="space-y-8 pb-8">
                <div>
                  <h1 className="text-3xl font-extrabold tracking-tight">Explore & Moods</h1>
                  <p className="text-xs text-[#A7A7A7] mt-1">
                    Audra Mobile moods, live regional Top Charts, and fresh album releases.
                  </p>
                </div>

                <section className="space-y-3">
                  <h2 className="text-xl font-bold">Browse by mood</h2>
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                    {AUDRA_MOODS.map((m) => (
                      <button
                        key={m.id}
                        onClick={() => void openMoodCollection(m)}
                        className="audra-keep-white relative h-24 rounded-xl p-4 text-left overflow-hidden hover:scale-[1.02] transition cursor-pointer"
                        style={{ backgroundColor: m.color }}
                      >
                        <div className="text-base font-extrabold text-white drop-shadow">{m.label}</div>
                        <img
                          src="./audra-logo.jpg"
                          alt=""
                          className="absolute -bottom-3 -right-3 w-14 h-14 rounded-lg rotate-12 opacity-40 object-cover"
                        />
                      </button>
                    ))}
                  </div>
                </section>

                {/* Deezer Music Discovery: Genres, Top Albums & Global Trending */}
                {deezerDiscovery.genres.length > 0 && (
                  <section className="space-y-3">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">Browse by genre</h2>
                      <span className="text-[11px] font-semibold text-[#A7A7A7]">Powered by Deezer</span>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {deezerDiscovery.genres.map((g) => (
                        <button
                          key={g.id}
                          onClick={() =>
                            void openReleaseCollection({
                              id: `dz_genre_${g.id}`,
                              title: g.name,
                              subtitle: "Deezer Genre Chart",
                              artworkUrl: g.pictureUrl,
                              browseId: `dz_genre:${g.id}:${g.name}`,
                            })
                          }
                          className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.16] text-xs font-bold text-white transition cursor-pointer"
                        >
                          {g.name}
                        </button>
                      ))}
                    </div>
                  </section>
                )}

                {deezerDiscovery.topAlbums.length > 0 && (
                  <section className="space-y-3">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">Trending Albums</h2>
                      <span className="text-[11px] font-semibold text-[#A7A7A7]">Deezer Discovery</span>
                    </div>
                    <HorizontalShelf>
                      {deezerDiscovery.topAlbums.map((alb) => (
                        <div
                          key={alb.id}
                          onClick={() => void openReleaseCollection(alb)}
                          className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                        >
                          <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                            <ArtworkImg src={alb.artworkUrl} alt={alb.title} className="w-full h-full object-cover" />
                          </div>
                          <div className="text-sm font-bold text-white truncate">{alb.title}</div>
                          <div className="text-xs text-[#A7A7A7] truncate mt-0.5">{alb.subtitle}</div>
                        </div>
                      ))}
                    </HorizontalShelf>
                  </section>
                )}

                {deezerDiscovery.trendingTracks.length > 0 && (
                  <section className="space-y-2">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">Global Discovery</h2>
                      <button
                        onClick={() =>
                          deezerDiscovery.trendingTracks[0] &&
                          void playTrack(
                            deezerDiscovery.trendingTracks[0],
                            deezerDiscovery.trendingTracks,
                            "Deezer Global Discovery"
                          )
                        }
                        className="text-xs font-bold hover:underline cursor-pointer"
                        style={{ color: accent.hex }}
                      >
                        Play all
                      </button>
                    </div>
                    <div className="space-y-0.5">
                      {deezerDiscovery.trendingTracks
                        .slice(0, 10)
                        .map((t, idx) => renderTableRow(t, deezerDiscovery.trendingTracks, "Deezer Global Discovery", idx))}
                    </div>
                  </section>
                )}

                {charts.map((sec) => (
                  <section key={sec.title} className="space-y-2">
                    <div className="flex items-center justify-between">
                      <h2 className="text-xl font-bold">{sec.title}</h2>
                      <button
                        onClick={() => sec.tracks[0] && void playTrack(sec.tracks[0], sec.tracks, sec.title)}
                        className="text-xs font-bold hover:underline cursor-pointer"
                        style={{ color: accent.hex }}
                      >
                        Play all
                      </button>
                    </div>
                    <div className="space-y-0.5">
                      {sec.tracks.slice(0, 10).map((t, idx) => renderTableRow(t, sec.tracks, sec.title, idx))}
                    </div>
                  </section>
                ))}
              </div>
            )}

            {/* ==================== SEARCH VIEW (Spotify Top Result + Songs Split!) ==================== */}
            {activeTab === "SEARCH" && (
              <div className="space-y-6 pb-8">
                {searching ? (
                  <div className="flex items-center justify-center gap-2.5 text-sm text-[#A7A7A7] py-16">
                    <div className="w-4 h-4 border-2 border-white/25 border-t-white rounded-full animate-spin" />
                    <span>Searching for &ldquo;{searchQuery}&rdquo;…</span>
                  </div>
                ) : searchResults.length === 0 ? (
                  <div className="space-y-5 pt-4">
                    {hasSearchedOnce && searchQuery.trim() && (
                      <div className="rounded-xl bg-white/[0.04] border border-white/[0.07] px-5 py-6 text-center space-y-1.5">
                        <div className="text-base font-bold text-white">
                          No results found for &ldquo;{searchQuery.trim()}&rdquo;
                        </div>
                        <div className="text-xs text-[#A7A7A7]">
                          Check spelling or try searching by artist name, song title, or mood below.
                        </div>
                      </div>
                    )}
                    <h2 className="text-2xl font-extrabold">Browse all</h2>
                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                      {AUDRA_MOODS.map((m) => (
                        <button
                          key={m.id}
                          onClick={() => void openMoodCollection(m)}
                          className="audra-keep-white relative h-28 rounded-xl p-4 text-left overflow-hidden hover:scale-[1.02] transition cursor-pointer"
                          style={{ backgroundColor: m.color }}
                        >
                          <div className="text-lg font-extrabold text-white">{m.label}</div>
                          <img
                            src="./audra-logo.jpg"
                            alt=""
                            className="absolute -bottom-3 -right-3 w-16 h-16 rounded-lg rotate-12 opacity-40 object-cover"
                          />
                        </button>
                      ))}
                    </div>
                  </div>
                ) : (
                  <>
                    <div className="grid grid-cols-1 lg:grid-cols-[0.85fr_1.15fr] gap-5">
                      {/* Top Result Hero Card */}
                      <section className="space-y-3">
                        <h2 className="text-xl font-extrabold">Top result</h2>
                        <div
                          onClick={() =>
                            void playTrack(searchResults[0], searchResults, `Search: ${searchQuery}`)
                          }
                          className="group relative rounded-xl bg-[#181818] hover:bg-[#282828] p-5 transition cursor-pointer space-y-3"
                        >
                          <ArtworkImg
                            src={searchResults[0].artworkUrl}
                            alt=""
                            className={`${
                              searchResults[0].isVideo && !desktopSettings.squareVideoThumbnails
                                ? "w-40 aspect-video"
                                : "w-24 h-24"
                            } rounded-lg object-cover shadow-xl`}
                          />
                          <div>
                            <div className="text-2xl font-extrabold text-white truncate">
                              {searchResults[0].title}
                            </div>
                            <div className="text-sm text-[#B3B3B3] mt-1 flex items-center gap-2">
                              <span className="truncate">
                                {searchResults[0].isVideo ? "Video" : "Song"} ·{" "}
                                <ArtistLinks
                                  artist={searchResults[0].artist}
                                  onOpenArtist={(name) => void openArtistPage(name)}
                                />
                              </span>
                              {desktopSettings.showStatsForNerds && (
                                <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-white/10 text-zinc-200 shrink-0">
                                  {searchResults[0].codecLabel}
                                </span>
                              )}
                            </div>
                          </div>
                          <button
                            className="absolute bottom-5 right-5 w-12 h-12 rounded-full shadow-2xl flex items-center justify-center opacity-0 translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition cursor-pointer"
                            style={{ backgroundColor: accent.hex, color: "#000000" }}
                          >
                            <Play className="w-5 h-5 ml-0.5" fill="currentColor" />
                          </button>
                        </div>
                      </section>

                      {/* Top 4 Songs */}
                      <section className="space-y-3">
                        <h2 className="text-xl font-extrabold">Songs</h2>
                        <div className="space-y-1">
                          {searchResults.slice(0, 4).map((t) => {
                            const active = currentTrack?.id === t.id;
                            return (
                              <div
                                key={t.id}
                                onClick={() => void playTrack(t, searchResults, `Search: ${searchQuery}`)}
                                className="group flex items-center gap-3 p-2 rounded-lg hover:bg-white/[0.08] transition cursor-pointer"
                              >
                                <img
                                  src={t.artworkUrl || "./audra-logo.jpg"}
                                  alt=""
                                  className="w-10 h-10 rounded object-cover shrink-0"
                                />
                                <div className="min-w-0 flex-1">
                                  <div
                                    className="text-sm font-semibold text-white truncate"
                                    style={{ color: active ? accent.hex : undefined }}
                                  >
                                    {t.title}
                                  </div>
                                  <div className="text-xs text-[#A7A7A7] truncate">
                                    <ArtistLinks artist={t.artist} onOpenArtist={(name) => void openArtistPage(name)} />
                                  </div>
                                </div>
                                <span className="text-xs tabular-nums text-[#A7A7A7]">
                                  {formatDuration(t.durationSec)}
                                </span>
                              </div>
                            );
                          })}
                        </div>
                      </section>
                    </div>

                    {/* Full Results Table */}
                    <section className="space-y-2 pt-2">
                      <h2 className="text-lg font-bold text-[#B3B3B3]">More results</h2>
                      {searchResults.slice(4).map((t, idx) =>
                        renderTableRow(t, searchResults, `Search: ${searchQuery}`, idx + 4)
                      )}
                    </section>
                  </>
                )}
              </div>
            )}

            {/* ==================== ARTIST PROFILE PAGE ==================== */}
            {activeTab === "ARTIST" && activeArtistPage && (
              <ArtistView
                artistPage={activeArtistPage}
                accentHex={accent.hex}
                onPlayAll={(tracks, lbl) => {
                  if (!tracks[0]) return;
                  if (desktopSettings.playResetsShuffle && shuffle) setShuffle(false);
                  void playTrack(tracks[0], tracks, lbl);
                }}
                onShuffleAll={(tracks, lbl) => {
                  if (tracks.length === 0) return;
                  const shuffled = [...tracks].sort(() => Math.random() - 0.5);
                  setShuffle(true);
                  void playTrack(shuffled[0], shuffled, lbl);
                }}
                onStartRadio={(artistName, seed) => void openRadioCollection(artistName, seed)}
                onSearchAll={(artistName) => void runSearch(artistName)}
                onOpenArtist={(artistName) => void openArtistPage(artistName)}
                renderTrackRow={(t, list, lbl, idx) => renderTableRow(t, list, lbl, idx)}
              />
            )}

            {/* ==================== COLLECTION / PLAYLIST VIEW ==================== */}
            {activeTab === "COLLECTION" && activeCollection && (
              <div className="space-y-6 pb-8">
                <div
                  className={`flex items-end gap-5 pt-2 ${
                    desktopSettings.fullScreenCovers
                      ? "audra-keep-white relative rounded-2xl overflow-hidden p-6 min-h-[220px] border border-white/10"
                      : ""
                  }`}
                >
                  {desktopSettings.fullScreenCovers && activeCollection.artworkUrl && (
                    <>
                      <div
                        className="absolute inset-0 bg-cover bg-center opacity-45 scale-105 pointer-events-none"
                        style={{ backgroundImage: `url("${activeCollection.artworkUrl.replace(/"/g, "%22")}")` }}
                      />
                      <div className="absolute inset-0 bg-gradient-to-t from-black/90 via-black/45 to-transparent pointer-events-none" />
                    </>
                  )}
                  <ArtworkImg
                    src={activeCollection.artworkUrl}
                    alt=""
                    className="relative z-10 w-44 h-44 rounded-lg object-cover shadow-2xl bg-[#242424] shrink-0"
                  />
                  <div className="relative z-10 min-w-0 space-y-2">
                    <div className="text-xs font-bold uppercase tracking-wider text-white/80">
                      {activeCollection.type}
                    </div>
                    <h1 className="text-4xl font-black tracking-tight text-white truncate">
                      {activeCollection.title}
                    </h1>
                    <div className="text-sm text-[#B3B3B3]">{activeCollection.subtitle}</div>
                  </div>
                </div>

                <div className="flex items-center gap-3">
                  <button
                    onClick={() => {
                      if (!activeCollection.tracks[0]) return;
                      if (desktopSettings.playResetsShuffle && shuffle) setShuffle(false);
                      void playTrack(activeCollection.tracks[0], activeCollection.tracks, activeCollection.title);
                    }}
                    disabled={activeCollection.tracks.length === 0}
                    className="w-13 h-13 rounded-full flex items-center justify-center hover:scale-105 disabled:opacity-40 transition cursor-pointer shadow-xl"
                    style={{ backgroundColor: accent.hex, color: "#000000" }}
                    title="Play"
                  >
                    <Play className="w-6 h-6 ml-0.5" fill="currentColor" />
                  </button>
                  <button
                    onClick={() => {
                      if (activeCollection.tracks.length === 0) return;
                      const shuffled = [...activeCollection.tracks].sort(() => Math.random() - 0.5);
                      setShuffle(true);
                      void playTrack(shuffled[0], shuffled, activeCollection.title);
                    }}
                    className="px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold flex items-center gap-2 transition cursor-pointer"
                  >
                    <Shuffle className="w-4 h-4" />
                    Shuffle
                  </button>
                  {activeCollection.isEditable &&
                    (confirmDeletePlaylistId === activeCollection.id ? (
                      <div className="flex items-center gap-1.5">
                        <button
                          onClick={() => {
                            const deletingId = activeCollection.id;
                            const deletedTitle = activeCollection.title;
                            setConfirmDeletePlaylistId(null);
                            setCustomPlaylists((prev) => prev.filter((p) => p.id !== deletingId));
                            if (stateRef.current.connectState?.isPaired) {
                              void window.audra.sendPlaylistDelete(deletingId);
                            }
                            setActiveCollection(null);
                            navigateTo("HOME");
                            showToast(`Deleted "${deletedTitle}"`);
                          }}
                          className="px-3.5 py-2 rounded-full bg-red-600 hover:bg-red-500 text-white text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                          Confirm Delete
                        </button>
                        <button
                          onClick={() => setConfirmDeletePlaylistId(null)}
                          className="px-3 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-zinc-200 text-xs font-semibold cursor-pointer"
                        >
                          Cancel
                        </button>
                      </div>
                    ) : (
                      <button
                        onClick={() => setConfirmDeletePlaylistId(activeCollection.id)}
                        className="px-3.5 py-2 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                        Delete
                      </button>
                    ))}
                </div>

                {/* Responsive Container-Query Table Header */}
                <div className="grid grid-cols-[32px_minmax(0,1fr)_auto] @md:grid-cols-[32px_minmax(0,1fr)_88px_auto] @lg:grid-cols-[36px_minmax(0,1.6fr)_minmax(0,1fr)_88px_auto] gap-3 px-3 pb-2 border-b border-white/10 text-xs font-semibold text-[#A7A7A7]">
                  <span className="text-center">#</span>
                  <span>Title</span>
                  <span className="hidden @lg:block">Album</span>
                  <span className="text-center hidden @md:block">Quality</span>
                  <span className="flex justify-end pr-1">
                    <Clock className="w-3.5 h-3.5" />
                  </span>
                </div>

                {activeCollection.loading ? (
                  <div className="flex items-center justify-center gap-2 text-sm text-[#A7A7A7] py-10">
                    <div className="w-4 h-4 border-2 border-white/25 border-t-white rounded-full animate-spin" />
                    <span>Loading tracks…</span>
                  </div>
                ) : activeCollection.tracks.length === 0 ? (
                  <div className="text-sm text-[#A7A7A7] py-10 text-center">
                    No tracks yet. Click + on any song to add it here.
                  </div>
                ) : (
                  <div className="space-y-0.5">
                    {activeCollection.tracks.map((t, idx) =>
                      renderTableRow(
                        t,
                        activeCollection.tracks,
                        activeCollection.title,
                        idx,
                        activeCollection.isEditable ? activeCollection.id : undefined
                      )
                    )}
                  </div>
                )}
              </div>
            )}

            {/* ==================== LIKED SONGS VIEW ==================== */}
            {activeTab === "LIKED" && (
              <div className="space-y-6 pb-8">
                <div className="flex items-end gap-5 pt-2">
                  <div className="audra-keep-white w-44 h-44 rounded-lg bg-gradient-to-br from-[#450AF5] via-[#6B3DF5] to-[#C4EFD9] shadow-2xl flex items-center justify-center shrink-0">
                    <Heart className="w-16 h-16 text-white" fill="white" />
                  </div>
                  <div className="space-y-2">
                    <div className="text-xs font-bold uppercase tracking-wider">Playlist</div>
                    <h1 className="text-5xl font-black tracking-tight">Liked Songs</h1>
                    <div className="text-sm text-[#B3B3B3]">Audra · {likedTracks.length} songs</div>
                  </div>
                </div>

                <div className="flex items-center gap-3">
                  <button
                    onClick={() => {
                      if (!likedTracks[0]) return;
                      if (desktopSettings.playResetsShuffle && shuffle) setShuffle(false);
                      void playTrack(likedTracks[0], likedTracks, "Liked Songs");
                    }}
                    disabled={likedTracks.length === 0}
                    className="w-13 h-13 rounded-full flex items-center justify-center hover:scale-105 disabled:opacity-40 transition cursor-pointer shadow-xl"
                    style={{ backgroundColor: accent.hex, color: "#000000" }}
                  >
                    <Play className="w-6 h-6 ml-0.5" fill="currentColor" />
                  </button>
                  {likedTracks.length > 0 && connectState?.isPaired && (
                    <button
                      onClick={() => {
                        const online = likedTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
                        void window.audra.syncFavorites(online);
                        showToast(`Synced ${online.length} liked songs with Audra Cloud`);
                      }}
                      className="px-4 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.18] text-xs font-bold cursor-pointer"
                    >
                      Sync Likes to Cloud
                    </button>
                  )}
                </div>

                {likedTracks.length === 0 ? (
                  <div className="text-sm text-[#A7A7A7] py-12 text-center">
                    Save tracks you love here — likes sync automatically across your phone and Windows PC when signed in with Google.
                  </div>
                ) : (
                  <div className="space-y-0.5">
                    {likedTracks.map((t, idx) => renderTableRow(t, likedTracks, "Liked Songs", idx))}
                  </div>
                )}
              </div>
            )}

            {/* ==================== LOCAL HI-RES VIEW ==================== */}
            {activeTab === "LOCAL" && (
              <div className="space-y-6 pb-8">
                <div className="flex items-end justify-between gap-4 pt-2 flex-wrap">
                  <div className="flex items-end gap-5">
                    <div className="audra-keep-white w-40 h-40 rounded-lg bg-gradient-to-br from-emerald-600 to-zinc-900 border border-white/10 shadow-2xl flex items-center justify-center shrink-0">
                      <Disc3 className="w-16 h-16 text-emerald-200" />
                    </div>
                    <div className="space-y-1.5">
                      <div className="text-xs font-bold uppercase tracking-wider text-emerald-300">
                        Lossless & Local Studio
                      </div>
                      <h1 className="text-4xl font-black tracking-tight">Local Hi-Res Audio</h1>
                      <div className="text-sm text-[#B3B3B3]">
                        FLAC, WAV, MP3, M4A, OPUS · {localTracks.length} files
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    {localFolders.length > 0 && (
                      <button
                        onClick={async () => {
                          const scanned = await window.audra.scanLocalFolders(localFolders);
                          setLocalTracks(scanned);
                          showToast(`Rescanned ${scanned.length} local files`);
                        }}
                        className="flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.18] text-xs font-bold cursor-pointer"
                      >
                        <RefreshCw className="w-3.5 h-3.5" />
                        Rescan
                      </button>
                    )}
                    <button
                      onClick={() => void addLocalFolder()}
                      className="flex items-center gap-1.5 px-4 py-2 rounded-full text-black text-xs font-bold hover:scale-105 transition cursor-pointer"
                      style={{ backgroundColor: accent.hex }}
                    >
                      <FolderPlus className="w-4 h-4" />
                      Add Folder
                    </button>
                  </div>
                </div>

                {localFolders.length > 0 && (
                  <div className="flex items-center gap-2 flex-wrap">
                    {localFolders.map((folder) => (
                      <div
                        key={folder}
                        className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/[0.06] border border-white/[0.08] text-xs text-zinc-300 max-w-xs"
                      >
                        <span className="truncate" title={folder}>
                          {folder}
                        </span>
                        <button
                          onClick={() => void removeLocalFolder(folder)}
                          className="text-zinc-400 hover:text-red-400 cursor-pointer shrink-0"
                          title={`Remove ${folder}`}
                        >
                          <X className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                {localTracks.length === 0 ? (
                  <div className="rounded-xl border border-dashed border-white/15 bg-white/[0.02] p-12 text-center space-y-2">
                    <div className="text-sm font-bold">No local music folders added yet</div>
                    <div className="text-xs text-[#A7A7A7]">
                      Click "Add Folder" to scan your Windows FLAC, WAV, or MP3 library.
                    </div>
                  </div>
                ) : (
                  <div className="space-y-0.5">
                    {localTracks.map((t, idx) => renderTableRow(t, localTracks, "Local Hi-Res Audio", idx))}
                  </div>
                )}
              </div>
            )}

            {/* ==================== AUDRA CONNECT VIEW ==================== */}
            {activeTab === "CONNECT" && (
              <ConnectPanel
                audraAccount={accounts.audra}
                connectState={connectState}
                isControllingRemote={isControllingRemote}
                accentHex={accent.hex}
                onOpenSignIn={() => void handleOpenSignIn()}
                onSignOut={handleCloudSignOut}
                onTransferToDevice={handleTransferToDevice}
                onPullToPc={handlePullToPc}
                onSetRemoteVolume={sendRemoteVolumeThrottled}
                onSyncFavorites={async () => {
                  pushLocalLibraryToCloud();
                  await window.audra.requestFullLibrarySync();
                  showToast("Synced your Likes, Playlists & History with Audra Cloud!");
                }}
              />
            )}

            {/* ==================== FULL SETTINGS & EDIT PROFILE VIEW ==================== */}
            {activeTab === "SETTINGS" && (
              <SettingsPanel
                accounts={accounts}
                connectState={connectState}
                settings={desktopSettings}
                accentKey={accentKey}
                accentHex={accent.hex}
                visualMode={visualMode}
                normalizationEnabled={normalizationEnabled}
                sleepTimerRemainingSec={sleepTimerRemainingSec}
                localFolders={localFolders}
                localTrackCount={localTracks.length}
                downloadedCount={downloadedTracks.length}
                cachedSongsInfo={cachedSongsInfo}
                likedTracks={likedTracks}
                recentTracks={recentTracks}
                playlistCount={customPlaylists.length}
                spotifyPlaylistCount={spotifyPlaylists.length}
                signingInSpotify={signingInProvider === "SPOTIFY"}
                spotifyLinkInput={spotifyLinkInput}
                importingSpotify={importingSpotify}
                appVersion={appVersion}
                updateState={updateState}
                onCheckForUpdates={handleManualCheckUpdates}
                onOpenUpdateModal={() => {
                  setUpdateModalVisible(true);
                  setUpdateMinimized(false);
                }}
                onOpenArtist={(artistName) => void openArtistPage(artistName)}
                onUpdateSettings={updateDesktopSettings}
                onChangeAccent={setAccentKey}
                onChangeVisualMode={setVisualMode}
                onToggleNormalization={(enabled) => {
                  setNormalizationEnabled(enabled);
                  engine.setNormalization(enabled);
                }}
                onSetSleepTimerMinutes={(minutes) => {
                  if (minutes === null) {
                    setSleepTimerRemainingSec(null);
                    engine.setSleepFadeMultiplier(1.0);
                    showToast("Sleep timer turned off");
                  } else {
                    setSleepTimerRemainingSec(minutes * 60);
                    showToast(`Sleep timer set for ${minutes} min`);
                  }
                }}
                onOpenEq={() => setEqOpen(true)}
                onOpenConnect={() => navigateTo("CONNECT")}
                onOpenSignIn={() => void handleOpenSignIn()}
                onOpenEditProfile={() => setEditProfileOpen(true)}
                onSyncCloudNow={async () => {
                  pushLocalLibraryToCloud();
                  await window.audra.requestFullLibrarySync();
                  void syncPersonalizedFeeds(accounts);
                  showToast("Synced library & refreshed mixes!");
                }}
                onSignOutCloud={handleCloudSignOut}
                onSignInSpotify={handleSignInSpotify}
                onSignOutSpotify={handleSignOutSpotify}
                onRefreshSpotify={async () => {
                  await syncPersonalizedFeeds(accounts);
                  showToast("Refreshed Spotify playlists");
                }}
                onChangeSpotifyLink={setSpotifyLinkInput}
                onImportSpotifyLink={handleImportSpotifyLink}
                onOpenDownloadsFolder={async () => {
                  await window.audra.openDownloadsFolder();
                }}
                onAddLocalFolder={addLocalFolder}
                onRemoveLocalFolder={removeLocalFolder}
                onRescanLocal={async () => {
                  const scanned = await window.audra.scanLocalFolders(localFolders, {
                    filterNonMusicAudio: desktopSettings.filterNonMusicAudio,
                    ignoreShortAudioSec: desktopSettings.ignoreShortAudioSec,
                    skipNomediaFolders: desktopSettings.skipNomediaFolders,
                  });
                  setLocalTracks(scanned);
                  showToast(`Rescanned ${scanned.length} local files`);
                }}
                onClearSongCache={async () => {
                  const res = await window.audra.clearSongCache();
                  setCachedSongsInfo({ count: 0, totalMb: 0 });
                  showToast(
                    res.freedMb && res.freedMb > 0
                      ? `Cleared ${res.freedMb} MB of song cache`
                      : "Cleared song stream cache"
                  );
                }}
                onClearImageCache={async () => {
                  await window.audra.clearImageCache();
                  showToast("Cleared cached album artwork");
                }}
                onOpenCacheFolder={async () => {
                  await window.audra.openCacheFolder();
                }}
                onExportData={async () => {
                  const payload = JSON.stringify(
                    {
                      app: "Audra Desktop",
                      version: appVersion,
                      exportedAt: new Date().toISOString(),
                      accentKey,
                      visualMode,
                      eqEnabled,
                      eqBands,
                      normalizationEnabled,
                      localFolders,
                      settings: desktopSettings,
                      likedTracks,
                      customPlaylists,
                      recentTracks,
                    },
                    null,
                    2
                  );
                  const date = new Date().toISOString().slice(0, 10);
                  const res = await window.audra.exportDataJson(payload, `audra-backup-${date}.json`);
                  if (res.ok) showToast("Exported Audra data backup!");
                }}
                onImportData={async () => {
                  const res = await window.audra.importDataJson();
                  if (!res.ok || !res.content) {
                    if (res.error) showToast(res.error);
                    return;
                  }
                  try {
                    const parsed = JSON.parse(res.content);
                    if (parsed.settings && typeof parsed.settings === "object") {
                      setDesktopSettings({ ...DEFAULT_DESKTOP_SETTINGS, ...parsed.settings });
                    }
                    if (Array.isArray(parsed.likedTracks)) {
                      setLikedTracks(parsed.likedTracks.filter((t: any) => t && typeof t.id === "string" && typeof t.title === "string"));
                    }
                    if (Array.isArray(parsed.customPlaylists)) {
                      setCustomPlaylists(parsed.customPlaylists.filter((p: any) => p && typeof p.id === "string" && typeof p.name === "string"));
                    }
                    if (Array.isArray(parsed.recentTracks)) {
                      setRecentTracks(parsed.recentTracks.filter((t: any) => t && typeof t.id === "string" && typeof t.title === "string"));
                    }
                    if (parsed.accentKey && parsed.accentKey in DESKTOP_ACCENTS) setAccentKey(parsed.accentKey);
                    if (parsed.visualMode && ["VINYL", "CD", "CASSETTE", "SPECTRUM", "ARTWORK"].includes(parsed.visualMode)) {
                      setVisualMode(parsed.visualMode);
                    }
                    if (typeof parsed.eqEnabled === "boolean") {
                      setEqEnabled(parsed.eqEnabled);
                      engine.setEq(parsed.eqEnabled, Array.isArray(parsed.eqBands) && parsed.eqBands.length === 10 ? parsed.eqBands : eqBands);
                    }
                    if (Array.isArray(parsed.eqBands) && parsed.eqBands.length === 10) {
                      setEqBands(parsed.eqBands);
                      engine.setEq(typeof parsed.eqEnabled === "boolean" ? parsed.eqEnabled : eqEnabled, parsed.eqBands);
                    }
                    if (typeof parsed.normalizationEnabled === "boolean") {
                      setNormalizationEnabled(parsed.normalizationEnabled);
                      engine.setNormalization(parsed.normalizationEnabled);
                    }
                    if (Array.isArray(parsed.localFolders)) {
                      setLocalFolders(parsed.localFolders.filter((f: any) => typeof f === "string"));
                    }
                    setTimeout(() => pushLocalLibraryToCloud(), 400);
                    showToast("Imported Audra backup & synced!");
                  } catch {
                    showToast("Invalid Audra JSON backup file");
                  }
                }}
                onResetListeningStats={() => {
                  setRecentTracks([]);
                  sessionPlayedIdsRef.current.clear();
                  void window.audra.cloudClearRecents?.();
                  showToast("Cleared listening history & cloud stats");
                }}
                onExportDiagnosticLog={async () => {
                  const report = [
                    "=== Audra Desktop Diagnostic Report (Privacy-Safe) ===",
                    `Timestamp: ${new Date().toISOString()}`,
                    `App Version: ${appVersion}`,
                    `Theme: ${desktopSettings.themeMode} | Accent: ${accentKey} | Language: ${desktopSettings.appLanguage}`,
                    `Signed In (Audra Cloud): ${Boolean(accounts.audra)}`,
                    `Realtime Relay Connected: ${Boolean(connectState?.relayConnected)}`,
                    `Online Peers: ${connectState?.devices.length || 0}`,
                    `Active Output: ${isControllingRemote ? "Remote Mobile" : "This Windows PC"}`,
                    `Current Track Codec: ${currentTrack?.codecLabel || "None"}`,
                    `EQ Enabled: ${eqEnabled} | Normalization: ${normalizationEnabled} | ReplayGain: ${desktopSettings.replayGainMode} | Spatial: ${desktopSettings.spatialAudio} | Crossfade: ${desktopSettings.crossfadeSec}s | SkipSilence: ${desktopSettings.skipSilence}`,
                    `Local Folders: ${localFolders.length} (${localTracks.length} files) | Downloads: ${downloadedTracks.length} | Cache: ${cachedSongsInfo.count} (${cachedSongsInfo.totalMb} MB)`,
                    `Library: ${likedTracks.length} liked, ${customPlaylists.length} playlists, ${recentTracks.length} recents`,
                  ].join("\n");
                  const date = new Date().toISOString().slice(0, 10);
                  const res = await window.audra.exportDiagnosticLog(report, `audra-diagnostics-${date}.txt`);
                  if (res.ok) showToast("Exported diagnostic log!");
                }}
                onPlayTrack={(t, list, lbl) => void playTrack(t, list, lbl)}
                onPlayLosslessRadio={async (chanIdx) => {
                  showToast("Connecting to 16-bit / 44.1 kHz FLAC live stream…");
                  const radio = await window.audra.getLosslessRadioTrack(chanIdx);
                  void playTrack(radio, [radio], "Lossless FLAC Radio");
                }}
              />
            )}
          </div>
        </main>

        {/* Right Pane: Persistent Spotify-Style Now Playing + Lyrics Preview + About the Artist */}
        {rightPanelOpen && (
          <RightPanel
            tab={rightPanelTab}
            onSelectTab={setRightPanelTab}
            onClose={() => setRightPanelOpen(false)}
            currentTrack={currentTrack}
            queue={queue}
            queueLabel={queueLabel}
            lyrics={lyrics}
            artistSpotlight={artistSpotlight}
            positionSec={positionSec}
            isPlaying={isPlaying}
            isFavorite={Boolean(currentTrack && likedIdSet.has(currentTrack.id))}
            accentHex={accent.hex}
            audioEngine={engine}
            connectState={connectState}
            isControllingRemote={isControllingRemote}
            hideLyricsPreview={desktopSettings.hideLyricsPreview}
            hideSongStatus={desktopSettings.hideSongStatus}
            showStatsForNerds={desktopSettings.showStatsForNerds}
            showQueueHistory={desktopSettings.showQueueHistory}
            syncedLyricsEnabled={desktopSettings.syncedLyricsEnabled}
            autoRomanizeLyrics={desktopSettings.autoRomanizeLyrics}
            reduceAnimation={desktopSettings.reduceAnimation}
            highPerformanceMode={desktopSettings.highPerformanceMode}
            artworkCornerStyle={desktopSettings.artworkCornerStyle}
            appLanguage={desktopSettings.appLanguage}
            backStack={backStack}
            onToggleFavorite={() => currentTrack && toggleFavorite(currentTrack)}
            onPlayTrack={(t, list, lbl) => void playTrack(t, list, lbl)}
            onRemoveFromQueue={(id) => setQueue((q) => q.filter((x) => x.id !== id))}
            onSeek={(sec) => handleSeek(sec)}
            onOpenStudio={() => {
              if (currentTrack) {
                setStudioFocus("VISUAL");
                setStudioOpen(true);
              }
            }}
            onOpenLyrics={() => {
              if (currentTrack) {
                setStudioFocus("LYRICS");
                setStudioOpen(true);
              }
            }}
            onSearchArtist={(artistName) => void openArtistPage(artistName)}
            onOpenConnectFull={() => navigateTo("CONNECT")}
            onTransferToDevice={(id) => void handleTransferToDevice(id)}
            onPullToPc={() => void handlePullToPc()}
            onSetRemoteVolume={sendRemoteVolumeThrottled}
          />
        )}

        {/* Full-Screen Now Playing Studio */}
        {studioOpen && currentTrack && (
          <NowPlayingStudio
            track={currentTrack}
            isPlaying={isPlaying}
            positionSec={positionSec}
            durationSec={durationSec}
            isFavorite={likedIdSet.has(currentTrack.id)}
            lyrics={lyrics}
            visualMode={visualMode}
            focus={studioFocus}
            isLightTheme={desktopSettings.themeMode === "LIGHT"}
            accentHex={accent.hex}
            secondaryHex={dynamicPalette.secondaryHex}
            deepBgHex={dynamicPalette.deepBgHex}
            playerBgStyle={desktopSettings.playerBgStyle}
            tonearmStyle={desktopSettings.tonearmStyle}
            tonearmColor={desktopSettings.tonearmColor}
            playerParticles={desktopSettings.playerParticles}
            artworkCornerStyle={desktopSettings.artworkCornerStyle}
            lyricsTextSize={desktopSettings.lyricsTextSize}
            lyricsHighlightStyle={desktopSettings.lyricsHighlightStyle}
            onChangeFocus={setStudioFocus}
            audioEngine={engine}
            remoteDeviceName={isControllingRemote ? connectState?.activeDeviceName || "Mobile" : null}
            syncedLyricsEnabled={desktopSettings.syncedLyricsEnabled}
            blurUnfocusedLyrics={desktopSettings.blurUnfocusedLyrics}
            autoRomanizeLyrics={desktopSettings.autoRomanizeLyrics}
            reduceAnimation={desktopSettings.reduceAnimation}
            reduceDynamicBlur={desktopSettings.reduceDynamicBlur}
            disableBlendEffects={desktopSettings.disableBlendEffects}
            artworkMeshBackground={desktopSettings.artworkMeshBackground}
            squareVideoThumbnails={desktopSettings.squareVideoThumbnails}
            highPerformanceMode={desktopSettings.highPerformanceMode}
            showStatsForNerds={desktopSettings.showStatsForNerds}
            appLanguage={desktopSettings.appLanguage}
            onToggleFavorite={() => toggleFavorite(currentTrack)}
            onOpenEq={() => setEqOpen(true)}
            onDownloadTrack={() => void downloadSingleTrack(currentTrack)}
            onToggleSyncedLyrics={(enabled) => updateDesktopSettings({ syncedLyricsEnabled: enabled })}
            onToggleRomanize={(enabled) => updateDesktopSettings({ autoRomanizeLyrics: enabled })}
            onClose={() => setStudioOpen(false)}
            onOpenConnect={() => {
              setStudioOpen(false);
              navigateTo("CONNECT");
            }}
            onOpenArtist={(artistName) => {
              setStudioOpen(false);
              void openArtistPage(artistName);
            }}
            onSeek={(sec) => handleSeek(sec)}
          />
        )}

        {/* Add-to-Playlist Quick Modal */}
        {addToPlaylistTrack && (
          <div
            className="fixed inset-0 z-50 bg-black/75 backdrop-blur-xs flex items-center justify-center p-4"
            onClick={() => setAddToPlaylistTrack(null)}
          >
            <div
              className="w-full max-w-sm rounded-2xl bg-[#181818] border border-white/10 p-5 space-y-3 shadow-2xl"
              onClick={(e) => e.stopPropagation()}
            >
              <div className="text-sm font-bold truncate">Add &ldquo;{addToPlaylistTrack.title}&rdquo;</div>
              <button
                onClick={() => {
                  setQueue((q) => (q.some((x) => x.id === addToPlaylistTrack.id) ? q : [...q, addToPlaylistTrack]));
                  showToast(`Added "${addToPlaylistTrack.title}" to Up Next`);
                  setAddToPlaylistTrack(null);
                }}
                className="w-full text-left px-3 py-2.5 rounded-lg bg-white/[0.07] hover:bg-white/[0.14] text-xs font-semibold cursor-pointer"
              >
                + Add to Up Next Queue
              </button>
              <div className="space-y-1 max-h-48 overflow-y-auto">
                {customPlaylists.map((pl) => (
                  <button
                    key={pl.id}
                    onClick={() => addTrackToPlaylist(pl.id, addToPlaylistTrack)}
                    className="w-full text-left px-3 py-2.5 rounded-lg hover:bg-white/[0.1] text-xs font-medium cursor-pointer"
                  >
                    {pl.name} ({pl.tracks.length} songs)
                  </button>
                ))}
              </div>
              <button
                onClick={() => setAddToPlaylistTrack(null)}
                className="w-full py-2 rounded-full bg-white text-black text-xs font-bold cursor-pointer"
              >
                Cancel
              </button>
            </div>
          </div>
        )}

        {/* Toast Pill (positioned relative to workspace so it NEVER overlaps PlayerBar or remote strips!) */}
        {toast && (
          <div className="absolute bottom-4 left-1/2 -translate-x-1/2 z-50 px-4 py-2 rounded-full bg-white text-black text-xs font-bold shadow-2xl pointer-events-none">
            {toast}
          </div>
        )}
      </div>

      {/* In-App Software Updater Modal & Minimized Background Pill (matching Audra Mobile) */}
      {updateState && (
        <>
          <AppUpdateModal
            state={updateState}
            visible={updateModalVisible}
            accentHex={accent.hex}
            onStartDownload={() => void window.audra.downloadUpdate?.()}
            onRetryUpdate={() => void window.audra.downloadUpdate?.()}
            onMinimize={() => {
              setUpdateModalVisible(false);
              setUpdateMinimized(true);
            }}
            onCancelDownload={() => {
              void window.audra.cancelUpdateDownload?.();
              setUpdateModalVisible(false);
              setUpdateMinimized(false);
            }}
            onInstallNow={() => void window.audra.installUpdate?.()}
            onDismissLater={() => {
              setUpdateModalVisible(false);
              setUpdateMinimized(false);
            }}
            onOpenReleasePage={() => void window.audra.openUpdateReleasePage?.()}
          />
          <MinimizedUpdatePill
            state={updateState}
            visible={updateMinimized && !updateModalVisible}
            accentHex={accent.hex}
            onExpandOrInstall={() => {
              setUpdateModalVisible(true);
              setUpdateMinimized(false);
            }}
          />
        </>
      )}

      {/* Spotify-Style Audra Cloud Log In / Sign Up Modal */}
      <SignInModal
        open={signInModalOpen}
        accentHex={accent.hex}
        onClose={() => setSignInModalOpen(false)}
        onCloudSignIn={handleCloudSignIn}
        onCloudSignInGoogle={handleCloudSignInGoogle}
        onCloudSignUp={handleCloudSignUp}
      />

      {/* Free Compressed Edit Profile Modal (256x256 <= 65 KB JPEG -> Supabase Storage) */}
      <EditProfileModal
        open={editProfileOpen}
        account={accounts.audra}
        accentHex={accent.hex}
        onClose={() => setEditProfileOpen(false)}
        onSaved={(nextAccounts, msg) => {
          if (nextAccounts) setAccounts(nextAccounts);
          showToast(msg);
        }}
      />

      {/* Equalizer Modal */}
      {eqOpen && (
        <EqualizerModal
          eqEnabled={eqEnabled}
          eqBands={eqBands}
          normalizationEnabled={normalizationEnabled}
          accentHex={accent.hex}
          onToggleEq={(enabled) => {
            setEqEnabled(enabled);
            engine.setEq(enabled, eqBands);
          }}
          onChangeBand={(idx, db) => {
            const next = eqBands.map((v, i) => (i === idx ? db : v));
            setEqBands(next);
            engine.setEq(eqEnabled, next);
          }}
          onApplyPreset={(bands) => {
            setEqBands(bands);
            setEqEnabled(true);
            engine.setEq(true, bands);
          }}
          onToggleNormalization={(enabled) => {
            setNormalizationEnabled(enabled);
            engine.setNormalization(enabled);
          }}
          onClose={() => setEqOpen(false)}
        />
      )}

      {/* Bottom Flat Black Spotify-Style Player Bar */}
      <PlayerBar
        track={currentTrack}
        isPlaying={isPlaying}
        isLoading={isLoadingStream}
        positionSec={positionSec}
        durationSec={durationSec}
        volume={volume}
        shuffle={shuffle}
        repeatMode={repeatMode}
        isFavorite={Boolean(currentTrack && likedIdSet.has(currentTrack.id))}
        accentHex={accent.hex}
        rightPanelOpen={rightPanelOpen}
        rightPanelTab={rightPanelTab}
        studioOpen={studioOpen}
        studioFocus={studioFocus}
        eqOpen={eqOpen}
        sleepTimerRemainingSec={sleepTimerRemainingSec}
        connectState={connectState}
        isControllingRemote={isControllingRemote}
        showTotalDuration={desktopSettings.showTotalDuration}
        artworkCornerStyle={desktopSettings.artworkCornerStyle}
        onTogglePlay={() => togglePlayPause()}
        onPrev={() => skipPrev()}
        onNext={() => skipNext()}
        onSeek={(sec) => handleSeek(sec)}
        onVolumeChange={handleVolumeChange}
        onToggleShuffle={() => {
          const next = !shuffle;
          setShuffle(next);
          if (isControllingRemote && connectState?.activeDeviceId) {
            void window.audra.sendRemoteCommand(connectState.activeDeviceId, "SET_SHUFFLE", { shuffle: next });
          } else {
            setTimeout(() => broadcastState(false), 80);
          }
        }}
        onCycleRepeat={() => {
          const next: RepeatMode = repeatMode === "OFF" ? "ALL" : repeatMode === "ALL" ? "ONE" : "OFF";
          setRepeatMode(next);
          if (isControllingRemote && connectState?.activeDeviceId) {
            void window.audra.sendRemoteCommand(connectState.activeDeviceId, "SET_REPEAT", { repeatMode: next });
          } else {
            setTimeout(() => broadcastState(false), 80);
          }
        }}
        onToggleFavorite={() => currentTrack && toggleFavorite(currentTrack)}
        onOpenQueue={() => {
          if (rightPanelOpen && rightPanelTab === "QUEUE") setRightPanelOpen(false);
          else {
            setRightPanelOpen(true);
            setRightPanelTab("QUEUE");
          }
        }}
        onOpenLyrics={() => {
          if (currentTrack) {
            if (studioOpen && studioFocus === "LYRICS") setStudioOpen(false);
            else {
              setStudioFocus("LYRICS");
              setStudioOpen(true);
            }
          } else {
            setRightPanelOpen(true);
            setRightPanelTab("NOW_PLAYING");
          }
        }}
        onOpenEq={() => setEqOpen((v) => !v)}
        onOpenDevices={() => {
          if (rightPanelOpen && rightPanelTab === "DEVICES") setRightPanelOpen(false);
          else {
            setRightPanelOpen(true);
            setRightPanelTab("DEVICES");
          }
        }}
        onOpenStudio={() => {
          if (!currentTrack) return;
          if (studioOpen && studioFocus === "VISUAL") setStudioOpen(false);
          else {
            setStudioFocus("VISUAL");
            setStudioOpen(true);
          }
        }}
        onCycleSleepTimer={() => {
          const steps = [15, 30, 45, 60, null];
          const curMin = sleepTimerRemainingSec ? Math.ceil(sleepTimerRemainingSec / 60) : null;
          const next =
            curMin === null
              ? 15
              : steps.find((m) => m !== null && m > curMin) ?? null;
          if (next === null) {
            setSleepTimerRemainingSec(null);
            engine.setSleepFadeMultiplier(1.0);
            showToast("Sleep timer turned off");
          } else {
            setSleepTimerRemainingSec(next * 60);
            showToast(`Sleep timer: ${next} min`);
          }
        }}
        onToggleRightPanel={() => setRightPanelOpen((v) => !v)}
        onOpenArtist={(artistName) => void openArtistPage(artistName)}
        onPullToPc={() => void handlePullToPc()}
        onSwitchToPhone={(deviceId) => void handleTransferToDevice(deviceId)}
      />
    </div>
  );
}
