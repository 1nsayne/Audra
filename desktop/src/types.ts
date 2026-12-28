export interface DesktopTrack {
  id: string;
  title: string;
  artist: string;
  album: string;
  durationSec: number;
  source: "YOUTUBE_MUSIC" | "LOCAL";
  youtubeVideoId?: string | null;
  streamUrl?: string | null;
  localPath?: string | null;
  artworkUrl?: string | null;
  codecLabel: string;
  bitrateKbps?: number;
  sampleRateHz?: number;
  isHiRes?: boolean;
  isVideo?: boolean;
  replayGainTrackDb?: number | null;
  replayGainAlbumDb?: number | null;
  downloadedPath?: string | null;
}

export interface DesktopLyricLine {
  timeSec: number;
  text: string;
}

export interface DesktopReleaseCard {
  id: string;
  title: string;
  subtitle: string;
  artworkUrl: string | null;
  browseId: string;
}

export interface DesktopPersonalizedHome {
  quickPicks: DesktopTrack[];
  mixes: DesktopReleaseCard[];
  playlists: DesktopReleaseCard[];
  likedSongs: DesktopTrack[];
}

export interface SpotifyPlaylistSummary {
  id: string;
  spotifyPlaylistId: string;
  title: string;
  subtitle: string;
  artworkUrl: string | null;
  trackCount: number;
}

export interface LocalUserProfile {
  id: string;
  name: string;
  avatarColor: string;
  favoriteArtists: string[];
  createdAt: number;
}

export interface AudraCloudAccount {
  userId: string;
  email: string;
  displayName: string;
  avatarColor: string;
  avatarUrl?: string | null;
  favoriteArtists: string[];
}

export interface DesktopAccountsState {
  audra: AudraCloudAccount | null;
  youtube: { signedIn: boolean; name: string; email: string; avatarUrl: string | null } | null;
  spotify: { signedIn: boolean; name: string; avatarUrl: string | null } | null;
  localProfiles?: LocalUserProfile[];
  activeLocalProfile?: LocalUserProfile | null;
}

export interface DesktopArtistSpotlight {
  name: string;
  subtitle: string;
  avatarUrl: string | null;
  description: string;
  topTracks: DesktopTrack[];
  genres?: string[];
  country?: string;
  similarArtists?: Array<{ name: string; artworkUrl: string | null; source: "Last.fm" | "Deezer" }>;
  sourceLabel?: string;
}

export interface DeezerDiscoveryBundle {
  trendingTracks: DesktopTrack[];
  topAlbums: DesktopReleaseCard[];
  genres: Array<{ id: string; name: string; pictureUrl: string | null }>;
}

export interface ChartSection {
  title: string;
  tracks: DesktopTrack[];
}

export interface CustomPlaylist {
  id: string;
  name: string;
  description: string;
  tracks: DesktopTrack[];
  createdAt: number;
}

export interface ActiveCollectionView {
  id: string;
  title: string;
  subtitle: string;
  type: "PLAYLIST" | "ALBUM" | "MIX" | "RADIO" | "LIKED" | "LOCAL" | "CHART";
  artworkUrl?: string | null;
  accentColor?: string;
  tracks: DesktopTrack[];
  loading?: boolean;
  isEditable?: boolean;
}

export interface AudraConnectPeer {
  deviceId: string;
  name: string;
  type: "ANDROID" | "WINDOWS" | "DESKTOP";
  isActivePlayer: boolean;
  transport: "OFFLINE" | "RELAY" | "LAN_WIFI";
  lanHost?: string | null;
  lanPort: number;
  volume: number;
  nowPlayingTitle?: string | null;
  nowPlayingArtist?: string | null;
  lastSeenMs: number;
}

export interface AudraConnectSnapshot {
  isPaired: boolean;
  pairCode: string;
  formattedPairCode: string;
  pairUri: string;
  qrDataUrl: string;
  myDeviceId: string;
  myDeviceName: string;
  lanHost: string;
  lanPort: number;
  transport: "OFFLINE" | "RELAY" | "LAN_WIFI";
  lanConnected: boolean;
  relayConnected: boolean;
  devices: AudraConnectPeer[];
  activeDeviceId: string | null;
  activeDeviceName: string | null;
  remoteIsPlaying: boolean;
  remoteVolume: number;
  statusText: string;
}

export type RepeatMode = "OFF" | "ALL" | "ONE";
export type VisualMode = "VINYL" | "CLASSIC_VINYL" | "CD" | "CASSETTE" | "SPECTRUM" | "ARTWORK";
export type NavTab =
  | "HOME"
  | "SEARCH"
  | "EXPLORE"
  | "COLLECTION"
  | "ARTIST"
  | "LOCAL"
  | "LIKED"
  | "CONNECT"
  | "SETTINGS";

export type DesktopUpdateStatus =
  | "IDLE"
  | "CHECKING"
  | "UP_TO_DATE"
  | "AVAILABLE"
  | "DOWNLOADING"
  | "VERIFYING"
  | "READY_TO_INSTALL"
  | "INSTALLING"
  | "ERROR";

export interface DesktopWhatsNewItem {
  title: string;
  detail: string;
}

export interface DesktopUpdateInfo {
  latestVersion: string;
  tagName: string;
  releaseTitle: string;
  downloadUrl: string;
  fileName: string;
  sizeBytes: number;
  sha256Url: string | null;
  releaseHtmlUrl: string;
  summaryHeadline: string;
  whatsNewItems: DesktopWhatsNewItem[];
  combinedReleaseCount: number;
  isPortableBuild: boolean;
}

export interface DesktopUpdateState {
  status: DesktopUpdateStatus;
  currentVersion: string;
  info: DesktopUpdateInfo | null;
  downloadedBytes: number;
  totalBytes: number;
  progress: number;
  downloadedFilePath: string | null;
  errorMessage: string | null;
  lastCheckedAt: number | null;
}
export type RightPanelTab = "NOW_PLAYING" | "QUEUE" | "DEVICES";
export type DesktopAccentKey =
  | "DYNAMIC"
  | "CUSTOM"
  | "EMERALD"
  | "CRIMSON"
  | "CYAN"
  | "VIOLET"
  | "AMBER"
  | "MONO";
export type ReplayGainMode = "OFF" | "TRACK" | "ALBUM" | "SMART";
export type AutomixPerfMode = "BATTERY" | "BALANCED" | "HIGH";
export type DesktopThemeMode = "AMOLED" | "DARK" | "LIGHT";
export type PlayerBgStyle =
  | "GRADIENT"
  | "BLURRED_ART"
  | "REACTIVE"
  | "SPOTLIGHT"
  | "SUBTLE"
  | "SOLID";
export type TonearmStyle = "REALISTIC" | "CLASSIC" | "MINIMAL" | "NONE";
export type TonearmColorStyle = "SILVER" | "STEALTH" | "GOLD" | "COPPER" | "ACCENT";
export type PlayerParticleEffect = "NONE" | "SPARKLES" | "EMBERS" | "COSMIC" | "PETALS";
export type ArtworkCornerStyle = "ROUNDED" | "SQUARE" | "CIRCULAR";
export type DesktopUiDensity = "COMPACT" | "COMFORTABLE" | "SPACIOUS";
export type DesktopAppFont =
  | "SYSTEM"
  | "YT_MUSIC"
  | "APPLE_MUSIC"
  | "SPOTIFY"
  | "EDITORIAL"
  | "STUDIO_MONO";
export type LyricsTextSize = "SMALL" | "MEDIUM" | "LARGE";
export type LyricsHighlightStyle = "BRIGHT" | "ACCENT_GLOW" | "PILL";

export interface DesktopSettings {
  // Streaming & Downloads & Lossless Audio
  streamingQuality: "LOSSLESS" | "HIGH" | "MEDIUM" | "LOW";
  downloadQuality: "LOSSLESS" | "HIGH" | "NORMAL";
  losslessAudioEnabled: boolean;
  lossyFallbackEnabled: boolean;
  losslessPreferOpusDownloads: boolean;
  losslessInternetArchiveEnabled: boolean;
  pcLanServerEnabled: boolean;
  jellyfinEnabled: boolean;
  jellyfinServerUrl: string;
  jellyfinUserId: string;
  jellyfinUserName: string;
  jellyfinAccessToken: string;
  tidalClientId: string;
  tidalAccessToken: string;
  tidalRefreshToken: string;
  tidalUserName: string;
  subsonicEnabled: boolean;
  subsonicServerUrl: string;
  subsonicUsername: string;
  subsonicPassword: string;
  fileFolderTemplate: string;
  playlistTemplate: string;
  keepPlaylistsUpdated: boolean;
  downloadLikedSongs: boolean;
  // Playback
  audioOutputDeviceId: string;
  gaplessPlayback: boolean;
  replayGainMode: ReplayGainMode;
  playResetsShuffle: boolean;
  continueToNextAlbum: boolean;
  crossfadeSec: number;
  fadeOnPlayPauseMs: number;
  automixEnabled: boolean;
  automixPerformance: AutomixPerfMode;
  skipSilence: boolean;
  fadeOutBeforePausing: boolean;
  spatialAudio: boolean;
  // Content Preferences
  preferMusicOnly: boolean;
  hideVideosFromHome: boolean;
  squareVideoThumbnails: boolean;
  // Appearance & Lyrics
  themeMode: DesktopThemeMode;
  customAccentHex: string;
  playerBgStyle: PlayerBgStyle;
  tonearmStyle: TonearmStyle;
  tonearmColor: TonearmColorStyle;
  playerParticles: PlayerParticleEffect;
  artworkCornerStyle: ArtworkCornerStyle;
  uiDensity: DesktopUiDensity;
  appFont: DesktopAppFont;
  lyricsTextSize: LyricsTextSize;
  lyricsHighlightStyle: LyricsHighlightStyle;
  reduceAnimation: boolean;
  reduceDynamicBlur: boolean;
  disableBlendEffects: boolean;
  fullScreenCovers: boolean;
  artworkMeshBackground: boolean;
  showTotalDuration: boolean;
  syncedLyricsEnabled: boolean;
  hideLyricsPreview: boolean;
  blurUnfocusedLyrics: boolean;
  autoRomanizeLyrics: boolean;
  // Performance
  highPerformanceMode: boolean;
  // Local Music
  filterNonMusicAudio: boolean;
  ignoreShortAudioSec: number;
  skipNomediaFolders: boolean;
  // Storage
  showCachedSongsFolder: boolean;
  songCacheLimitMb: number;
  // Data
  workOutGenres: boolean;
  lastFmApiKey: string;
  // Misc
  playNextOnSwipe: boolean;
  dontRepeatSession: boolean;
  showQueueHistory: boolean;
  hideSongStatus: boolean;
  showStatsForNerds: boolean;
  // Language
  appLanguage: string;
}

export const DEFAULT_DESKTOP_SETTINGS: DesktopSettings = {
  streamingQuality: "LOSSLESS",
  downloadQuality: "LOSSLESS",
  losslessAudioEnabled: true,
  lossyFallbackEnabled: true,
  losslessPreferOpusDownloads: true,
  losslessInternetArchiveEnabled: true,
  pcLanServerEnabled: false,
  jellyfinEnabled: false,
  jellyfinServerUrl: "",
  jellyfinUserId: "",
  jellyfinUserName: "",
  jellyfinAccessToken: "",
  tidalClientId: "",
  tidalAccessToken: "",
  tidalRefreshToken: "",
  tidalUserName: "",
  subsonicEnabled: false,
  subsonicServerUrl: "",
  subsonicUsername: "",
  subsonicPassword: "",
  fileFolderTemplate: "{artist} - {title}",
  playlistTemplate: "{artist} - {title}",
  keepPlaylistsUpdated: false,
  downloadLikedSongs: false,
  audioOutputDeviceId: "default",
  gaplessPlayback: true,
  replayGainMode: "OFF",
  playResetsShuffle: false,
  continueToNextAlbum: false,
  crossfadeSec: 0,
  fadeOnPlayPauseMs: 0,
  automixEnabled: false,
  automixPerformance: "BALANCED",
  skipSilence: false,
  fadeOutBeforePausing: true,
  spatialAudio: false,
  preferMusicOnly: true,
  hideVideosFromHome: false,
  squareVideoThumbnails: false,
  themeMode: "AMOLED",
  customAccentHex: "#1ED760",
  playerBgStyle: "GRADIENT",
  tonearmStyle: "REALISTIC",
  tonearmColor: "SILVER",
  playerParticles: "NONE",
  artworkCornerStyle: "ROUNDED",
  uiDensity: "COMFORTABLE",
  appFont: "SYSTEM",
  lyricsTextSize: "MEDIUM",
  lyricsHighlightStyle: "BRIGHT",
  reduceAnimation: false,
  reduceDynamicBlur: false,
  disableBlendEffects: false,
  fullScreenCovers: false,
  artworkMeshBackground: true,
  showTotalDuration: true,
  syncedLyricsEnabled: true,
  hideLyricsPreview: false,
  blurUnfocusedLyrics: true,
  autoRomanizeLyrics: true,
  highPerformanceMode: false,
  filterNonMusicAudio: true,
  ignoreShortAudioSec: 30,
  skipNomediaFolders: true,
  showCachedSongsFolder: false,
  songCacheLimitMb: 512,
  workOutGenres: true,
  lastFmApiKey: "",
  playNextOnSwipe: false,
  dontRepeatSession: false,
  showQueueHistory: false,
  hideSongStatus: false,
  showStatsForNerds: true,
  appLanguage: "English",
};

export interface EqPreset {
  id: string;
  name: string;
  bands: number[];
}

export const EQ_FREQUENCIES = [31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000] as const;

export const EQ_PRESETS: EqPreset[] = [
  { id: "audiophile", name: "Audiophile", bands: [1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6] },
  { id: "flat", name: "Flat Reference", bands: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },
  { id: "bass", name: "Deep Bass", bands: [5.5, 4.5, 3.0, 1.0, 0, 0, 0.5, 1.2, 1.5, 1.0] },
  { id: "vocal", name: "Vocal Clarity", bands: [-1.0, -0.5, 0, 1.5, 3.2, 3.8, 2.6, 1.2, 0.4, 0] },
  { id: "late_night", name: "Late Night", bands: [2.2, 1.5, 0.5, 0, -0.5, 0.4, 0.8, -0.5, -1.2, -1.8] },
];

export const DESKTOP_ACCENTS: Record<DesktopAccentKey, { label: string; hex: string; glow: string }> = {
  DYNAMIC: { label: "Dynamic (Album)", hex: "#1ED760", glow: "rgba(30, 215, 96, 0.24)" },
  CUSTOM: { label: "Custom", hex: "#1ED760", glow: "rgba(30, 215, 96, 0.24)" },
  EMERALD: { label: "Audra Emerald", hex: "#1ED760", glow: "rgba(30, 215, 96, 0.22)" },
  CRIMSON: { label: "Studio Crimson", hex: "#FF3B6B", glow: "rgba(255, 59, 107, 0.22)" },
  CYAN: { label: "Hi-Res Cyan", hex: "#38BDF8", glow: "rgba(56, 189, 248, 0.22)" },
  VIOLET: { label: "Midnight Violet", hex: "#A78BFA", glow: "rgba(167, 139, 250, 0.24)" },
  AMBER: { label: "Warm Analog", hex: "#F59E0B", glow: "rgba(245, 158, 11, 0.22)" },
  MONO: { label: "Studio Mono", hex: "#F4F4F6", glow: "rgba(244, 244, 246, 0.18)" },
};

export const AUDRA_MOODS = [
  { id: "energize", label: "Energize", query: "upbeat pop hits energize", color: "#E11D48" },
  { id: "relax", label: "Relax", query: "chill indie acoustic relax", color: "#0EA5E9" },
  { id: "focus", label: "Focus", query: "lofi beats instrumental focus", color: "#8B5CF6" },
  { id: "opm", label: "OPM Hits", query: "OPM top hits philippines", color: "#10B981" },
  { id: "workout", label: "Workout", query: "hype hip hop workout bangers", color: "#F97316" },
  { id: "late_night", label: "Late Night", query: "late night r&b chill vibes", color: "#6366F1" },
  { id: "sad", label: "Sad / Hugot", query: "opm hugot sad songs", color: "#64748B" },
  { id: "romance", label: "Romance", query: "romantic love songs acoustic", color: "#EC4899" },
] as const;

declare global {
  interface Window {
    audra: {
      minimize: () => Promise<void>;
      maximizeToggle: () => Promise<void>;
      isMaximized: () => Promise<boolean>;
      close: () => Promise<void>;
      setTheme: (mode: string) => Promise<void>;
      getAppVersion: () => Promise<string>;
      getProxyBaseUrl: () => Promise<string>;
      getUpdateState: () => Promise<DesktopUpdateState | null>;
      checkForUpdates: () => Promise<DesktopUpdateState | null>;
      downloadUpdate: () => Promise<DesktopUpdateState | null>;
      cancelUpdateDownload: () => Promise<DesktopUpdateState | null>;
      installUpdate: () => Promise<{ ok: boolean; error?: string }>;
      openUpdateReleasePage: () => Promise<void>;
      searchMusic: (query: string, preferMusicOnly?: boolean) => Promise<DesktopTrack[]>;
      findVerifiedTrack: (title: string, artist: string, durationSec: number) => Promise<DesktopTrack | null>;
      fetchTopCharts: () => Promise<ChartSection[]>;
      fetchNewReleases: () => Promise<DesktopReleaseCard[]>;
      fetchCollectionTracks: (browseId: string) => Promise<DesktopTrack[]>;
      fetchArtistSpotlight: (artistName: string, lastFmApiKey?: string) => Promise<DesktopArtistSpotlight | null>;
      fetchSongRadio: (videoId: string) => Promise<DesktopTrack[]>;
      fetchDeezerDiscovery: () => Promise<DeezerDiscoveryBundle>;
      fetchTrackRecommendations: (title: string, artist: string, lastFmApiKey?: string) => Promise<DesktopTrack[]>;
      resolveStream: (videoId: string, forceRefresh?: boolean, maxBitrateKbps?: number) => Promise<any>;
      fetchLyrics: (
        title: string,
        artist: string,
        durationSec: number,
        youtubeVideoId?: string | null,
        localPath?: string | null
      ) => Promise<DesktopLyricLine[]>;
      getAccountsState: () => Promise<DesktopAccountsState>;
      cloudSignIn: (
        email: string,
        password: string
      ) => Promise<{ ok: boolean; error?: string; accounts?: DesktopAccountsState }>;
      cloudSignInGoogle: () => Promise<{ ok: boolean; error?: string; accounts?: DesktopAccountsState }>;
      cloudSignUp: (
        email: string,
        password: string,
        displayName: string,
        favoriteArtists?: string[]
      ) => Promise<{
        ok: boolean;
        needsEmailConfirm?: boolean;
        message?: string;
        error?: string;
        accounts?: DesktopAccountsState;
      }>;
      cloudSignOut: () => Promise<DesktopAccountsState>;
      cloudUpdateProfile: (
        displayName: string,
        favoriteArtists: string[],
        avatarColor?: string,
        avatarUrl?: string | null
      ) => Promise<{ ok: boolean; error?: string; accounts: DesktopAccountsState }>;
      cloudUploadAvatar: (
        base64Jpeg: string
      ) => Promise<{ ok: boolean; avatarUrl?: string; sizeBytes?: number; error?: string }>;
      cloudRemoveAvatar: () => Promise<{ ok: boolean }>;
      clearImageCache: () => Promise<{ ok: boolean; error?: string }>;
      clearSongCache: () => Promise<{ ok: boolean; freedMb?: number }>;
      setSongCacheLimit: (limitMb: number) => Promise<{ ok: boolean; limitMb: number }>;
      getCachedSongs: () => Promise<{
        items: Array<{ videoId: string; filePath: string; sizeBytes: number; codec: string; bitrateKbps: number }>;
        totalMb: number;
        folderPath: string;
      }>;
      openCacheFolder: () => Promise<{ ok: boolean }>;
      cloudClearRecents: () => Promise<{ ok: boolean }>;
      downloadTrack: (
        track: DesktopTrack,
        opts?: {
          quality?: "LOSSLESS" | "HIGH" | "NORMAL";
          lossyFallbackEnabled?: boolean;
          preferOpusDownloads?: boolean;
          jellyfin?: { serverUrl: string; userId: string; accessToken: string } | null;
          subsonic?: { serverUrl: string; username: string; password: string } | null;
          fileFolderTemplate?: string;
          playlistTemplate?: string;
          playlistName?: string;
          trackNumber?: number;
        }
      ) => Promise<{ ok: boolean; filePath?: string; sizeBytes?: number; error?: string }>;
      listDownloads: () => Promise<DesktopTrack[]>;
      openDownloadsFolder: () => Promise<{ ok: boolean; folderPath: string }>;
      testSubsonicServer: (cfg: {
        serverUrl: string;
        username: string;
        password: string;
      }) => Promise<{ ok: boolean; info?: string; error?: string }>;
      signInJellyfin: (
        serverUrl: string,
        username: string,
        password: string
      ) => Promise<{
        ok: boolean;
        serverUrl?: string;
        accessToken?: string;
        userId?: string;
        userName?: string;
        error?: string;
      }>;
      findJellyfinMatch: (
        cfg: { serverUrl: string; userId: string; accessToken: string },
        title: string,
        artist: string
      ) => Promise<DesktopTrack | null>;
      signInTidalOAuth: (clientId: string) => Promise<{
        ok: boolean;
        accessToken?: string;
        refreshToken?: string;
        displayName?: string;
        error?: string;
      }>;
      startPcLosslessServer: (pin?: string) => Promise<{
        running: boolean;
        url: string;
        pin: string;
        port: number;
        totalTracks: number;
        losslessTracks: number;
        serverName: string;
      }>;
      stopPcLosslessServer: () => Promise<{
        running: boolean;
        url: string;
        pin: string;
        port: number;
        totalTracks: number;
        losslessTracks: number;
        serverName: string;
      }>;
      getPcLosslessServerStatus: () => Promise<{
        running: boolean;
        url: string;
        pin: string;
        port: number;
        totalTracks: number;
        losslessTracks: number;
        serverName: string;
      }>;
      searchLossless: (
        query: string,
        opts?: {
          internetArchive?: boolean;
          jellyfin?: { serverUrl: string; userId: string; accessToken: string } | null;
          subsonic?: { serverUrl: string; username: string; password: string } | null;
        }
      ) => Promise<DesktopTrack[]>;
      findSubsonicMatch: (
        cfg: { serverUrl: string; username: string; password: string },
        title: string,
        artist: string
      ) => Promise<DesktopTrack | null>;
      getLosslessRadioTrack: (channelIndex?: number) => Promise<DesktopTrack>;
      exportDataJson: (
        jsonContent: string,
        defaultName?: string
      ) => Promise<{ ok: boolean; canceled?: boolean; filePath?: string }>;
      importDataJson: () => Promise<{ ok: boolean; canceled?: boolean; content?: string; error?: string }>;
      exportDiagnosticLog: (
        logText: string,
        defaultName?: string
      ) => Promise<{ ok: boolean; canceled?: boolean; filePath?: string }>;
      cloudPullLibrary: () => Promise<{ liked: any[]; playlists: any[]; recents: any[] } | null>;
      requestPhoneSignIn: () => Promise<{ ok: boolean; connectState?: AudraConnectSnapshot; error?: string }>;
      createLocalProfile: (
        name: string,
        favoriteArtists: string[],
        avatarColor?: string
      ) => Promise<DesktopAccountsState>;
      selectLocalProfile: (profileId: string) => Promise<DesktopAccountsState>;
      deleteLocalProfile: (profileId: string) => Promise<DesktopAccountsState>;
      signOutLocalProfile: () => Promise<DesktopAccountsState>;
      signOutYouTubeMusic: () => Promise<DesktopAccountsState>;
      fetchPersonalizedYtm: () => Promise<DesktopPersonalizedHome | null>;
      signInSpotify: () => Promise<{ ok: boolean; accounts?: DesktopAccountsState; canceled?: boolean }>;
      signOutSpotify: () => Promise<DesktopAccountsState>;
      fetchSpotifyPlaylists: () => Promise<SpotifyPlaylistSummary[]>;
      fetchSpotifyPlaylistTracks: (playlistId: string) => Promise<DesktopTrack[]>;
      importSpotifyLink: (rawUrl: string) => Promise<{ summary: SpotifyPlaylistSummary; tracks: DesktopTrack[] } | null>;
      pickLocalFolder: () => Promise<string | null>;
      scanLocalFolders: (
        folders: string[],
        options?: { filterNonMusicAudio?: boolean; ignoreShortAudioSec?: number; skipNomediaFolders?: boolean }
      ) => Promise<DesktopTrack[]>;
      getConnectState: () => Promise<AudraConnectSnapshot | null>;
      pairConnect: (code: string) => Promise<AudraConnectSnapshot>;
      regenerateConnectCode: () => Promise<AudraConnectSnapshot>;
      unpairConnect: () => Promise<AudraConnectSnapshot>;
      updateLocalConnectState: (state: any, broadcast?: boolean, forceRelay?: boolean) => Promise<void>;
      setLocalActiveDevice: () => Promise<void>;
      transferPlaybackTo: (targetDeviceId: string, snapshot: any) => Promise<void>;
      pullPlaybackToPc: () => Promise<void>;
      sendRemoteCommand: (targetDeviceId: string, action: string, extra?: any) => Promise<void>;
      syncFavorites: (tracks: any[]) => Promise<void>;
      sendLikeDelta: (track: any, isLiked: boolean) => Promise<void>;
      sendPlaylistUpsert: (playlist: any) => Promise<void>;
      sendPlaylistDelete: (playlistId: string) => Promise<void>;
      sendRecentTrack: (track: any) => Promise<void>;
      syncFullLibrary: (liked: any[], playlists: any[], recents: any[]) => Promise<void>;
      requestFullLibrarySync: () => Promise<void>;
      onConnectState: (cb: (state: AudraConnectSnapshot) => void) => () => void;
      onMaximizeChanged: (cb: (isMax: boolean) => void) => () => void;
      onRemoteStateUpdate: (cb: (payload: any) => void) => () => void;
      onTransferReceived: (cb: (payload: any) => void) => () => void;
      onPullRequested: (cb: (payload: { requesterId: string; requesterName: string }) => void) => () => void;
      onRemoteCommand: (cb: (payload: any) => void) => () => void;
      onFavoritesSynced: (cb: (tracks: any[]) => void) => () => void;
      onLikeDelta: (cb: (payload: { track: any; isLiked: boolean }) => void) => () => void;
      onPlaylistSynced: (cb: (payload: { playlist: any; replaceTracks: boolean }) => void) => () => void;
      onPlaylistDeleted: (cb: (playlistId: string) => void) => () => void;
      onRecentsSynced: (cb: (tracks: any[]) => void) => () => void;
      onLibrarySyncRequested: (cb: () => void) => () => void;
      onAccountSynced: (cb: (payload: { accounts: DesktopAccountsState; fromDeviceName: string }) => void) => () => void;
      onCloudAccountChanged: (cb: (accounts: DesktopAccountsState) => void) => () => void;
      onCloudLibraryLoaded: (cb: (bundle: { liked: any[]; playlists: any[]; recents: any[] }) => void) => () => void;
      onAccountLoginDenied: (cb: (payload: { fromDeviceName: string }) => void) => () => void;
      onMediaKey: (cb: (key: string) => void) => () => void;
      onUpdateState: (cb: (state: DesktopUpdateState) => void) => () => void;
    };
  }
}
