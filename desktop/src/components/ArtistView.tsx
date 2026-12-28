import React, { useState } from "react";
import { BadgeCheck, Play, Radio, Search, Shuffle, Clock } from "lucide-react";
import type { DesktopArtistSpotlight, DesktopTrack } from "../types";
import { ArtworkImg, HorizontalShelf } from "./UiPrimitives";

export interface ActiveArtistPage {
  name: string;
  spotlight: DesktopArtistSpotlight | null;
  tracks: DesktopTrack[];
  loading: boolean;
}

interface ArtistViewProps {
  artistPage: ActiveArtistPage;
  accentHex: string;
  onPlayAll: (tracks: DesktopTrack[], label: string) => void;
  onShuffleAll: (tracks: DesktopTrack[], label: string) => void;
  onStartRadio: (artistName: string, seed: DesktopTrack) => void;
  onSearchAll: (artistName: string) => void;
  onOpenArtist: (artistName: string) => void;
  renderTrackRow: (
    track: DesktopTrack,
    list: DesktopTrack[],
    label: string,
    idx: number
  ) => React.ReactNode;
}

export const ArtistView: React.FC<ArtistViewProps> = ({
  artistPage,
  accentHex,
  onPlayAll,
  onShuffleAll,
  onStartRadio,
  onSearchAll,
  onOpenArtist,
  renderTrackRow,
}) => {
  const [expandedTracks, setExpandedTracks] = useState(false);
  const { name, spotlight, tracks, loading } = artistPage;
  const displayName = spotlight?.name || name;
  const heroArt = spotlight?.avatarUrl || tracks[0]?.artworkUrl || null;
  const visibleTracks = expandedTracks ? tracks : tracks.slice(0, 8);

  return (
    <div className="space-y-7 pb-10">
      {/* Artist Hero Banner */}
      <div className="relative rounded-2xl overflow-hidden p-6 sm:p-7 bg-[#181818]/75 border border-white/[0.08]">
        <div
          className="absolute inset-0 pointer-events-none"
          style={{
            background: `linear-gradient(135deg, ${accentHex}29 0%, transparent 62%)`,
          }}
        />
        <div className="relative z-10 flex flex-col sm:flex-row items-start sm:items-end gap-6">
          <div className="w-36 h-36 sm:w-44 sm:h-44 rounded-full overflow-hidden bg-[#242424] shadow-2xl ring-2 ring-white/15 shrink-0">
            <ArtworkImg
              src={heroArt}
              alt={displayName}
              className="w-full h-full object-cover object-top"
            />
          </div>

          <div className="min-w-0 flex-1 space-y-2">
            <div className="inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-wider text-white/90">
              <BadgeCheck className="w-4 h-4 shrink-0" style={{ color: accentHex }} />
              <span>Artist</span>
              {spotlight?.country ? (
                <span className="text-zinc-400 font-semibold">· {spotlight.country}</span>
              ) : null}
            </div>

            <h1 className="text-3xl sm:text-5xl font-black tracking-tight text-white leading-tight break-words">
              {displayName}
            </h1>

            <div className="text-sm text-[#B3B3B3]">
              {spotlight?.subtitle ||
                (loading ? "Loading artist profile…" : `${tracks.length} songs available`)}
            </div>

            {spotlight?.genres && spotlight.genres.length > 0 && (
              <div className="flex flex-wrap gap-1.5 pt-1">
                {spotlight.genres.slice(0, 5).map((g) => (
                  <span
                    key={g}
                    className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-white/[0.1] text-zinc-200 capitalize"
                  >
                    {g}
                  </span>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Action Buttons */}
      <div className="flex items-center gap-3 flex-wrap">
        <button
          type="button"
          disabled={tracks.length === 0}
          onClick={() => onPlayAll(tracks, displayName)}
          className="w-13 h-13 rounded-full flex items-center justify-center hover:scale-105 disabled:opacity-40 transition cursor-pointer shadow-xl"
          style={{ backgroundColor: accentHex, color: "#000000" }}
          title={`Play ${displayName}`}
        >
          <Play className="w-6 h-6 ml-0.5" fill="currentColor" />
        </button>

        <button
          type="button"
          disabled={tracks.length === 0}
          onClick={() => onShuffleAll(tracks, displayName)}
          className="px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] disabled:opacity-40 text-xs font-bold text-white flex items-center gap-2 transition cursor-pointer"
        >
          <Shuffle className="w-4 h-4" />
          Shuffle
        </button>

        {tracks[0] && (
          <button
            type="button"
            onClick={() => onStartRadio(displayName, tracks[0])}
            className="px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold text-white flex items-center gap-2 transition cursor-pointer"
          >
            <Radio className="w-4 h-4" style={{ color: accentHex }} />
            Artist Radio
          </button>
        )}

        <button
          type="button"
          onClick={() => onSearchAll(displayName)}
          className="px-4 py-2 rounded-full bg-white/[0.06] hover:bg-white/[0.14] text-xs font-semibold text-zinc-300 hover:text-white flex items-center gap-2 transition cursor-pointer"
        >
          <Search className="w-3.5 h-3.5" />
          Search all songs
        </button>
      </div>

      {/* Popular Songs */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-extrabold tracking-tight text-white">Popular</h2>
          {tracks.length > 0 && (
            <span className="text-xs text-[#A7A7A7]">{tracks.length} tracks</span>
          )}
        </div>

        <div className="grid grid-cols-[32px_minmax(0,1fr)_auto] @md:grid-cols-[32px_minmax(0,1fr)_88px_auto] @lg:grid-cols-[36px_minmax(0,1.6fr)_minmax(0,1fr)_88px_auto] gap-3 px-3 pb-2 border-b border-white/10 text-xs font-semibold text-[#A7A7A7]">
          <span className="text-center">#</span>
          <span>Title</span>
          <span className="hidden @lg:block">Album</span>
          <span className="text-center hidden @md:block">Quality</span>
          <span className="flex justify-end pr-1">
            <Clock className="w-3.5 h-3.5" />
          </span>
        </div>

        {loading && tracks.length === 0 ? (
          <div className="flex items-center justify-center gap-2.5 text-sm text-[#A7A7A7] py-12">
            <div className="w-4 h-4 border-2 border-white/25 border-t-white rounded-full animate-spin" />
            <span>Loading songs by {displayName}…</span>
          </div>
        ) : tracks.length === 0 ? (
          <div className="rounded-xl bg-white/[0.03] border border-white/[0.07] py-10 px-5 text-center space-y-2">
            <div className="text-sm font-semibold text-white">No songs loaded yet for {displayName}</div>
            <button
              type="button"
              onClick={() => onSearchAll(displayName)}
              className="px-4 py-1.5 rounded-full text-xs font-bold text-black cursor-pointer"
              style={{ backgroundColor: accentHex }}
            >
              Search &ldquo;{displayName}&rdquo;
            </button>
          </div>
        ) : (
          <>
            <div className="space-y-0.5">
              {visibleTracks.map((t, idx) => renderTrackRow(t, tracks, displayName, idx))}
            </div>
            {tracks.length > 8 && (
              <button
                type="button"
                onClick={() => setExpandedTracks((v) => !v)}
                className="px-3 py-1.5 text-xs font-bold text-[#B3B3B3] hover:text-white transition cursor-pointer"
              >
                {expandedTracks ? "Show less" : `See more (${tracks.length - 8} more songs)`}
              </button>
            )}
          </>
        )}
      </section>

      {/* Fans Also Like (Similar Artists via Last.fm + Deezer) */}
      {spotlight?.similarArtists && spotlight.similarArtists.length > 0 && (
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-xl font-extrabold tracking-tight text-white">Fans also like</h2>
            <span className="text-[11px] font-semibold text-[#A7A7A7]">
              {spotlight.similarArtists.some((s) => s.source === "Last.fm")
                ? "Last.fm · Deezer"
                : "Deezer"}
            </span>
          </div>
          <HorizontalShelf>
            {spotlight.similarArtists.map((sim) => (
              <button
                key={sim.name}
                type="button"
                onClick={() => onOpenArtist(sim.name)}
                className="group w-[160px] shrink-0 p-3.5 rounded-xl bg-[#181818]/75 hover:bg-[#282828] transition text-left cursor-pointer space-y-3"
              >
                <div className="w-full aspect-square rounded-full overflow-hidden bg-[#242424] shadow-lg flex items-center justify-center">
                  {sim.artworkUrl ? (
                    <ArtworkImg
                      src={sim.artworkUrl}
                      alt={sim.name}
                      className="w-full h-full object-cover object-top group-hover:scale-105 transition duration-300"
                    />
                  ) : (
                    <span
                      className="text-3xl font-black text-black w-full h-full flex items-center justify-center"
                      style={{ backgroundColor: accentHex }}
                    >
                      {sim.name.slice(0, 1).toUpperCase()}
                    </span>
                  )}
                </div>
                <div className="min-w-0">
                  <div className="text-sm font-bold text-white truncate group-hover:underline">
                    {sim.name}
                  </div>
                  <div className="text-xs text-[#A7A7A7] mt-0.5">Artist</div>
                </div>
              </button>
            ))}
          </HorizontalShelf>
        </section>
      )}

      {/* About Artist Bio */}
      {spotlight?.description && (
        <section className="space-y-3">
          <h2 className="text-xl font-extrabold tracking-tight text-white">About</h2>
          <div className="rounded-2xl bg-[#181818]/75 border border-white/[0.06] p-5 space-y-2.5">
            <p className="text-sm text-[#D4D4D8] leading-relaxed whitespace-pre-line">
              {spotlight.description}
            </p>
            {spotlight.sourceLabel && (
              <div className="text-[11px] text-zinc-500 pt-1">
                Sources: {spotlight.sourceLabel}
              </div>
            )}
          </div>
        </section>
      )}
    </div>
  );
};
