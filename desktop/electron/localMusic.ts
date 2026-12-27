import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import type { DesktopTrack } from "./ytmusic";

const AUDIO_EXTS = new Set([".flac", ".wav", ".mp3", ".m4a", ".opus", ".ogg", ".aac", ".webm"]);

export function scanLocalAudioFolder(folderPath: string, maxFiles = 1500): DesktopTrack[] {
  const results: DesktopTrack[] = [];
  if (!folderPath || !fs.existsSync(folderPath)) return results;

  const walk = (dir: string) => {
    if (results.length >= maxFiles) return;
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
        durationSec: 0,
        source: "LOCAL",
        localPath: fullPath,
        youtubeVideoId: null,
        artworkUrl: null,
        codecLabel: isHiRes ? `${codec} · Lossless` : codec,
        isHiRes,
      });
    }
  };

  walk(folderPath);
  return results;
}
