import React, { useEffect, useMemo, useState } from "react";
import {
  User,
  Download,
  PlayCircle,
  Video,
  Palette,
  Gauge,
  FileMusic,
  HardDrive,
  Database,
  Sliders,
  Activity,
  Globe,
  Info,
  LogIn,
  LogOut,
  Link2,
  Pencil,
  SlidersHorizontal,
  Smartphone,
  RefreshCw,
  FolderPlus,
  FolderOpen,
  Trash2,
  X,
  Check,
  Search,
  FileDown,
  FileUp,
  RotateCcw,
  Moon,
  Headphones,
  Sparkles,
} from "lucide-react";
import {
  DESKTOP_ACCENTS,
  type ArtworkCornerStyle,
  type AudraConnectSnapshot,
  type DesktopAccentKey,
  type DesktopAccountsState,
  type DesktopAppFont,
  type DesktopSettings,
  type DesktopThemeMode,
  type DesktopTrack,
  type DesktopUiDensity,
  type DesktopUpdateState,
  type LyricsHighlightStyle,
  type LyricsTextSize,
  type PlayerBgStyle,
  type PlayerParticleEffect,
  type ReplayGainMode,
  type TonearmColorStyle,
  type TonearmStyle,
  type VisualMode,
} from "../types";
import { ArtistLinks, ArtworkImg } from "./UiPrimitives";
import { inferGenresFromTracks, tr } from "../utils/i18n";

type SettingsSectionId =
  | "ACCOUNT"
  | "DOWNLOADS"
  | "PLAYBACK"
  | "CONTENT"
  | "APPEARANCE"
  | "PERFORMANCE"
  | "LOCAL"
  | "STORAGE"
  | "DATA"
  | "MISC"
  | "DIAGNOSTICS"
  | "LANGUAGE"
  | "ABOUT";

interface SettingsPanelProps {
  accounts: DesktopAccountsState;
  connectState: AudraConnectSnapshot | null;
  settings: DesktopSettings;
  accentKey: DesktopAccentKey;
  accentHex: string;
  visualMode: VisualMode;
  normalizationEnabled: boolean;
  sleepTimerRemainingSec: number | null;
  localFolders: string[];
  localTrackCount: number;
  downloadedCount: number;
  cachedSongsInfo: { count: number; totalMb: number };
  likedTracks: DesktopTrack[];
  recentTracks: DesktopTrack[];
  playlistCount: number;
  spotifyPlaylistCount: number;
  signingInSpotify: boolean;
  spotifyLinkInput: string;
  importingSpotify: boolean;
  appVersion: string;
  updateState?: DesktopUpdateState | null;
  onCheckForUpdates?: () => Promise<void>;
  onOpenUpdateModal?: () => void;
  onOpenArtist?: (artistName: string) => void;
  onUpdateSettings: (patch: Partial<DesktopSettings>) => void;
  onChangeAccent: (key: DesktopAccentKey) => void;
  onChangeVisualMode: (mode: VisualMode) => void;
  onToggleNormalization: (enabled: boolean) => void;
  onSetSleepTimerMinutes: (minutes: number | null) => void;
  onOpenEq: () => void;
  onOpenConnect: () => void;
  onOpenSignIn: () => void;
  onOpenEditProfile: () => void;
  onSyncCloudNow: () => Promise<void>;
  onSignOutCloud: () => Promise<void>;
  onSignInSpotify: () => Promise<void>;
  onSignOutSpotify: () => Promise<void>;
  onRefreshSpotify: () => Promise<void>;
  onChangeSpotifyLink: (val: string) => void;
  onImportSpotifyLink: () => Promise<void>;
  onOpenDownloadsFolder: () => Promise<void>;
  onAddLocalFolder: () => Promise<void>;
  onRemoveLocalFolder: (folder: string) => Promise<void>;
  onRescanLocal: () => Promise<void>;
  onClearSongCache: () => Promise<void>;
  onClearImageCache: () => Promise<void>;
  onOpenCacheFolder: () => Promise<void>;
  onExportData: () => Promise<void>;
  onImportData: () => Promise<void>;
  onResetListeningStats: () => void;
  onExportDiagnosticLog: () => Promise<void>;
  onPlayTrack?: (track: DesktopTrack, list: DesktopTrack[], label: string) => void;
  onPlayLosslessRadio?: (channelIndex: number) => Promise<void>;
}

const LANGUAGES = ["English", "Filipino", "Español", "日本語", "한국어"];
const FILE_TEMPLATES = [
  { id: "{artist} - {title}", label: "Music\\Audra" },
  { id: "{albumartist}/{album}/{artist} - {title}", label: "Album folders" },
];
const PLAYLIST_TEMPLATES = [
  { id: "{artist} - {title}", label: "Music\\Audra" },
  { id: "Playlists/{playlist}/{tracknumber} - {artist} - {title}", label: "Playlist folders" },
];

const ToggleRow: React.FC<{
  title: string;
  subtitle?: string;
  checked: boolean;
  accentHex: string;
  onChange: (next: boolean) => void;
}> = ({ title, subtitle, checked, accentHex, onChange }) => (
  <div className="flex items-center justify-between gap-4 py-3 border-b border-white/[0.06] last:border-b-0">
    <div className="min-w-0">
      <div className="text-[13.5px] font-semibold text-white">{title}</div>
      {subtitle && <div className="text-xs text-zinc-400 mt-0.5 leading-relaxed">{subtitle}</div>}
    </div>
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      onClick={() => onChange(!checked)}
      className="w-11 h-6 rounded-full p-0.5 transition shrink-0 cursor-pointer flex items-center"
      style={{ backgroundColor: checked ? accentHex : "var(--audra-chip)" }}
    >
      <span
        className={`w-5 h-5 rounded-full bg-white shadow transition-transform ${
          checked ? "translate-x-5" : "translate-x-0"
        }`}
      />
    </button>
  </div>
);

const SegmentedRow = <T extends string>({
  title,
  subtitle,
  value,
  options,
  accentHex,
  onChange,
}: {
  title: string;
  subtitle?: string;
  value: T;
  options: { id: T; label: string }[];
  accentHex: string;
  onChange: (next: T) => void;
}) => (
  <div className="py-3 border-b border-white/[0.06] last:border-b-0 space-y-2.5">
    <div>
      <div className="text-[13.5px] font-semibold text-white">{title}</div>
      {subtitle && <div className="text-xs text-zinc-400 mt-0.5 leading-relaxed">{subtitle}</div>}
    </div>
    <div className="inline-flex flex-wrap gap-1.5 p-1 rounded-xl bg-black/30 border border-white/[0.06]">
      {options.map((opt) => {
        const active = opt.id === value;
        return (
          <button
            key={opt.id}
            type="button"
            onClick={() => onChange(opt.id)}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-bold transition cursor-pointer ${
              active ? "" : "text-zinc-400 hover:text-white"
            }`}
            style={active ? { backgroundColor: accentHex, color: "#000000" } : undefined}
          >
            {opt.label}
          </button>
        );
      })}
    </div>
  </div>
);

export const SettingsPanel: React.FC<SettingsPanelProps> = ({
  accounts,
  connectState,
  settings,
  accentKey,
  accentHex,
  visualMode,
  normalizationEnabled,
  sleepTimerRemainingSec,
  localFolders,
  localTrackCount,
  downloadedCount,
  cachedSongsInfo,
  likedTracks,
  recentTracks,
  playlistCount,
  spotifyPlaylistCount,
  signingInSpotify,
  spotifyLinkInput,
  importingSpotify,
  appVersion,
  updateState = null,
  onCheckForUpdates,
  onOpenUpdateModal,
  onOpenArtist,
  onUpdateSettings,
  onChangeAccent,
  onChangeVisualMode,
  onToggleNormalization,
  onSetSleepTimerMinutes,
  onOpenEq,
  onOpenConnect,
  onOpenSignIn,
  onOpenEditProfile,
  onSyncCloudNow,
  onSignOutCloud,
  onSignInSpotify,
  onSignOutSpotify,
  onRefreshSpotify,
  onChangeSpotifyLink,
  onImportSpotifyLink,
  onOpenDownloadsFolder,
  onAddLocalFolder,
  onRemoveLocalFolder,
  onRescanLocal,
  onClearSongCache,
  onClearImageCache,
  onOpenCacheFolder,
  onExportData,
  onImportData,
  onResetListeningStats,
  onExportDiagnosticLog,
  onPlayTrack,
  onPlayLosslessRadio,
}) => {
  const [activeSection, setActiveSection] = useState<SettingsSectionId>("ACCOUNT");
  const [filterQuery, setFilterQuery] = useState("");
  const [confirmResetStats, setConfirmResetStats] = useState(false);
  const [audioOutputs, setAudioOutputs] = useState<Array<{ deviceId: string; label: string }>>([]);
  const [subsonicTesting, setSubsonicTesting] = useState(false);
  const [subsonicStatus, setSubsonicStatus] = useState<{ ok: boolean; text: string } | null>(null);
  const [jfPassInput, setJfPassInput] = useState("");
  const [jfBusy, setJfBusy] = useState(false);
  const [jfStatus, setJfStatus] = useState<{ ok: boolean; text: string } | null>(null);
  const [tidalBusy, setTidalBusy] = useState(false);
  const [tidalStatus, setTidalStatus] = useState<{ ok: boolean; text: string } | null>(null);
  const [pcServerInfo, setPcServerInfo] = useState<{
    running: boolean;
    url: string;
    pin: string;
    totalTracks: number;
    losslessTracks: number;
  } | null>(null);

  useEffect(() => {
    void window.audra.getPcLosslessServerStatus?.().then((st) => {
      if (st) setPcServerInfo(st);
    });
  }, [settings.pcLanServerEnabled, localTrackCount]);

  useEffect(() => {
    const loadOutputs = async () => {
      try {
        if (!navigator.mediaDevices?.enumerateDevices) return;
        const list = await navigator.mediaDevices.enumerateDevices();
        const outs = list
          .filter((d) => d.kind === "audiooutput")
          .map((d, i) => ({
            deviceId: d.deviceId || "default",
            label: d.label || (d.deviceId === "default" ? "System Default Output" : `Audio Output ${i + 1}`),
          }));
        setAudioOutputs(outs);
      } catch {
        // ignore
      }
    };
    void loadOutputs();
    navigator.mediaDevices?.addEventListener?.("devicechange", loadOutputs);
    return () => navigator.mediaDevices?.removeEventListener?.("devicechange", loadOutputs);
  }, []);

  const lang = settings.appLanguage || "English";

  const sections = useMemo(
    () => [
      { id: "ACCOUNT" as const, label: tr(lang, "account"), icon: <User className="w-4 h-4" />, keywords: "profile edit avatar photo name google spotify sync streaming quality" },
      { id: "DOWNLOADS" as const, label: tr(lang, "downloads"), icon: <Download className="w-4 h-4" />, keywords: "download quality folder template playlist liked offline music audra" },
      { id: "PLAYBACK" as const, label: tr(lang, "playback"), icon: <PlayCircle className="w-4 h-4" />, keywords: "output device dac gapless replaygain shuffle crossfade fade automix silence sleep timer spatial eq normalization" },
      { id: "CONTENT" as const, label: tr(lang, "content"), icon: <Video className="w-4 h-4" />, keywords: "video music only square thumbnails home" },
      { id: "APPEARANCE" as const, label: tr(lang, "appearance"), icon: <Palette className="w-4 h-4" />, keywords: "theme accent dynamic custom color picker amoled dark light background gradient blurred art reactive spotlight solid visualizer vinyl tonearm particles artwork shape font density lyrics size highlight blur romanize duration animation covers mesh blend" },
      { id: "PERFORMANCE" as const, label: tr(lang, "performance"), icon: <Gauge className="w-4 h-4" />, keywords: "high performance refresh animation blur fps" },
      { id: "LOCAL" as const, label: tr(lang, "localMusic"), icon: <FileMusic className="w-4 h-4" />, keywords: "local folder scan flac wav mp3 short audio nomedia filter" },
      { id: "STORAGE" as const, label: tr(lang, "storage"), icon: <HardDrive className="w-4 h-4" />, keywords: "cache limit clear image song storage mb folder" },
      { id: "DATA" as const, label: tr(lang, "yourData"), icon: <Database className="w-4 h-4" />, keywords: "recap replay stats export import json backup reset genres" },
      { id: "MISC" as const, label: tr(lang, "misc"), icon: <Sliders className="w-4 h-4" />, keywords: "swipe queue history repeat stats nerds codec hide song status" },
      { id: "DIAGNOSTICS" as const, label: tr(lang, "diagnostics"), icon: <Activity className="w-4 h-4" />, keywords: "log export debug report" },
      { id: "LANGUAGE" as const, label: tr(lang, "language"), icon: <Globe className="w-4 h-4" />, keywords: "language english filipino spanish japanese korean" },
      { id: "ABOUT" as const, label: tr(lang, "about"), icon: <Info className="w-4 h-4" />, keywords: "about version audra developer credits build" },
    ],
    [lang]
  );

  const q = filterQuery.trim().toLowerCase();
  const visibleSections = q
    ? sections.filter((s) => s.label.toLowerCase().includes(q) || s.keywords.includes(q))
    : sections;

  const currentSection =
    visibleSections.length === 0
      ? null
      : visibleSections.some((s) => s.id === activeSection)
        ? activeSection
        : visibleSections[0].id;

  // Computed Audra Recap stats (100% real from listening history + liked songs)
  const recapData = useMemo(() => {
    const pool = recentTracks.length > 0 ? recentTracks : likedTracks;
    const artistCounts = new Map<string, number>();
    for (const t of pool) {
      const a = t.artist || "Unknown Artist";
      artistCounts.set(a, (artistCounts.get(a) || 0) + 1);
    }
    const topArtists = Array.from(artistCounts.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5);
    const genres = settings.workOutGenres ? inferGenresFromTracks(pool) : [];
    return { topTracks: pool.slice(0, 5), topArtists, genres, totalPool: pool.length };
  }, [recentTracks, likedTracks, settings.workOutGenres]);

  const rowMatch = (text: string) => !q || text.toLowerCase().includes(q);

  return (
    <div className="max-w-5xl mx-auto pb-8 pt-2 space-y-5">
      {/* Header */}
      <div className="flex items-center justify-between gap-4 flex-wrap">
        <div className="flex items-center gap-3.5">
          <img
            src="./audra-logo.jpg"
            alt="Audra"
            className="w-11 h-11 rounded-xl object-cover ring-1 ring-white/15"
          />
          <div>
            <h1 className="text-2xl font-extrabold text-white tracking-tight">{tr(lang, "settings")}</h1>
            <p className="text-xs text-zinc-400">Audra Desktop Studio · v{appVersion}</p>
          </div>
        </div>

        <div className="relative w-72 max-w-full">
          <Search className="w-3.5 h-3.5 text-zinc-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={filterQuery}
            onChange={(e) => setFilterQuery(e.target.value)}
            placeholder={tr(lang, "searchSettings")}
            className="w-full bg-white/[0.06] border border-white/10 rounded-full pl-8 pr-8 py-1.5 text-xs text-white placeholder-zinc-400 focus:outline-none focus:border-white/35"
          />
          {filterQuery && (
            <button
              onClick={() => setFilterQuery("")}
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-zinc-400 hover:text-white cursor-pointer"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>
      </div>

      {/* Empty Search State (Matches Android SettingsScreen 1:1!) */}
      {visibleSections.length === 0 ? (
        <div className="rounded-2xl bg-[#181818] border border-white/[0.06] py-14 px-6 flex flex-col items-center justify-center text-center gap-3">
          <div className="text-sm font-bold text-white">
            No settings matching &ldquo;{filterQuery.trim()}&rdquo;
          </div>
          <button
            onClick={() => setFilterQuery("")}
            className="px-4 py-1.5 rounded-full text-xs font-bold text-black cursor-pointer"
            style={{ backgroundColor: accentHex }}
          >
            {tr(lang, "clearSearch")}
          </button>
        </div>
      ) : (
        /* 2-Column Responsive Settings Layout with Sticky Category Rail */
        <div className="grid grid-cols-1 md:grid-cols-[224px_minmax(0,1fr)] gap-5 items-start">
          <nav className="rounded-2xl bg-[#181818] border border-white/[0.06] p-2 space-y-0.5 md:sticky md:top-2">
            {visibleSections.map((sec) => {
              const active = currentSection === sec.id;
              return (
                <button
                  key={sec.id}
                  onClick={() => setActiveSection(sec.id)}
                  className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-[13px] font-semibold transition cursor-pointer text-left ${
                    active ? "text-black" : "text-zinc-300 hover:bg-white/[0.06] hover:text-white"
                  }`}
                  style={active ? { backgroundColor: accentHex } : undefined}
                >
                  {sec.icon}
                  <span className="truncate">{sec.label}</span>
                </button>
              );
            })}
          </nav>

          {/* Right Content Pane */}
          <div className="rounded-2xl bg-[#181818] border border-white/[0.06] p-5 space-y-5 min-w-0">
            {/* 1. ACCOUNT & EDIT PROFILE */}
            {currentSection === "ACCOUNT" && (
              <div className="space-y-5">
                <div>
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "account")}</h2>
                  <p className="text-xs text-zinc-400">
                    Sign in with Google to sync profile, likes, playlists, and automatic Phone ↔ PC playback.
                  </p>
                </div>

                {/* Google Profile Card */}
                <div className="rounded-xl bg-black/25 border border-white/[0.07] p-4 space-y-3.5">
                  <div className="flex items-center justify-between gap-3 flex-wrap">
                    <div className="flex items-center gap-3 min-w-0">
                      {accounts.audra ? (
                        <div
                          className="w-12 h-12 rounded-full overflow-hidden flex items-center justify-center font-black text-base text-black shrink-0 ring-1 ring-white/15"
                          style={{ backgroundColor: accounts.audra.avatarColor || accentHex }}
                        >
                          {accounts.audra.avatarUrl ? (
                            <ArtworkImg
                              src={accounts.audra.avatarUrl}
                              alt={accounts.audra.displayName}
                              className="w-full h-full object-cover"
                            />
                          ) : (
                            accounts.audra.displayName.slice(0, 1).toUpperCase()
                          )}
                        </div>
                      ) : (
                        <div className="w-12 h-12 rounded-full bg-white/[0.08] flex items-center justify-center shrink-0">
                          <User className="w-5 h-5 text-zinc-400" />
                        </div>
                      )}
                      <div className="min-w-0">
                        <div className="text-sm font-bold text-white truncate">
                          {accounts.audra ? accounts.audra.displayName : "Not signed in"}
                        </div>
                        <div className="text-xs text-zinc-400 truncate">
                          {accounts.audra
                            ? accounts.audra.email
                            : "Sign in with Google to sync across your phone and PC"}
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center gap-2 flex-wrap">
                      {accounts.audra ? (
                        <>
                          <button
                            onClick={onOpenEditProfile}
                            className="px-3.5 py-1.5 rounded-full text-xs font-bold flex items-center gap-1.5 text-black transition hover:opacity-90 cursor-pointer"
                            style={{ backgroundColor: accentHex }}
                          >
                            <Pencil className="w-3.5 h-3.5" />
                            {tr(lang, "editProfile")}
                          </button>
                          <button
                            onClick={() => void onSyncCloudNow()}
                            className="px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-semibold text-white flex items-center gap-1.5 cursor-pointer"
                          >
                            <RefreshCw className="w-3.5 h-3.5" />
                            Sync
                          </button>
                          <button
                            onClick={() => void onSignOutCloud()}
                            className="px-3 py-1.5 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-semibold flex items-center gap-1.5 cursor-pointer"
                          >
                            <LogOut className="w-3.5 h-3.5" />
                            {tr(lang, "signOut")}
                          </button>
                        </>
                      ) : (
                        <button
                          onClick={onOpenSignIn}
                          className="px-4 py-2 rounded-full text-xs font-bold text-black flex items-center gap-1.5 cursor-pointer"
                          style={{ backgroundColor: accentHex }}
                        >
                          <LogIn className="w-3.5 h-3.5" />
                          {tr(lang, "signInGoogle")}
                        </button>
                      )}
                    </div>
                  </div>
                </div>

                {/* Streaming Quality & Lossless Sources */}
                <SegmentedRow
                  title="Streaming audio quality"
                  subtitle="Lossless prioritizes true 16-bit/24-bit FLAC from connected lossless sources and max OPUS 160k on YouTube"
                  value={settings.streamingQuality}
                  options={[
                    { id: "LOSSLESS", label: "Lossless / Max" },
                    { id: "HIGH", label: "High (256k)" },
                    { id: "MEDIUM", label: "Medium (160k)" },
                    { id: "LOW", label: "Low (96k)" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ streamingQuality: v })}
                />

                <div className="rounded-xl bg-black/25 border border-white/[0.07] p-4 space-y-3">
                  <div className="flex items-center justify-between gap-2">
                    <div>
                      <div className="text-sm font-bold text-white flex items-center gap-2">
                        Lossless Sources & Existing Accounts
                        <span
                          className="text-[10px] font-extrabold px-2 py-0.5 rounded-full text-black"
                          style={{ backgroundColor: accentHex }}
                        >
                          FLAC
                        </span>
                      </div>
                      <div className="text-xs text-zinc-400 mt-0.5">
                        Connect your own accounts (token-only auth) or share this PC&apos;s FLAC folders to your phone over Wi-Fi.
                      </div>
                    </div>
                  </div>

                  <ToggleRow
                    title="Enable lossless audio mode"
                    subtitle="Stream & download real 16-bit/24-bit FLAC from your connected accounts & local files"
                    checked={settings.losslessAudioEnabled}
                    accentHex={accentHex}
                    onChange={(v) =>
                      onUpdateSettings({
                        losslessAudioEnabled: v,
                        streamingQuality: v ? "LOSSLESS" : settings.streamingQuality,
                        downloadQuality: v ? "LOSSLESS" : settings.downloadQuality,
                      })
                    }
                  />

                  <ToggleRow
                    title="Lossy fallback"
                    subtitle={
                      settings.lossyFallbackEnabled
                        ? "On · Falls back to YouTube OPUS 160k / AAC when no connected lossless source has the song"
                        : "Off · Downloads require a connected FLAC source (strict lossless mode)"
                    }
                    checked={settings.lossyFallbackEnabled}
                    accentHex={accentHex}
                    onChange={(v) => onUpdateSettings({ lossyFallbackEnabled: v })}
                  />

                  {/* 1. Share PC Lossless Library over Wi-Fi to Audra Android */}
                  <div className="pt-2 border-t border-white/[0.06] space-y-2">
                    <ToggleRow
                      title="1. Share PC Lossless Library over Wi-Fi (PC → Phone)"
                      subtitle="Turns Audra Desktop into a bit-exact LAN FLAC server so your phone streams & downloads your PC's FLAC files directly"
                      checked={settings.pcLanServerEnabled}
                      accentHex={accentHex}
                      onChange={async (v) => {
                        onUpdateSettings({ pcLanServerEnabled: v });
                        const st = v
                          ? await window.audra.startPcLosslessServer()
                          : await window.audra.stopPcLosslessServer();
                        setPcServerInfo(st);
                      }}
                    />
                    {pcServerInfo?.running && (
                      <div className="rounded-lg bg-emerald-500/10 border border-emerald-500/25 px-3 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
                        <div className="space-y-0.5">
                          <div className="font-bold text-emerald-300">
                            LAN Server Active · {pcServerInfo.losslessTracks} FLAC / {pcServerInfo.totalTracks} tracks
                          </div>
                          <div className="text-zinc-300 font-mono">
                            URL: {pcServerInfo.url}  ·  PIN: {pcServerInfo.pin}
                          </div>
                        </div>
                        <span className="text-[11px] text-zinc-400">
                          Enter in Audra Mobile → Settings → Lossless sources
                        </span>
                      </div>
                    )}
                  </div>

                  {/* 2. Jellyfin Account (Token-Only Auth — password never stored!) */}
                  <div className="pt-2 border-t border-white/[0.06] space-y-2.5">
                    <div className="flex items-center justify-between gap-2">
                      <div>
                        <div className="text-[13px] font-semibold text-white">2. Your Jellyfin Account (Token Only)</div>
                        <div className="text-xs text-zinc-400">
                          {settings.jellyfinEnabled && settings.jellyfinAccessToken
                            ? `Connected as ${settings.jellyfinUserName} on ${settings.jellyfinServerUrl} · Token stored (password discarded)`
                            : "Password is sent once to mint an AccessToken; Audra stores the token, never your password."}
                        </div>
                      </div>
                      {settings.jellyfinEnabled && settings.jellyfinAccessToken && (
                        <button
                          type="button"
                          onClick={() => {
                            onUpdateSettings({
                              jellyfinEnabled: false,
                              jellyfinUserId: "",
                              jellyfinUserName: "",
                              jellyfinAccessToken: "",
                            });
                            setJfStatus(null);
                          }}
                          className="px-3 py-1 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-bold cursor-pointer"
                        >
                          Sign out
                        </button>
                      )}
                    </div>
                    {!(settings.jellyfinEnabled && settings.jellyfinAccessToken) && (
                      <>
                        <div className="grid grid-cols-1 md:grid-cols-3 gap-2">
                          <input
                            type="text"
                            placeholder="Jellyfin URL (https://jellyfin.example.com)"
                            value={settings.jellyfinServerUrl}
                            onChange={(e) => onUpdateSettings({ jellyfinServerUrl: e.target.value })}
                            className="px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                          />
                          <input
                            type="text"
                            placeholder="Username"
                            value={settings.jellyfinUserName}
                            onChange={(e) => onUpdateSettings({ jellyfinUserName: e.target.value })}
                            className="px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                          />
                          <input
                            type="password"
                            placeholder="Password (not saved)"
                            value={jfPassInput}
                            onChange={(e) => setJfPassInput(e.target.value)}
                            className="px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                          />
                        </div>
                        <div className="flex items-center justify-between gap-2">
                          <span className={`text-xs ${jfStatus ? (jfStatus.ok ? "text-emerald-400" : "text-red-400") : "text-zinc-400"}`}>
                            {jfStatus?.text || "Streams bit-exact raw FLAC (static=true)"}
                          </span>
                          <button
                            type="button"
                            disabled={jfBusy}
                            onClick={async () => {
                              setJfBusy(true);
                              setJfStatus({ ok: true, text: "Signing in & minting token…" });
                              const res = await window.audra.signInJellyfin(
                                settings.jellyfinServerUrl,
                                settings.jellyfinUserName,
                                jfPassInput
                              );
                              setJfBusy(false);
                              if (res.ok && res.accessToken && res.userId) {
                                setJfPassInput("");
                                onUpdateSettings({
                                  jellyfinEnabled: true,
                                  jellyfinServerUrl: res.serverUrl || settings.jellyfinServerUrl,
                                  jellyfinUserId: res.userId,
                                  jellyfinUserName: res.userName || settings.jellyfinUserName,
                                  jellyfinAccessToken: res.accessToken,
                                  losslessAudioEnabled: true,
                                });
                                setJfStatus({ ok: true, text: `Connected as ${res.userName} (token stored)` });
                              } else {
                                setJfStatus({ ok: false, text: res.error || "Sign-in failed" });
                              }
                            }}
                            className="px-3.5 py-1.5 rounded-full text-xs font-bold text-black cursor-pointer disabled:opacity-50"
                            style={{ backgroundColor: accentHex }}
                          >
                            {jfBusy ? "Signing in…" : "Connect Jellyfin"}
                          </button>
                        </div>
                      </>
                    )}
                  </div>

                  {/* 3. Official TIDAL OAuth 2.1 PKCE Account */}
                  <div className="pt-2 border-t border-white/[0.06] space-y-2.5">
                    <div className="flex items-center justify-between gap-2">
                      <div>
                        <div className="text-[13px] font-semibold text-white">3. Your TIDAL Account (Official OAuth 2.1)</div>
                        <div className="text-xs text-zinc-400">
                          {settings.tidalAccessToken
                            ? `Connected as ${settings.tidalUserName || "TIDAL Member"} via official OAuth 2.1 PKCE`
                            : "Connect your existing TIDAL account in browser (Redirect URI: http://127.0.0.1:43822/tidal-callback)"}
                        </div>
                      </div>
                      {settings.tidalAccessToken && (
                        <button
                          type="button"
                          onClick={() => {
                            onUpdateSettings({ tidalAccessToken: "", tidalRefreshToken: "", tidalUserName: "" });
                            setTidalStatus(null);
                          }}
                          className="px-3 py-1 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-bold cursor-pointer"
                        >
                          Disconnect
                        </button>
                      )}
                    </div>
                    {!settings.tidalAccessToken && (
                      <div className="flex items-center gap-2">
                        <input
                          type="text"
                          placeholder="TIDAL Developer Client ID (developer.tidal.com)"
                          value={settings.tidalClientId}
                          onChange={(e) => onUpdateSettings({ tidalClientId: e.target.value })}
                          className="flex-1 px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                        />
                        <button
                          type="button"
                          disabled={tidalBusy}
                          onClick={async () => {
                            setTidalBusy(true);
                            setTidalStatus({ ok: true, text: "Opening TIDAL login in browser…" });
                            const res = await window.audra.signInTidalOAuth(settings.tidalClientId);
                            setTidalBusy(false);
                            if (res.ok && res.accessToken) {
                              onUpdateSettings({
                                tidalAccessToken: res.accessToken,
                                tidalRefreshToken: res.refreshToken || "",
                                tidalUserName: res.displayName || "TIDAL Member",
                                losslessAudioEnabled: true,
                              });
                              setTidalStatus({ ok: true, text: `Connected as ${res.displayName}` });
                            } else {
                              setTidalStatus({ ok: false, text: res.error || "TIDAL sign-in cancelled" });
                            }
                          }}
                          className="px-3.5 py-2 rounded-full text-xs font-bold text-black cursor-pointer disabled:opacity-50 shrink-0"
                          style={{ backgroundColor: accentHex }}
                        >
                          {tidalBusy ? "Waiting…" : "Connect TIDAL"}
                        </button>
                      </div>
                    )}
                    {tidalStatus && (
                      <div className={`text-xs ${tidalStatus.ok ? "text-emerald-400" : "text-red-400"}`}>
                        {tidalStatus.text}
                      </div>
                    )}
                  </div>

                  {/* 4. Navidrome / OpenSubsonic Account */}
                  <div className="pt-2 border-t border-white/[0.06] space-y-2.5">
                    <ToggleRow
                      title="4. Your Navidrome / OpenSubsonic Account"
                      subtitle="Auto-upgrades matching streams & downloads to true bit-exact FLAC (format=raw)"
                      checked={settings.subsonicEnabled}
                      accentHex={accentHex}
                      onChange={(v) => onUpdateSettings({ subsonicEnabled: v })}
                    />
                    <div className="grid grid-cols-1 md:grid-cols-3 gap-2">
                      <input
                        type="text"
                        placeholder="Server URL (http://localhost:4533)"
                        value={settings.subsonicServerUrl}
                        onChange={(e) => onUpdateSettings({ subsonicServerUrl: e.target.value })}
                        className="px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                      />
                      <input
                        type="text"
                        placeholder="Username"
                        value={settings.subsonicUsername}
                        onChange={(e) => onUpdateSettings({ subsonicUsername: e.target.value })}
                        className="px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                      />
                      <input
                        type="password"
                        placeholder="Password"
                        value={settings.subsonicPassword}
                        onChange={(e) => onUpdateSettings({ subsonicPassword: e.target.value })}
                        className="px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                      />
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <span
                        className={`text-xs ${
                          subsonicStatus
                            ? subsonicStatus.ok
                              ? "text-emerald-400"
                              : "text-red-400"
                            : "text-zinc-400"
                        }`}
                      >
                        {subsonicStatus?.text ||
                          (settings.subsonicEnabled && settings.subsonicServerUrl
                            ? `Configured · ${settings.subsonicServerUrl}`
                            : "Free self-hosted FLAC via Navidrome")}
                      </span>
                      <button
                        type="button"
                        disabled={subsonicTesting}
                        onClick={async () => {
                          setSubsonicTesting(true);
                          setSubsonicStatus({ ok: true, text: "Testing connection…" });
                          const res = await window.audra.testSubsonicServer({
                            serverUrl: settings.subsonicServerUrl,
                            username: settings.subsonicUsername,
                            password: settings.subsonicPassword,
                          });
                          setSubsonicTesting(false);
                          if (res.ok) {
                            onUpdateSettings({ subsonicEnabled: true, losslessAudioEnabled: true });
                            setSubsonicStatus({ ok: true, text: `Connected to ${res.info}` });
                          } else {
                            setSubsonicStatus({ ok: false, text: res.error || "Connection failed" });
                          }
                        }}
                        className="px-3.5 py-1.5 rounded-full text-xs font-bold text-black cursor-pointer disabled:opacity-50"
                        style={{ backgroundColor: accentHex }}
                      >
                        {subsonicTesting ? "Testing…" : "Connect"}
                      </button>
                    </div>
                  </div>

                  {/* 5. Free Legal Lossless Catalog */}
                  <div className="pt-2 border-t border-white/[0.06] space-y-2">
                    <ToggleRow
                      title="5. Internet Archive FLAC in Search"
                      subtitle="Include free legal 16-bit & 24-bit FLAC recordings in Search for streaming & .flac downloads"
                      checked={settings.losslessInternetArchiveEnabled}
                      accentHex={accentHex}
                      onChange={(v) => onUpdateSettings({ losslessInternetArchiveEnabled: v })}
                    />
                    <div className="flex flex-wrap items-center gap-2 pt-1">
                      <button
                        type="button"
                        onClick={() => void onPlayLosslessRadio?.(0)}
                        className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold text-white flex items-center gap-1.5 cursor-pointer"
                      >
                        <Headphones className="w-3.5 h-3.5" style={{ color: accentHex }} />
                        Play Radio Paradise Main (16-bit FLAC)
                      </button>
                      <button
                        type="button"
                        onClick={() => void onPlayLosslessRadio?.(1)}
                        className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold text-white flex items-center gap-1.5 cursor-pointer"
                      >
                        <Headphones className="w-3.5 h-3.5" style={{ color: accentHex }} />
                        Mellow Mix (FLAC)
                      </button>
                    </div>
                  </div>
                </div>

                {/* Spotify Optional Import */}
                <div className="rounded-xl bg-black/25 border border-white/[0.07] p-4 space-y-3">
                  <div className="flex items-center justify-between gap-3 flex-wrap">
                    <div className="flex items-center gap-3 min-w-0">
                      <div
                        className="w-10 h-10 rounded-full flex items-center justify-center font-black text-sm text-black shrink-0"
                        style={{ backgroundColor: accentHex }}
                      >
                        S
                      </div>
                      <div className="min-w-0">
                        <div className="text-sm font-bold text-white">Spotify Import</div>
                        <div className="text-xs text-zinc-400 truncate">
                          {accounts.spotify
                            ? `Connected as ${accounts.spotify.name} · ${spotifyPlaylistCount} playlists`
                            : "Connect Spotify or paste any public playlist link"}
                        </div>
                      </div>
                    </div>
                    {accounts.spotify ? (
                      <div className="flex items-center gap-2">
                        <button
                          onClick={() => void onRefreshSpotify()}
                          className="px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-semibold text-white cursor-pointer"
                        >
                          Refresh
                        </button>
                        <button
                          onClick={() => void onSignOutSpotify()}
                          className="px-3 py-1.5 rounded-full bg-red-500/15 hover:bg-red-500/25 text-red-400 text-xs font-semibold cursor-pointer"
                        >
                          {tr(lang, "signOut")}
                        </button>
                      </div>
                    ) : (
                      <button
                        onClick={() => void onSignInSpotify()}
                        disabled={signingInSpotify}
                        className="px-3.5 py-1.5 rounded-full text-black font-bold text-xs cursor-pointer disabled:opacity-50"
                        style={{ backgroundColor: accentHex }}
                      >
                        {signingInSpotify ? "Opening…" : "Connect Spotify"}
                      </button>
                    )}
                  </div>

                  <div className="flex items-center gap-2 pt-2 border-t border-white/[0.06]">
                    <Link2 className="w-4 h-4 text-zinc-400 shrink-0" />
                    <input
                      type="text"
                      value={spotifyLinkInput}
                      onChange={(e) => onChangeSpotifyLink(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === "Enter") void onImportSpotifyLink();
                      }}
                      placeholder="Paste public Spotify playlist URL…"
                      className="flex-1 bg-white/[0.06] border border-white/10 rounded-lg px-3 py-1.5 text-xs text-white placeholder-zinc-400 focus:outline-none focus:border-white/35"
                    />
                    <button
                      onClick={() => void onImportSpotifyLink()}
                      disabled={importingSpotify || !spotifyLinkInput.trim()}
                      className="px-3.5 py-1.5 rounded-lg bg-white text-black font-bold text-xs disabled:opacity-40 cursor-pointer"
                    >
                      {importingSpotify ? "Importing…" : "Import"}
                    </button>
                  </div>
                </div>

                {/* Audra Connect Quick Access */}
                <button
                  onClick={onOpenConnect}
                  className="w-full flex items-center justify-between gap-3 p-4 rounded-xl bg-black/25 hover:bg-white/[0.06] border border-white/[0.07] transition cursor-pointer text-left"
                >
                  <div className="flex items-center gap-3">
                    <Smartphone className="w-5 h-5" style={{ color: accentHex }} />
                    <div>
                      <div className="text-sm font-bold text-white">Audra Connect (Phone ↔ PC)</div>
                      <div className="text-xs text-zinc-400">
                        {connectState?.devices.length
                          ? `${connectState.devices.length} online device ready for live switching`
                          : "Sign in with the same Google account on mobile to switch sound seamlessly"}
                      </div>
                    </div>
                  </div>
                  <span className="text-xs font-bold" style={{ color: accentHex }}>
                    Open →
                  </span>
                </button>
              </div>
            )}

            {/* 2. DOWNLOADS */}
            {currentSection === "DOWNLOADS" && (
              <div className="space-y-2">
                <div className="mb-3">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "downloads")}</h2>
                  <p className="text-xs text-zinc-400">
                    Offline songs save directly to your Windows Music\Audra folder ({downloadedCount} saved).
                  </p>
                </div>

                <SegmentedRow
                  title="Download quality"
                  subtitle={
                    settings.downloadQuality === "LOSSLESS"
                      ? "True FLAC (lossless sources) · Max OPUS 160k / 256k (YouTube)"
                      : settings.downloadQuality === "HIGH"
                        ? "Crisp 256 kbps (.m4a universal compatibility)"
                        : "Space-saving 128 kbps (.m4a)"
                  }
                  value={settings.downloadQuality}
                  options={[
                    { id: "LOSSLESS", label: "Lossless" },
                    { id: "HIGH", label: "High" },
                    { id: "NORMAL", label: "Normal" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ downloadQuality: v })}
                />

                <ToggleRow
                  title="OPUS 160k max quality downloads"
                  subtitle="Use highest-bitrate OPUS 160k (48 kHz) on YouTube downloads when Download quality is Lossless; turn off for universal .m4a AAC"
                  checked={settings.losslessPreferOpusDownloads}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ losslessPreferOpusDownloads: v })}
                />

                <div className="flex items-center justify-between gap-4 py-3 border-b border-white/[0.06]">
                  <div>
                    <div className="text-[13.5px] font-semibold text-white">Save folder</div>
                    <div className="text-xs text-zinc-400 mt-0.5">
                      Music\Audra · {downloadedCount} offline {downloadedCount === 1 ? "song" : "songs"}
                    </div>
                  </div>
                  <button
                    onClick={() => void onOpenDownloadsFolder()}
                    className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold text-white flex items-center gap-1.5 cursor-pointer"
                  >
                    <FolderOpen className="w-3.5 h-3.5" />
                    Open folder
                  </button>
                </div>

                <SegmentedRow
                  title="File and folder template"
                  subtitle={`Music\\Audra\\${settings.fileFolderTemplate}`}
                  value={settings.fileFolderTemplate}
                  options={FILE_TEMPLATES}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ fileFolderTemplate: v })}
                />

                <SegmentedRow
                  title="Playlist template"
                  subtitle={`Music\\Audra\\${settings.playlistTemplate}`}
                  value={settings.playlistTemplate}
                  options={PLAYLIST_TEMPLATES}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ playlistTemplate: v })}
                />

                <ToggleRow
                  title="Keep playlists updated"
                  subtitle="Automatically downloads newly added songs when opening synced playlists"
                  checked={settings.keepPlaylistsUpdated}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ keepPlaylistsUpdated: v })}
                />

                <ToggleRow
                  title="Download liked songs"
                  subtitle="Automatically saves every song you like to Music\Audra for offline listening"
                  checked={settings.downloadLikedSongs}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ downloadLikedSongs: v })}
                />
              </div>
            )}

            {/* 3. PLAYBACK */}
            {currentSection === "PLAYBACK" && (
              <div className="space-y-2">
                <div className="mb-3">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "playback")}</h2>
                  <p className="text-xs text-zinc-400">
                    Audio output, ReplayGain, crossfade, gapless transitions, silence skipping, and spatial DSP.
                  </p>
                </div>

                {/* Real Windows Audio Output Device Picker */}
                {audioOutputs.length > 0 && (
                  <div className="py-3 border-b border-white/[0.06] flex items-center justify-between gap-4 flex-wrap">
                    <div className="flex items-center gap-2.5 min-w-0">
                      <Headphones className="w-4 h-4 shrink-0" style={{ color: accentHex }} />
                      <div>
                        <div className="text-[13.5px] font-semibold text-white">Audio output device</div>
                        <div className="text-xs text-zinc-400">Route playback directly to a DAC, headphones, or speakers</div>
                      </div>
                    </div>
                    <select
                      value={settings.audioOutputDeviceId}
                      onChange={(e) => onUpdateSettings({ audioOutputDeviceId: e.target.value })}
                      className="bg-black/40 border border-white/15 rounded-lg px-3 py-1.5 text-xs font-semibold text-white max-w-[260px] focus:outline-none"
                    >
                      {audioOutputs.map((dev) => (
                        <option key={dev.deviceId} value={dev.deviceId} className="bg-[#181818] text-white">
                          {dev.label}
                        </option>
                      ))}
                    </select>
                  </div>
                )}

                <ToggleRow
                  title="Gapless playback"
                  subtitle="Pre-resolves the next track ahead of time for instant zero-gap transitions"
                  checked={settings.gaplessPlayback}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ gaplessPlayback: v })}
                />

                <ToggleRow
                  title="Loudness normalization"
                  subtitle="Levels every track to a consistent loudness target (persisted across restarts)"
                  checked={normalizationEnabled}
                  accentHex={accentHex}
                  onChange={onToggleNormalization}
                />

                <SegmentedRow<ReplayGainMode>
                  title="ReplayGain"
                  subtitle="Normalize local FLAC/MP3 files using embedded ReplayGain Track or Album tags"
                  value={settings.replayGainMode}
                  options={[
                    { id: "OFF", label: "Off" },
                    { id: "TRACK", label: "Track" },
                    { id: "ALBUM", label: "Album" },
                    { id: "SMART", label: "Smart" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ replayGainMode: v })}
                />

                <ToggleRow
                  title="Play resets shuffle"
                  subtitle="On: pressing Play on an album or playlist turns shuffle off so tracks play in order"
                  checked={settings.playResetsShuffle}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ playResetsShuffle: v })}
                />

                <ToggleRow
                  title="Continue to next album"
                  subtitle="When a playlist or album finishes, seamlessly continue into the next collection before AutoPlay"
                  checked={settings.continueToNextAlbum}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ continueToNextAlbum: v })}
                />

                <div className="py-3 border-b border-white/[0.06] space-y-2">
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-[13.5px] font-semibold text-white">Crossfade</div>
                      <div className="text-xs text-zinc-400">Dual-deck smooth overlap between tracks</div>
                    </div>
                    <span className="text-xs font-bold tabular-nums" style={{ color: accentHex }}>
                      {settings.crossfadeSec === 0 ? "Off" : `${settings.crossfadeSec}s`}
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={12}
                    step={1}
                    value={settings.crossfadeSec}
                    onChange={(e) => onUpdateSettings({ crossfadeSec: Number(e.target.value) })}
                    className="w-full cursor-pointer"
                    style={{ accentColor: accentHex }}
                  />
                </div>

                <div className="py-3 border-b border-white/[0.06] space-y-2">
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-[13.5px] font-semibold text-white">Fade on play, pause &amp; skip</div>
                      <div className="text-xs text-zinc-400">Smoothly ramps volume when starting, pausing, or skipping</div>
                    </div>
                    <span className="text-xs font-bold tabular-nums" style={{ color: accentHex }}>
                      {settings.fadeOnPlayPauseMs === 0 ? "Off" : `${settings.fadeOnPlayPauseMs}ms`}
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={1000}
                    step={100}
                    value={settings.fadeOnPlayPauseMs}
                    onChange={(e) => onUpdateSettings({ fadeOnPlayPauseMs: Number(e.target.value) })}
                    className="w-full cursor-pointer"
                    style={{ accentColor: accentHex }}
                  />
                </div>

                <ToggleRow
                  title="Automix [BETA]"
                  subtitle="Automatically applies a smart 5-second beat-overlap crossfade between songs"
                  checked={settings.automixEnabled}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ automixEnabled: v })}
                />

                <ToggleRow
                  title="Skip silence"
                  subtitle="Detects silent passages longer than a second and advances past dead air"
                  checked={settings.skipSilence}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ skipSilence: v })}
                />

                {/* Sleep Timer Controls */}
                <div className="py-3 border-b border-white/[0.06] space-y-2.5">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <Moon className="w-4 h-4" style={{ color: accentHex }} />
                      <div>
                        <div className="text-[13.5px] font-semibold text-white">{tr(lang, "sleepTimer")}</div>
                        <div className="text-xs text-zinc-400">
                          {sleepTimerRemainingSec
                            ? `Pausing in ${Math.floor(sleepTimerRemainingSec / 60)}m ${sleepTimerRemainingSec % 60}s`
                            : "Automatically pause playback after a set duration"}
                        </div>
                      </div>
                    </div>
                  </div>
                  <div className="inline-flex flex-wrap gap-1.5 p-1 rounded-xl bg-black/30 border border-white/[0.06]">
                    {[
                      { min: null, label: "Off" },
                      { min: 15, label: "15m" },
                      { min: 30, label: "30m" },
                      { min: 45, label: "45m" },
                      { min: 60, label: "60m" },
                    ].map((opt) => {
                      const active =
                        opt.min === null
                          ? sleepTimerRemainingSec === null
                          : sleepTimerRemainingSec !== null &&
                            Math.ceil(sleepTimerRemainingSec / 60) <= opt.min &&
                            Math.ceil(sleepTimerRemainingSec / 60) > opt.min - 15;
                      return (
                        <button
                          key={opt.label}
                          type="button"
                          onClick={() => onSetSleepTimerMinutes(opt.min)}
                          className={`px-3 py-1.5 rounded-lg text-xs font-bold transition cursor-pointer ${
                            active ? "" : "text-zinc-400 hover:text-white"
                          }`}
                          style={active ? { backgroundColor: accentHex, color: "#000000" } : undefined}
                        >
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>
                </div>

                <ToggleRow
                  title="Fade out before pausing"
                  subtitle="Gradually lowers volume over the final 30 seconds of Sleep Timer"
                  checked={settings.fadeOutBeforePausing}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ fadeOutBeforePausing: v })}
                />

                <ToggleRow
                  title="Spatial audio"
                  subtitle="True L/R channel-split Haas stereo widener for a wider soundstage"
                  checked={settings.spatialAudio}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ spatialAudio: v })}
                />

                <div className="pt-2">
                  <button
                    onClick={onOpenEq}
                    className="w-full flex items-center justify-between p-3.5 rounded-xl bg-black/25 hover:bg-white/[0.06] border border-white/[0.07] transition cursor-pointer"
                  >
                    <div className="flex items-center gap-3">
                      <SlidersHorizontal className="w-4 h-4" style={{ color: accentHex }} />
                      <div className="text-left">
                        <div className="text-sm font-bold text-white">{tr(lang, "equalizer")}</div>
                        <div className="text-xs text-zinc-400">10-band Web Audio DSP EQ, presets &amp; soft limiter</div>
                      </div>
                    </div>
                    <span className="text-xs font-bold" style={{ color: accentHex }}>
                      Open EQ →
                    </span>
                  </button>
                </div>
              </div>
            )}

            {/* 4. CONTENT PREFERENCES */}
            {currentSection === "CONTENT" && (
              <div className="space-y-2">
                <div className="mb-3">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "content")}</h2>
                  <p className="text-xs text-zinc-400">Control how songs and music videos appear across Home and Search.</p>
                </div>

                <ToggleRow
                  title="Prefer music-only version"
                  subtitle="Prioritizes official audio tracks over YouTube video uploads in Search"
                  checked={settings.preferMusicOnly}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ preferMusicOnly: v })}
                />
                <ToggleRow
                  title="Hide videos from Home"
                  subtitle="Hides video-only items from Home quick picks and shelves"
                  checked={settings.hideVideosFromHome}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ hideVideosFromHome: v })}
                />
                <ToggleRow
                  title="Square video thumbnails"
                  subtitle="Crop music video thumbnails to 1:1 square artwork in Search and Studio"
                  checked={settings.squareVideoThumbnails}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ squareVideoThumbnails: v })}
                />
              </div>
            )}

            {/* 5. APPEARANCE */}
            {currentSection === "APPEARANCE" && (
              <div className="space-y-2">
                <div className="mb-3">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "appearance")}</h2>
                  <p className="text-xs text-zinc-400">Theme surface, accent color, visualizer deck, and lyrics styling.</p>
                </div>

                <SegmentedRow<DesktopThemeMode>
                  title="App theme"
                  subtitle="Matches Audra Mobile's AMOLED, Studio Dark, and Light surfaces"
                  value={settings.themeMode}
                  options={[
                    { id: "AMOLED", label: "AMOLED Black" },
                    { id: "DARK", label: "Studio Dark" },
                    { id: "LIGHT", label: "Light" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ themeMode: v })}
                />

                <div className="py-3 border-b border-white/[0.06] space-y-2.5">
                  <div className="flex items-center justify-between gap-2">
                    <div>
                      <div className="text-[13.5px] font-semibold text-white">Accent color</div>
                      <div className="text-xs text-zinc-400">
                        {accentKey === "DYNAMIC"
                          ? "Automatically adapts to the currently playing song's album artwork"
                          : accentKey === "CUSTOM"
                            ? "Pick any custom hex color for buttons, sliders, and glow"
                            : "Choose Dynamic, Custom, or a curated studio preset"}
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-2 flex-wrap">
                    {(Object.keys(DESKTOP_ACCENTS) as DesktopAccentKey[]).map((key) => {
                      const item = DESKTOP_ACCENTS[key];
                      const active = accentKey === key;
                      const chipBg =
                        key === "DYNAMIC"
                          ? accentHex
                          : key === "CUSTOM"
                            ? settings.customAccentHex || "#1ED760"
                            : item.hex;
                      return (
                        <button
                          key={key}
                          onClick={() => onChangeAccent(key)}
                          className={`px-3 py-1.5 rounded-full text-xs font-bold flex items-center gap-2 border transition cursor-pointer ${
                            active
                              ? "text-black border-transparent"
                              : "bg-white/[0.05] text-zinc-300 border-white/10 hover:bg-white/[0.1]"
                          }`}
                          style={active ? { backgroundColor: chipBg } : undefined}
                        >
                          <span
                            className="w-3 h-3 rounded-full border border-black/25"
                            style={
                              key === "DYNAMIC"
                                ? {
                                    background:
                                      "conic-gradient(#FF3B6B, #F59E0B, #1ED760, #38BDF8, #A855F7, #FF3B6B)",
                                  }
                                : { backgroundColor: chipBg }
                            }
                          />
                          {item.label}
                        </button>
                      );
                    })}
                  </div>

                  {accentKey === "CUSTOM" && (
                    <div className="pt-2 flex items-center gap-3 flex-wrap">
                      <label className="inline-flex items-center gap-2 px-3 py-1.5 rounded-lg bg-white/[0.05] border border-white/10 text-xs font-semibold text-zinc-200 cursor-pointer">
                        <input
                          type="color"
                          value={settings.customAccentHex || "#1ED760"}
                          onChange={(e) => onUpdateSettings({ customAccentHex: e.target.value.toUpperCase() })}
                          className="w-5 h-5 rounded border-0 bg-transparent cursor-pointer"
                        />
                        <span className="font-mono">{(settings.customAccentHex || "#1ED760").toUpperCase()}</span>
                      </label>
                      {["#1ED760", "#FF3B6B", "#38BDF8", "#A855F7", "#F59E0B", "#FB7185", "#2DD4BF", "#FACC15"].map(
                        (hex) => (
                          <button
                            key={hex}
                            type="button"
                            onClick={() => onUpdateSettings({ customAccentHex: hex })}
                            className="w-6 h-6 rounded-full border transition hover:scale-110 cursor-pointer"
                            style={{
                              backgroundColor: hex,
                              borderColor:
                                (settings.customAccentHex || "").toUpperCase() === hex
                                  ? "#FFFFFF"
                                  : "rgba(255,255,255,0.2)",
                            }}
                            title={hex}
                          />
                        )
                      )}
                    </div>
                  )}
                </div>

                <SegmentedRow<PlayerBgStyle>
                  title="Player background"
                  subtitle="Backdrop style for Now Playing Studio & Full-Screen Lyrics"
                  value={settings.playerBgStyle}
                  options={[
                    { id: "GRADIENT", label: "Gradient" },
                    { id: "BLURRED_ART", label: "Blurred Art" },
                    { id: "REACTIVE", label: "Reactive" },
                    { id: "SPOTLIGHT", label: "Spotlight" },
                    { id: "SUBTLE", label: "Subtle" },
                    { id: "SOLID", label: "Solid" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ playerBgStyle: v })}
                />

                <SegmentedRow<VisualMode>
                  title="Audra Visualizer style"
                  subtitle="Choose your Now Playing Studio deck (Picture Vinyl, Black LP, Oversize CD, Cassette, FFT, or Artwork)"
                  value={visualMode}
                  options={[
                    { id: "VINYL", label: "Picture Vinyl" },
                    { id: "CLASSIC_VINYL", label: "Black LP" },
                    { id: "CD", label: "Oversize CD" },
                    { id: "CASSETTE", label: "Cassette" },
                    { id: "SPECTRUM", label: "512-pt FFT" },
                    { id: "ARTWORK", label: "Artwork" },
                  ]}
                  accentHex={accentHex}
                  onChange={onChangeVisualMode}
                />

                <SegmentedRow<TonearmStyle>
                  title="Tonearm style"
                  subtitle="Turntable tonearm design for Picture Vinyl and Black LP"
                  value={settings.tonearmStyle}
                  options={[
                    { id: "REALISTIC", label: "Realistic" },
                    { id: "CLASSIC", label: "Classic" },
                    { id: "MINIMAL", label: "Minimal" },
                    { id: "NONE", label: "Hidden" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ tonearmStyle: v })}
                />

                {settings.tonearmStyle !== "NONE" && (
                  <SegmentedRow<TonearmColorStyle>
                    title="Tonearm finish"
                    subtitle="Anodized metal finish for the turntable arm and gimbal"
                    value={settings.tonearmColor}
                    options={[
                      { id: "SILVER", label: "Silver" },
                      { id: "STEALTH", label: "Stealth" },
                      { id: "GOLD", label: "Warm Gold" },
                      { id: "COPPER", label: "Copper" },
                      { id: "ACCENT", label: "Accent" },
                    ]}
                    accentHex={accentHex}
                    onChange={(v) => onUpdateSettings({ tonearmColor: v })}
                  />
                )}

                <SegmentedRow<PlayerParticleEffect>
                  title="Ambient particles"
                  subtitle="Subtle animated atmosphere floating behind Now Playing Studio"
                  value={settings.playerParticles}
                  options={[
                    { id: "NONE", label: "Off" },
                    { id: "SPARKLES", label: "Sparkles" },
                    { id: "EMBERS", label: "Embers" },
                    { id: "COSMIC", label: "Cosmic" },
                    { id: "PETALS", label: "Petals" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ playerParticles: v })}
                />

                <SegmentedRow<ArtworkCornerStyle>
                  title="Album artwork shape"
                  subtitle="Corner style for Now Playing cover art and player thumbnails"
                  value={settings.artworkCornerStyle}
                  options={[
                    { id: "ROUNDED", label: "Rounded" },
                    { id: "SQUARE", label: "Square" },
                    { id: "CIRCULAR", label: "Circular" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ artworkCornerStyle: v })}
                />

                <SegmentedRow<DesktopUiDensity>
                  title="UI density"
                  subtitle="Adjust overall desktop layout density and typography scale"
                  value={settings.uiDensity}
                  options={[
                    { id: "COMPACT", label: "Compact" },
                    { id: "COMFORTABLE", label: "Comfortable" },
                    { id: "SPACIOUS", label: "Spacious" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ uiDensity: v })}
                />

                <SegmentedRow<DesktopAppFont>
                  title="App font"
                  subtitle="Choose your preferred typography across the desktop interface"
                  value={settings.appFont}
                  options={[
                    { id: "SYSTEM", label: "System" },
                    { id: "YT_MUSIC", label: "YT Music" },
                    { id: "APPLE_MUSIC", label: "Apple Music" },
                    { id: "SPOTIFY", label: "Spotify" },
                    { id: "EDITORIAL", label: "Editorial" },
                    { id: "STUDIO_MONO", label: "Studio Mono" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ appFont: v })}
                />

                <SegmentedRow<LyricsTextSize>
                  title="Lyrics text size"
                  subtitle="Adjust lyric font scale in Split View and Full-Screen Lyrics"
                  value={settings.lyricsTextSize}
                  options={[
                    { id: "SMALL", label: "Compact" },
                    { id: "MEDIUM", label: "Standard" },
                    { id: "LARGE", label: "Large" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ lyricsTextSize: v })}
                />

                <SegmentedRow<LyricsHighlightStyle>
                  title="Lyrics highlight style"
                  subtitle="How the active sung line stands out in synced lyrics"
                  value={settings.lyricsHighlightStyle}
                  options={[
                    { id: "BRIGHT", label: "Crisp White" },
                    { id: "ACCENT_GLOW", label: "Accent Color" },
                    { id: "PILL", label: "Highlighted Card" },
                  ]}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ lyricsHighlightStyle: v })}
                />

                <ToggleRow
                  title="Reduce animation"
                  subtitle="Stops disc spin, spectrum animation, and UI motion transitions"
                  checked={settings.reduceAnimation}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ reduceAnimation: v })}
                />
                <ToggleRow
                  title="Reduce dynamic blur"
                  subtitle="Replaces heavy blurred artwork backdrops and frosted layers with crisp flat tints"
                  checked={settings.reduceDynamicBlur}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ reduceDynamicBlur: v })}
                />
                <ToggleRow
                  title="Disable blend effects"
                  subtitle="Turns off ambient color washes behind Home and Now Playing Studio"
                  checked={settings.disableBlendEffects}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ disableBlendEffects: v })}
                />
                <ToggleRow
                  title="Full-screen covers"
                  subtitle="Displays wide hero cover headers on albums, playlists, and Liked Songs"
                  checked={settings.fullScreenCovers}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ fullScreenCovers: v })}
                />
                <ToggleRow
                  title="Artwork mesh background"
                  subtitle="Soft multi-tone radial glow behind Home and Now Playing Studio"
                  checked={settings.artworkMeshBackground}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ artworkMeshBackground: v })}
                />
                <ToggleRow
                  title="Show total duration"
                  subtitle="Shows full track length instead of remaining countdown on the player bar"
                  checked={settings.showTotalDuration}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ showTotalDuration: v })}
                />
                <ToggleRow
                  title="Synced lyrics"
                  subtitle="Highlights and auto-scrolls the active lyric line in real time"
                  checked={settings.syncedLyricsEnabled}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ syncedLyricsEnabled: v })}
                />
                <ToggleRow
                  title="Hide Lyrics Preview"
                  subtitle="Hides the inline lyrics preview card in the Now Playing side panel"
                  checked={settings.hideLyricsPreview}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ hideLyricsPreview: v })}
                />
                <ToggleRow
                  title="Blur unfocused lyrics"
                  subtitle="Softly blurs inactive lyric lines in full-screen Studio"
                  checked={settings.blurUnfocusedLyrics}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ blurUnfocusedLyrics: v })}
                />
                <ToggleRow
                  title="Auto-romanize lyrics"
                  subtitle="Shows offline Latin pronunciation underneath Korean, Japanese & Cyrillic lines"
                  checked={settings.autoRomanizeLyrics}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ autoRomanizeLyrics: v })}
                />
              </div>
            )}

            {/* 6. PERFORMANCE */}
            {currentSection === "PERFORMANCE" && (
              <div className="space-y-2">
                <div className="mb-3">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "performance")}</h2>
                  <p className="text-xs text-zinc-400">Balance 60 fps visualizers and blur effects against CPU/GPU usage.</p>
                </div>
                <ToggleRow
                  title="High performance mode"
                  subtitle="Runs 60 fps FFT visualizers and full blur effects (Off caps FFT to 30 fps to save battery)"
                  checked={settings.highPerformanceMode}
                  accentHex={accentHex}
                  onChange={(v) =>
                    onUpdateSettings({
                      highPerformanceMode: v,
                      ...(v ? { reduceAnimation: false, reduceDynamicBlur: false } : {}),
                    })
                  }
                />
              </div>
            )}

            {/* 7. LOCAL MUSIC */}
            {currentSection === "LOCAL" && (
              <div className="space-y-4">
                <div className="flex items-center justify-between gap-3 flex-wrap">
                  <div>
                    <h2 className="text-lg font-extrabold text-white">{tr(lang, "localMusic")}</h2>
                    <p className="text-xs text-zinc-400">
                      {localTrackCount} local FLAC / WAV / MP3 / M4A / OPUS tracks scanned.
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      onClick={() => void onRescanLocal()}
                      className="px-3 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-semibold text-white flex items-center gap-1.5 cursor-pointer"
                    >
                      <RefreshCw className="w-3.5 h-3.5" />
                      Rescan
                    </button>
                    <button
                      onClick={() => void onAddLocalFolder()}
                      className="px-3.5 py-1.5 rounded-full text-black text-xs font-bold flex items-center gap-1.5 cursor-pointer"
                      style={{ backgroundColor: accentHex }}
                    >
                      <FolderPlus className="w-3.5 h-3.5" />
                      Add folder
                    </button>
                  </div>
                </div>

                {localFolders.length > 0 && (
                  <div className="space-y-1.5">
                    {localFolders.map((folder) => (
                      <div
                        key={folder}
                        className="flex items-center justify-between gap-3 px-3.5 py-2.5 rounded-xl bg-black/25 border border-white/[0.06]"
                      >
                        <span className="text-xs text-zinc-300 truncate font-mono">{folder}</span>
                        <button
                          onClick={() => void onRemoveLocalFolder(folder)}
                          className="text-zinc-400 hover:text-red-400 cursor-pointer shrink-0"
                          title="Remove folder"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                <div>
                  <ToggleRow
                    title="Filter non-music audio"
                    subtitle="Skips ringtones, notifications, call recordings, voice notes, and podcasts during scan"
                    checked={settings.filterNonMusicAudio}
                    accentHex={accentHex}
                    onChange={(v) => onUpdateSettings({ filterNonMusicAudio: v })}
                  />
                  <div className="py-3 border-b border-white/[0.06] space-y-2">
                    <div className="flex items-center justify-between">
                      <div>
                        <div className="text-[13.5px] font-semibold text-white">Ignore short audio</div>
                        <div className="text-xs text-zinc-400">
                          Hide audio clips shorter than {settings.ignoreShortAudioSec}s
                        </div>
                      </div>
                      <span className="text-xs font-bold tabular-nums" style={{ color: accentHex }}>
                        {settings.ignoreShortAudioSec === 0 ? "Off" : `${settings.ignoreShortAudioSec}s`}
                      </span>
                    </div>
                    <input
                      type="range"
                      min={0}
                      max={60}
                      step={5}
                      value={settings.ignoreShortAudioSec}
                      onChange={(e) => onUpdateSettings({ ignoreShortAudioSec: Number(e.target.value) })}
                      className="w-full cursor-pointer"
                      style={{ accentColor: accentHex }}
                    />
                  </div>
                  <ToggleRow
                    title="Skip .nomedia folders"
                    subtitle="Skips subdirectories containing a .nomedia marker file"
                    checked={settings.skipNomediaFolders}
                    accentHex={accentHex}
                    onChange={(v) => onUpdateSettings({ skipNomediaFolders: v })}
                  />
                </div>
              </div>
            )}

            {/* 8. STORAGE */}
            {currentSection === "STORAGE" && (
              <div className="space-y-3">
                <div className="mb-2">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "storage")}</h2>
                  <p className="text-xs text-zinc-400">
                    Manage bounded LRU song cache ({cachedSongsInfo.count} songs · {cachedSongsInfo.totalMb} MB used) and artwork cache.
                  </p>
                </div>

                <ToggleRow
                  title="Show cached songs folder"
                  subtitle="Displays a quick Cached Songs shortcut in your Library sidebar"
                  checked={settings.showCachedSongsFolder}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ showCachedSongsFolder: v })}
                />

                <div className="py-3 border-b border-white/[0.06] space-y-2">
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-[13.5px] font-semibold text-white">Song cache limit</div>
                      <div className="text-xs text-zinc-400">Auto-evicts oldest cached streams when disk limit is reached</div>
                    </div>
                    <span className="text-xs font-bold tabular-nums" style={{ color: accentHex }}>
                      {settings.songCacheLimitMb >= 1024
                        ? `${(settings.songCacheLimitMb / 1024).toFixed(1)} GB`
                        : `${settings.songCacheLimitMb} MB`}
                    </span>
                  </div>
                  <input
                    type="range"
                    min={128}
                    max={2048}
                    step={128}
                    value={settings.songCacheLimitMb}
                    onChange={(e) => onUpdateSettings({ songCacheLimitMb: Number(e.target.value) })}
                    className="w-full cursor-pointer"
                    style={{ accentColor: accentHex }}
                  />
                </div>

                <div className="flex flex-wrap gap-2.5 pt-2">
                  <button
                    onClick={() => void onClearSongCache()}
                    className="px-4 py-2 rounded-xl bg-white/[0.07] hover:bg-white/[0.12] border border-white/[0.08] text-xs font-bold text-white flex items-center gap-2 cursor-pointer"
                  >
                    <Trash2 className="w-3.5 h-3.5 text-zinc-400" />
                    Clear song cache ({cachedSongsInfo.totalMb} MB)
                  </button>
                  <button
                    onClick={() => void onClearImageCache()}
                    className="px-4 py-2 rounded-xl bg-white/[0.07] hover:bg-white/[0.12] border border-white/[0.08] text-xs font-bold text-white flex items-center gap-2 cursor-pointer"
                  >
                    <Trash2 className="w-3.5 h-3.5 text-zinc-400" />
                    Clear image cache
                  </button>
                  <button
                    onClick={() => void onOpenCacheFolder()}
                    className="px-4 py-2 rounded-xl bg-white/[0.07] hover:bg-white/[0.12] border border-white/[0.08] text-xs font-bold text-white flex items-center gap-2 cursor-pointer"
                  >
                    <FolderOpen className="w-3.5 h-3.5 text-zinc-400" />
                    Open cache folder
                  </button>
                </div>
              </div>
            )}

            {/* 9. YOUR DATA & AUDRA RECAP */}
            {currentSection === "DATA" && (
              <div className="space-y-4">
                <div>
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "yourData")}</h2>
                  <p className="text-xs text-zinc-400">Your Audra Recap, full JSON backups, and listening stats.</p>
                </div>

                <div className="grid grid-cols-3 gap-3">
                  <div className="rounded-xl bg-black/25 border border-white/[0.06] p-3.5">
                    <div className="text-xl font-black text-white tabular-nums">{likedTracks.length}</div>
                    <div className="text-[11px] text-zinc-400 mt-0.5">{tr(lang, "likedSongs")}</div>
                  </div>
                  <div className="rounded-xl bg-black/25 border border-white/[0.06] p-3.5">
                    <div className="text-xl font-black text-white tabular-nums">{playlistCount}</div>
                    <div className="text-[11px] text-zinc-400 mt-0.5">Playlists</div>
                  </div>
                  <div className="rounded-xl bg-black/25 border border-white/[0.06] p-3.5">
                    <div className="text-xl font-black text-white tabular-nums">{recentTracks.length}</div>
                    <div className="text-[11px] text-zinc-400 mt-0.5">Recent Plays</div>
                  </div>
                </div>

                {/* Live Audra Recap Snapshot */}
                <div
                  className="rounded-2xl p-4 border border-white/[0.08] space-y-3"
                  style={{ background: `linear-gradient(135deg, ${accentHex}22 0%, rgba(0,0,0,0.22) 100%)` }}
                >
                  <div className="flex items-center gap-2">
                    <Sparkles className="w-4 h-4" style={{ color: accentHex }} />
                    <span className="text-sm font-extrabold text-white">{tr(lang, "recap")}</span>
                  </div>
                  {recapData.totalPool === 0 ? (
                    <div className="text-xs text-zinc-400">Play or like a few songs to build your Audra Recap!</div>
                  ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                      <div className="space-y-1.5">
                        <div className="text-[11px] font-bold uppercase tracking-wider text-zinc-400">Top Artists</div>
                        {recapData.topArtists.map(([artist, cnt], i) => (
                          <div key={artist} className="flex items-center justify-between text-xs">
                            <span className="text-white font-semibold truncate">
                              {i + 1}.{" "}
                              <ArtistLinks
                                artist={artist}
                                onOpenArtist={onOpenArtist}
                                linkClassName="hover:underline cursor-pointer"
                              />
                            </span>
                            <span className="text-zinc-400 tabular-nums ml-2">{cnt}</span>
                          </div>
                        ))}
                      </div>
                      <div className="space-y-1.5">
                        <div className="text-[11px] font-bold uppercase tracking-wider text-zinc-400">Top Tracks</div>
                        {recapData.topTracks.map((t, i) => (
                          <div
                            key={t.id}
                            className="w-full flex items-center justify-between text-xs text-left"
                          >
                            <button
                              type="button"
                              onClick={() => onPlayTrack?.(t, recapData.topTracks, "Audra Recap")}
                              className="text-white font-semibold truncate hover:underline cursor-pointer text-left"
                            >
                              {i + 1}. {t.title}
                            </button>
                            <span className="text-zinc-400 truncate ml-2 max-w-[90px]">
                              <ArtistLinks artist={t.artist} onOpenArtist={onOpenArtist} />
                            </span>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {settings.workOutGenres && recapData.genres.length > 0 && (
                    <div className="pt-2 border-t border-white/[0.08] space-y-2">
                      <div className="text-[11px] font-bold uppercase tracking-wider text-zinc-400">
                        Top Genres (Auto-detected)
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                        {recapData.genres.map((g) => (
                          <div key={g.genre} className="space-y-1">
                            <div className="flex justify-between text-[11px]">
                              <span className="font-semibold text-white">{g.genre}</span>
                              <span className="text-zinc-400 tabular-nums">{g.pct}%</span>
                            </div>
                            <div className="h-1.5 rounded-full bg-white/10 overflow-hidden">
                              <div
                                className="h-full rounded-full"
                                style={{ width: `${Math.max(8, g.pct)}%`, backgroundColor: accentHex }}
                              />
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </div>

                <ToggleRow
                  title="Work out genres"
                  subtitle="Automatically categorizes your listening into genres inside Audra Recap"
                  checked={settings.workOutGenres}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ workOutGenres: v })}
                />

                {/* Metadata, Lyrics & Discovery Sources (MusicBrainz, Cover Art Archive, LRCLIB, YTM, Deezer, Last.fm) */}
                <div className="rounded-2xl bg-black/25 border border-white/[0.06] p-4 space-y-3">
                  <div>
                    <div className="text-[13.5px] font-bold text-white">Metadata, Lyrics &amp; Discovery Sources</div>
                    <div className="text-xs text-zinc-400 mt-0.5 leading-relaxed">
                      Lyrics: Sidecar .lrc · LRCLIB · YouTube Music (Musixmatch &amp; LyricFind timed) · Lyrics.ovh ·
                      Artwork &amp; Info: MusicBrainz + Cover Art Archive · Discovery &amp; Similar Artists: Deezer API
                    </div>
                  </div>
                  <div className="space-y-1.5">
                    <div className="text-xs font-semibold text-zinc-300">
                      Optional Last.fm API Key (Similar artists &amp; track recommendations)
                    </div>
                    <input
                      type="password"
                      value={settings.lastFmApiKey}
                      onChange={(e) => onUpdateSettings({ lastFmApiKey: e.target.value })}
                      placeholder="Paste your free Last.fm API key (optional — Deezer works without a key)"
                      className="w-full px-3 py-2 rounded-lg bg-black/40 border border-white/10 text-xs text-white placeholder-zinc-500 outline-none focus:border-white/30"
                    />
                  </div>
                </div>

                <div className="flex flex-wrap gap-2.5 pt-1">
                  <button
                    onClick={() => void onExportData()}
                    className="px-4 py-2 rounded-xl text-black text-xs font-bold flex items-center gap-2 cursor-pointer"
                    style={{ backgroundColor: accentHex }}
                  >
                    <FileUp className="w-3.5 h-3.5" />
                    Export data (JSON)
                  </button>
                  <button
                    onClick={() => void onImportData()}
                    className="px-4 py-2 rounded-xl bg-white/[0.07] hover:bg-white/[0.12] border border-white/[0.08] text-xs font-bold text-white flex items-center gap-2 cursor-pointer"
                  >
                    <FileDown className="w-3.5 h-3.5" />
                    Import data (JSON)
                  </button>
                  {confirmResetStats ? (
                    <div className="flex items-center gap-2">
                      <button
                        onClick={() => {
                          setConfirmResetStats(false);
                          onResetListeningStats();
                        }}
                        className="px-3.5 py-2 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold cursor-pointer"
                      >
                        Confirm Reset
                      </button>
                      <button
                        onClick={() => setConfirmResetStats(false)}
                        className="px-3 py-2 rounded-xl bg-white/[0.08] text-xs font-semibold text-zinc-300 cursor-pointer"
                      >
                        {tr(lang, "cancel")}
                      </button>
                    </div>
                  ) : (
                    <button
                      onClick={() => setConfirmResetStats(true)}
                      className="px-4 py-2 rounded-xl bg-red-500/12 hover:bg-red-500/20 text-red-400 text-xs font-bold flex items-center gap-2 cursor-pointer"
                    >
                      <RotateCcw className="w-3.5 h-3.5" />
                      Reset listening stats
                    </button>
                  )}
                </div>
              </div>
            )}

            {/* 10. MISCELLANEOUS */}
            {currentSection === "MISC" && (
              <div className="space-y-2">
                <div className="mb-3">
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "misc")}</h2>
                </div>
                <ToggleRow
                  title="Play next on quick-add"
                  subtitle="On: quick-adding a song inserts it next in queue. Off: adds to the end of queue."
                  checked={settings.playNextOnSwipe}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ playNextOnSwipe: v })}
                />
                <ToggleRow
                  title="Don't repeat songs in current session"
                  subtitle="AutoPlay and Song Radio skip tracks already played during this session"
                  checked={settings.dontRepeatSession}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ dontRepeatSession: v })}
                />
                <ToggleRow
                  title="Show queue history"
                  subtitle="Display previously played songs above Now Playing in the Queue panel"
                  checked={settings.showQueueHistory}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ showQueueHistory: v })}
                />
                <ToggleRow
                  title="Hide Song Status"
                  subtitle="Hides the playback source header in the Now Playing panel"
                  checked={settings.hideSongStatus}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ hideSongStatus: v })}
                />
                <ToggleRow
                  title="Show stats for nerds"
                  subtitle="Displays codec, bitrate, and sample rate badges across tables, Search, and Studio"
                  checked={settings.showStatsForNerds}
                  accentHex={accentHex}
                  onChange={(v) => onUpdateSettings({ showStatsForNerds: v })}
                />
              </div>
            )}

            {/* 11. DIAGNOSTICS */}
            {currentSection === "DIAGNOSTICS" && (
              <div className="space-y-4">
                <div>
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "diagnostics")}</h2>
                  <p className="text-xs text-zinc-400">
                    Export a sanitized diagnostic log (zero tokens, cookies, or passwords included).
                  </p>
                </div>
                <button
                  onClick={() => void onExportDiagnosticLog()}
                  className="px-4 py-2.5 rounded-xl bg-white/[0.08] hover:bg-white/[0.14] border border-white/[0.08] text-xs font-bold text-white flex items-center gap-2 cursor-pointer"
                >
                  <Activity className="w-4 h-4" style={{ color: accentHex }} />
                  Export diagnostic log (.txt)
                </button>
              </div>
            )}

            {/* 12. LANGUAGE */}
            {currentSection === "LANGUAGE" && (
              <div className="space-y-3">
                <div>
                  <h2 className="text-lg font-extrabold text-white">{tr(lang, "language")}</h2>
                  <p className="text-xs text-zinc-400">Translates navigation, settings, and player labels live.</p>
                </div>
                <div className="divide-y divide-white/[0.06] rounded-xl bg-black/25 border border-white/[0.06] overflow-hidden">
                  {LANGUAGES.map((l) => {
                    const selected = settings.appLanguage === l;
                    return (
                      <button
                        key={l}
                        onClick={() => onUpdateSettings({ appLanguage: l })}
                        className="w-full flex items-center justify-between px-4 py-3 text-sm font-medium hover:bg-white/[0.06] transition cursor-pointer"
                      >
                        <span className={selected ? "text-white font-bold" : "text-zinc-300"}>{l}</span>
                        {selected && <Check className="w-4 h-4" style={{ color: accentHex }} />}
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            {/* 13. ABOUT AUDRA (Matches Android AboutScreen + In-App Updates!) */}
            {currentSection === "ABOUT" && rowMatch("about audra version build developer update check release") && (
              <div className="space-y-4">
                <div className="flex items-center gap-4">
                  <img
                    src="./audra-logo.jpg"
                    alt="Audra"
                    className="w-16 h-16 rounded-2xl object-cover ring-1 ring-white/15 shadow-lg"
                  />
                  <div>
                    <h2 className="text-xl font-black text-white">Audra Studio</h2>
                    <div className="text-xs text-zinc-400 mt-0.5">
                      Desktop v{appVersion} · Electron + Web Audio 10-Band DSP
                    </div>
                  </div>
                </div>

                {/* In-App Software Updates Card (matching Audra Mobile) */}
                <div className="rounded-xl bg-black/25 border border-white/[0.08] p-4 space-y-3">
                  <div className="flex items-center justify-between gap-3 flex-wrap">
                    <div className="min-w-0">
                      <div className="text-sm font-bold text-white">App updates</div>
                      <div className="text-xs text-zinc-400 mt-0.5">
                        {updateState?.status === "CHECKING"
                          ? "Checking GitHub Releases…"
                          : updateState?.status === "DOWNLOADING" && updateState.info
                            ? `Downloading v${updateState.info.latestVersion} (${Math.round((updateState.progress || 0) * 100)}%)…`
                            : updateState?.status === "VERIFYING" && updateState.info
                              ? `Verifying v${updateState.info.latestVersion} package integrity…`
                              : updateState?.status === "READY_TO_INSTALL" && updateState.info
                                ? `Audra v${updateState.info.latestVersion} is ready to install`
                                : updateState?.info
                                  ? `Audra v${updateState.info.latestVersion} is available (installed: v${appVersion})`
                                  : updateState?.status === "UP_TO_DATE"
                                    ? `You're up to date on v${appVersion}`
                                    : updateState?.status === "ERROR"
                                      ? updateState.errorMessage || "Could not check for updates"
                                      : `Installed version v${appVersion} · Checks GitHub Releases automatically`}
                      </div>
                    </div>

                    <div className="flex items-center gap-2 shrink-0">
                      {updateState?.info && onOpenUpdateModal && (
                        <button
                          type="button"
                          onClick={onOpenUpdateModal}
                          className="px-3.5 py-1.5 rounded-full text-black text-xs font-bold flex items-center gap-1.5 hover:scale-[1.02] transition cursor-pointer"
                          style={{ backgroundColor: accentHex }}
                        >
                          <Download className="w-3.5 h-3.5" />
                          {updateState.status === "READY_TO_INSTALL"
                            ? "Install update"
                            : updateState.status === "DOWNLOADING"
                              ? "View progress"
                              : `Update to v${updateState.info.latestVersion}`}
                        </button>
                      )}
                      {onCheckForUpdates && (
                        <button
                          type="button"
                          disabled={
                            updateState?.status === "CHECKING" ||
                            updateState?.status === "DOWNLOADING" ||
                            updateState?.status === "VERIFYING"
                          }
                          onClick={() => void onCheckForUpdates()}
                          className="px-3.5 py-1.5 rounded-full bg-white/[0.08] hover:bg-white/[0.15] disabled:opacity-50 text-xs font-bold text-white flex items-center gap-1.5 transition cursor-pointer"
                        >
                          <RefreshCw
                            className={`w-3.5 h-3.5 ${updateState?.status === "CHECKING" ? "animate-spin" : ""}`}
                          />
                          {updateState?.status === "CHECKING" ? "Checking…" : "Check for updates"}
                        </button>
                      )}
                    </div>
                  </div>
                </div>

                <div className="rounded-xl bg-black/25 border border-white/[0.06] p-4 space-y-2 text-xs text-zinc-300">
                  <div className="flex justify-between">
                    <span className="text-zinc-400">Audio Engine</span>
                    <span className="font-semibold text-white">Dual-Deck 10-Band EQ + Haas Spatial</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-zinc-400">Cloud Sync</span>
                    <span className="font-semibold text-white">Supabase Realtime Phone ↔ PC</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-zinc-400">Offline Folder</span>
                    <span className="font-semibold text-white">Music\Audra</span>
                  </div>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
