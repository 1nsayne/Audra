import type { Metadata, Viewport } from "next";
import localFont from "next/font/local";
import { ThemeProvider } from "@/components/ThemeProvider";
import "./globals.css";

const plusJakarta = localFont({
  src: "../fonts/font_yt_music.ttf",
  variable: "--font-jakarta",
  weight: "300 800",
  display: "swap",
});

const inter = localFont({
  src: "../fonts/font_apple_music.ttf",
  variable: "--font-inter",
  weight: "300 800",
  display: "swap",
});

const dmSans = localFont({
  src: "../fonts/font_spotify.ttf",
  variable: "--font-dmsans",
  weight: "300 800",
  display: "swap",
});

function resolveSiteUrl(): URL {
  const raw =
    process.env.NEXT_PUBLIC_SITE_URL ||
    (process.env.VERCEL_PROJECT_PRODUCTION_URL
      ? `https://${process.env.VERCEL_PROJECT_PRODUCTION_URL}`
      : process.env.VERCEL_URL
      ? `https://${process.env.VERCEL_URL}`
      : "http://localhost:3000");
  try {
    return new URL(raw);
  } catch {
    return new URL("http://localhost:3000");
  }
}

export const metadata: Metadata = {
  metadataBase: resolveSiteUrl(),
  title: {
    default: "Audra — Audiophile Music Player for Android",
    template: "%s · Audra",
  },
  description:
    "Native Android audiophile music player blending local Hi-Res FLAC/WAV/LHDCv5 audio, instant YouTube Music streaming, EBU R128 volume normalization, full-screen Up Next · Lyrics · Related queue, Clear CD & Vinyl visualizers, resilient offline downloads, and 10-band DSP EQ.",
  keywords: [
    "Audra",
    "Android music player",
    "Hi-Res audio",
    "FLAC player Android",
    "YouTube Music client",
    "open source music player",
    "10-band equalizer",
    "vinyl turntable music player",
    "synced lyrics",
    "offline music player APK",
  ],
  authors: [{ name: "Eljan F. Ajento (1nsayne)", url: "https://github.com/1nsayne" }],
  creator: "Eljan F. Ajento (1nsayne)",
  icons: {
    icon: "/brand/audra-logo.jpg",
    apple: "/brand/audra-logo.jpg",
  },
  openGraph: {
    type: "website",
    title: "Audra — Audiophile Music Player for Android",
    description:
      "Local Hi-Res FLAC & LHDCv5 audio, instant YouTube Music streaming, EBU R128 loudness normalization, full-screen Up Next · Lyrics · Related queue, 6 live visualizers, resilient offline downloads, and 10-band DSP EQ. Free & open source for Android 8.0+.",
    siteName: "Audra",
    images: [
      {
        url: "/brand/audra-logo.jpg",
        width: 1024,
        height: 1024,
        alt: "Audra — Native Android Audiophile Music Player",
      },
    ],
  },
  twitter: {
    card: "summary_large_image",
    title: "Audra — Audiophile Music Player for Android",
    description:
      "Local Hi-Res audio + instant YouTube Music streaming + Clear CD, Vinyl & Audio-Reactive visualizers + 10-band DSP EQ. Free APK for Android.",
    images: ["/brand/audra-logo.jpg"],
  },
};

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: dark)", color: "#09090b" },
    { media: "(prefers-color-scheme: light)", color: "#fafafa" },
  ],
  width: "device-width",
  initialScale: 1,
};

const themeInitScript = `
(function() {
  try {
    var t = localStorage.getItem('audra-web-theme');
    if (t === 'dark' || t === 'amoled' || t === 'light') {
      document.documentElement.dataset.theme = t;
    } else {
      document.documentElement.dataset.theme = 'dark';
    }
    var f = localStorage.getItem('audra-web-font');
    if (f === 'jakarta' || f === 'inter' || f === 'dmsans') {
      document.documentElement.dataset.font = f;
    } else {
      document.documentElement.dataset.font = 'jakarta';
    }
  } catch (e) {}
})();
`;

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html
      lang="en"
      data-theme="dark"
      data-font="jakarta"
      suppressHydrationWarning
      className={`${plusJakarta.variable} ${inter.variable} ${dmSans.variable}`}
    >
      <head>
        <script dangerouslySetInnerHTML={{ __html: themeInitScript }} />
      </head>
      <body className="min-h-screen antialiased selection:bg-[#39d98a]/25 selection:text-inherit">
        <ThemeProvider>{children}</ThemeProvider>
      </body>
    </html>
  );
}
