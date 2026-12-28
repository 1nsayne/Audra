import { contextBridge, ipcRenderer } from "electron";

export const audraApi = {
  // Window controls
  minimize: () => ipcRenderer.invoke("window:minimize"),
  maximizeToggle: () => ipcRenderer.invoke("window:maximize"),
  isMaximized: (): Promise<boolean> => ipcRenderer.invoke("window:isMaximized"),
  close: () => ipcRenderer.invoke("window:close"),
  setTheme: (mode: string) => ipcRenderer.invoke("window:setTheme", mode),
  getAppVersion: (): Promise<string> => ipcRenderer.invoke("app:getVersion"),
  getProxyBaseUrl: (): Promise<string> => ipcRenderer.invoke("audio:proxyBase"),

  // In-App Updates (matching Audra Mobile)
  getUpdateState: () => ipcRenderer.invoke("update:getState"),
  checkForUpdates: () => ipcRenderer.invoke("update:check"),
  downloadUpdate: () => ipcRenderer.invoke("update:download"),
  cancelUpdateDownload: () => ipcRenderer.invoke("update:cancel"),
  installUpdate: () => ipcRenderer.invoke("update:install"),
  openUpdateReleasePage: () => ipcRenderer.invoke("update:openReleasePage"),

  // YouTube Music & Lyrics
  searchMusic: (query: string, preferMusicOnly = true) =>
    ipcRenderer.invoke("ytm:search", query, preferMusicOnly),
  findVerifiedTrack: (title: string, artist: string, durationSec: number) =>
    ipcRenderer.invoke("ytm:findVerified", title, artist, durationSec),
  fetchTopCharts: () => ipcRenderer.invoke("ytm:charts"),
  fetchNewReleases: () => ipcRenderer.invoke("ytm:newReleases"),
  fetchCollectionTracks: (browseId: string) => ipcRenderer.invoke("ytm:collection", browseId),
  fetchArtistSpotlight: (artistName: string, lastFmApiKey?: string) =>
    ipcRenderer.invoke("ytm:artistSpotlight", artistName, lastFmApiKey),
  fetchSongRadio: (videoId: string) => ipcRenderer.invoke("ytm:radio", videoId),
  fetchDeezerDiscovery: () => ipcRenderer.invoke("meta:deezerDiscovery"),
  fetchTrackRecommendations: (title: string, artist: string, lastFmApiKey?: string) =>
    ipcRenderer.invoke("meta:trackRecommendations", title, artist, lastFmApiKey),
  resolveStream: (videoId: string, forceRefresh = false, maxBitrateKbps = 99999) =>
    ipcRenderer.invoke("ytm:resolveStream", videoId, forceRefresh, maxBitrateKbps),
  fetchLyrics: (
    title: string,
    artist: string,
    durationSec: number,
    youtubeVideoId?: string | null,
    localPath?: string | null
  ) => ipcRenderer.invoke("ytm:lyrics", title, artist, durationSec, youtubeVideoId, localPath),

  // Accounts & Personalized Feeds (Spotify-Style Audra Cloud Account + Optional Spotify)
  getAccountsState: () => ipcRenderer.invoke("auth:getState"),
  cloudSignIn: (email: string, password: string) => ipcRenderer.invoke("auth:cloudSignIn", email, password),
  cloudSignInGoogle: () => ipcRenderer.invoke("auth:cloudSignInGoogle"),
  cloudSignUp: (email: string, password: string, displayName: string, favoriteArtists: string[] = []) =>
    ipcRenderer.invoke("auth:cloudSignUp", email, password, displayName, favoriteArtists),
  cloudSignOut: () => ipcRenderer.invoke("auth:cloudSignOut"),
  cloudUpdateProfile: (
    displayName: string,
    favoriteArtists: string[],
    avatarColor?: string,
    avatarUrl?: string | null
  ) => ipcRenderer.invoke("auth:cloudUpdateProfile", displayName, favoriteArtists, avatarColor, avatarUrl),
  cloudUploadAvatar: (base64Jpeg: string) => ipcRenderer.invoke("auth:cloudUploadAvatar", base64Jpeg),
  cloudRemoveAvatar: () => ipcRenderer.invoke("auth:cloudRemoveAvatar"),
  clearImageCache: () => ipcRenderer.invoke("storage:clearImageCache"),
  clearSongCache: () => ipcRenderer.invoke("storage:clearSongCache"),
  setSongCacheLimit: (limitMb: number) => ipcRenderer.invoke("storage:setSongCacheLimit", limitMb),
  getCachedSongs: () => ipcRenderer.invoke("storage:getCachedSongs"),
  openCacheFolder: () => ipcRenderer.invoke("storage:openCacheFolder"),
  cloudClearRecents: () => ipcRenderer.invoke("cloud:clearRecents"),
  downloadTrack: (track: any, opts?: any) => ipcRenderer.invoke("downloads:downloadTrack", track, opts),
  listDownloads: () => ipcRenderer.invoke("downloads:list"),
  openDownloadsFolder: () => ipcRenderer.invoke("downloads:openFolder"),
  testSubsonicServer: (cfg: { serverUrl: string; username: string; password: string }) =>
    ipcRenderer.invoke("lossless:testSubsonic", cfg),
  signInJellyfin: (serverUrl: string, username: string, password: string) =>
    ipcRenderer.invoke("lossless:signInJellyfin", serverUrl, username, password),
  findJellyfinMatch: (
    cfg: { serverUrl: string; userId: string; accessToken: string },
    title: string,
    artist: string
  ) => ipcRenderer.invoke("lossless:findJellyfinMatch", cfg, title, artist),
  signInTidalOAuth: (clientId: string) => ipcRenderer.invoke("lossless:signInTidalOAuth", clientId),
  startPcLosslessServer: (pin?: string) => ipcRenderer.invoke("lossless:startPcServer", pin),
  stopPcLosslessServer: () => ipcRenderer.invoke("lossless:stopPcServer"),
  getPcLosslessServerStatus: () => ipcRenderer.invoke("lossless:getPcServerStatus"),
  searchLossless: (
    query: string,
    opts?: {
      internetArchive?: boolean;
      jellyfin?: { serverUrl: string; userId: string; accessToken: string } | null;
      subsonic?: { serverUrl: string; username: string; password: string } | null;
    }
  ) => ipcRenderer.invoke("lossless:search", query, opts),
  findSubsonicMatch: (
    cfg: { serverUrl: string; username: string; password: string },
    title: string,
    artist: string
  ) => ipcRenderer.invoke("lossless:findSubsonicMatch", cfg, title, artist),
  getLosslessRadioTrack: (channelIndex = 0) => ipcRenderer.invoke("lossless:radioTrack", channelIndex),
  exportDataJson: (jsonContent: string, defaultName?: string) =>
    ipcRenderer.invoke("data:exportJson", jsonContent, defaultName),
  importDataJson: () => ipcRenderer.invoke("data:importJson"),
  exportDiagnosticLog: (logText: string, defaultName?: string) =>
    ipcRenderer.invoke("data:exportDiagnosticLog", logText, defaultName),
  cloudPullLibrary: () => ipcRenderer.invoke("auth:cloudPullLibrary"),
  requestPhoneSignIn: () => ipcRenderer.invoke("auth:requestPhoneSignIn"),
  createLocalProfile: (name: string, favoriteArtists: string[], avatarColor?: string) =>
    ipcRenderer.invoke("auth:createLocalProfile", name, favoriteArtists, avatarColor),
  selectLocalProfile: (profileId: string) => ipcRenderer.invoke("auth:selectLocalProfile", profileId),
  deleteLocalProfile: (profileId: string) => ipcRenderer.invoke("auth:deleteLocalProfile", profileId),
  signOutLocalProfile: () => ipcRenderer.invoke("auth:signOutLocalProfile"),
  signOutYouTubeMusic: () => ipcRenderer.invoke("auth:signOutYtm"),
  fetchPersonalizedYtm: () => ipcRenderer.invoke("auth:fetchYtmPersonal"),
  signInSpotify: () => ipcRenderer.invoke("auth:signInSpotify"),
  signOutSpotify: () => ipcRenderer.invoke("auth:signOutSpotify"),
  fetchSpotifyPlaylists: () => ipcRenderer.invoke("auth:fetchSpotifyPlaylists"),
  fetchSpotifyPlaylistTracks: (playlistId: string) =>
    ipcRenderer.invoke("auth:fetchSpotifyTracks", playlistId),
  importSpotifyLink: (rawUrl: string) => ipcRenderer.invoke("auth:importSpotifyLink", rawUrl),

  // Local Hi-Res Music
  pickLocalFolder: (): Promise<string | null> => ipcRenderer.invoke("local:pickFolder"),
  scanLocalFolders: (folders: string[], options?: any) => ipcRenderer.invoke("local:scan", folders, options),

  // Audra Connect (Spotify Connect–style Phone <-> PC Sync)
  getConnectState: () => ipcRenderer.invoke("connect:getState"),
  pairConnect: (code: string) => ipcRenderer.invoke("connect:pair", code),
  regenerateConnectCode: () => ipcRenderer.invoke("connect:regenerate"),
  unpairConnect: () => ipcRenderer.invoke("connect:unpair"),
  updateLocalConnectState: (state: any, broadcast = false, forceRelay = false) =>
    ipcRenderer.invoke("connect:updateLocalState", state, broadcast, forceRelay),
  setLocalActiveDevice: () => ipcRenderer.invoke("connect:setLocalActive"),
  transferPlaybackTo: (targetDeviceId: string, snapshot: any) =>
    ipcRenderer.invoke("connect:transfer", targetDeviceId, snapshot),
  pullPlaybackToPc: () => ipcRenderer.invoke("connect:pull"),
  sendRemoteCommand: (targetDeviceId: string, action: string, extra?: any) =>
    ipcRenderer.invoke("connect:command", targetDeviceId, action, extra || {}),
  syncFavorites: (tracks: any[]) => ipcRenderer.invoke("connect:syncFavorites", tracks),
  sendLikeDelta: (track: any, isLiked: boolean) => ipcRenderer.invoke("connect:sendLikeDelta", track, isLiked),
  sendPlaylistUpsert: (playlist: any) => ipcRenderer.invoke("connect:sendPlaylistUpsert", playlist),
  sendPlaylistDelete: (playlistId: string) => ipcRenderer.invoke("connect:sendPlaylistDelete", playlistId),
  sendRecentTrack: (track: any) => ipcRenderer.invoke("connect:sendRecentTrack", track),
  syncFullLibrary: (liked: any[], playlists: any[], recents: any[]) =>
    ipcRenderer.invoke("connect:syncFullLibrary", liked, playlists, recents),
  requestFullLibrarySync: () => ipcRenderer.invoke("connect:requestFullLibrarySync"),

  // Event Subscriptions
  onConnectState: (cb: (state: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:state", handler);
    return () => ipcRenderer.removeListener("connect:state", handler);
  },
  onMaximizeChanged: (cb: (isMax: boolean) => void) => {
    const handler = (_: any, isMax: boolean) => cb(isMax);
    ipcRenderer.on("window:maximizeChanged", handler);
    return () => ipcRenderer.removeListener("window:maximizeChanged", handler);
  },
  onRemoteStateUpdate: (cb: (payload: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:remoteState", handler);
    return () => ipcRenderer.removeListener("connect:remoteState", handler);
  },
  onTransferReceived: (cb: (payload: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:transfer", handler);
    return () => ipcRenderer.removeListener("connect:transfer", handler);
  },
  onPullRequested: (cb: (payload: { requesterId: string; requesterName: string }) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:pullRequest", handler);
    return () => ipcRenderer.removeListener("connect:pullRequest", handler);
  },
  onRemoteCommand: (cb: (payload: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:remoteCmd", handler);
    return () => ipcRenderer.removeListener("connect:remoteCmd", handler);
  },
  onFavoritesSynced: (cb: (tracks: any[]) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:favoritesSynced", handler);
    return () => ipcRenderer.removeListener("connect:favoritesSynced", handler);
  },
  onLikeDelta: (cb: (payload: { track: any; isLiked: boolean }) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:likeDelta", handler);
    return () => ipcRenderer.removeListener("connect:likeDelta", handler);
  },
  onPlaylistSynced: (cb: (payload: { playlist: any; replaceTracks: boolean }) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:playlistSynced", handler);
    return () => ipcRenderer.removeListener("connect:playlistSynced", handler);
  },
  onPlaylistDeleted: (cb: (playlistId: string) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:playlistDeleted", handler);
    return () => ipcRenderer.removeListener("connect:playlistDeleted", handler);
  },
  onRecentsSynced: (cb: (tracks: any[]) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:recentsSynced", handler);
    return () => ipcRenderer.removeListener("connect:recentsSynced", handler);
  },
  onLibrarySyncRequested: (cb: () => void) => {
    const handler = () => cb();
    ipcRenderer.on("connect:librarySyncRequested", handler);
    return () => ipcRenderer.removeListener("connect:librarySyncRequested", handler);
  },
  onAccountSynced: (cb: (payload: { accounts: any; fromDeviceName: string }) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("auth:accountSynced", handler);
    return () => ipcRenderer.removeListener("auth:accountSynced", handler);
  },
  onCloudAccountChanged: (cb: (accounts: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("auth:cloudAccountChanged", handler);
    return () => ipcRenderer.removeListener("auth:cloudAccountChanged", handler);
  },
  onCloudLibraryLoaded: (cb: (bundle: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("cloud:libraryLoaded", handler);
    return () => ipcRenderer.removeListener("cloud:libraryLoaded", handler);
  },
  onAccountLoginDenied: (cb: (payload: { fromDeviceName: string }) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("auth:accountDenied", handler);
    return () => ipcRenderer.removeListener("auth:accountDenied", handler);
  },
  onMediaKey: (cb: (key: string) => void) => {
    const handler = (_: any, key: string) => cb(key);
    ipcRenderer.on("media:key", handler);
    return () => ipcRenderer.removeListener("media:key", handler);
  },
  onUpdateState: (cb: (state: any) => void) => {
    const handler = (_: any, state: any) => cb(state);
    ipcRenderer.on("update:state", handler);
    return () => ipcRenderer.removeListener("update:state", handler);
  },
};

contextBridge.exposeInMainWorld("audra", audraApi);
