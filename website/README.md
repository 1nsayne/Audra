# Audra Website

Official landing page, interactive showcase, changelog, and APK download portal for **Audra** — the native Android audiophile music player.

Built with **Next.js (App Router)**, **TypeScript**, and **Tailwind CSS**, ready for one-click production hosting on **Vercel**.

## Highlights

- **Live GitHub Release Sync**: Automatically pulls the latest release version, direct `.apk` download URL, APK file size, download count, and `.sha256` checksum from `1nsayne/Audra` via GitHub Releases API (with 5-minute ISR caching and automatic static fallback).
- **Interactive Appearance Studio Preview**: Try Audra's **Clear CD / SACD**, **Vinyl Turntable** (with 4 hardware finishes), **Audio-Reactive 64-Bar FFT**, and **Retro Cassette** visualizers right in the browser.
- **Full Light, Dark & AMOLED Themes**: Mirrors Audra's own Appearance Studio theme system.
- **Real App Screenshot Lightbox**: High-resolution gallery of Audra's actual Android screens.
- **Dedicated Changelog Route (`/changelog`)**: Versioned patch history synced with GitHub Releases.

## Local Development

```bash
npm install
npm run dev
```

Open [http://localhost:3000](http://localhost:3000).

## Deploy to Vercel

### Option A: Deploy directly from the `1nsayne/Audra` repository
1. Import `1nsayne/Audra` in the [Vercel Dashboard](https://vercel.com/new).
2. Set **Root Directory** to `website`.
3. Keep default Next.js build settings (`npm run build`).
4. *(Optional)* Add a `GITHUB_TOKEN` environment variable (public read-only PAT) for higher GitHub API rate limits on release sync.
5. Click **Deploy**.

### Option B: Deploy as a standalone Vercel project via CLI
```bash
cd website
vercel
vercel --prod
```

### Option C: Move to its own GitHub repository
The `website/` folder is 100% self-contained (zero imports outside `website/`). Copy its contents into a new repository and connect that repo directly to Vercel.
