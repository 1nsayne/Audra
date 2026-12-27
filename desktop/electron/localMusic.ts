import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import type { DesktopTrack } from "./ytmusic";

const AUDIO_EXTS = new Set([".flac", ".wav", ".mp3", ".m4a", ".opus", ".ogg", ".aac", ".webm"]);

const NON_MUSIC_PATH_REGEX =
  /(^|[\\/])(ringtones?|notifications?|alarms?|whatsapp\s*audio|voice\s*notes?|call\s*recordings?|recordings?|podcasts?|audiobooks?|telegram\s*audio|slack|discord\s*cache)([\\/]|$)/i;
const NON_MUSIC_FILE_REGEX = /^(ptt-|aud-\d{8}-wa|call_|voice[\s_-]?note|ringtone|notification|alarm)/i;

export interface LocalScanOptions {
  filterNonMusicAudio?: boolean;
  ignoreShortAudioSec?: number;
  skipNomediaFolders?: boolean;
}

interface ParsedAudioMeta {
  durationSec: number;
  replayGainTrackDb: number | null;
  replayGainAlbumDb: number | null;
}

function parseHeaderMetadata(fullPath: string, ext: string, fileSize: number): ParsedAudioMeta {
  let durationSec = 0;
  let replayGainTrackDb: number | null = null;
  let replayGainAlbumDb: number | null = null;

  try {
    const fd = fs.openSync(fullPath, "r");
    try {
      const readLen = Math.min(fileSize, 32768);
      const buf = Buffer.alloc(readLen);
      const bytesRead = fs.readSync(fd, buf, 0, readLen, 0);
      const slice = buf.subarray(0, bytesRead);

      // 1) Parse exact duration for WAV (RIFF) and FLAC (STREAMINFO)
      if (ext === ".wav" && bytesRead >= 44 && slice.toString("ascii", 0, 4) === "RIFF") {
        const byteRate = slice.readUInt32LE(28);
        if (byteRate > 0) {
          durationSec = Math.round(Math.max(0, fileSize - 44) / byteRate);
        }
      } else if (ext === ".flac" && bytesRead >= 42 && slice.toString("ascii", 0, 4) === "fLaC") {
        // STREAMINFO block begins at offset 8 (4-byte block header at 4..7)
        const b10 = slice[18];
        const b11 = slice[19];
        const b12 = slice[20];
        const sampleRate = (b10 << 12) | (b11 << 4) | (b12 >> 4);
        const totalSamplesHigh = b12 & 0x0f;
        const totalSamplesLow = slice.readUInt32BE(21);
        const totalSamples = totalSamplesHigh * 4294967296 + totalSamplesLow;
        if (sampleRate > 0 && totalSamples > 0) {
          durationSec = Math.round(totalSamples / sampleRate);
        }
      }

      // 2) Fallback duration estimate for compressed files (MP3/M4A/OGG/OPUS/AAC)
      if (durationSec <= 0 && fileSize > 0) {
        const estBytesPerSec = ext === ".flac" ? 110000 : ext === ".wav" ? 176400 : 24000;
        durationSec = Math.max(1, Math.round(fileSize / estBytesPerSec));
      }

      // 3) Scan ASCII/UTF-8 header bytes for ReplayGain Vorbis/ID3/iTunes tags
      const ascii = slice.toString("latin1");
      const trackMatch = /REPLAYGAIN_TRACK_GAIN[\x00=\s:]*([+-]?\d+(?:\.\d+)?)\s*dB?/i.exec(ascii);
      if (trackMatch) {
        const parsed = Number.parseFloat(trackMatch[1]);
        if (Number.isFinite(parsed)) replayGainTrackDb = parsed;
      }
      const albumMatch = /REPLAYGAIN_ALBUM_GAIN[\x00=\s:]*([+-]?\d+(?:\.\d+)?)\s*dB?/i.exec(ascii);
      if (albumMatch) {
        const parsed = Number.parseFloat(albumMatch[1]);
        if (Number.isFinite(parsed)) replayGainAlbumDb = parsed;
      }
    } finally {
      fs.closeSync(fd);
    }
  } catch {
    // ignore unreadable header
  }

  return { durationSec, replayGainTrackDb, replayGainAlbumDb };
}

export function scanLocalAudioFolder(
  folderPath: string,
  options: LocalScanOptions = {},
  maxFiles = 1500
): DesktopTrack[] {
  const results: DesktopTrack[] = [];
  if (!folderPath || !fs.existsSync(folderPath)) return results;

  const filterNonMusic = options.filterNonMusicAudio ?? true;
  const ignoreShortSec = Math.max(0, options.ignoreShortAudioSec ?? 0);
  const skipNomedia = options.skipNomediaFolders ?? true;

  const walk = (dir: string) => {
    if (results.length >= maxFiles) return;
    if (skipNomedia && dir !== folderPath && fs.existsSync(path.join(dir, ".nomedia"))) {
      return;
    }
    if (filterNonMusic && dir !== folderPath && NON_MUSIC_PATH_REGEX.test(dir)) {
      return;
    }
    let entries: fs.Dirent[];
    try {
      entries = fs.readdirSync(dir, { withFileTypes: true });
    } catch {
      return;
    }
    for (const entry of entries) {
      if (results.length >= maxFiles) break;
      const fullPath = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        if (!entry.name.startsWith(".")) walk(fullPath);
        continue;
      }
      const ext = path.extname(entry.name).toLowerCase();
      if (!AUDIO_EXTS.has(ext)) continue;
      if (filterNonMusic && NON_MUSIC_FILE_REGEX.test(entry.name)) continue;

      let fileSize = 0;
      try {
        fileSize = fs.statSync(fullPath).size;
      } catch {
        continue;
      }
      if (fileSize < 1024) continue;

      const meta = parseHeaderMetadata(fullPath, ext, fileSize);
      if (ignoreShortSec > 0 && meta.durationSec > 0 && meta.durationSec < ignoreShortSec) {
        continue;
      }

      const stem = path.basename(entry.name, ext).replace(/_/g, " ").trim();
      const dashIdx = stem.indexOf(" - ");
      const artist = dashIdx > 0 ? stem.slice(0, dashIdx).trim() : path.basename(path.dirname(fullPath));
      const title = dashIdx > 0 ? stem.slice(dashIdx + 3).trim() : stem;
      const album = path.basename(path.dirname(fullPath)) || "Local Library";
      const codec = ext.replace(".", "").toUpperCase();
      const isHiRes = ext === ".flac" || ext === ".wav";
      const id = "loc_" + crypto.createHash("sha1").update(fullPath).digest("hex").slice(0, 12);

      results.push({
        id,
        title: title || entry.name,
        artist: artist || "Local Artist",
        album,
        durationSec: meta.durationSec,
        source: "LOCAL",
        localPath: fullPath,
        youtubeVideoId: null,
        artworkUrl: null,
        codecLabel: isHiRes ? `${codec} · Lossless` : codec,
        isHiRes,
        replayGainTrackDb: meta.replayGainTrackDb,
        replayGainAlbumDb: meta.replayGainAlbumDb,
      });
    }
  };

  walk(folderPath);
  return results;
}
