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
