import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Search, FolderPlus, Play, Heart, Plus, Disc3, Sparkles, RefreshCw } from "lucide-react";
import { AudraDesktopAudioEngine } from "./audio/audioEngine";
import { ConnectPanel } from "./components/ConnectPanel";
import { EqualizerModal } from "./components/EqualizerModal";
import { NowPlayingStudio } from "./components/NowPlayingStudio";
import { PlayerBar } from "./components/PlayerBar";
import { RightDrawer } from "./components/RightDrawer";
import { Sidebar } from "./components/Sidebar";
import { TitleBar } from "./components/TitleBar";
import type {
  AudraConnectSnapshot,
  ChartSection,
  DesktopLyricLine,
  DesktopTrack,
  NavTab,
  RepeatMode,
  VisualMode,
} from "./types";

const STORAGE_LIKED_KEY = "audra_desktop_liked_v1";
const STORAGE_FOLDERS_KEY = "audra_desktop_folders_v1";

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
  const [activeTab, setActiveTab] = useState<NavTab>("HOME");
  const [charts, setCharts] = useState<ChartSection[]>([]);
  const [loadingCharts, setLoadingCharts] = useState(true);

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

  // Playback state
  const [currentTrack, setCurrentTrack] = useState<DesktopTrack | null>(null);
  const [queue, setQueue] = useState<DesktopTrack[]>([]);
  const [backStack, setBackStack] = useState<DesktopTrack[]>([]);
  const [queueLabel, setQueueLabel] = useState("Up Next");
  const [isPlaying, setIsPlaying] = useState(false);
  const [isLoadingStream, setIsLoadingStream] = useState(false);
  const [positionSec, setPositionSec] = useState(0);
  const [durationSec, setDurationSec] = useState(0);
  const [volume, setVolume] = useState(80);
  const [shuffle, setShuffle] = useState(false);
  const [repeatMode, setRepeatMode] = useState<RepeatMode>("OFF");
  const [lyrics, setLyrics] = useState<DesktopLyricLine[]>([]);

  // Studio, Drawer, EQ & Toast
  const [studioOpen, setStudioOpen] = useState(false);
  const [visualMode, setVisualMode] = useState<VisualMode>("VINYL");
  const [drawerMode, setDrawerMode] = useState<"QUEUE" | "LYRICS" | null>(null);
  const [eqOpen, setEqOpen] = useState(false);
  const [eqEnabled, setEqEnabled] = useState(true);
  const [eqBands, setEqBands] = useState<number[]>([1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6]);
  const [normalizationEnabled, setNormalizationEnabled] = useState(true);
  const [toast, setToast] = useState<string | null>(null);

  // Audra Connect state
  const [connectState, setConnectState] = useState<AudraConnectSnapshot | null>(null);
  const isControllingRemote = Boolean(
    connectState?.isPaired &&
      connectState.activeDeviceId &&
      connectState.activeDeviceId !== connectState.myDeviceId
  );

  // Refs for fresh closures inside Electron IPC callbacks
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
  };

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    setTimeout(() => {
      setToast((cur) => (cur === msg ? null : cur));
    }, 3200);
  }, []);

  const buildLocalWireState = useCallback((forceActive = false) => {
    const s = stateRef.current;
    const active = forceActive || !s.isControllingRemote;
    const posMs = active ? Math.max(0, Math.round(engine.audio.currentTime * 1000)) : Math.round(s.positionSec * 1000);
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
  }, [engine]);

  const broadcastState = useCallback(
    (forceRelay = false) => {
      if (stateRef.current.isControllingRemote) return;
      void window.audra.updateLocalConnectState(buildLocalWireState(true), true, forceRelay);
    },
    [buildLocalWireState]
  );

  // Play track locally (or forward to Android phone if phone is currently active!)
  const playTrack = useCallback(
    async (
      track: DesktopTrack,
      upcomingList?: DesktopTrack[],
      label?: string,
      opts?: { startPosSec?: number; autoPlay?: boolean; bypassRemoteForward?: boolean }
    ) => {
      const s = stateRef.current;
      const bypass = opts?.bypassRemoteForward ?? false;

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
        return;
      }

      if (!bypass) {
        void window.audra.setLocalActiveDevice();
      }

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
      setLyrics([]);

      // Fetch synced lyrics quietly in background
      void window.audra.fetchLyrics(track.title, track.artist, track.durationSec || 0).then((lines) => {
        if (stateRef.current.currentTrack?.id === track.id) setLyrics(lines);
      });

      const base = s.proxyBase || (await window.audra.getProxyBaseUrl());
      let resolvedTrack = track;
      let playUrl = "";
      let loudnessDb: number | null = null;

      if (track.source === "LOCAL" && track.localPath) {
        playUrl = `${base}/local?path=${encodeURIComponent(track.localPath)}`;
      } else {
        let vid = track.youtubeVideoId;
        if (!vid) {
          const found = await window.audra.searchMusic(`${track.title} ${track.artist}`);
          vid = found[0]?.youtubeVideoId || null;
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

      // Seed smart radio if queue is empty and track is YouTube Music
      if (nextQueue.length === 0 && resolvedTrack.youtubeVideoId) {
        void window.audra.fetchSongRadio(resolvedTrack.youtubeVideoId).then((radio) => {
          if (radio.length > 0 && stateRef.current.currentTrack?.id === resolvedTrack.id) {
            setQueue(radio);
            setQueueLabel(`${resolvedTrack.title} Radio`);
          }
        });
      }

      // Update Windows System Media Transport Controls (SMTC)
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

      setTimeout(() => broadcastState(false), 350);
    },
    [engine, broadcastState, showToast]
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
          broadcastState(false);
        });
      } else {
        engine.pause();
        setIsPlaying(false);
        broadcastState(false);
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
    },
    [engine]
  );

  // Initial load: proxy URL, charts, local folders, Connect state
  useEffect(() => {
    void window.audra.getProxyBaseUrl().then(setProxyBase);
    void window.audra.getConnectState().then(setConnectState);
    void window.audra
      .fetchTopCharts()
      .then(setCharts)
      .finally(() => setLoadingCharts(false));

    if (localFolders.length > 0) {
      void window.audra.scanLocalFolders(localFolders).then(setLocalTracks);
    }
  }, []);

  // Persist liked songs & folders
  useEffect(() => {
    localStorage.setItem(STORAGE_LIKED_KEY, JSON.stringify(likedTracks));
  }, [likedTracks]);

  useEffect(() => {
    localStorage.setItem(STORAGE_FOLDERS_KEY, JSON.stringify(localFolders));
  }, [localFolders]);

  // Audio element events
  useEffect(() => {
    const a = engine.audio;
    const onTime = () => {
      if (stateRef.current.isControllingRemote) return;
      setPositionSec(a.currentTime || 0);
      if (Number.isFinite(a.duration) && a.duration > 0) {
        setDurationSec(a.duration);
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

  // Periodic local state sync to paired phone (every 5s while playing) + smooth remote ticker
  useEffect(() => {
    const id = setInterval(() => {
      const s = stateRef.current;
      if (s.isControllingRemote) {
        if (s.isPlaying && s.currentTrack) {
          setPositionSec((p) => Math.min(p + 1, s.durationSec || s.currentTrack?.durationSec || 86400));
        }
      } else if (s.isPlaying && s.currentTrack && s.connectState?.isPaired) {
        void window.audra.updateLocalConnectState(buildLocalWireState(true), true, false);
      }
    }, 1000);
    return () => clearInterval(id);
  }, [buildLocalWireState]);

  // Subscribe to Audra Connect IPC events & Windows hardware media keys
  useEffect(() => {
    const unsubs = [
      window.audra.onConnectState((snap) => setConnectState(snap)),
      window.audra.onRemoteStateUpdate((ev) => {
        if (!engine.audio.paused) engine.pause();
        const remoteTrack = fromWireTrack(ev.track);
        const elapsedSec = ev.isPlaying ? Math.max(0, Math.min(15, (Date.now() - (ev.sentAtMs || Date.now())) / 1000)) : 0;
        const pos = Math.max(0, Math.floor((ev.positionMs || 0) / 1000 + elapsedSec));
        if (remoteTrack) {
          const changed = stateRef.current.currentTrack?.id !== remoteTrack.id;
          setCurrentTrack(remoteTrack);
          setDurationSec(remoteTrack.durationSec || 0);
          if (changed) {
            void window.audra.fetchLyrics(remoteTrack.title, remoteTrack.artist, remoteTrack.durationSec).then(setLyrics);
          }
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
        const elapsedSec = ev.isPlaying ? Math.max(0, Math.min(12, (Date.now() - (ev.sentAtMs || Date.now())) / 1000)) : 0;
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
            if (t) {
              setQueue((prev) => (prev.some((x) => x.id === t.id) ? prev : [...prev, t]));
            }
            break;
          }
        }
      }),
      window.audra.onFavoritesSynced((tracks) => {
        const imported = tracks.map(fromWireTrack).filter(Boolean) as DesktopTrack[];
        if (imported.length === 0) return;
        setLikedTracks((prev) => {
          const map = new Map(prev.map((t) => [t.id, t]));
          imported.forEach((t) => map.set(t.id, t));
          return Array.from(map.values());
        });
        showToast(`Synced ${imported.length} liked songs from phone`);
      }),
      window.audra.onMediaKey((key) => {
        if (key === "MediaPlayPause") togglePlayPause();
        else if (key === "MediaNextTrack") skipNext();
        else if (key === "MediaPreviousTrack") skipPrev();
      }),
    ];
    return () => unsubs.forEach((u) => u());
  }, [engine, buildLocalWireState, playTrack, togglePlayPause, skipNext, skipPrev, handleSeek, broadcastState, showToast]);

  // Global keyboard shortcuts (Space, Ctrl+K)
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement)?.tagName;
      if (e.ctrlKey && e.key.toLowerCase() === "k") {
        e.preventDefault();
        setActiveTab("SEARCH");
        return;
      }
      if (tag === "INPUT" || tag === "TEXTAREA") return;
      if (e.code === "Space") {
        e.preventDefault();
        togglePlayPause();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [togglePlayPause]);

  // Search handler
  const runSearch = async (q: string) => {
    setSearchQuery(q);
    if (!q.trim()) {
      setSearchResults([]);
      return;
    }
    setSearching(true);
    try {
      const res = await window.audra.searchMusic(q.trim());
      setSearchResults(res);
    } finally {
      setSearching(false);
    }
  };

  const likedIdSet = useMemo(() => new Set(likedTracks.map((t) => t.id)), [likedTracks]);

  const toggleFavorite = (track: DesktopTrack) => {
    setLikedTracks((prev) =>
      prev.some((t) => t.id === track.id) ? prev.filter((t) => t.id !== track.id) : [track, ...prev]
    );
  };

  const addLocalFolder = async () => {
    const folder = await window.audra.pickLocalFolder();
    if (!folder) return;
    const next = localFolders.includes(folder) ? localFolders : [...localFolders, folder];
    setLocalFolders(next);
    const scanned = await window.audra.scanLocalFolders(next);
    setLocalTracks(scanned);
    showToast(`Scanned ${scanned.length} local audio files`);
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

  const renderTrackRow = (track: DesktopTrack, list: DesktopTrack[], label: string, idx: number) => {
    const active = currentTrack?.id === track.id;
    const liked = likedIdSet.has(track.id);
    return (
      <div
        key={`${track.id}-${idx}`}
        className={`group flex items-center gap-3 px-3 py-2 rounded-xl transition ${
          active ? "bg-emerald-500/14 border border-emerald-500/25" : "hover:bg-white/[0.05] border border-transparent"
        }`}
      >
        <button
          onClick={() => void playTrack(track, list, label)}
          className="relative w-11 h-11 rounded-lg overflow-hidden bg-zinc-800 shrink-0 cursor-pointer"
        >
          {track.artworkUrl ? (
            <img src={track.artworkUrl} alt="" className="w-full h-full object-cover" />
          ) : (
            <div className="w-full h-full bg-gradient-to-br from-emerald-500/25 to-zinc-900 flex items-center justify-center text-xs font-bold text-zinc-200">
              <Disc3 className="w-4 h-4 text-emerald-400" />
            </div>
          )}
          <div className="absolute inset-0 bg-black/50 opacity-0 group-hover:opacity-100 flex items-center justify-center transition">
            <Play className="w-4 h-4 text-white" fill="currentColor" />
          </div>
        </button>

        <button
          onClick={() => void playTrack(track, list, label)}
          className="min-w-0 flex-1 text-left cursor-pointer"
        >
          <div className={`text-[13.5px] font-semibold truncate ${active ? "text-emerald-300" : "text-white"}`}>
            {track.title}
          </div>
          <div className="text-xs text-zinc-400 truncate">{track.artist}</div>
        </button>

        <span className="hidden md:inline-block text-[10px] font-semibold px-2 py-0.5 rounded bg-white/[0.06] text-zinc-300">
          {track.codecLabel}
        </span>

        <span className="text-xs tabular-nums text-zinc-500 w-10 text-right">{formatDuration(track.durationSec)}</span>

        <button
          onClick={() => toggleFavorite(track)}
          className={`p-1.5 rounded-lg transition cursor-pointer ${
            liked ? "text-rose-400" : "text-zinc-500 opacity-0 group-hover:opacity-100 hover:text-white"
          }`}
          title="Like"
        >
          <Heart className="w-4 h-4" fill={liked ? "currentColor" : "none"} />
        </button>

        <button
          onClick={() => {
            setQueue((prev) => (prev.some((x) => x.id === track.id) ? prev : [...prev, track]));
            showToast(`Added "${track.title}" to Up Next`);
          }}
          className="p-1.5 rounded-lg text-zinc-500 opacity-0 group-hover:opacity-100 hover:text-white transition cursor-pointer"
          title="Add to queue"
        >
          <Plus className="w-4 h-4" />
        </button>
      </div>
    );
  };

  return (
    <div className="h-screen w-screen flex flex-col bg-[#050507] text-white overflow-hidden">
      <TitleBar connectState={connectState} onOpenConnect={() => setActiveTab("CONNECT")} />

      <div className="flex-1 flex min-h-0 relative">
        <Sidebar
          activeTab={activeTab}
          onSelectTab={(tab) => {
            setStudioOpen(false);
            setActiveTab(tab);
          }}
          likedCount={likedTracks.length}
          localCount={localTracks.length}
          connectState={connectState}
          onOpenEq={() => setEqOpen(true)}
          onOpenStudio={() => setStudioOpen(true)}
          hasActiveTrack={Boolean(currentTrack)}
        />

        {/* Main Content Area */}
        <main className="flex-1 overflow-y-auto px-7 py-6 min-w-0">
          {activeTab === "HOME" && (
            <div className="max-w-5xl mx-auto space-y-8 pb-8">
              <div className="rounded-3xl bg-gradient-to-br from-emerald-500/18 via-[#0E1117] to-[#0A0B0F] border border-white/[0.08] p-6 flex items-center justify-between gap-6">
                <div>
                  <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-emerald-500/20 text-emerald-300 text-[11px] font-semibold mb-2">
                    <Sparkles className="w-3 h-3" />
                    Audra Windows Studio · Audra Connect Ready
                  </div>
                  <h1 className="text-2xl font-bold tracking-tight">Listen on PC, hand off to Phone anytime.</h1>
                  <p className="text-sm text-zinc-400 mt-1 max-w-xl">
                    Stream YouTube Music, play lossless local FLAC & WAV files with 10-band DSP EQ, and seamlessly switch playback between your Windows PC and Android phone.
                  </p>
                </div>
                <button
                  onClick={() => setActiveTab("CONNECT")}
                  className="shrink-0 px-4 py-2.5 rounded-xl bg-emerald-400 text-black text-xs font-bold hover:bg-emerald-300 transition cursor-pointer"
                >
                  {connectState?.devices.length ? "Switch Device" : "Pair Phone"}
                </button>
              </div>

              {loadingCharts ? (
                <div className="text-sm text-zinc-400 py-10 text-center">Loading live Top Charts...</div>
              ) : (
                charts.map((sec) => (
                  <section key={sec.title} className="space-y-3">
                    <div className="flex items-center justify-between">
                      <h2 className="text-lg font-bold tracking-tight text-white">{sec.title}</h2>
                      <button
                        onClick={() => sec.tracks[0] && void playTrack(sec.tracks[0], sec.tracks, sec.title)}
                        className="text-xs font-semibold text-emerald-400 hover:text-emerald-300 cursor-pointer"
                      >
                        Play all
                      </button>
                    </div>
                    <div className="space-y-1">
                      {sec.tracks.slice(0, 15).map((t, idx) => renderTrackRow(t, sec.tracks, sec.title, idx))}
                    </div>
                  </section>
                ))
              )}
            </div>
          )}

          {activeTab === "SEARCH" && (
            <div className="max-w-4xl mx-auto space-y-5 pb-8">
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  void runSearch(searchQuery);
                }}
                className="flex items-center gap-2.5 bg-white/[0.06] border border-white/10 rounded-2xl px-4 py-2.5 focus-within:border-emerald-400 transition"
              >
                <Search className="w-4 h-4 text-zinc-400" />
                <input
                  autoFocus
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Search any song, artist, or YouTube video (Press Enter)..."
                  className="flex-1 bg-transparent text-sm text-white placeholder-zinc-500 focus:outline-none"
                />
                <button
                  type="submit"
                  className="px-4 py-1.5 rounded-xl bg-white text-black text-xs font-bold hover:bg-zinc-200 transition cursor-pointer"
                >
                  Search
                </button>
              </form>

              {searching ? (
                <div className="text-sm text-zinc-400 py-10 text-center">Searching YouTube Music...</div>
              ) : searchResults.length === 0 ? (
                <div className="text-sm text-zinc-500 py-12 text-center">
                  Type a track or artist name and press Enter to stream instantly (or send straight to your phone via Audra Connect).
                </div>
              ) : (
                <div className="space-y-1">
                  {searchResults.map((t, idx) => renderTrackRow(t, searchResults, `Search: ${searchQuery}`, idx))}
                </div>
              )}
            </div>
          )}

          {activeTab === "LOCAL" && (
            <div className="max-w-4xl mx-auto space-y-5 pb-8">
              <div className="flex items-center justify-between gap-4">
                <div>
                  <h1 className="text-2xl font-bold tracking-tight">Local Hi-Res Library</h1>
                  <p className="text-xs text-zinc-400 mt-1">
                    FLAC, WAV, MP3, M4A, OPUS, and OGG played directly with real-time 512-pt FFT & 10-band EQ.
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  {localFolders.length > 0 && (
                    <button
                      onClick={() => void window.audra.scanLocalFolders(localFolders).then(setLocalTracks)}
                      className="flex items-center gap-1.5 px-3 py-2 rounded-xl bg-white/[0.07] hover:bg-white/[0.12] text-xs font-semibold cursor-pointer"
                    >
                      <RefreshCw className="w-3.5 h-3.5" />
                      Rescan
                    </button>
                  )}
                  <button
                    onClick={() => void addLocalFolder()}
                    className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-emerald-400 text-black text-xs font-bold hover:bg-emerald-300 transition cursor-pointer"
                  >
                    <FolderPlus className="w-4 h-4" />
                    Add Music Folder
                  </button>
                </div>
              </div>

              {localTracks.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-white/15 bg-white/[0.02] p-12 text-center space-y-2">
                  <div className="text-sm font-semibold text-zinc-200">No local music folders added yet</div>
                  <div className="text-xs text-zinc-500">Click "Add Music Folder" to import your Windows FLAC or MP3 collection.</div>
                </div>
              ) : (
                <div className="space-y-1">
                  {localTracks.map((t, idx) => renderTrackRow(t, localTracks, "Local Hi-Res Library", idx))}
                </div>
              )}
            </div>
          )}

          {activeTab === "LIKED" && (
            <div className="max-w-4xl mx-auto space-y-4 pb-8">
              <div className="flex items-center justify-between">
                <h1 className="text-2xl font-bold tracking-tight">Liked Songs</h1>
                {likedTracks.length > 0 && connectState?.isPaired && (
                  <button
                    onClick={() => {
                      const onlineFavs = likedTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
                      void window.audra.syncFavorites(onlineFavs);
                      showToast(`Synced ${onlineFavs.length} liked songs to Phone`);
                    }}
                    className="px-3.5 py-1.5 rounded-xl bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-emerald-300 cursor-pointer"
                  >
                    Sync Likes to Phone
                  </button>
                )}
              </div>
              {likedTracks.length === 0 ? (
                <div className="text-sm text-zinc-500 py-12 text-center">
                  Tap the heart icon on any song — or click "Sync likes" on your phone to mirror your Android favorites here.
                </div>
              ) : (
                <div className="space-y-1">
                  {likedTracks.map((t, idx) => renderTrackRow(t, likedTracks, "Liked Songs", idx))}
                </div>
              )}
            </div>
          )}

          {activeTab === "CONNECT" && (
            <ConnectPanel
              connectState={connectState}
              isControllingRemote={isControllingRemote}
              onPairCode={async (code) => {
                const snap = await window.audra.pairConnect(code);
                setConnectState(snap);
                showToast(`Paired with Audra Connect (${snap.formattedPairCode})`);
              }}
              onRegenerateCode={async () => {
                const snap = await window.audra.regenerateConnectCode();
                setConnectState(snap);
                showToast(`New Connect code: ${snap.formattedPairCode}`);
              }}
              onUnpair={async () => {
                const snap = await window.audra.unpairConnect();
                setConnectState(snap);
                showToast("Unpaired from Audra Connect");
              }}
              onTransferToDevice={handleTransferToDevice}
              onPullToPc={handlePullToPc}
              onSetRemoteVolume={(vol) => {
                if (connectState?.activeDeviceId) {
                  void window.audra.sendRemoteCommand(connectState.activeDeviceId, "SET_VOLUME", { volume: vol });
                }
              }}
              onSyncFavorites={async () => {
                const onlineFavs = likedTracks.filter((t) => t.youtubeVideoId).map(toWireTrack);
                if (onlineFavs.length === 0) {
                  showToast("Like some songs first to sync them");
                  return;
                }
                await window.audra.syncFavorites(onlineFavs);
                showToast(`Synced ${onlineFavs.length} liked songs to Phone`);
              }}
            />
          )}
        </main>

        {/* Right Slide Drawer (Queue & Synced Lyrics) */}
        {drawerMode && (
          <RightDrawer
            mode={drawerMode}
            onSwitchMode={setDrawerMode}
            onClose={() => setDrawerMode(null)}
            currentTrack={currentTrack}
            queue={queue}
            queueLabel={queueLabel}
            lyrics={lyrics}
            positionSec={positionSec}
            onPlayFromQueue={(t) => void playTrack(t, queue, queueLabel)}
            onRemoveFromQueue={(id) => setQueue((q) => q.filter((x) => x.id !== id))}
            onSeek={(sec) => handleSeek(sec)}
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
            onChangeVisualMode={setVisualMode}
            audioEngine={engine}
            remoteDeviceName={isControllingRemote ? connectState?.activeDeviceName || "Android Phone" : null}
            onClose={() => setStudioOpen(false)}
            onOpenConnect={() => {
              setStudioOpen(false);
              setActiveTab("CONNECT");
            }}
            onSeek={(sec) => handleSeek(sec)}
          />
        )}

        {/* Toast Notification */}
        {toast && (
          <div className="fixed top-14 left-1/2 -translate-x-1/2 z-50 px-4 py-2 rounded-full bg-[#151922] border border-emerald-500/35 text-xs font-semibold text-white shadow-2xl">
            {toast}
          </div>
        )}
      </div>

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
        connectState={connectState}
        isControllingRemote={isControllingRemote}
        onTogglePlay={() => togglePlayPause()}
        onPrev={() => skipPrev()}
        onNext={() => skipNext()}
        onSeek={(sec) => handleSeek(sec)}
        onVolumeChange={handleVolumeChange}
        onToggleShuffle={() => setShuffle((v) => !v)}
        onCycleRepeat={() =>
          setRepeatMode((m) => (m === "OFF" ? "ALL" : m === "ALL" ? "ONE" : "OFF"))
        }
        onToggleFavorite={() => currentTrack && toggleFavorite(currentTrack)}
        onOpenQueue={() => setDrawerMode((m) => (m === "QUEUE" ? null : "QUEUE"))}
        onOpenLyrics={() => setDrawerMode((m) => (m === "LYRICS" ? null : "LYRICS"))}
        onOpenEq={() => setEqOpen(true)}
        onOpenConnect={() => {
          setStudioOpen(false);
          setActiveTab("CONNECT");
        }}
        onOpenStudio={() => currentTrack && setStudioOpen((v) => !v)}
        onPullToPc={() => void handlePullToPc()}
      />
    </div>
  );
}
