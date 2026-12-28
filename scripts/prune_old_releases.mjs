#!/usr/bin/env node
/**
 * Prunes older Windows release installers in `desktop/release/`,
 * keeping only the newest 3 versions (current + last 2 versions).
 */
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const releaseDir = path.resolve(__dirname, "..", "desktop", "release");
const KEEP_VERSIONS = 3; // current + last 2 versions

if (!fs.existsSync(releaseDir)) process.exit(0);

const fileRegex = /^Audra-Windows-v(\d+)\.(\d+)\.(\d+)-.*\.(exe|blockmap)$/i;
const entries = fs.readdirSync(releaseDir);

const byVersion = new Map();
for (const name of entries) {
  const m = fileRegex.exec(name);
  if (!m) continue;
  const major = Number(m[1]);
  const minor = Number(m[2]);
  const patch = Number(m[3]);
  const key = `${major}.${minor}.${patch}`;
  const score = major * 1_000_000 + minor * 1_000 + patch;
  if (!byVersion.has(key)) byVersion.set(key, { key, score, files: [] });
  byVersion.get(key).files.push(name);
}

const sorted = Array.from(byVersion.values()).sort((a, b) => b.score - a.score);
const toDelete = sorted.slice(KEEP_VERSIONS);

let removedCount = 0;
let freedBytes = 0;
for (const group of toDelete) {
  for (const name of group.files) {
    const full = path.join(releaseDir, name);
    try {
      const st = fs.statSync(full);
      fs.unlinkSync(full);
      removedCount++;
      freedBytes += st.size;
    } catch {
      // ignore locked files
    }
  }
}

if (removedCount > 0) {
  console.log(
    `Pruned ${removedCount} old release file(s) across ${toDelete.length} version(s) (freed ${(freedBytes / (1024 * 1024)).toFixed(1)} MB; kept latest ${KEEP_VERSIONS} versions).`
  );
}
