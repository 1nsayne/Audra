#!/usr/bin/env node
/**
 * Audra Unified Version Bumper (Single Source of Truth)
 *
 * Keeps Android (version.properties), Windows Desktop (desktop/package.json &
 * desktop/package-lock.json) locked to clean SemVer MAJOR.MINOR.PATCH
 * (e.g. 1.3.3 -> 1.3.4 -> 1.3.5).
 *
 * Usage:
 *   node scripts/bump_version.mjs                     # +1 patch (default)
 *   node scripts/bump_version.mjs --patch             # +1 patch (1.3.3 -> 1.3.4)
 *   node scripts/bump_version.mjs --minor             # +1 minor (1.3.4 -> 1.4.0)
 *   node scripts/bump_version.mjs --major             # +1 major (1.3.4 -> 2.0.0)
 *   node scripts/bump_version.mjs --set 1.3.4         # set explicit version
 *   node scripts/bump_version.mjs --sync-only         # sync desktop files to version.properties
 *   node scripts/bump_version.mjs --print             # print current version (e.g. 1.3.3)
 *   node scripts/bump_version.mjs --check-bumped-since <git-ref>
 *       Exit 0 if current version.properties is strictly newer than <git-ref>,
 *       exit 1 otherwise. Used by .githooks/pre-commit & GitHub Actions to
 *       guarantee exactly +1 bump with zero double-bumping.
 *
 * Optional flags:
 *   --codename "Name"   Override VERSION_CODENAME
 *   --channel stable|beta|dev
 *   --quiet             Minimal output
 */

import fs from "node:fs";
import path from "node:path";
import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, "..");

const VERSION_PROPS_PATH = path.join(ROOT_DIR, "version.properties");
const DESKTOP_PKG_PATH = path.join(ROOT_DIR, "desktop", "package.json");
const DESKTOP_LOCK_PATH = path.join(ROOT_DIR, "desktop", "package-lock.json");

const ZERO_SHA_RE = /^0+$/;

function todayIso() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function computeSemVerCode(major, minor, patch) {
  return major * 10_000 + minor * 100 + patch;
}

function parseVersionProps(text) {
  const map = {};
  for (const rawLine of text.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith("#")) continue;
    const idx = line.indexOf("=");
    if (idx === -1) continue;
    const key = line.slice(0, idx).trim();
    const val = line.slice(idx + 1).trim();
    map[key] = val;
  }
  const major = Number.parseInt(map.VERSION_MAJOR ?? "1", 10);
  const minor = Number.parseInt(map.VERSION_MINOR ?? "0", 10);
  const patch = Number.parseInt(map.VERSION_PATCH ?? "0", 10);
  if (Number.isNaN(major) || Number.isNaN(minor) || Number.isNaN(patch)) {
    throw new Error("Invalid VERSION_MAJOR/MINOR/PATCH in version.properties");
  }
  const computedCode = computeSemVerCode(major, minor, patch);
  const parsedCode = Number.parseInt(map.VERSION_CODE ?? String(computedCode), 10);
  const code = Number.isNaN(parsedCode) ? computedCode : Math.max(parsedCode, computedCode);
  const channel = (map.VERSION_CHANNEL || "stable").toLowerCase();
  const codename = map.VERSION_CODENAME ?? "";
  const date = map.VERSION_DATE || todayIso();

  return { major, minor, patch, code, channel, codename, date };
}

function formatVersion(v) {
  return `${v.major}.${v.minor}.${v.patch}`;
}

function compareSemVer(a, b) {
  if (a.major !== b.major) return a.major - b.major;
  if (a.minor !== b.minor) return a.minor - b.minor;
  return a.patch - b.patch;
}

function renderVersionProps(v) {
  const cur = formatVersion(v);
  const nextPatch = `${v.major}.${v.minor}.${v.patch + 1}`;
  const nextMinor = `${v.major}.${v.minor + 1}.0`;
  const nextMajor = `${v.major + 1}.0.0`;
  return [
    "# ==============================================================================",
    "# Audra Version Configuration (Single Source of Truth)",
    "# ==============================================================================",
    "# Auto-bumped +1 patch on every commit/push via .githooks/pre-commit & CI.",
    "# Manual commands:",
    `#   node scripts/bump_version.mjs                       ${cur} -> ${nextPatch}`,
    `#   node scripts/bump_version.mjs --minor               ${cur} -> ${nextMinor}`,
    `#   node scripts/bump_version.mjs --major               ${cur} -> ${nextMajor}`,
    `#   .\\gradlew.bat printVersion                          Show resolved metadata`,
    `#   .\\gradlew.bat setChannel -Pchannel=stable|beta|dev  Switch release channel`,
    "# ==============================================================================",
    "",
    `# Semantic Version (SemVer -> v${cur})`,
    `VERSION_MAJOR=${v.major}`,
    `VERSION_MINOR=${v.minor}`,
    `VERSION_PATCH=${v.patch}`,
    "",
    "# Android monotonic versionCode (synced to MAJOR*10000 + MINOR*100 + PATCH)",
    `VERSION_CODE=${v.code}`,
    "",
    "# Release Channel: stable | beta | dev",
    `VERSION_CHANNEL=${v.channel}`,
    "",
    "# Human-friendly release codename (shown in About, Settings & What's New)",
    `VERSION_CODENAME=${v.codename}`,
    "",
    "# Release Date (ISO YYYY-MM-DD, auto-updated on version bumps)",
    `VERSION_DATE=${v.date}`,
    "",
  ].join("\n");
}

function syncDesktopJson(versionStr) {
  if (fs.existsSync(DESKTOP_PKG_PATH)) {
    const raw = fs.readFileSync(DESKTOP_PKG_PATH, "utf8");
    const updated = raw.replace(
      /("version"\s*:\s*)"[^"]*"/,
      `$1"${versionStr}"`
    );
    if (updated !== raw) {
      fs.writeFileSync(DESKTOP_PKG_PATH, updated, "utf8");
    }
  }

  if (fs.existsSync(DESKTOP_LOCK_PATH)) {
    const raw = fs.readFileSync(DESKTOP_LOCK_PATH, "utf8");
    // Only update root "version" and root package packages[""].version cleanly
    const lock = JSON.parse(raw);
    let changed = false;
    if (lock.version !== versionStr) {
      lock.version = versionStr;
      changed = true;
    }
    if (lock.packages && lock.packages[""] && lock.packages[""].version !== versionStr) {
      lock.packages[""].version = versionStr;
      changed = true;
    }
    if (changed) {
      const eol = raw.includes("\r\n") ? "\r\n" : "\n";
      const trailing = raw.endsWith("\n") ? eol : "";
      const serialized = JSON.stringify(lock, null, 2).replace(/\n/g, eol) + trailing;
      fs.writeFileSync(DESKTOP_LOCK_PATH, serialized, "utf8");
    }
  }
}

function readVersionAtGitRef(ref) {
  let effectiveRef = ref;
  if (!effectiveRef || ZERO_SHA_RE.test(effectiveRef)) {
    // New branch or first push: fall back to HEAD~1 if present
    try {
      execFileSync("git", ["rev-parse", "--verify", "HEAD~1"], {
        cwd: ROOT_DIR,
        stdio: ["ignore", "pipe", "ignore"],
      });
      effectiveRef = "HEAD~1";
    } catch {
      return null;
    }
  }

  try {
    const text = execFileSync("git", ["show", `${effectiveRef}:version.properties`], {
      cwd: ROOT_DIR,
      encoding: "utf8",
      stdio: ["ignore", "pipe", "ignore"],
    });
    return parseVersionProps(text);
  } catch {
    return null;
  }
}

function parseArgs(argv) {
  const opts = {
    mode: "patch",
    setVersion: null,
    checkRef: null,
    codename: null,
    channel: null,
    quiet: false,
    help: false,
  };

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === "--patch") opts.mode = "patch";
    else if (arg === "--minor") opts.mode = "minor";
    else if (arg === "--major") opts.mode = "major";
    else if (arg === "--sync-only") opts.mode = "sync";
    else if (arg === "--print") opts.mode = "print";
    else if (arg === "--set") {
      opts.mode = "set";
      opts.setVersion = argv[++i];
    } else if (arg === "--check-bumped-since") {
      opts.mode = "check";
      opts.checkRef = argv[++i] ?? "HEAD";
    } else if (arg === "--codename") {
      opts.codename = argv[++i] ?? "";
    } else if (arg === "--channel") {
      opts.channel = (argv[++i] ?? "").toLowerCase();
    } else if (arg === "--quiet" || arg === "-q") {
      opts.quiet = true;
    } else if (arg === "--help" || arg === "-h") {
      opts.help = true;
    } else {
      throw new Error(`Unknown argument: ${arg}`);
    }
  }
  return opts;
}

function main() {
  const opts = parseArgs(process.argv.slice(2));
  if (opts.help) {
    console.log(
      [
        "Audra Unified Version Bumper",
        "  node scripts/bump_version.mjs [--patch|--minor|--major|--set X.Y.Z|--sync-only|--print]",
        "  node scripts/bump_version.mjs --check-bumped-since <git-ref>",
        "  Options: --codename <name> --channel <stable|beta|dev> --quiet",
      ].join("\n")
    );
    return;
  }

  if (!fs.existsSync(VERSION_PROPS_PATH)) {
    throw new Error(`Missing ${VERSION_PROPS_PATH}`);
  }

  const current = parseVersionProps(fs.readFileSync(VERSION_PROPS_PATH, "utf8"));

  if (opts.mode === "print") {
    console.log(formatVersion(current));
    return;
  }

  if (opts.mode === "check") {
    const prev = readVersionAtGitRef(opts.checkRef);
    if (!prev) {
      // No prior version.properties to compare against (initial commit) -> treat as bumped
      if (!opts.quiet) {
        console.log(`No previous version.properties at ${opts.checkRef}; skipping bump.`);
      }
      process.exit(0);
    }
    const alreadyBumped = compareSemVer(current, prev) > 0;
    if (!opts.quiet) {
      console.log(
        alreadyBumped
          ? `Version already bumped (${formatVersion(prev)} -> ${formatVersion(current)}).`
          : `Version unchanged since ${opts.checkRef} (${formatVersion(current)}).`
      );
    }
    process.exit(alreadyBumped ? 0 : 1);
  }

  const next = { ...current };
  const prevStr = formatVersion(current);

  if (opts.mode === "patch") {
    next.patch += 1;
    next.code = Math.max(current.code + 1, computeSemVerCode(next.major, next.minor, next.patch));
    next.date = todayIso();
  } else if (opts.mode === "minor") {
    next.minor += 1;
    next.patch = 0;
    next.code = Math.max(current.code + 1, computeSemVerCode(next.major, next.minor, 0));
    next.date = todayIso();
  } else if (opts.mode === "major") {
    next.major += 1;
    next.minor = 0;
    next.patch = 0;
    next.code = Math.max(current.code + 1, computeSemVerCode(next.major, 0, 0));
    next.date = todayIso();
  } else if (opts.mode === "set") {
    const raw = (opts.setVersion || "").replace(/^v/i, "").trim();
    const match = raw.match(/^(\d+)\.(\d+)\.(\d+)$/);
    if (!match) {
      throw new Error(`--set expects MAJOR.MINOR.PATCH (got "${opts.setVersion}")`);
    }
    next.major = Number.parseInt(match[1], 10);
    next.minor = Number.parseInt(match[2], 10);
    next.patch = Number.parseInt(match[3], 10);
    const targetCode = computeSemVerCode(next.major, next.minor, next.patch);
    next.code = compareSemVer(next, current) > 0
      ? Math.max(current.code + 1, targetCode)
      : targetCode;
    next.date = todayIso();
  } else if (opts.mode === "sync") {
    next.code = Math.max(current.code, computeSemVerCode(next.major, next.minor, next.patch));
  }

  if (opts.codename !== null) {
    next.codename = opts.codename.trim();
  }
  if (opts.channel !== null) {
    if (!["stable", "beta", "dev"].includes(opts.channel)) {
      throw new Error(`Invalid channel "${opts.channel}" (use stable, beta, or dev)`);
    }
    next.channel = opts.channel;
  }

  const nextStr = formatVersion(next);
  fs.writeFileSync(VERSION_PROPS_PATH, renderVersionProps(next), "utf8");
  syncDesktopJson(nextStr);

  if (!opts.quiet) {
    if (opts.mode === "sync") {
      console.log(`Synced Audra version v${nextStr} (code=${next.code})`);
    } else {
      console.log(`Bumped Audra version v${prevStr} -> v${nextStr} (code=${next.code}, date=${next.date})`);
    }
  }
}

try {
  main();
} catch (err) {
  console.error(`[bump_version] ${err instanceof Error ? err.message : String(err)}`);
  process.exit(1);
}
