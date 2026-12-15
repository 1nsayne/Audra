#!/usr/bin/env python3
"""
Compile GitHub Release Notes for Audra from PATCH_NOTES.md.

Rolls up every `## Patch X.Y.Z` entry strictly newer than the previous release
tag up through the current release tag, merges their highlights and categorized
changes, embeds visual "What's New" snapshots from docs/screenshots/, and
appends APK download, SHA-256 verification, GitHub Packages, and full changelog
links.

Uses Python standard library only (zero external dependencies for GitHub Actions).
"""

from __future__ import annotations

import argparse
import html
import os
import re
import subprocess
import sys
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple
from urllib.parse import quote


SEMVER_RE = re.compile(
    r"^v?(?P<major>\d+)\.(?P<minor>\d+)\.(?P<patch>\d+)(?:-(?P<pre>[0-9A-Za-z.-]+))?$"
)
PATCH_HEADING_RE = re.compile(
    r"^##\s+Patch\s+v?(?P<ver>\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?)"
    r"(?:\s*[—–-]\s*\*?(?P<codename>.+?)\*?)?\s*$"
)
SUBHEADING_RE = re.compile(r"^###\s+(?P<title>.+?)\s*$")
DATE_RE = re.compile(r"^\*\*Date:\*\*\s*(?P<date>.+?)\s*$")
MD_IMAGE_RE = re.compile(r"!\[(?P<alt>[^\]]*)\]\((?P<src>[^)\s]+)(?:\s+\"[^\"]*\")?\)")
HTML_IMG_RE = re.compile(r"<img\b[^>]*>", re.IGNORECASE)
HTML_ATTR_RE = re.compile(r'([a-zA-Z0-9_-]+)\s*=\s*["\']([^"\']*)["\']')

IMAGE_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp", ".gif"}

# Ordered showcase screenshots with human-friendly captions.
CURATED_SCREENSHOTS: List[Tuple[str, str]] = [
    ("whats_new", "What's New"),
    ("home", "Home & Quick Picks"),
    ("homev1", "Home & Quick Picks"),
    ("now_playing_vinyl", "Now Playing · Vinyl Turntable"),
    ("vinyl", "Vinyl Turntable Player"),
    ("now_playing_cassette", "Now Playing · Retro Cassette"),
    ("cassette", "Retro Cassette Deck"),
    ("now_playing_pulse", "Now Playing · Pulse Ring"),
    ("now_playing", "Now Playing"),
    ("appearance", "Appearance Studio"),
    ("appearance_studio", "Appearance Studio"),
    ("explore", "Explore & Local Top 20"),
    ("search", "Smart Multi-Category Search"),
    ("library", "Library & History"),
    ("queue", "2-Tier Smart Queue"),
    ("lyrics", "Synced Lyrics"),
    ("patch_notes", "In-App Patch Notes"),
    ("about", "About & Support"),
]

CATEGORY_ORDER: List[Tuple[str, str]] = [
    ("NEW", "New Features"),
    ("BUFFED", "Performance & Improvements"),
    ("UI_UX", "UI / UX Fixes"),
    ("BUGFIX", "Bugfixes"),
    ("SECURITY", "Security"),
]


@dataclass(frozen=True, order=True)
class SemVer:
    major: int
    minor: int
    patch: int
    # Stable releases sort higher than pre-releases of the same numeric tuple.
    is_stable: int = 1
    prerelease: str = ""

    @classmethod
    def parse(cls, raw: str) -> Optional["SemVer"]:
        match = SEMVER_RE.match(raw.strip())
        if not match:
            return None
        pre = match.group("pre") or ""
        return cls(
            major=int(match.group("major")),
            minor=int(match.group("minor")),
            patch=int(match.group("patch")),
            is_stable=0 if pre else 1,
            prerelease=pre,
        )

    @property
    def clean(self) -> str:
        base = f"{self.major}.{self.minor}.{self.patch}"
        return f"{base}-{self.prerelease}" if self.prerelease else base

    @property
    def tag(self) -> str:
        return f"v{self.clean}"


@dataclass
class Snapshot:
    rel_path: str
    caption: str


@dataclass
class PatchEntry:
    version: SemVer
    codename: str = ""
    date: str = ""
    highlights: str = ""
    categories: Dict[str, List[str]] = field(default_factory=dict)
    other_sections: Dict[str, List[str]] = field(default_factory=dict)
    snapshots: List[Snapshot] = field(default_factory=list)

    @property
    def total_changes(self) -> int:
        count = sum(len(items) for items in self.categories.values())
        count += sum(len(items) for items in self.other_sections.values())
        return count


def run_git(args: Sequence[str], cwd: Path) -> str:
    try:
        proc = subprocess.run(
            ["git", *args],
            cwd=str(cwd),
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode != 0:
            return ""
        return proc.stdout.strip()
    except OSError:
        return ""


def read_version_properties(repo_root: Path) -> Optional[SemVer]:
    props_path = repo_root / "version.properties"
    if not props_path.is_file():
        return None
    values: Dict[str, str] = {}
    for line in props_path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, val = line.split("=", 1)
        values[key.strip()] = val.strip()
    if all(k in values for k in ("VERSION_MAJOR", "VERSION_MINOR", "VERSION_PATCH")):
        return SemVer.parse(
            f"{values['VERSION_MAJOR']}.{values['VERSION_MINOR']}.{values['VERSION_PATCH']}"
        )
    return None


def detect_previous_tag(current_ver: SemVer, repo_root: Path) -> Optional[Tuple[str, SemVer]]:
    raw_tags = run_git(["tag", "--list", "v*"], cwd=repo_root)
    if not raw_tags:
        return None
    candidates: List[Tuple[SemVer, str]] = []
    for tag in raw_tags.splitlines():
        tag = tag.strip()
        parsed = SemVer.parse(tag)
        if parsed is not None and parsed < current_ver:
            candidates.append((parsed, tag))
    if not candidates:
        return None
    candidates.sort(key=lambda pair: pair[0], reverse=True)
    best_ver, best_tag = candidates[0]
    return best_tag, best_ver


def classify_subheading(title: str) -> Optional[str]:
    low = title.lower()
    if any(token in low for token in ("snapshot", "what's new", "whats new", "screenshot", "preview")):
        return "SNAPSHOTS"
    if "security" in low:
        return "SECURITY"
    if "ui" in low or "ux" in low or "visual" in low or "design" in low:
        return "UI_UX"
    if "bug" in low or "fix" in low:
        return "BUGFIX"
    if any(token in low for token in ("buff", "improv", "perf", "optim")):
        return "BUFFED"
    if "new" in low or "feature" in low or "added" in low:
        return "NEW"
    return None


def friendly_caption(stem: str) -> str:
    low = stem.lower()
    for key, label in CURATED_SCREENSHOTS:
        if low == key or low.startswith(f"{key}_") or low.startswith(f"{key}-"):
            if low == key:
                return label
            suffix = stem[len(key) + 1 :].replace("_", " ").replace("-", " ").strip()
            if suffix:
                return f"{label} ({suffix.title()})"
            return label
    return stem.replace("_", " ").replace("-", " ").strip().title()


def normalize_local_image_path(raw_src: str, repo_root: Path) -> Optional[str]:
    src = raw_src.strip()
    if not src:
        return None
    if src.startswith(("http://", "https://")):
        # Convert raw GitHub URLs pointing at this repo's docs/screenshots back if needed,
        # or keep external URLs as-is.
        return src
    clean = src.lstrip("./").replace("\\", "/")
    candidate = (repo_root / clean).resolve()
    try:
        rel = candidate.relative_to(repo_root.resolve())
    except ValueError:
        return None
    if candidate.is_file() and candidate.suffix.lower() in IMAGE_EXTENSIONS:
        return rel.as_posix()
    return None


def extract_images_from_line(line: str, repo_root: Path) -> List[Snapshot]:
    found: List[Snapshot] = []
    for match in MD_IMAGE_RE.finditer(line):
        norm = normalize_local_image_path(match.group("src"), repo_root)
        if norm:
            alt = match.group("alt").strip() or friendly_caption(Path(norm).stem)
            found.append(Snapshot(rel_path=norm, caption=alt))
    for match in HTML_IMG_RE.finditer(line):
        attrs = dict((k.lower(), v) for k, v in HTML_ATTR_RE.findall(match.group(0)))
        src = attrs.get("src", "")
        norm = normalize_local_image_path(src, repo_root)
        if norm:
            alt = html.unescape(attrs.get("alt", "").strip()) or friendly_caption(Path(norm).stem)
            found.append(Snapshot(rel_path=norm, caption=alt))
    return found


def parse_patch_notes(path: Path, repo_root: Path) -> List[PatchEntry]:
    if not path.is_file():
        return []

    lines = path.read_text(encoding="utf-8").splitlines()
    entries: List[PatchEntry] = []
    current: Optional[PatchEntry] = None
    active_bucket: Optional[str] = None
    active_other_title: Optional[str] = None
    highlight_lines: List[str] = []
    in_highlights = False

    def flush_highlights() -> None:
        nonlocal in_highlights, highlight_lines
        if current is not None and highlight_lines:
            merged = " ".join(part.strip() for part in highlight_lines if part.strip())
            merged = re.sub(r"^\*\*Patch Highlights:\*\*\s*", "", merged, flags=re.IGNORECASE)
            current.highlights = merged.strip()
        highlight_lines = []
        in_highlights = False

    for raw_line in lines:
        stripped = raw_line.strip()

        patch_match = PATCH_HEADING_RE.match(stripped)
        if patch_match:
            flush_highlights()
            parsed_ver = SemVer.parse(patch_match.group("ver"))
            if parsed_ver is None:
                current = None
                continue
            codename = (patch_match.group("codename") or "").strip().strip("*_")
            current = PatchEntry(version=parsed_ver, codename=codename)
            entries.append(current)
            active_bucket = None
            active_other_title = None
            continue

        if current is None:
            continue

        if stripped == "---":
            flush_highlights()
            active_bucket = None
            active_other_title = None
            continue

        date_match = DATE_RE.match(stripped)
        if date_match and not current.date:
            current.date = date_match.group("date").strip()
            continue

        if stripped.startswith(">"):
            quote_text = stripped.lstrip(">").strip()
            if re.match(r"^\*\*Patch Highlights:\*\*", quote_text, re.IGNORECASE) or in_highlights:
                in_highlights = True
                if quote_text:
                    highlight_lines.append(quote_text)
                continue
        elif in_highlights:
            flush_highlights()

        sub_match = SUBHEADING_RE.match(stripped)
        if sub_match:
            flush_highlights()
            heading_title = sub_match.group("title").strip()
            bucket = classify_subheading(heading_title)
            if bucket is not None:
                active_bucket = bucket
                active_other_title = None
            else:
                active_bucket = "OTHER"
                active_other_title = heading_title
            continue

        # Capture any snapshot images embedded inside this patch section.
        for snap in extract_images_from_line(raw_line, repo_root):
            if all(existing.rel_path != snap.rel_path for existing in current.snapshots):
                current.snapshots.append(snap)

        if active_bucket == "SNAPSHOTS":
            continue

        bullet_match = re.match(r"^[-*]\s+(?P<text>.+)$", stripped)
        if bullet_match and active_bucket is not None:
            bullet_text = bullet_match.group("text").strip()
            if active_bucket == "OTHER" and active_other_title:
                current.other_sections.setdefault(active_other_title, []).append(bullet_text)
            else:
                current.categories.setdefault(active_bucket, []).append(bullet_text)
        elif (
            active_bucket is not None
            and stripped
            and raw_line.startswith(("  ", "\t"))
            and not stripped.startswith(("<", "|"))
        ):
            # Continuation line for the previous bullet item.
            if active_bucket == "OTHER" and active_other_title:
                bucket_list = current.other_sections.get(active_other_title)
            else:
                bucket_list = current.categories.get(active_bucket)
            if bucket_list:
                bucket_list[-1] = f"{bucket_list[-1]} {stripped}"

    flush_highlights()
    entries.sort(key=lambda entry: entry.version, reverse=True)
    return entries


def collect_snapshots(
    included_patches: Sequence[PatchEntry],
    screenshots_dir: Path,
    repo_root: Path,
) -> List[Snapshot]:
    ordered: List[Snapshot] = []
    seen: set[str] = set()

    def add_snapshot(snap: Snapshot) -> None:
        key = snap.rel_path.lower()
        if key not in seen:
            seen.add(key)
            ordered.append(snap)

    # 1. Explicit snapshots referenced in the included patches' PATCH_NOTES.md sections.
    for patch in included_patches:
        for snap in patch.snapshots:
            add_snapshot(snap)

    # 2. Release-specific snapshots under docs/screenshots/whats_new/ (if present).
    whats_new_dir = screenshots_dir / "whats_new"
    if whats_new_dir.is_dir():
        for file_path in sorted(whats_new_dir.iterdir(), key=lambda p: p.name.lower()):
            if file_path.is_file() and file_path.suffix.lower() in IMAGE_EXTENSIONS:
                rel = file_path.resolve().relative_to(repo_root.resolve()).as_posix()
                add_snapshot(Snapshot(rel_path=rel, caption=friendly_caption(file_path.stem)))

    # 3. Curated showcase screenshots in docs/screenshots/ in priority display order.
    if screenshots_dir.is_dir():
        disk_images = [
            p
            for p in sorted(screenshots_dir.iterdir(), key=lambda p: p.name.lower())
            if p.is_file() and p.suffix.lower() in IMAGE_EXTENSIONS
        ]
        # Priority sort by curated key order, then alphabetical for any extras.
        def sort_key(path: Path) -> Tuple[int, str]:
            stem_low = path.stem.lower()
            for idx, (key, _) in enumerate(CURATED_SCREENSHOTS):
                if stem_low == key or stem_low.startswith(f"{key}_") or stem_low.startswith(f"{key}-"):
                    return (idx, stem_low)
            return (len(CURATED_SCREENSHOTS), stem_low)

        for file_path in sorted(disk_images, key=sort_key):
            rel = file_path.resolve().relative_to(repo_root.resolve()).as_posix()
            add_snapshot(Snapshot(rel_path=rel, caption=friendly_caption(file_path.stem)))

    return ordered


def to_raw_github_url(rel_path: str, repo: str, ref: str) -> str:
    if rel_path.startswith(("http://", "https://")):
        return rel_path
    encoded_path = "/".join(quote(segment) for segment in rel_path.split("/"))
    encoded_ref = quote(ref, safe="/")
    return f"https://raw.githubusercontent.com/{repo}/{encoded_ref}/{encoded_path}"


def render_snapshot_gallery(snapshots: Sequence[Snapshot], repo: str, ref: str) -> str:
    if not snapshots:
        return ""

    # Display up to 4 phones side by side per row.
    max_per_row = 4 if len(snapshots) >= 4 else len(snapshots)
    img_width = 260 if len(snapshots) == 1 else (230 if len(snapshots) == 2 else 205)

    lines: List[str] = ["### What's New — Snapshots", ""]
    lines.append('<table align="center">')
    for start in range(0, len(snapshots), max_per_row):
        row = snapshots[start : start + max_per_row]
        lines.append("  <tr>")
        for snap in row:
            url = to_raw_github_url(snap.rel_path, repo, ref)
            safe_alt = html.escape(snap.caption, quote=True)
            safe_caption = html.escape(snap.caption, quote=False)
            lines.append(
                f'    <td align="center" valign="top">'
                f'<img src="{url}" alt="{safe_alt}" width="{img_width}" />'
                f"<br /><sub><b>{safe_caption}</b></sub>"
                f"</td>"
            )
        lines.append("  </tr>")
    lines.append("</table>")
    lines.append("")
    return "\n".join(lines)


def fallback_git_commits(prev_tag: Optional[str], repo_root: Path) -> List[str]:
    rev_range = f"{prev_tag}..HEAD" if prev_tag else "HEAD"
    raw = run_git(
        ["log", rev_range, "--no-merges", "--max-count=30", "--pretty=format:%s (`%h`)"],
        cwd=repo_root,
    )
    if not raw:
        return []
    return [line.strip() for line in raw.splitlines() if line.strip()]


def read_sha256_value(sha_path: Optional[Path]) -> Optional[str]:
    if sha_path is None or not sha_path.is_file():
        return None
    content = sha_path.read_text(encoding="utf-8").strip()
    if not content:
        return None
    return content.split()[0]


def compile_markdown(
    current_ver: SemVer,
    prev_tag: Optional[str],
    prev_ver: Optional[SemVer],
    all_patches: Sequence[PatchEntry],
    screenshots_dir: Path,
    repo_root: Path,
    repo: str,
    ref: str,
    sha256_hash: Optional[str],
) -> str:
    # Select every patch strictly newer than prev_ver and <= current_ver.
    if prev_ver is not None:
        included = [p for p in all_patches if prev_ver < p.version <= current_ver]
    else:
        exact = [p for p in all_patches if p.version == current_ver]
        included = exact if exact else [p for p in all_patches if p.version <= current_ver][:1]

    # Sort newest first.
    included.sort(key=lambda p: p.version, reverse=True)
    multi_patch = len(included) > 1
    lead_patch = included[0] if included else None

    out: List[str] = []

    # 1. Header
    if lead_patch and lead_patch.codename:
        out.append(f"## Audra {current_ver.tag} — *{lead_patch.codename}*")
    else:
        out.append(f"## Audra {current_ver.tag}")
    out.append("")

    if prev_tag and included:
        oldest_ver = included[-1].version.clean
        newest_ver = included[0].version.clean
        if multi_patch:
            scope_detail = (
                f"All changes from **`{prev_tag}`** to **`{current_ver.tag}`** "
                f"({len(included)} patches compiled: `{oldest_ver}` → `{newest_ver}`)."
            )
        else:
            scope_detail = f"All changes since **`{prev_tag}`** (Patch `{newest_ver}`)."
        out.append(f"> **Release Scope:** {scope_detail}")
        out.append("")
    elif included:
        out.append(f"> **Release Scope:** Audra **`{current_ver.tag}`** initial release notes.")
        out.append("")

    # 2. What's New — Visual Snapshots
    snapshots = collect_snapshots(included, screenshots_dir, repo_root)
    gallery_md = render_snapshot_gallery(snapshots, repo, ref)
    if gallery_md:
        out.append(gallery_md)

    # 3. Patch Highlights
    highlights_entries = [p for p in included if p.highlights]
    if highlights_entries:
        out.append("### Patch Highlights")
        out.append("")
        if len(highlights_entries) == 1:
            out.append(f"> {highlights_entries[0].highlights}")
        else:
            for p in highlights_entries:
                title_suffix = f" (*{p.codename}*)" if p.codename else ""
                out.append(f"- **`{p.version.tag}`**{title_suffix}: {p.highlights}")
        out.append("")

    # 4. Included Patches Summary Table (when multiple patches are compiled together)
    if multi_patch:
        out.append("### Included Patches")
        out.append("")
        out.append("| Patch | Codename | Date | Changes |")
        out.append("| --- | --- | --- | ---: |")
        for p in included:
            codename = p.codename or "—"
            date_str = p.date or "—"
            out.append(f"| **`{p.version.clean}`** | {codename} | {date_str} | {p.total_changes} |")
        out.append("")

    # 5. Compiled Categorized Changes
    if included:
        section_header = (
            f"### All Changes (`{prev_tag}` → `{current_ver.tag}`)"
            if prev_tag
            else f"### Changes in `{current_ver.tag}`"
        )
        out.append(section_header)
        out.append("")

        for cat_key, cat_title in CATEGORY_ORDER:
            merged_items: List[Tuple[str, str]] = []
            seen_texts: set[str] = set()
            for p in included:
                for item in p.categories.get(cat_key, []):
                    norm_key = item.strip().lower()
                    if norm_key not in seen_texts:
                        seen_texts.add(norm_key)
                        merged_items.append((p.version.tag, item))
            if not merged_items:
                continue
            out.append(f"#### {cat_title}")
            for ver_tag, item in merged_items:
                if multi_patch:
                    out.append(f"- `{ver_tag}` {item}")
                else:
                    out.append(f"- {item}")
            out.append("")

        # Preserve any non-standard ### headings from PATCH_NOTES.md.
        extra_buckets: Dict[str, List[Tuple[str, str]]] = {}
        for p in included:
            for heading, items in p.other_sections.items():
                for item in items:
                    extra_buckets.setdefault(heading, []).append((p.version.tag, item))
        for heading, items in extra_buckets.items():
            out.append(f"#### {heading}")
            for ver_tag, item in items:
                if multi_patch:
                    out.append(f"- `{ver_tag}` {item}")
                else:
                    out.append(f"- {item}")
            out.append("")
    else:
        # Graceful fallback if no PATCH_NOTES.md section exists for this version range yet.
        commits = fallback_git_commits(prev_tag, repo_root)
        out.append(
            f"### Changes (`{prev_tag}` → `{current_ver.tag}`)"
            if prev_tag
            else f"### Changes in `{current_ver.tag}`"
        )
        out.append("")
        if commits:
            for commit_line in commits:
                out.append(f"- {commit_line}")
        else:
            out.append(f"- Production build for Audra `{current_ver.tag}`.")
        out.append("")

    # 6. Install & Verification
    apk_name = f"Audra-{current_ver.tag}.apk"
    out.append("---")
    out.append("")
    out.append("### Download & Install")
    out.append("")
    out.append(f"1. Download **`{apk_name}`** from **Assets** below (Android 8.0+ / API 26+).")
    out.append(f"2. *(Optional)* Verify integrity using **`{apk_name}.sha256`**.")
    out.append(
        f"3. Also published to **GitHub Packages**: "
        f"`com.audra.music:audra-android:{current_ver.clean}`."
    )
    if sha256_hash:
        out.append("")
        out.append(f"**APK SHA-256:** `{sha256_hash}`")
    out.append("")

    # 7. Footer Links
    footer_links: List[str] = []
    if prev_tag:
        compare_url = f"https://github.com/{repo}/compare/{prev_tag}...{current_ver.tag}"
        footer_links.append(f"**Full Changelog:** [{prev_tag}...{current_ver.tag}]({compare_url})")
    patch_notes_url = f"https://github.com/{repo}/blob/{ref}/PATCH_NOTES.md"
    footer_links.append(f"**Complete Patch History:** [PATCH_NOTES.md]({patch_notes_url})")
    out.append(" · ".join(footer_links))
    out.append("")

    return "\n".join(out)


def parse_args(argv: Optional[Sequence[str]] = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Compile Audra GitHub Release notes from PATCH_NOTES.md."
    )
    parser.add_argument(
        "--current-tag",
        default="",
        help="Target release tag (e.g. v1.1.6). Defaults to version.properties.",
    )
    parser.add_argument(
        "--prev-tag",
        default="",
        help="Previous release tag (e.g. v1.0.0). Auto-detected from git tags when omitted.",
    )
    parser.add_argument(
        "--patch-notes",
        default="PATCH_NOTES.md",
        help="Path to PATCH_NOTES.md relative to repo root or absolute.",
    )
    parser.add_argument(
        "--screenshots-dir",
        default="docs/screenshots",
        help="Directory containing showcase / What's New screenshots.",
    )
    parser.add_argument(
        "--repo",
        default=os.environ.get("GITHUB_REPOSITORY", "1nsayne/Audra"),
        help="GitHub repository in owner/name format.",
    )
    parser.add_argument(
        "--ref",
        default="",
        help="Git ref used for raw image URLs (defaults to --current-tag).",
    )
    parser.add_argument(
        "--sha256-file",
        default="",
        help="Optional path to .sha256 file whose checksum will be embedded in release notes.",
    )
    parser.add_argument(
        "--output",
        default="dist/RELEASE_NOTES.md",
        help="Destination path for compiled release notes Markdown.",
    )
    return parser.parse_args(argv)


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = parse_args(argv)
    repo_root = Path.cwd().resolve()

    if args.current_tag:
        current_ver = SemVer.parse(args.current_tag)
        if current_ver is None:
            print(f"Error: invalid --current-tag '{args.current_tag}'", file=sys.stderr)
            return 2
    else:
        current_ver = read_version_properties(repo_root)
        if current_ver is None:
            print(
                "Error: --current-tag not provided and version.properties not found.",
                file=sys.stderr,
            )
            return 2

    prev_tag: Optional[str] = None
    prev_ver: Optional[SemVer] = None
    if args.prev_tag:
        prev_ver = SemVer.parse(args.prev_tag)
        if prev_ver is None:
            print(f"Error: invalid --prev-tag '{args.prev_tag}'", file=sys.stderr)
            return 2
        prev_tag = args.prev_tag if args.prev_tag.startswith("v") else f"v{args.prev_tag}"
    else:
        detected = detect_previous_tag(current_ver, repo_root)
        if detected is not None:
            prev_tag, prev_ver = detected

    patch_notes_path = Path(args.patch_notes)
    if not patch_notes_path.is_absolute():
        patch_notes_path = repo_root / patch_notes_path

    screenshots_dir = Path(args.screenshots_dir)
    if not screenshots_dir.is_absolute():
        screenshots_dir = repo_root / screenshots_dir

    sha_path: Optional[Path] = None
    if args.sha256_file:
        sha_path = Path(args.sha256_file)
        if not sha_path.is_absolute():
            sha_path = repo_root / sha_path

    ref = args.ref.strip() or current_ver.tag
    all_patches = parse_patch_notes(patch_notes_path, repo_root)
    markdown = compile_markdown(
        current_ver=current_ver,
        prev_tag=prev_tag,
        prev_ver=prev_ver,
        all_patches=all_patches,
        screenshots_dir=screenshots_dir,
        repo_root=repo_root,
        repo=args.repo,
        ref=ref,
        sha256_hash=read_sha256_value(sha_path),
    )

    output_path = Path(args.output)
    if not output_path.is_absolute():
        output_path = repo_root / output_path
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_text(markdown, encoding="utf-8")

    print(
        f"Compiled release notes for {current_ver.tag} "
        f"(previous: {prev_tag or 'none'}) -> {output_path}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
