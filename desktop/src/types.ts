export interface DesktopTrack {
  id: string;
  title: string;
  artist: string;
  album: string;
  durationSec: number;
  source: "YOUTUBE_MUSIC" | "LOCAL";
  youtubeVideoId?: string | null;
  localPath?: string | null;
  artworkUrl?: string | null;
  codecLabel: string;
  bitrateKbps?: number;
  sampleRateHz?: number;
  isHiRes?: boolean;
}

export interface DesktopLyricLine {
  timeSec: number;
  text: string;
}

export interface ChartSection {
  title: string;
  tracks: DesktopTrack[];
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
export type VisualMode = "VINYL" | "CD" | "SPECTRUM" | "ARTWORK";
export type NavTab = "HOME" | "SEARCH" | "LOCAL" | "LIKED" | "CONNECT";

export interface EqPreset {
  id: string;
  name: string;
  bands: number[]; // 10 bands: 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k
}

export const EQ_FREQUENCIES = [31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000] as const;

export const EQ_PRESETS: EqPreset[] = [
  { id: "audiophile", name: "Audiophile", bands: [1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6] },
  { id: "flat", name: "Flat Reference", bands: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },
  { id: "bass", name: "Deep Bass", bands: [5.5, 4.5, 3.0, 1.0, 0, 0, 0.5, 1.2, 1.5, 1.0] },
  { id: "vocal", name: "Vocal Clarity", bands: [-1.0, -0.5, 0, 1.5, 3.2, 3.8, 2.6, 1.2, 0.4, 0] },
  { id: "late_night", name: "Late Night", bands: [2.2, 1.5, 0.5, 0, -0.5, 0.4, 0.8, -0.5, -1.2, -1.8] },
];

declare global {
  interface Window {
    audra: {
      minimize: () => Promise<void>;
      maximizeToggle: () => Promise<void>;
      close: () => Promise<void>;
      getProxyBaseUrl: () => Promise<string>;
      searchMusic: (query: string) => Promise<DesktopTrack[]>;
      fetchTopCharts: () => Promise<ChartSection[]>;
      fetchSongRadio: (videoId: string) => Promise<DesktopTrack[]>;
      resolveStream: (videoId: string, forceRefresh?: boolean) => Promise<any>;
      fetchLyrics: (title: string, artist: string, durationSec: number) => Promise<DesktopLyricLine[]>;
      pickLocalFolder: () => Promise<string | null>;
      scanLocalFolders: (folders: string[]) => Promise<DesktopTrack[]>;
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
      onConnectState: (cb: (state: AudraConnectSnapshot) => void) => () => void;
      onRemoteStateUpdate: (cb: (payload: any) => void) => () => void;
      onTransferReceived: (cb: (payload: any) => void) => () => void;
      onPullRequested: (cb: (payload: { requesterId: string; requesterName: string }) => void) => () => void;
      onRemoteCommand: (cb: (payload: any) => void) => () => void;
      onFavoritesSynced: (cb: (tracks: any[]) => void) => () => void;
      onMediaKey: (cb: (key: string) => void) => () => void;
    };
  }
}
