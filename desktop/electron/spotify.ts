import type { DesktopTrack } from "./ytmusic";

export interface SpotifyAccountProfile {
  name: string;
  avatarUrl: string | null;
}

export interface SpotifyPlaylistSummary {
  id: string;
  spotifyPlaylistId: string;
  title: string;
  subtitle: string;
  artworkUrl: string | null;
  trackCount: number;
}

const DESKTOP_UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36";

export async function fetchSpotifyAccessToken(spDc: string): Promise<string | null> {
  if (!spDc.trim()) return null;
  try {
    const res = await fetch(
      "https://open.spotify.com/get_access_token?reason=transport&productType=web_player",
      {
        headers: {
          Cookie: `sp_dc=${spDc.trim()}`,
          "User-Agent": DESKTOP_UA,
          Accept: "application/json",
          Referer: "https://open.spotify.com/",
        },
      }
    );
    if (!res.ok) return null;
    const json: any = await res.json();
    if (json?.isAnonymous) return null;
    return typeof json?.accessToken === "string" && json.accessToken.trim()
      ? json.accessToken.trim()
      : null;
  } catch {
    return null;
  }
}

export async function fetchSpotifyProfile(accessToken: string): Promise<SpotifyAccountProfile | null> {
  try {
    const res = await fetch("https://api.spotify.com/v1/me", {
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "User-Agent": DESKTOP_UA,
        Accept: "application/json",
      },
    });
    if (!res.ok) return null;
    const json: any = await res.json();
    const name = String(json?.display_name || json?.id || "Spotify User").trim();
    const avatarUrl = json?.images?.[0]?.url || null;
    return { name, avatarUrl };
  } catch {
    return null;
  }
}

export async function fetchSpotifyUserPlaylists(accessToken: string): Promise<SpotifyPlaylistSummary[]> {
  try {
    const res = await fetch("https://api.spotify.com/v1/me/playlists?limit=40", {
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "User-Agent": DESKTOP_UA,
        Accept: "application/json",
      },
    });
    if (!res.ok) return [];
    const json: any = await res.json();
    const items: any[] = json?.items || [];
    const out: SpotifyPlaylistSummary[] = [];
    for (const pl of items) {
      const pid = String(pl?.id || "").trim();
      const title = String(pl?.name || "").trim();
      if (!pid || !title) continue;
      const count = Number(pl?.tracks?.total) || 0;
      const owner = String(pl?.owner?.display_name || "Spotify").trim();
      out.push({
        id: `sp_pl_${pid}`,
        spotifyPlaylistId: pid,
        title,
        subtitle: `Spotify · ${owner} · ${count} songs`,
        artworkUrl: pl?.images?.[0]?.url || null,
        trackCount: count,
      });
    }
    return out;
  } catch {
    return [];
  }
}

export async function fetchSpotifyPlaylistTracks(
  playlistId: string,
  accessToken?: string | null
): Promise<DesktopTrack[]> {
  // 1) Official Spotify Web API when authenticated
  if (accessToken) {
    try {
      const res = await fetch(`https://api.spotify.com/v1/playlists/${playlistId}/tracks?limit=50`, {
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "User-Agent": DESKTOP_UA,
          Accept: "application/json",
        },
      });
      if (res.ok) {
        const json: any = await res.json();
        const items: any[] = json?.items || [];
        const tracks: DesktopTrack[] = [];
        for (const it of items) {
          const t = it?.track;
          if (!t?.id || !t?.name) continue;
          const artists = Array.isArray(t.artists)
            ? t.artists.map((a: any) => a?.name).filter(Boolean).join(", ")
            : "Spotify Artist";
          tracks.push({
            id: `sp_${t.id}`,
            title: String(t.name),
            artist: artists || "Spotify Artist",
            album: String(t.album?.name || "Spotify"),
            durationSec: Math.max(1, Math.round((Number(t.duration_ms) || 200_000) / 1000)),
            source: "YOUTUBE_MUSIC",
            youtubeVideoId: null,
            artworkUrl: t.album?.images?.[0]?.url || null,
            codecLabel: "OPUS · 160k",
            bitrateKbps: 160,
            sampleRateHz: 48000,
          });
        }
        if (tracks.length > 0) return tracks;
      }
    } catch {
      // fall through to public embed fallback
    }
  }

  // 2) Public Spotify embed fallback (zero auth needed for public playlists!)
  return fetchSpotifyFromEmbed("playlist", playlistId).then((r) => r?.tracks || []);
}

export async function importSpotifyLink(
  rawUrl: string
): Promise<{ summary: SpotifyPlaylistSummary; tracks: DesktopTrack[] } | null> {
  const m = rawUrl
    .trim()
    .match(/(?:https:\/\/open\.spotify\.com\/(?:intl-[a-z-]+\/)?|spotify:)(playlist|album)[/:]([a-zA-Z0-9]{15,30})/);
  const type = (m?.[1] as "playlist" | "album") || "playlist";
  const id = m?.[2] || (/^[a-zA-Z0-9]{22}$/.test(rawUrl.trim()) ? rawUrl.trim() : null);
  if (!id) return null;
  return fetchSpotifyFromEmbed(type, id);
}

async function fetchSpotifyFromEmbed(
  type: "playlist" | "album",
  id: string
): Promise<{ summary: SpotifyPlaylistSummary; tracks: DesktopTrack[] } | null> {
  try {
    const res = await fetch(`https://open.spotify.com/embed/${type}/${id}`, {
      headers: { "User-Agent": DESKTOP_UA },
    });
    if (!res.ok) return null;
    const html = await res.text();
    const match = html.match(/<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)<\/script>/);
    if (!match) return null;
    const root = JSON.parse(match[1]);
    const entity = root?.props?.pageProps?.state?.data?.entity;
    if (!entity) return null;

    const title = String(entity.name || "Spotify Playlist");
    const cover = entity?.coverArt?.sources?.[0]?.url || null;
    const trackList: any[] = entity.trackList || [];
    const tracks: DesktopTrack[] = [];
    for (let i = 0; i < trackList.length; i++) {
      const t = trackList[i];
      if (!t?.title) continue;
      const uri = String(t.uri || `spotify:track:${id}_${i}`);
      const tid = uri.split(":").pop() || `${id}_${i}`;
      tracks.push({
        id: `sp_${tid}`,
        title: String(t.title),
        artist: String(t.subtitle || "Spotify Artist").replace(/\u00A0/g, " ").trim(),
        album: title,
        durationSec: Math.max(1, Math.round((Number(t.duration) || 200_000) / 1000)),
        source: "YOUTUBE_MUSIC",
        youtubeVideoId: null,
        artworkUrl: type === "album" ? cover : null,
        codecLabel: "OPUS · 160k",
        bitrateKbps: 160,
        sampleRateHz: 48000,
      });
    }
    if (tracks.length === 0) return null;
    return {
      summary: {
        id: `sp_${type}_${id}`,
        spotifyPlaylistId: id,
        title,
        subtitle: `Spotify · ${tracks.length} songs`,
        artworkUrl: cover,
        trackCount: tracks.length,
      },
      tracks,
    };
  } catch {
    return null;
  }
}
