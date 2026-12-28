import React, { useCallback, useEffect, useRef, useState } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";

const FALLBACK_ART = "./audra-logo.jpg";

interface ArtworkImgProps extends Omit<React.ImgHTMLAttributes<HTMLImageElement>, "src"> {
  src?: string | null;
  fallbackSrc?: string;
}

/** Image wrapper that gracefully falls back to the Audra emblem if a remote artwork URL fails or expires. */
export const ArtworkImg: React.FC<ArtworkImgProps> = ({
  src,
  fallbackSrc = FALLBACK_ART,
  onError,
  ...rest
}) => {
  const [imgSrc, setImgSrc] = useState<string>(src || fallbackSrc);

  useEffect(() => {
    setImgSrc(src || fallbackSrc);
  }, [src, fallbackSrc]);

  return (
    <img
      {...rest}
      src={imgSrc}
      onError={(e) => {
        if (imgSrc !== fallbackSrc) {
          setImgSrc(fallbackSrc);
        }
        onError?.(e);
      }}
    />
  );
};

interface HorizontalShelfProps {
  children: React.ReactNode;
  className?: string;
}

/**
 * Windows-friendly horizontal card carousel with smart left/right arrow controls
 * that appear automatically whenever content overflows horizontally.
 */
export const HorizontalShelf: React.FC<HorizontalShelfProps> = ({ children, className = "" }) => {
  const scrollerRef = useRef<HTMLDivElement | null>(null);
  const [canLeft, setCanLeft] = useState(false);
  const [canRight, setCanRight] = useState(false);

  const measure = useCallback(() => {
    const el = scrollerRef.current;
    if (!el) return;
    setCanLeft(el.scrollLeft > 8);
    setCanRight(el.scrollLeft + el.clientWidth < el.scrollWidth - 8);
  }, []);

  useEffect(() => {
    measure();
    const el = scrollerRef.current;
    if (!el) return;
    const ro = new ResizeObserver(() => measure());
    ro.observe(el);
    return () => ro.disconnect();
  }, [measure, children]);

  const scrollByAmount = (dir: -1 | 1) => {
    const el = scrollerRef.current;
    if (!el) return;
    el.scrollBy({ left: dir * Math.max(260, el.clientWidth * 0.72), behavior: "smooth" });
  };

  return (
    <div className="relative group/shelf">
      <div
        ref={scrollerRef}
        onScroll={measure}
        className={`flex gap-4 overflow-x-auto pb-2 no-scrollbar scroll-smooth ${className}`}
      >
        {children}
      </div>

      {canLeft && (
        <button
          type="button"
          onClick={() => scrollByAmount(-1)}
          aria-label="Scroll left"
          className="absolute left-1 top-1/2 -translate-y-1/2 z-20 w-9 h-9 rounded-full bg-black/80 hover:bg-black text-white border border-white/15 shadow-xl flex items-center justify-center opacity-0 group-hover/shelf:opacity-100 focus:opacity-100 transition cursor-pointer"
        >
          <ChevronLeft className="w-5 h-5" />
        </button>
      )}

      {canRight && (
        <button
          type="button"
          onClick={() => scrollByAmount(1)}
          aria-label="Scroll right"
          className="absolute right-1 top-1/2 -translate-y-1/2 z-20 w-9 h-9 rounded-full bg-black/80 hover:bg-black text-white border border-white/15 shadow-xl flex items-center justify-center opacity-0 group-hover/shelf:opacity-100 focus:opacity-100 transition cursor-pointer"
        >
          <ChevronRight className="w-5 h-5" />
        </button>
      )}
    </div>
  );
};

const NON_CLICKABLE_ARTISTS = new Set([
  "",
  "unknown artist",
  "local artist",
  "unknown",
  "various artists",
]);

/** Splits multi-artist credits ("Curse One, Ms. Yumi", "A & B", "A feat. B") while keeping "Ben&Ben" intact. */
function splitArtistTokens(raw: string): Array<{ text: string; clickable: boolean; query: string }> {
  const input = String(raw || "").trim();
  if (!input) return [];
  const sepRegex = /(\s*,\s*|\s+&\s+|\s+(?:feat\.?|ft\.?|featuring)\s+|\s+[x×]\s+|\s*[•·]\s*)/i;
  const parts = input.split(sepRegex).filter((p) => p.length > 0);
  return parts.map((part, idx) => {
    const isSep = idx % 2 === 1;
    if (isSep) return { text: part, clickable: false, query: "" };
    const cleanQuery = part
      .replace(/\s*-\s*Topic$/i, "")
      .replace(/\s*VEVO$/i, "")
      .trim();
    const clickable = cleanQuery.length >= 2 && !NON_CLICKABLE_ARTISTS.has(cleanQuery.toLowerCase());
    return { text: part, clickable, query: cleanQuery };
  });
}

interface ArtistLinksProps {
  artist: string;
  onOpenArtist?: (artistName: string) => void;
  className?: string;
  linkClassName?: string;
  stopPropagation?: boolean;
}

/**
 * Renders an artist credit string where every individual artist name is clickable
 * to open that artist's dedicated Artist Page (never accidentally playing the parent track).
 */
export const ArtistLinks: React.FC<ArtistLinksProps> = ({
  artist,
  onOpenArtist,
  className = "",
  linkClassName = "hover:underline hover:text-white transition cursor-pointer",
  stopPropagation = true,
}) => {
  if (!onOpenArtist) {
    return <span className={className}>{artist}</span>;
  }
  const tokens = splitArtistTokens(artist);
  if (tokens.length === 0) {
    return <span className={className}>{artist}</span>;
  }
  return (
    <span className={className}>
      {tokens.map((tok, i) =>
        tok.clickable ? (
          <span
            key={`${tok.query}-${i}`}
            role="link"
            tabIndex={0}
            title={`Open ${tok.query}`}
            onClick={(e) => {
              if (stopPropagation) e.stopPropagation();
              onOpenArtist(tok.query);
            }}
            onKeyDown={(e) => {
              if (e.key === "Enter" || e.key === " ") {
                e.preventDefault();
                if (stopPropagation) e.stopPropagation();
                onOpenArtist(tok.query);
              }
            }}
            className={linkClassName}
          >
            {tok.text}
          </span>
        ) : (
          <React.Fragment key={`sep-${i}`}>{tok.text}</React.Fragment>
        )
      )}
    </span>
  );
};
