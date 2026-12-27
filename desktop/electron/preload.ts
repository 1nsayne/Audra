import { contextBridge, ipcRenderer } from "electron";

export const audraApi = {
  // Window controls
  minimize: () => ipcRenderer.invoke("window:minimize"),
  maximizeToggle: () => ipcRenderer.invoke("window:maximize"),
  close: () => ipcRenderer.invoke("window:close"),
  getProxyBaseUrl: (): Promise<string> => ipcRenderer.invoke("audio:proxyBase"),

  // YouTube Music & Lyrics
  searchMusic: (query: string) => ipcRenderer.invoke("ytm:search", query),
  findVerifiedTrack: (title: string, artist: string, durationSec: number) =>
    ipcRenderer.invoke("ytm:findVerified", title, artist, durationSec),
  fetchTopCharts: () => ipcRenderer.invoke("ytm:charts"),
  fetchNewReleases: () => ipcRenderer.invoke("ytm:newReleases"),
  fetchCollectionTracks: (browseId: string) => ipcRenderer.invoke("ytm:collection", browseId),
  fetchArtistSpotlight: (artistName: string) => ipcRenderer.invoke("ytm:artistSpotlight", artistName),
  fetchSongRadio: (videoId: string) => ipcRenderer.invoke("ytm:radio", videoId),
  resolveStream: (videoId: string, forceRefresh = false) =>
    ipcRenderer.invoke("ytm:resolveStream", videoId, forceRefresh),
  fetchLyrics: (title: string, artist: string, durationSec: number) =>
    ipcRenderer.invoke("ytm:lyrics", title, artist, durationSec),

  // Accounts & Personalized Feeds (Google External-Browser OAuth + Spotify)
  getAccountsState: () => ipcRenderer.invoke("auth:getState"),
  signInYouTubeMusic: () => ipcRenderer.invoke("auth:signInYtm"),
  cancelGoogleSignIn: () => ipcRenderer.invoke("auth:cancelGoogleSignIn"),
  saveGoogleOAuthConfig: (clientId: string, clientSecret: string) =>
    ipcRenderer.invoke("auth:saveGoogleOAuthConfig", clientId, clientSecret),
  importGoogleOAuthJson: () => ipcRenderer.invoke("auth:importGoogleOAuthJson"),
  openExternalUrl: (url: string) => ipcRenderer.invoke("auth:openExternal", url),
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
  scanLocalFolders: (folders: string[]) => ipcRenderer.invoke("local:scan", folders),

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

  // Event Subscriptions
  onConnectState: (cb: (state: any) => void) => {
    const handler = (_: any, payload: any) => cb(payload);
    ipcRenderer.on("connect:state", handler);
    return () => ipcRenderer.removeListener("connect:state", handler);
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
  onMediaKey: (cb: (key: string) => void) => {
    const handler = (_: any, key: string) => cb(key);
    ipcRenderer.on("media:key", handler);
    return () => ipcRenderer.removeListener("media:key", handler);
  },
};

contextBridge.exposeInMainWorld("audra", audraApi);
