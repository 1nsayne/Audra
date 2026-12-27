import React, { useState } from "react";
import {
  Library,
  Plus,
  PanelLeftClose,
  PanelLeftOpen,
  Heart,
  HardDrive,
  ListMusic,
  X,
  Radio,
  Disc3,
  Pin,
} from "lucide-react";
import type {
  ActiveCollectionView,
  AudraConnectSnapshot,
  ChartSection,
  CustomPlaylist,
  DesktopAccountsState,
  DesktopReleaseCard,
  DesktopTrack,
  NavTab,
  SpotifyPlaylistSummary,
} from "../types";
import { ArtworkImg } from "./UiPrimitives";
import { tr } from "../utils/i18n";

interface SidebarProps {
  collapsed: boolean;
  onToggleCollapse: () => void;
  activeTab: NavTab;
  activeCollectionId: string | null;
  likedTracks: DesktopTrack[];
  ytLikedSongs: DesktopTrack[];
  ytPlaylists: DesktopReleaseCard[];
  spotifyPlaylists: SpotifyPlaylistSummary[];
  localTracks: DesktopTrack[];
  customPlaylists: CustomPlaylist[];
  charts: ChartSection[];
  newReleases: DesktopReleaseCard[];
  recentArtists: { name: string; artworkUrl?: string | null }[];
  connectState: AudraConnectSnapshot | null;
  accounts: DesktopAccountsState;
  accentHex: string;
  showCachedSongsFolder?: boolean;
  cachedSongsCount?: number;
  appLanguage?: string;
  onOpenCachedSongs?: () => void;
  onSelectTab: (tab: NavTab) => void;
  onOpenCollection: (col: ActiveCollectionView) => void;
  onOpenRelease: (rel: DesktopReleaseCard) => void;
  onOpenSpotifyPlaylist: (pl: SpotifyPlaylistSummary) => void;
  onOpenArtistSearch: (artistName: string) => void;
  onCreatePlaylist: (name: string) => void;
  onOpenSignIn: () => void;
}

type LibFilter = "ALL" | "PLAYLISTS" | "LOCAL" | "ALBUMS" | "ARTISTS";

export const Sidebar: React.FC<SidebarProps> = ({
  collapsed,
  onToggleCollapse,
  activeTab,
  activeCollectionId,
  likedTracks,
  ytLikedSongs,
  ytPlaylists,
  spotifyPlaylists,
  localTracks,
  customPlaylists,
  charts,
  newReleases,
  recentArtists,
  connectState,
  accounts,
  accentHex,
  showCachedSongsFolder = false,
  cachedSongsCount = 0,
  appLanguage = "English",
  onOpenCachedSongs,
  onSelectTab,
  onOpenCollection,
  onOpenRelease,
  onOpenSpotifyPlaylist,
  onOpenArtistSearch,
  onCreatePlaylist,
  onOpenSignIn,
}) => {
  const isSignedIn = Boolean(
    accounts.audra || accounts.activeLocalProfile || accounts.youtube?.signedIn || accounts.spotify?.signedIn
  );
  const [filter, setFilter] = useState<LibFilter>("ALL");
  const [promoDismissed, setPromoDismissed] = useState(false);
  const [creating, setCreating] = useState(false);
  const [newName, setNewName] = useState("");

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = newName.trim();
    if (!trimmed) return;
    onCreatePlaylist(trimmed);
    setNewName("");
    setCreating(false);
  };

  if (collapsed) {
    return (
      <aside className="w-[74px] bg-[#121212] rounded-xl flex flex-col items-center py-3 gap-2 shrink-0 overflow-y-auto no-scrollbar">
        <button
          onClick={onToggleCollapse}
          className="w-11 h-11 rounded-full flex items-center justify-center text-zinc-400 hover:text-white hover:bg-white/[0.08] transition cursor-pointer"
          title="Expand Your Library"
        >
          <PanelLeftOpen className="w-5 h-5" />
        </button>

        <button
          onClick={() => {
            onToggleCollapse();
            setCreating(true);
          }}
          className="w-10 h-10 rounded-full flex items-center justify-center bg-[#1F1F1F] hover:bg-[#2A2A2A] text-zinc-300 hover:text-white transition cursor-pointer"
          title="Create Playlist"
        >
          <Plus className="w-4.5 h-4.5" />
        </button>

        <button
          onClick={() => onSelectTab("LIKED")}
          className={`w-12 h-12 rounded-lg bg-gradient-to-br from-indigo-600 via-violet-600 to-teal-300 flex items-center justify-center transition cursor-pointer ${
            activeTab === "LIKED" ? "ring-2 ring-white" : "opacity-90 hover:opacity-100"
          }`}
          title={`Liked Songs (${likedTracks.length})`}
        >
          <Heart className="w-5 h-5 text-white" fill="white" />
        </button>

        <button
          onClick={() => onSelectTab("LOCAL")}
          className={`w-12 h-12 rounded-lg bg-gradient-to-br from-emerald-700 to-zinc-900 border border-white/10 flex items-center justify-center transition cursor-pointer ${
            activeTab === "LOCAL" ? "ring-2 ring-white" : "opacity-90 hover:opacity-100"
          }`}
          title={`Local Hi-Res (${localTracks.length})`}
        >
          <HardDrive className="w-5 h-5 text-emerald-300" />
        </button>

        {customPlaylists.map((pl) => (
          <button
            key={pl.id}
            onClick={() =>
              onOpenCollection({
                id: pl.id,
                title: pl.name,
                subtitle: `Playlist · ${pl.tracks.length} songs`,
                type: "PLAYLIST",
                artworkUrl: pl.tracks[0]?.artworkUrl || null,
                tracks: pl.tracks,
                isEditable: true,
              })
            }
            className="w-12 h-12 rounded-lg overflow-hidden bg-[#242424] flex items-center justify-center hover:ring-2 hover:ring-white/40 transition cursor-pointer"
            title={pl.name}
          >
            {pl.tracks[0]?.artworkUrl ? (
              <img src={pl.tracks[0].artworkUrl} alt="" className="w-full h-full object-cover" />
            ) : (
              <ListMusic className="w-5 h-5 text-zinc-400" />
            )}
          </button>
        ))}

        {charts.map((c, idx) => (
          <button
            key={c.title}
            onClick={() =>
              onOpenCollection({
                id: `chart_${idx}`,
                title: c.title,
                subtitle: `Audra Charts · ${c.tracks.length} songs`,
                type: "CHART",
                artworkUrl: c.tracks[0]?.artworkUrl || null,
                tracks: c.tracks,
              })
            }
            className="w-12 h-12 rounded-lg overflow-hidden bg-[#242424] hover:ring-2 hover:ring-white/40 transition cursor-pointer"
            title={c.title}
          >
            {c.tracks[0]?.artworkUrl ? (
              <img src={c.tracks[0].artworkUrl} alt="" className="w-full h-full object-cover" />
            ) : (
              <Radio className="w-5 h-5 text-zinc-400 mx-auto" />
            )}
          </button>
        ))}
      </aside>
    );
  }

  return (
    <aside className="w-[286px] bg-[#121212] rounded-xl flex flex-col shrink-0 overflow-hidden">
      {/* Header: Your Library + Create + Collapse */}
      <div className="px-4 pt-3.5 pb-2.5 flex items-center justify-between gap-2">
        <button
          onClick={onToggleCollapse}
          className="flex items-center gap-2.5 text-[#B3B3B3] hover:text-white transition cursor-pointer"
          title="Collapse Your Library"
        >
          <Library className="w-5 h-5" />
          <span className="text-[15px] font-bold tracking-tight text-white">Your Library</span>
        </button>

        <div className="flex items-center gap-1">
          <button
            onClick={() => setCreating((v) => !v)}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-[#1F1F1F] hover:bg-[#2A2A2A] text-xs font-bold text-white transition cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" />
            Create
          </button>
          <button
            onClick={onToggleCollapse}
            className="w-7 h-7 rounded-full flex items-center justify-center text-zinc-400 hover:text-white hover:bg-white/[0.08] transition cursor-pointer"
            title="Collapse sidebar"
          >
            <PanelLeftClose className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Inline Create Playlist Input */}
      {creating && (
        <form onSubmit={handleCreate} className="px-3 pb-2.5 flex items-center gap-1.5">
          <input
            autoFocus
            type="text"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Escape") {
                setCreating(false);
                setNewName("");
              }
            }}
            placeholder="New playlist name..."
            className="flex-1 bg-[#242424] rounded-lg px-2.5 py-1.5 text-xs text-white placeholder-zinc-400 focus:outline-none focus:ring-1 focus:ring-white/50"
          />
          <button
            type="submit"
            className="px-2.5 py-1.5 rounded-lg bg-white text-black text-xs font-bold cursor-pointer"
          >
            Add
          </button>
        </form>
      )}

      {/* Filter Pills (mirroring Spotify's Playlists / Podcasts / Albums / Artists) */}
      <div className="px-3.5 pb-2.5 flex items-center gap-1.5 overflow-x-auto no-scrollbar">
        {(
          [
            { id: "PLAYLISTS", label: "Playlists" },
            { id: "LOCAL", label: "Local Hi-Res" },
            { id: "ALBUMS", label: "Albums" },
            { id: "ARTISTS", label: "Artists" },
          ] as { id: LibFilter; label: string }[]
        ).map((pill) => {
          const active = filter === pill.id;
          return (
            <button
              key={pill.id}
              onClick={() => setFilter(active ? "ALL" : pill.id)}
              className={`px-3 py-1.5 rounded-full text-xs font-medium whitespace-nowrap transition cursor-pointer ${
                active ? "bg-white text-black font-semibold" : "bg-[#232323] text-white hover:bg-[#2E2E2E]"
              }`}
            >
              {pill.label}
            </button>
          );
        })}
      </div>

      {/* Scrollable Library Content */}
      <div className="flex-1 overflow-y-auto px-2 pb-3 space-y-1">
        {/* Signature Promo Card — Sign in for Personalized Mixes OR Sync with Audra Mobile */}
        {!promoDismissed && filter === "ALL" && (
          <div className="relative mx-1.5 mb-2.5 rounded-xl bg-gradient-to-br from-[#372863] via-[#261D46] to-[#1A1629] p-3.5 overflow-hidden border border-white/[0.06]">
            <button
              onClick={() => setPromoDismissed(true)}
              className="absolute top-2.5 right-2.5 w-6 h-6 rounded-full flex items-center justify-center text-white/70 hover:text-white hover:bg-black/30 cursor-pointer"
              title="Dismiss"
            >
              <X className="w-3.5 h-3.5" />
            </button>
            <div className="text-[13px] font-bold text-white pr-5 leading-snug">
              {!isSignedIn
                ? "Sign in with Google"
                : connectState?.devices.length
                  ? `Connected to ${connectState.devices[0].name}`
                  : "Sync with Audra Mobile"}
            </div>
            <div className="text-[11.5px] text-zinc-200/80 mt-1 leading-relaxed pr-10">
              {!isSignedIn
                ? "Sync your likes, playlists, personalized mixes, and live playback between Phone & PC."
                : connectState?.devices.length
                  ? "Switch audio output & control volume seamlessly between your phone and PC."
                  : "Open Audra on your phone with the same Google account to switch sound seamlessly."}
            </div>
            <div className="mt-3 flex items-center justify-between">
              <button
                onClick={() => (!isSignedIn ? onOpenSignIn() : onSelectTab("CONNECT"))}
                className="px-3.5 py-1.5 rounded-full bg-white text-black text-xs font-bold hover:scale-105 transition cursor-pointer"
              >
                {!isSignedIn ? "Sign in" : connectState?.devices.length ? "Switch output" : "Open Connect"}
              </button>
            </div>
            <img
              src="./audra-logo.jpg"
              alt=""
              className="absolute -bottom-2 -right-2 w-14 h-14 rounded-full object-cover opacity-90 ring-2 ring-white/15 shadow-lg pointer-events-none"
            />
          </div>
        )}

        {/* Liked Songs */}
        {(filter === "ALL" || filter === "PLAYLISTS") && (
          <button
            onClick={() => onSelectTab("LIKED")}
            className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
              activeTab === "LIKED" ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
            }`}
          >
            <div className="w-12 h-12 rounded-md bg-gradient-to-br from-[#450AF5] via-[#6B3DF5] to-[#C4EFD9] flex items-center justify-center shrink-0">
              <Heart className="w-5 h-5 text-white" fill="white" />
            </div>
            <div className="min-w-0 flex-1">
              <div
                className="text-[14px] font-semibold truncate"
                style={{ color: activeTab === "LIKED" ? accentHex : "#FFFFFF" }}
              >
                Liked Songs
              </div>
              <div className="text-xs text-[#A7A7A7] flex items-center gap-1 truncate mt-0.5">
                <Pin className="w-3 h-3 shrink-0" style={{ color: accentHex }} />
                <span>Playlist · {likedTracks.length} songs</span>
              </div>
            </div>
          </button>
        )}

        {/* Local Hi-Res Audio */}
        {(filter === "ALL" || filter === "LOCAL") && (
          <button
            onClick={() => onSelectTab("LOCAL")}
            className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
              activeTab === "LOCAL" ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
            }`}
          >
            <div
              className="w-12 h-12 rounded-md border border-white/10 flex items-center justify-center shrink-0"
              style={{ background: `linear-gradient(135deg, ${accentHex}66 0%, #18181d 100%)` }}
            >
              <HardDrive className="w-5 h-5 text-white" />
            </div>
            <div className="min-w-0 flex-1">
              <div
                className="text-[14px] font-semibold truncate"
                style={{ color: activeTab === "LOCAL" ? accentHex : undefined }}
              >
                {tr(appLanguage, "localMusic")}
              </div>
              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">
                FLAC / WAV / MP3 · {localTracks.length} files
              </div>
            </div>
          </button>
        )}

        {/* Cached Songs Folder (shown when Storage -> Show cached songs folder is ON) */}
        {(filter === "ALL" || filter === "LOCAL") && showCachedSongsFolder && onOpenCachedSongs && (
          <button
            onClick={onOpenCachedSongs}
            className="w-full flex items-center gap-3 p-2 rounded-lg text-left hover:bg-white/[0.06] transition cursor-pointer"
          >
            <div className="w-12 h-12 rounded-md bg-white/[0.08] border border-white/10 flex items-center justify-center shrink-0">
              <Disc3 className="w-5 h-5" style={{ color: accentHex }} />
            </div>
            <div className="min-w-0 flex-1">
              <div className="text-[14px] font-semibold truncate text-white">
                {tr(appLanguage, "cachedSongs")}
              </div>
              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">
                {cachedSongsCount} cached streams on disk
              </div>
            </div>
          </button>
        )}

        {/* Synced YouTube Music Liked Songs */}
        {(filter === "ALL" || filter === "PLAYLISTS") && ytLikedSongs.length > 0 && (
          <button
            onClick={() =>
              onOpenCollection({
                id: "yt_liked_songs",
                title: "YT Music Liked Songs",
                subtitle: `${accounts.youtube?.name || "YouTube Music"} · ${ytLikedSongs.length} synced songs`,
                type: "PLAYLIST",
                artworkUrl: ytLikedSongs[0]?.artworkUrl || null,
                tracks: ytLikedSongs,
              })
            }
            className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
              activeTab === "COLLECTION" && activeCollectionId === "yt_liked_songs"
                ? "bg-white/[0.11]"
                : "hover:bg-white/[0.06]"
            }`}
          >
            <div className="w-12 h-12 rounded-md bg-gradient-to-br from-rose-600 to-red-900 flex items-center justify-center shrink-0">
              <Heart className="w-5 h-5 text-white" fill="white" />
            </div>
            <div className="min-w-0 flex-1">
              <div
                className="text-[14px] font-semibold truncate"
                style={{
                  color:
                    activeTab === "COLLECTION" && activeCollectionId === "yt_liked_songs"
                      ? accentHex
                      : "#FFFFFF",
                }}
              >
                YT Music Liked Songs
              </div>
              <div className="text-xs text-[#A7A7A7] truncate mt-0.5">
                Synced · {ytLikedSongs.length} songs
              </div>
            </div>
          </button>
        )}

        {/* Synced YouTube Music Account Playlists */}
        {(filter === "ALL" || filter === "PLAYLISTS") &&
          ytPlaylists.map((pl) => {
            const isSel = activeTab === "COLLECTION" && activeCollectionId === pl.id;
            return (
              <button
                key={pl.id}
                onClick={() => onOpenRelease(pl)}
                className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
                  isSel ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
                }`}
              >
                <div className="w-12 h-12 rounded-md overflow-hidden bg-[#282828] shrink-0">
                  <img src={pl.artworkUrl || "./audra-logo.jpg"} alt="" className="w-full h-full object-cover" />
                </div>
                <div className="min-w-0 flex-1">
                  <div className="text-[14px] font-semibold truncate" style={{ color: isSel ? accentHex : "#FFFFFF" }}>
                    {pl.title}
                  </div>
                  <div className="text-xs text-[#A7A7A7] truncate mt-0.5">YouTube Music · {pl.subtitle}</div>
                </div>
              </button>
            );
          })}

        {/* Synced Spotify Account Playlists */}
        {(filter === "ALL" || filter === "PLAYLISTS") &&
          spotifyPlaylists.map((pl) => {
            const isSel = activeTab === "COLLECTION" && activeCollectionId === pl.id;
            return (
              <button
                key={pl.id}
                onClick={() => onOpenSpotifyPlaylist(pl)}
                className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
                  isSel ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
                }`}
              >
                <div className="w-12 h-12 rounded-md overflow-hidden bg-[#1DB954]/20 shrink-0">
                  <img src={pl.artworkUrl || "./audra-logo.jpg"} alt="" className="w-full h-full object-cover" />
                </div>
                <div className="min-w-0 flex-1">
                  <div className="text-[14px] font-semibold truncate" style={{ color: isSel ? accentHex : "#FFFFFF" }}>
                    {pl.title}
                  </div>
                  <div className="text-xs text-[#A7A7A7] truncate mt-0.5">{pl.subtitle}</div>
                </div>
              </button>
            );
          })}

        {/* User Custom Playlists */}
        {(filter === "ALL" || filter === "PLAYLISTS") &&
          customPlaylists.map((pl) => {
            const isSel = activeTab === "COLLECTION" && activeCollectionId === pl.id;
            return (
              <button
                key={pl.id}
                onClick={() =>
                  onOpenCollection({
                    id: pl.id,
                    title: pl.name,
                    subtitle: `Playlist · Audra · ${pl.tracks.length} songs`,
                    type: "PLAYLIST",
                    artworkUrl: pl.tracks[0]?.artworkUrl || null,
                    tracks: pl.tracks,
                    isEditable: true,
                  })
                }
                className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
                  isSel ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
                }`}
              >
                <div className="w-12 h-12 rounded-md overflow-hidden bg-[#282828] flex items-center justify-center shrink-0">
                  {pl.tracks[0]?.artworkUrl ? (
                    <ArtworkImg src={pl.tracks[0].artworkUrl} alt="" className="w-full h-full object-cover" />
                  ) : (
                    <ListMusic className="w-5 h-5 text-zinc-400" />
                  )}
                </div>
                <div className="min-w-0 flex-1">
                  <div
                    className="text-[14px] font-semibold truncate"
                    style={{ color: isSel ? accentHex : "#FFFFFF" }}
                  >
                    {pl.name}
                  </div>
                  <div className="text-xs text-[#A7A7A7] truncate mt-0.5">
                    Playlist · {pl.tracks.length} songs
                  </div>
                </div>
              </button>
            );
          })}

        {/* Live Charts in Library */}
        {(filter === "ALL" || filter === "PLAYLISTS") &&
          charts.map((c, idx) => {
            const colId = `chart_${idx}`;
            const isSel = activeTab === "COLLECTION" && activeCollectionId === colId;
            return (
              <button
                key={c.title}
                onClick={() =>
                  onOpenCollection({
                    id: colId,
                    title: c.title,
                    subtitle: `Audra Charts · ${c.tracks.length} songs`,
                    type: "CHART",
                    artworkUrl: c.tracks[0]?.artworkUrl || null,
                    tracks: c.tracks,
                  })
                }
                className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
                  isSel ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
                }`}
              >
                <div className="w-12 h-12 rounded-md overflow-hidden bg-[#282828] shrink-0 relative">
                  {c.tracks[0]?.artworkUrl ? (
                    <img src={c.tracks[0].artworkUrl} alt="" className="w-full h-full object-cover" />
                  ) : (
                    <Radio className="w-5 h-5 text-zinc-400 m-3.5" />
                  )}
                  <img
                    src="./audra-logo.jpg"
                    alt=""
                    className="absolute top-1 left-1 w-3.5 h-3.5 rounded-full object-cover ring-1 ring-black/60"
                  />
                </div>
                <div className="min-w-0 flex-1">
                  <div
                    className="text-[14px] font-semibold truncate"
                    style={{ color: isSel ? accentHex : "#FFFFFF" }}
                  >
                    {c.title}
                  </div>
                  <div className="text-xs text-[#A7A7A7] truncate mt-0.5">Playlist · Made by Audra</div>
                </div>
              </button>
            );
          })}

        {/* Albums / New Releases */}
        {(filter === "ALL" || filter === "ALBUMS") &&
          newReleases.slice(0, 6).map((rel) => {
            const isSel = activeTab === "COLLECTION" && activeCollectionId === rel.id;
            return (
              <button
                key={rel.id}
                onClick={() => onOpenRelease(rel)}
                className={`w-full flex items-center gap-3 p-2 rounded-lg text-left transition cursor-pointer ${
                  isSel ? "bg-white/[0.11]" : "hover:bg-white/[0.06]"
                }`}
              >
                <div className="w-12 h-12 rounded-md overflow-hidden bg-[#282828] shrink-0 flex items-center justify-center">
                  {rel.artworkUrl ? (
                    <img src={rel.artworkUrl} alt="" className="w-full h-full object-cover" />
                  ) : (
                    <Disc3 className="w-5 h-5 text-zinc-400" />
                  )}
                </div>
                <div className="min-w-0 flex-1">
                  <div
                    className="text-[14px] font-semibold truncate"
                    style={{ color: isSel ? accentHex : "#FFFFFF" }}
                  >
                    {rel.title}
                  </div>
                  <div className="text-xs text-[#A7A7A7] truncate mt-0.5">Album · {rel.subtitle}</div>
                </div>
              </button>
            );
          })}

        {/* Artists */}
        {(filter === "ALL" || filter === "ARTISTS") &&
          recentArtists.slice(0, 6).map((artist) => (
            <button
              key={artist.name}
              onClick={() => onOpenArtistSearch(artist.name)}
              className="w-full flex items-center gap-3 p-2 rounded-lg text-left hover:bg-white/[0.06] transition cursor-pointer"
            >
              <div className="w-12 h-12 rounded-full overflow-hidden bg-[#282828] shrink-0 flex items-center justify-center">
                {artist.artworkUrl ? (
                  <img src={artist.artworkUrl} alt="" className="w-full h-full object-cover" />
                ) : (
                  <span className="text-sm font-bold text-zinc-300">{artist.name.slice(0, 2).toUpperCase()}</span>
                )}
              </div>
              <div className="min-w-0 flex-1">
                <div className="text-[14px] font-semibold text-white truncate">{artist.name}</div>
                <div className="text-xs text-[#A7A7A7] truncate mt-0.5">Artist</div>
              </div>
            </button>
          ))}
      </div>
    </aside>
  );
};
