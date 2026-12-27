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
  LogIn,
  LogOut,
  Link2,
} from "lucide-react";
import { AudraDesktopAudioEngine } from "./audio/audioEngine";
import { ConnectPanel } from "./components/ConnectPanel";
import { EqualizerModal } from "./components/EqualizerModal";
import { NowPlayingStudio } from "./components/NowPlayingStudio";
import { PlayerBar } from "./components/PlayerBar";
import { RightPanel } from "./components/RightPanel";
import { Sidebar } from "./components/Sidebar";
import { SignInModal } from "./components/SignInModal";
import { TitleBar } from "./components/TitleBar";
import {
  AUDRA_MOODS,
  DESKTOP_ACCENTS,
  type ActiveCollectionView,
  type AudraConnectSnapshot,
  type ChartSection,
  type CustomPlaylist,
  type DesktopAccentKey,
  type DesktopAccountsState,
  type DesktopArtistSpotlight,
  type DesktopLyricLine,
  type DesktopReleaseCard,
  type DesktopTrack,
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

export default function App() {
  const audioRef = useRef<AudraDesktopAudioEngine | null>(null);
  if (!audioRef.current) {
    audioRef.current = new AudraDesktopAudioEngine();
  }
  const engine = audioRef.current;

  const [proxyBase, setProxyBase] = useState("");
  const [navStack, setNavStack] = useState<NavTab[]>(["HOME"]);
  const [navIdx, setNavIdx] = useState(0);
  const activeTab = navStack[navIdx] || "HOME";

  const navigateTo = useCallback(
    (tab: NavTab) => {
      setStudioOpen(false);
      setNavStack((prev) => {
        if (prev[navIdx] === tab) return prev;
        const sliced = prev.slice(0, navIdx + 1);
        return [...sliced, tab].slice(-30);
      });
      setNavIdx((prev) => Math.min(prev + 1, 29));
    },
    [navIdx]
  );

  const goBack = () => {
    setStudioOpen(false);
    setNavIdx((i) => Math.max(0, i - 1));
  };
  const goForward = () => {
    setStudioOpen(false);
    setNavIdx((i) => Math.min(navStack.length - 1, i + 1));
  };

  // Layout & Personalization
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const [rightPanelOpen, setRightPanelOpen] = useState(true);
  const [rightPanelTab, setRightPanelTab] = useState<RightPanelTab>("NOW_PLAYING");
  const [homeChip, setHomeChip] = useState<"ALL" | "MUSIC" | "LOCAL" | "CHARTS">("ALL");
  const [accentKey, setAccentKey] = useState<DesktopAccentKey>(() => {
    const saved = localStorage.getItem(STORAGE_ACCENT_KEY) as DesktopAccentKey | null;
    return saved && saved in DESKTOP_ACCENTS ? saved : "EMERALD";
  });
  const accent = DESKTOP_ACCENTS[accentKey];

  // Catalog & Collections
  const [charts, setCharts] = useState<ChartSection[]>([]);
  const [newReleases, setNewReleases] = useState<DesktopReleaseCard[]>([]);
  const [loadingCharts, setLoadingCharts] = useState(true);
  const [activeCollection, setActiveCollection] = useState<ActiveCollectionView | null>(null);

  // Per-User Accounts & Personalized Recommendations (Spotify-Style Audra Cloud Account + Optional Spotify)
  const [accounts, setAccounts] = useState<DesktopAccountsState>({
    audra: null,
    youtube: null,
    spotify: null,
    localProfiles: [],
    activeLocalProfile: null,
  });
  const [signInModalOpen, setSignInModalOpen] = useState(false);
  const [waitingPhoneApproval, setWaitingPhoneApproval] = useState(false);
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

  // Studio, EQ & Toast
  const [studioOpen, setStudioOpen] = useState(false);
  const [visualMode, setVisualMode] = useState<VisualMode>("VINYL");
  const [eqOpen, setEqOpen] = useState(false);
  const [eqEnabled, setEqEnabled] = useState(true);
  const [eqBands, setEqBands] = useState<number[]>([1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6]);
  const [normalizationEnabled, setNormalizationEnabled] = useState(true);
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
  };
  const lastAutoSyncAtRef = useRef(0);
  const lastVolBroadcastAtRef = useRef(0);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 3200);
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
    void window.audra.fetchLyrics(track.title, track.artist, track.durationSec || 0).then((lines) => {
      if (stateRef.current.currentTrack?.id === track.id) setLyrics(lines);
    });
    void window.audra.fetchArtistSpotlight(track.artist).then((spot) => {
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

      // Record in Recents
      setRecentTracks((prev) => [track, ...prev.filter((x) => x.id !== track.id)].slice(0, 24));

      if (!bypass && s.isControllingRemote && s.connectState?.activeDeviceId && track.youtubeVideoId) {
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

      if (!bypass) void window.audra.setLocalActiveDevice();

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

      setCurrentTrack(track);
      setPositionSec(opts?.startPosSec || 0);
      setDurationSec(track.durationSec || 0);
      setIsLoadingStream(true);
      hydrateTrackExtras(track);

      const base = s.proxyBase || (await window.audra.getProxyBaseUrl());
      let resolvedTrack = track;
      let playUrl = "";
      let loudnessDb: number | null = null;

      if (track.source === "LOCAL" && track.localPath) {
        playUrl = `${base}/local?path=${encodeURIComponent(track.localPath)}`;
      } else {
        let vid = track.youtubeVideoId;
        if (!vid) {
          const verified = await window.audra.findVerifiedTrack(
            track.title,
            track.artist,
            track.durationSec || 0
          );
          vid = verified?.youtubeVideoId || null;
          if (!vid) {
            const found = await window.audra.searchMusic(`${track.title} ${track.artist}`);
            vid = found[0]?.youtubeVideoId || null;
          }
        }
        if (!vid) {
          setIsLoadingStream(false);
          showToast(`Could not find stream for "${track.title}"`);
          return;
        }
        const info = await window.audra.resolveStream(vid, false);
        if (!info) {
          setIsLoadingStream(false);
          showToast(`Stream unavailable for "${track.title}"`);
          return;
        }
        loudnessDb = info.loudnessDb ?? null;
        resolvedTrack = {
          ...track,
          youtubeVideoId: vid,
          durationSec: info.durationSec || track.durationSec,
          codecLabel: `${info.codec} · ${info.bitrateKbps}k`,
          bitrateKbps: info.bitrateKbps,
          sampleRateHz: info.sampleRateHz,
        };
        setCurrentTrack(resolvedTrack);
        setDurationSec(resolvedTrack.durationSec || 0);
        playUrl = `${base}/stream?videoId=${encodeURIComponent(vid)}`;
      }

      try {
        await engine.loadAndPlay(playUrl, opts?.startPosSec || 0, opts?.autoPlay !== false, loudnessDb);
        setIsPlaying(opts?.autoPlay !== false);
      } catch {
        setIsPlaying(false);
        showToast(`Playback failed for "${track.title}"`);
      } finally {
        setIsLoadingStream(false);
      }

      if (nextQueue.length === 0 && resolvedTrack.youtubeVideoId) {
        void window.audra.fetchSongRadio(resolvedTrack.youtubeVideoId).then((radio) => {
          if (radio.length > 0 && stateRef.current.currentTrack?.id === resolvedTrack.id) {
            setQueue(radio);
            setQueueLabel(`${resolvedTrack.title} Radio`);
          }
        });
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
        void engine.play().then(() => {
          setIsPlaying(true);
          broadcastState(true);
        });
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
      if (s.queue.length === 0) return;
      const pickIdx = s.shuffle ? Math.floor(Math.random() * s.queue.length) : 0;
      const next = s.queue[pickIdx];
      const rest = s.queue.filter((_, idx) => idx !== pickIdx);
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
        void window.audra.sendRemoteCommand(s.connectState.activeDeviceId, "SET_VOLUME", { volume: clamped });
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
    [engine, broadcastState]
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
    if (!url) return;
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
    setActiveCollection({
      id: imported.summary.id,
      title: imported.summary.title,
      subtitle: imported.summary.subtitle,
      type: "PLAYLIST",
      artworkUrl: imported.summary.artworkUrl,
      tracks: imported.tracks,
    });
    navigateTo("COLLECTION");
    showToast(`Imported "${imported.summary.title}" (${imported.tracks.length} songs)`);
  };

  const openSpotifyPlaylistCollection = async (pl: SpotifyPlaylistSummary) => {
    const preloaded = importedSpotifyTracks[pl.id];
    setActiveCollection({
      id: pl.id,
      title: pl.title,
      subtitle: `${pl.subtitle} · Audio matched via Audra`,
      type: "PLAYLIST",
      artworkUrl: pl.artworkUrl,
      tracks: preloaded || [],
      loading: !preloaded,
    });
    navigateTo("COLLECTION");
    if (preloaded) return;
    const tracks = await window.audra.fetchSpotifyPlaylistTracks(pl.spotifyPlaylistId);
    setActiveCollection((cur) => (cur && cur.id === pl.id ? { ...cur, tracks, loading: false } : cur));
  };

  // Initial Data Load
  useEffect(() => {
    void window.audra.getProxyBaseUrl().then(setProxyBase);
    void window.audra.getConnectState().then(setConnectState);
    void window.audra.getAccountsState().then((st) => {
      setAccounts(st);
      void syncPersonalizedFeeds(st);
    });
    void Promise.all([window.audra.fetchTopCharts(), window.audra.fetchNewReleases()])
      .then(([c, r]) => {
        setCharts(c);
        setNewReleases(r);
      })
      .finally(() => setLoadingCharts(false));

    if (localFolders.length > 0) {
      void window.audra.scanLocalFolders(localFolders).then(setLocalTracks);
    }
  }, [syncPersonalizedFeeds]);

  // Persistence
  useEffect(() => localStorage.setItem(STORAGE_LIKED_KEY, JSON.stringify(likedTracks)), [likedTracks]);
  useEffect(() => localStorage.setItem(STORAGE_FOLDERS_KEY, JSON.stringify(localFolders)), [localFolders]);
  useEffect(() => localStorage.setItem(STORAGE_PLAYLISTS_KEY, JSON.stringify(customPlaylists)), [customPlaylists]);
  useEffect(() => localStorage.setItem(STORAGE_RECENTS_KEY, JSON.stringify(recentTracks)), [recentTracks]);
  useEffect(() => {
    localStorage.setItem(STORAGE_ACCENT_KEY, accentKey);
    document.documentElement.style.setProperty("--audra-accent", DESKTOP_ACCENTS[accentKey].hex);
  }, [accentKey]);

  // Audio Element Listeners
  useEffect(() => {
    const a = engine.audio;
    const onTime = () => {
      if (stateRef.current.isControllingRemote) return;
      setPositionSec(a.currentTime || 0);
      if (Number.isFinite(a.duration) && a.duration > 0) setDurationSec(a.duration);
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
        const myId = stateRef.current.connectState?.myDeviceId;
        if (ev.targetDeviceId !== myId) {
          engine.pause();
          setIsPlaying(Boolean(ev.isPlaying));
          return;
        }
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
        engine.pause();
        void window.audra.transferPlaybackTo(requesterId, snap);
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
        setWaitingPhoneApproval(false);
        setSignInModalOpen(false);
        setAccounts(nextAccounts);
        const who = nextAccounts.youtube?.name || nextAccounts.spotify?.name || "your account";
        showToast(`Signed in as ${who} via ${fromDeviceName} — loading your mixes!`);
        void syncPersonalizedFeeds(nextAccounts);
      }),
      window.audra.onAccountLoginDenied(({ fromDeviceName }) => {
        setWaitingPhoneApproval(false);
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

  // Global Space shortcut
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement)?.tagName;
      if (tag === "INPUT" || tag === "TEXTAREA") return;
      if (e.code === "Space") {
        e.preventDefault();
        togglePlayPause();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [togglePlayPause]);

  // Derived Spotify-style Audra Daily Mixes & Popular Radios built from real chart/library tracks!
  const allChartTracks = useMemo(() => charts.flatMap((c) => c.tracks), [charts]);
  const signedInDisplayName =
    accounts.audra?.displayName ||
    accounts.activeLocalProfile?.name ||
    accounts.youtube?.name ||
    accounts.spotify?.name ||
    null;

  const dailyMixes = useMemo(() => {
    const pool = [...ytQuickPicks, ...ytLikedSongs, ...recentTracks, ...likedTracks, ...allChartTracks];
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
          setActiveCollection({
            id: `chart_${c.title}`,
            title: c.title,
            subtitle: `Audra Charts · ${c.tracks.length} songs`,
            type: "CHART",
            artworkUrl: c.tracks[0]?.artworkUrl,
            tracks: c.tracks,
          });
          navigateTo("COLLECTION");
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
          setActiveCollection({
            id: pl.id,
            title: pl.name,
            subtitle: `Playlist · ${pl.tracks.length} songs`,
            type: "PLAYLIST",
            artworkUrl: pl.tracks[0]?.artworkUrl,
            tracks: pl.tracks,
            isEditable: true,
          });
          navigateTo("COLLECTION");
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
  const runSearch = async (q: string) => {
    setSearchQuery(q);
    if (!q.trim()) {
      setSearchResults([]);
      return;
    }
    navigateTo("SEARCH");
    setSearching(true);
    try {
      const res = await window.audra.searchMusic(q.trim());
      setSearchResults(res);
    } finally {
      setSearching(false);
    }
  };

  const openReleaseCollection = async (rel: DesktopReleaseCard) => {
    setActiveCollection({
      id: rel.id,
      title: rel.title,
      subtitle: rel.subtitle,
      type: "ALBUM",
      artworkUrl: rel.artworkUrl,
      tracks: [],
      loading: true,
    });
    navigateTo("COLLECTION");
    const tracks = await window.audra.fetchCollectionTracks(rel.browseId);
    setActiveCollection((cur) =>
      cur && cur.id === rel.id ? { ...cur, tracks, loading: false } : cur
    );
  };

  const openRadioCollection = async (artist: string, seed: DesktopTrack) => {
    const id = `radio_${artist}`;
    setActiveCollection({
      id,
      title: `${artist} Radio`,
      subtitle: `Made for you by Audra · Based on ${artist}`,
      type: "RADIO",
      artworkUrl: seed.artworkUrl,
      tracks: [seed],
      loading: true,
    });
    navigateTo("COLLECTION");
    const radio = seed.youtubeVideoId ? await window.audra.fetchSongRadio(seed.youtubeVideoId) : [];
    const combined = [seed, ...radio.filter((x) => x.id !== seed.id)];
    setActiveCollection((cur) => (cur && cur.id === id ? { ...cur, tracks: combined, loading: false } : cur));
  };

  const openMoodCollection = async (mood: (typeof AUDRA_MOODS)[number]) => {
    const id = `mood_${mood.id}`;
    setActiveCollection({
      id,
      title: mood.label,
      subtitle: "Audra Mood Mix · Curated live",
      type: "MIX",
      accentColor: mood.color,
      tracks: [],
      loading: true,
    });
    navigateTo("COLLECTION");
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
  };

  const addLocalFolder = async () => {
    const folder = await window.audra.pickLocalFolder();
    if (!folder) return;
    const next = localFolders.includes(folder) ? localFolders : [...localFolders, folder];
    setLocalFolders(next);
    const scanned = await window.audra.scanLocalFolders(next);
    setLocalTracks(scanned);
    showToast(`Imported ${scanned.length} local audio files`);
  };

  const handleTransferToDevice = async (deviceId: string) => {
    const snap = buildLocalWireState(true);
    engine.pause();
    await window.audra.transferPlaybackTo(deviceId, snap);
    const peerName = connectState?.devices.find((d) => d.deviceId === deviceId)?.name || "Phone";
    showToast(`Switched playback to ${peerName}`);
  };

  const handlePullToPc = async () => {
    await window.audra.pullPlaybackToPc();
    showToast("Switching playback to this Windows PC...");
  };

  // Spotify-style Table Track Row
  const renderTableRow = (track: DesktopTrack, list: DesktopTrack[], label: string, idx: number) => {
    const active = currentTrack?.id === track.id;
    const liked = likedIdSet.has(track.id);
    return (
      <div
        key={`${track.id}-${idx}`}
        className={`group grid grid-cols-[36px_1.6fr_1fr_92px_72px] items-center gap-3 px-3 py-2 rounded-md transition ${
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

        <button
          onClick={() => void playTrack(track, list, label)}
          className="flex items-center gap-3 min-w-0 text-left cursor-pointer"
        >
          <img
            src={track.artworkUrl || "./audra-logo.jpg"}
            alt=""
            className="w-10 h-10 rounded object-cover shrink-0 bg-[#242424]"
          />
          <div className="min-w-0">
            <div
              className="text-[14px] font-medium truncate"
              style={{ color: active ? accent.hex : "#FFFFFF" }}
            >
              {track.title}
            </div>
            <div className="text-xs text-[#B3B3B3] truncate">{track.artist}</div>
          </div>
        </button>

        <div className="text-xs text-[#A7A7A7] truncate hidden md:block">{track.album}</div>

        <div className="text-[10px] font-bold px-2 py-0.5 rounded bg-white/[0.07] text-zinc-300 text-center truncate">
          {track.codecLabel}
        </div>

        <div className="flex items-center justify-end gap-2">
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
          <button
            onClick={() =>
              customPlaylists.length > 0
                ? setAddToPlaylistTrack(track)
                : (setQueue((q) => (q.some((x) => x.id === track.id) ? q : [...q, track])),
                  showToast(`Added "${track.title}" to queue`))
            }
            className="opacity-0 group-hover:opacity-100 text-[#A7A7A7] hover:text-white transition cursor-pointer"
            title={customPlaylists.length > 0 ? "Add to playlist or queue" : "Add to queue"}
          >
            <Plus className="w-4 h-4" />
          </button>
          <span className="text-xs tabular-nums text-[#A7A7A7] w-9 text-right">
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
        canGoBack={navIdx > 0}
        canGoForward={navIdx < navStack.length - 1}
        connectState={connectState}
        accounts={accounts}
        signingInGoogle={waitingPhoneApproval}
        accentHex={accent.hex}
        onGoBack={goBack}
        onGoForward={goForward}
        onGoHome={() => navigateTo("HOME")}
        onGoExplore={() => navigateTo("EXPLORE")}
        onSearchChange={(q) => {
          setSearchQuery(q);
          if (q.trim() && activeTab !== "SEARCH") navigateTo("SEARCH");
        }}
        onSearchSubmit={(q) => void runSearch(q)}
        onOpenConnect={() => navigateTo("CONNECT")}
        onOpenEq={() => setEqOpen(true)}
        onSignInGoogle={() => void handleOpenSignIn()}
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
          onSelectTab={navigateTo}
          onOpenCollection={(col) => {
            setActiveCollection(col);
            navigateTo("COLLECTION");
          }}
          onOpenRelease={(rel) => void openReleaseCollection(rel)}
          onOpenSpotifyPlaylist={(pl) => void openSpotifyPlaylistCollection(pl)}
          onOpenArtistSearch={(artist) => void runSearch(artist)}
          onCreatePlaylist={createPlaylist}
        />

        {/* Center Pane: Dynamic Main Stage */}
        <main className="flex-1 bg-[#121212] rounded-xl overflow-y-auto min-w-0 relative">
          {/* Dynamic Top Gradient Wash (exact Spotify violet/tinted glow at top of main pane) */}
          <div
            className="absolute inset-x-0 top-0 h-72 pointer-events-none"
            style={{
              background:
                activeTab === "HOME"
                  ? "linear-gradient(180deg, rgba(66, 52, 118, 0.52) 0%, rgba(18, 18, 18, 0) 100%)"
                  : activeTab === "LIKED"
                    ? "linear-gradient(180deg, rgba(80, 56, 160, 0.65) 0%, rgba(18, 18, 18, 0) 100%)"
                    : activeTab === "LOCAL"
                      ? "linear-gradient(180deg, rgba(16, 120, 82, 0.5) 0%, rgba(18, 18, 18, 0) 100%)"
                      : `linear-gradient(180deg, ${accent.glow} 0%, rgba(18, 18, 18, 0) 100%)`,
            }}
          />

          <div className="relative z-10 px-6 py-4 min-h-full">
            {/* ==================== HOME VIEW ==================== */}
            {activeTab === "HOME" && (
              <div className="space-y-7 pb-8">
                {/* Filter Pills (All | Music | Local Hi-Res | Top Charts) */}
                <div className="flex items-center gap-2">
                  {(
                    [
                      { id: "ALL", label: "All" },
                      { id: "MUSIC", label: "Music" },
                      { id: "LOCAL", label: "Local Hi-Res" },
                      { id: "CHARTS", label: "Top Charts" },
                    ] as const
                  ).map((chip) => {
                    const active = homeChip === chip.id;
                    return (
                      <button
                        key={chip.id}
                        onClick={() => {
                          setHomeChip(chip.id);
                          if (chip.id === "LOCAL") navigateTo("LOCAL");
                        }}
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
                          <div className="w-full h-full bg-gradient-to-br from-[#450AF5] via-[#6B3DF5] to-[#C4EFD9] flex items-center justify-center">
                            <Heart className="w-5 h-5 text-white" fill="white" />
                          </div>
                        ) : item.isLocal ? (
                          <div className="w-full h-full bg-gradient-to-br from-emerald-600 to-zinc-900 flex items-center justify-center">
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
                  <div className="text-sm text-[#A7A7A7] py-12 text-center">Loading your Audra mixes & charts...</div>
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
                    {homeChip !== "CHARTS" && ytPersonalMixes.length > 0 && (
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
                        <div className="flex gap-4 overflow-x-auto pb-2 no-scrollbar">
                          {ytPersonalMixes.slice(0, 10).map((mix, idx) => {
                            const pal = MIX_PALETTES[idx % MIX_PALETTES.length];
                            return (
                              <div
                                key={mix.id}
                                onClick={() => void openReleaseCollection(mix)}
                                className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                              >
                                <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                  <img
                                    src={mix.artworkUrl || "./audra-logo.jpg"}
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
                        </div>
                      </section>
                    )}

                    {/* Real Per-User Spotify Playlists Shelf (when signed into Spotify!) */}
                    {homeChip !== "CHARTS" && spotifyPlaylists.length > 0 && (
                      <section className="space-y-3">
                        <div className="flex items-end justify-between">
                          <div>
                            <div className="text-xs font-medium text-[#A7A7A7]">Your Spotify Library</div>
                            <h2 className="text-2xl font-extrabold tracking-tight text-white">
                              {accounts.spotify?.name ? `${accounts.spotify.name}'s Playlists` : "Spotify Playlists"}
                            </h2>
                          </div>
                        </div>
                        <div className="flex gap-4 overflow-x-auto pb-2 no-scrollbar">
                          {spotifyPlaylists.slice(0, 10).map((pl) => (
                            <div
                              key={pl.id}
                              onClick={() => void openSpotifyPlaylistCollection(pl)}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <img
                                  src={pl.artworkUrl || "./audra-logo.jpg"}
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
                        </div>
                      </section>
                    )}

                    {/* Shelf 1: Made For You — Audra Daily Mixes (EXACTLY like Spotify Daily Mix 01..06 with Audra Logo!) */}
                    {homeChip !== "CHARTS" && dailyMixes.length > 0 && (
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

                        <div className="flex gap-4 overflow-x-auto pb-2 no-scrollbar">
                          {dailyMixes.map((mix) => (
                            <div
                              key={mix.id}
                              onClick={() => {
                                setActiveCollection({
                                  id: mix.id,
                                  title: mix.title,
                                  subtitle: mix.subtitle,
                                  type: "MIX",
                                  artworkUrl: mix.tracks[0]?.artworkUrl,
                                  accentColor: mix.palette.bg,
                                  tracks: mix.tracks,
                                });
                                navigateTo("COLLECTION");
                              }}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <img
                                  src={mix.tracks[0]?.artworkUrl || "./audra-logo.jpg"}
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
                        </div>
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

                        <div className="flex gap-4 overflow-x-auto pb-2 no-scrollbar">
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
                                    <img
                                      src={rad.relatedArts[0]}
                                      alt=""
                                      className="w-12 h-12 rounded-full object-cover border-2 border-black/15 -mr-3 opacity-90"
                                    />
                                  )}
                                  <img
                                    src={rad.seed.artworkUrl || "./audra-logo.jpg"}
                                    alt={rad.artist}
                                    className="w-17 h-17 rounded-full object-cover border-2 border-black/20 z-10 shadow-md"
                                  />
                                  {rad.relatedArts[1] && (
                                    <img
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
                        </div>
                      </section>
                    )}

                    {/* Shelf 3: New Releases */}
                    {newReleases.length > 0 && (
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

                        <div className="flex gap-4 overflow-x-auto pb-2 no-scrollbar">
                          {newReleases.slice(0, 8).map((rel) => (
                            <div
                              key={rel.id}
                              onClick={() => void openReleaseCollection(rel)}
                              className="group w-[176px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <img
                                  src={rel.artworkUrl || "./audra-logo.jpg"}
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
                        </div>
                      </section>
                    )}

                    {/* Shelf 4: Recents / Listen Again */}
                    {recentTracks.length > 0 && (
                      <section className="space-y-3">
                        <h2 className="text-2xl font-extrabold tracking-tight text-white">Recents</h2>
                        <div className="flex gap-4 overflow-x-auto pb-2 no-scrollbar">
                          {recentTracks.slice(0, 8).map((t) => (
                            <div
                              key={t.id}
                              onClick={() => void playTrack(t, recentTracks, "Recents")}
                              className="group w-[166px] shrink-0 p-3 rounded-lg bg-[#181818]/75 hover:bg-[#282828] transition cursor-pointer"
                            >
                              <div className="relative w-full aspect-square rounded-md overflow-hidden bg-[#242424] mb-3 shadow-lg">
                                <img
                                  src={t.artworkUrl || "./audra-logo.jpg"}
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
                              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">{t.artist}</div>
                            </div>
                          ))}
                        </div>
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
                        className="relative h-24 rounded-xl p-4 text-left overflow-hidden hover:scale-[1.02] transition cursor-pointer"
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
                  <div className="text-sm text-[#A7A7A7] py-16 text-center">Searching Audra catalog...</div>
                ) : searchResults.length === 0 ? (
                  <div className="space-y-4 pt-4">
                    <h2 className="text-2xl font-extrabold">Browse all</h2>
                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                      {AUDRA_MOODS.map((m) => (
                        <button
                          key={m.id}
                          onClick={() => void openMoodCollection(m)}
                          className="relative h-28 rounded-xl p-4 text-left overflow-hidden hover:scale-[1.02] transition cursor-pointer"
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
                          <img
                            src={searchResults[0].artworkUrl || "./audra-logo.jpg"}
                            alt=""
                            className="w-24 h-24 rounded-lg object-cover shadow-xl"
                          />
                          <div>
                            <div className="text-2xl font-extrabold text-white truncate">
                              {searchResults[0].title}
                            </div>
                            <div className="text-sm text-[#B3B3B3] mt-1 flex items-center gap-2">
                              <span>Song · {searchResults[0].artist}</span>
                              <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-white/10 text-zinc-200">
                                {searchResults[0].codecLabel}
                              </span>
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
                                    className="text-sm font-semibold truncate"
                                    style={{ color: active ? accent.hex : "#FFFFFF" }}
                                  >
                                    {t.title}
                                  </div>
                                  <div className="text-xs text-[#A7A7A7] truncate">{t.artist}</div>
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

            {/* ==================== COLLECTION / PLAYLIST VIEW ==================== */}
            {activeTab === "COLLECTION" && activeCollection && (
              <div className="space-y-6 pb-8">
                <div className="flex items-end gap-5 pt-2">
                  <img
                    src={activeCollection.artworkUrl || "./audra-logo.jpg"}
                    alt=""
                    className="w-44 h-44 rounded-lg object-cover shadow-2xl bg-[#242424] shrink-0"
                  />
                  <div className="min-w-0 space-y-2">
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
                    onClick={() =>
                      activeCollection.tracks[0] &&
                      void playTrack(activeCollection.tracks[0], activeCollection.tracks, activeCollection.title)
                    }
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
                  {activeCollection.isEditable && (
                    <button
                      onClick={() => {
                        const deletingId = activeCollection.id;
                        setCustomPlaylists((prev) => prev.filter((p) => p.id !== deletingId));
                        if (stateRef.current.connectState?.isPaired) {
                          void window.audra.sendPlaylistDelete(deletingId);
                        }
                        setActiveCollection(null);
                        navigateTo("HOME");
                        showToast(`Deleted "${activeCollection.title}"`);
                      }}
                      className="px-3.5 py-2 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                      Delete
                    </button>
                  )}
                </div>

                {/* Table Header */}
                <div className="grid grid-cols-[36px_1.6fr_1fr_92px_72px] gap-3 px-3 pb-2 border-b border-white/10 text-xs font-semibold text-[#A7A7A7]">
                  <span className="text-center">#</span>
                  <span>Title</span>
                  <span className="hidden md:block">Album</span>
                  <span className="text-center">Quality</span>
                  <span className="flex justify-end">
                    <Clock className="w-3.5 h-3.5" />
                  </span>
                </div>

                {activeCollection.loading ? (
                  <div className="text-sm text-[#A7A7A7] py-10 text-center">Loading tracks...</div>
                ) : activeCollection.tracks.length === 0 ? (
                  <div className="text-sm text-[#A7A7A7] py-10 text-center">
                    No tracks yet. Click + on any song to add it here.
                  </div>
                ) : (
                  <div className="space-y-0.5">
                    {activeCollection.tracks.map((t, idx) =>
                      renderTableRow(t, activeCollection.tracks, activeCollection.title, idx)
                    )}
                  </div>
                )}
              </div>
            )}

            {/* ==================== LIKED SONGS VIEW ==================== */}
            {activeTab === "LIKED" && (
              <div className="space-y-6 pb-8">
                <div className="flex items-end gap-5 pt-2">
                  <div className="w-44 h-44 rounded-lg bg-gradient-to-br from-[#450AF5] via-[#6B3DF5] to-[#C4EFD9] shadow-2xl flex items-center justify-center shrink-0">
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
                    onClick={() => likedTracks[0] && void playTrack(likedTracks[0], likedTracks, "Liked Songs")}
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
                        showToast(`Synced ${online.length} liked songs to Android`);
                      }}
                      className="px-4 py-2 rounded-full bg-white/[0.1] hover:bg-white/[0.18] text-xs font-bold cursor-pointer"
                    >
                      Sync Likes to Phone
                    </button>
                  )}
                </div>

                {likedTracks.length === 0 ? (
                  <div className="text-sm text-[#A7A7A7] py-12 text-center">
                    Save tracks you love here — or tap "Sync likes" in Audra Android to import your mobile favorites.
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
                    <div className="w-40 h-40 rounded-lg bg-gradient-to-br from-emerald-600 to-zinc-900 border border-white/10 shadow-2xl flex items-center justify-center shrink-0">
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
                        onClick={() => void window.audra.scanLocalFolders(localFolders).then(setLocalTracks)}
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
                onOpenSignIn={() => void handleOpenSignIn()}
                onSignOut={handleCloudSignOut}
                onTransferToDevice={handleTransferToDevice}
                onPullToPc={handlePullToPc}
                onSetRemoteVolume={(vol) => {
                  if (connectState?.activeDeviceId) {
                    void window.audra.sendRemoteCommand(connectState.activeDeviceId, "SET_VOLUME", { volume: vol });
                  }
                }}
                onSyncFavorites={async () => {
                  pushLocalLibraryToCloud();
                  await window.audra.requestFullLibrarySync();
                  showToast("Synced your Likes, Playlists & History with Audra Cloud!");
                }}
              />
            )}

            {/* ==================== PERSONALIZE & SETTINGS VIEW ==================== */}
            {activeTab === "SETTINGS" && (
              <div className="max-w-3xl mx-auto space-y-6 pb-8 pt-2">
                <div className="flex items-center gap-3.5">
                  <img
                    src="./audra-logo.jpg"
                    alt="Audra"
                    className="w-12 h-12 rounded-xl object-cover ring-1 ring-white/15"
                  />
                  <div>
                    <h1 className="text-2xl font-extrabold">Settings & Personalize</h1>
                    <p className="text-xs text-[#A7A7A7]">Audra Desktop Studio · v1.3.02</p>
                  </div>
                </div>

                {/* Connected Accounts (YouTube Music + Spotify) — Per-User Recommendations & Playlists */}
                <div className="rounded-xl bg-[#181818] p-5 space-y-4 border border-white/[0.06]">
                  <div>
                    <div className="text-sm font-bold">Accounts & Personalized Recommendations</div>
                    <div className="text-xs text-[#A7A7A7] mt-0.5">
                      Sign in with your YouTube Music or Spotify account so your Home mixes, Quick Picks, Liked Songs, and playlists are unique to you. Credentials are encrypted with Windows DPAPI.
                    </div>
                  </div>

                  {/* Audra Cloud Account Row */}
                  <div className="rounded-xl bg-white/[0.04] p-4 flex items-center justify-between gap-4 flex-wrap">
                    <div className="flex items-center gap-3 min-w-0">
                      {accounts.audra ? (
                        <div
                          className="w-11 h-11 rounded-full flex items-center justify-center font-black text-base text-black shadow"
                          style={{ backgroundColor: accounts.audra.avatarColor }}
                        >
                          {accounts.audra.displayName.slice(0, 1).toUpperCase()}
                        </div>
                      ) : (
                        <img
                          src="./audra-logo.jpg"
                          alt="Audra"
                          className="w-11 h-11 rounded-full object-cover ring-1 ring-white/20"
                        />
                      )}
                      <div className="min-w-0">
                        <div className="text-sm font-bold text-white truncate">
                          {accounts.audra ? accounts.audra.displayName : "Audra Account"}
                        </div>
                        <div className="text-xs text-[#A7A7A7] truncate">
                          {accounts.audra
                            ? `${accounts.audra.email} · Cloud sync & live Phone ↔ PC playback active`
                            : "Log in with your email & password to sync Likes, Playlists & live playback across Phone & PC"}
                        </div>
                      </div>
                    </div>
                    <div className="flex items-center gap-2">
                      {accounts.audra ? (
                        <>
                          <button
                            onClick={async () => {
                              pushLocalLibraryToCloud();
                              await window.audra.requestFullLibrarySync();
                              void syncPersonalizedFeeds(accounts);
                              showToast("Synced library & refreshed mixes!");
                            }}
                            className="px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold cursor-pointer"
                          >
                            Sync now
                          </button>
                          <button
                            onClick={() => void handleCloudSignOut()}
                            className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-bold cursor-pointer"
                          >
                            <LogOut className="w-3.5 h-3.5" />
                            Sign out
                          </button>
                        </>
                      ) : (
                        <button
                          onClick={() => void handleOpenSignIn()}
                          className="flex items-center gap-1.5 px-4 py-2 rounded-full bg-white text-black text-xs font-bold hover:scale-105 transition cursor-pointer"
                        >
                          <LogIn className="w-3.5 h-3.5" />
                          Log in
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Spotify Account Row */}
                  <div className="rounded-xl bg-white/[0.04] p-4 space-y-3">
                    <div className="flex items-center justify-between gap-4 flex-wrap">
                      <div className="flex items-center gap-3 min-w-0">
                        {accounts.spotify?.avatarUrl ? (
                          <img
                            src={accounts.spotify.avatarUrl}
                            alt=""
                            className="w-11 h-11 rounded-full object-cover ring-1 ring-white/20"
                          />
                        ) : (
                          <div className="w-11 h-11 rounded-full bg-[#1ED760]/20 border border-[#1ED760]/40 flex items-center justify-center text-[#1ED760] font-black text-sm">
                            SP
                          </div>
                        )}
                        <div className="min-w-0">
                          <div className="text-sm font-bold text-white truncate">
                            {accounts.spotify?.signedIn ? accounts.spotify.name : "Spotify"}
                          </div>
                          <div className="text-xs text-[#A7A7A7] truncate">
                            {accounts.spotify?.signedIn
                              ? `Connected · ${spotifyPlaylists.length} playlists synced`
                              : "Sign in to sync your personal Spotify playlists (Discover Weekly, Daily Mixes)"}
                          </div>
                        </div>
                      </div>
                      <div className="flex items-center gap-2">
                        {accounts.spotify?.signedIn ? (
                          <>
                            <button
                              onClick={() => void syncPersonalizedFeeds(accounts)}
                              className="px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold cursor-pointer"
                            >
                              Refresh
                            </button>
                            <button
                              onClick={() => void handleSignOutSpotify()}
                              className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-bold cursor-pointer"
                            >
                              <LogOut className="w-3.5 h-3.5" />
                              Sign out
                            </button>
                          </>
                        ) : (
                          <button
                            onClick={() => void handleSignInSpotify()}
                            disabled={signingInProvider !== null}
                            className="flex items-center gap-1.5 px-4 py-2 rounded-full text-black text-xs font-bold hover:scale-105 disabled:opacity-50 transition cursor-pointer"
                            style={{ backgroundColor: "#1ED760" }}
                          >
                            <LogIn className="w-3.5 h-3.5" />
                            {signingInProvider === "SPOTIFY" ? "Signing in..." : "Sign in with Spotify"}
                          </button>
                        )}
                      </div>
                    </div>

                    {/* Quick Public Spotify Playlist/Album Import */}
                    <div className="flex items-center gap-2 pt-2 border-t border-white/[0.07]">
                      <Link2 className="w-4 h-4 text-[#A7A7A7] shrink-0" />
                      <input
                        type="text"
                        value={spotifyLinkInput}
                        onChange={(e) => setSpotifyLinkInput(e.target.value)}
                        placeholder="Or paste any public Spotify playlist / album URL to import..."
                        className="flex-1 bg-black/35 border border-white/10 rounded-lg px-3 py-1.5 text-xs text-white placeholder-zinc-500 focus:outline-none focus:border-white/40"
                      />
                      <button
                        onClick={() => void handleImportSpotifyLink()}
                        className="px-3.5 py-1.5 rounded-lg bg-white/[0.12] hover:bg-white/[0.2] text-xs font-bold text-white cursor-pointer"
                      >
                        Import
                      </button>
                    </div>
                  </div>
                </div>

                {/* Accent Color Picker */}
                <div className="rounded-xl bg-[#181818] p-5 space-y-3 border border-white/[0.06]">
                  <div className="text-sm font-bold">Accent Color</div>
                  <div className="flex items-center gap-2.5 flex-wrap">
                    {(Object.keys(DESKTOP_ACCENTS) as DesktopAccentKey[]).map((key) => {
                      const opt = DESKTOP_ACCENTS[key];
                      const active = accentKey === key;
                      return (
                        <button
                          key={key}
                          onClick={() => setAccentKey(key)}
                          className={`flex items-center gap-2 px-3.5 py-2 rounded-full text-xs font-bold transition cursor-pointer ${
                            active ? "bg-white text-black" : "bg-white/[0.07] text-zinc-200 hover:bg-white/[0.12]"
                          }`}
                        >
                          <span className="w-3 h-3 rounded-full" style={{ backgroundColor: opt.hex }} />
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>
                </div>

                {/* Default Visualizer Mode */}
                <div className="rounded-xl bg-[#181818] p-5 space-y-3 border border-white/[0.06]">
                  <div className="text-sm font-bold">Now Playing Studio Visualizer</div>
                  <div className="flex items-center gap-2 flex-wrap">
                    {(["VINYL", "CD", "CASSETTE", "SPECTRUM", "ARTWORK"] as VisualMode[]).map((m) => (
                      <button
                        key={m}
                        onClick={() => setVisualMode(m)}
                        className={`px-3.5 py-2 rounded-full text-xs font-bold transition cursor-pointer ${
                          visualMode === m ? "bg-white text-black" : "bg-white/[0.07] text-zinc-200 hover:bg-white/[0.12]"
                        }`}
                      >
                        {m === "VINYL"
                          ? "Vinyl Turntable"
                          : m === "CD"
                            ? "Clear CD / SACD"
                            : m === "CASSETTE"
                              ? "Retro Cassette"
                              : m === "SPECTRUM"
                                ? "512-pt FFT"
                                : "Artwork"}
                      </button>
                    ))}
                  </div>
                </div>

                {/* Audio Engine & Connect Shortcuts */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <button
                    onClick={() => setEqOpen(true)}
                    className="rounded-xl bg-[#181818] hover:bg-[#232323] p-4 text-left border border-white/[0.06] flex items-center gap-3.5 transition cursor-pointer"
                  >
                    <SlidersHorizontal className="w-5 h-5" style={{ color: accent.hex }} />
                    <div>
                      <div className="text-sm font-bold">10-Band DSP Equalizer</div>
                      <div className="text-xs text-[#A7A7A7]">EQ presets, loudness normalization & limiter</div>
                    </div>
                  </button>
                  <button
                    onClick={() => navigateTo("CONNECT")}
                    className="rounded-xl bg-[#181818] hover:bg-[#232323] p-4 text-left border border-white/[0.06] flex items-center gap-3.5 transition cursor-pointer"
                  >
                    <Smartphone className="w-5 h-5" style={{ color: accent.hex }} />
                    <div>
                      <div className="text-sm font-bold">Audra Connect (Phone ↔ PC)</div>
                      <div className="text-xs text-[#A7A7A7]">
                        {connectState?.devices.length
                          ? `Paired with ${connectState.devices[0].name}`
                          : "Manage pairing QR & device switching"}
                      </div>
                    </div>
                  </button>
                </div>
              </div>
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
            onToggleFavorite={() => currentTrack && toggleFavorite(currentTrack)}
            onPlayTrack={(t, list, lbl) => void playTrack(t, list, lbl)}
            onRemoveFromQueue={(id) => setQueue((q) => q.filter((x) => x.id !== id))}
            onSeek={(sec) => handleSeek(sec)}
            onOpenStudio={() => currentTrack && setStudioOpen(true)}
            onOpenConnectFull={() => navigateTo("CONNECT")}
            onTransferToDevice={(id) => void handleTransferToDevice(id)}
            onPullToPc={() => void handlePullToPc()}
            onSetRemoteVolume={(vol) => {
              if (connectState?.activeDeviceId) {
                void window.audra.sendRemoteCommand(connectState.activeDeviceId, "SET_VOLUME", { volume: vol });
              }
            }}
          />
        )}

        {/* Full-Screen Now Playing Studio */}
        {studioOpen && currentTrack && (
          <NowPlayingStudio
            track={currentTrack}
            isPlaying={isPlaying}
            positionSec={positionSec}
            lyrics={lyrics}
            visualMode={visualMode}
            accentHex={accent.hex}
            onChangeVisualMode={setVisualMode}
            audioEngine={engine}
            remoteDeviceName={isControllingRemote ? connectState?.activeDeviceName || "Android Phone" : null}
            onClose={() => setStudioOpen(false)}
            onOpenConnect={() => {
              setStudioOpen(false);
              navigateTo("CONNECT");
            }}
            onSeek={(sec) => handleSeek(sec)}
          />
        )}

        {/* Add-to-Playlist Quick Modal */}
        {addToPlaylistTrack && (
          <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
            <div className="w-full max-w-sm rounded-2xl bg-[#181818] border border-white/10 p-5 space-y-3">
              <div className="text-sm font-bold truncate">Add "{addToPlaylistTrack.title}"</div>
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

        {/* Toast Pill */}
        {toast && (
          <div className="fixed bottom-24 left-1/2 -translate-x-1/2 z-50 px-4 py-2 rounded-full bg-white text-black text-xs font-bold shadow-2xl">
            {toast}
          </div>
        )}
      </div>

      {/* Spotify-Style Audra Cloud Log In / Sign Up Modal */}
      <SignInModal
        open={signInModalOpen}
        accentHex={accent.hex}
        onClose={() => {
          setSignInModalOpen(false);
          setWaitingPhoneApproval(false);
        }}
        onCloudSignIn={handleCloudSignIn}
        onCloudSignUp={handleCloudSignUp}
      />

      {/* Equalizer Modal */}
      {eqOpen && (
        <EqualizerModal
          eqEnabled={eqEnabled}
          eqBands={eqBands}
          normalizationEnabled={normalizationEnabled}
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
        connectState={connectState}
        isControllingRemote={isControllingRemote}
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
          setRightPanelOpen(true);
          setRightPanelTab("QUEUE");
        }}
        onOpenLyrics={() => {
          if (currentTrack) setStudioOpen(true);
          else {
            setRightPanelOpen(true);
            setRightPanelTab("NOW_PLAYING");
          }
        }}
        onOpenEq={() => setEqOpen(true)}
        onOpenDevices={() => {
          setRightPanelOpen(true);
          setRightPanelTab("DEVICES");
        }}
        onOpenStudio={() => currentTrack && setStudioOpen((v) => !v)}
        onToggleRightPanel={() => setRightPanelOpen((v) => !v)}
        onPullToPc={() => void handlePullToPc()}
        onSwitchToPhone={(deviceId) => void handleTransferToDevice(deviceId)}
      />
    </div>
  );
}
