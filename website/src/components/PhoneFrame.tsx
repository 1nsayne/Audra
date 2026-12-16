import React from "react";

interface PhoneFrameProps {
  children: React.ReactNode;
  size?: "md" | "lg";
  className?: string;
}

/**
 * Clean hardware frame calibrated to Audra's exact 460x1024 Android capture ratio.
 * No fake punch-hole colliding with the real status bar, no overlapping badges, no cropping.
 */
export function PhoneFrame({
  children,
  size = "lg",
  className = "",
}: PhoneFrameProps) {
  const outerPadding = size === "lg" ? "p-[7px] rounded-[40px]" : "p-[5px] rounded-[28px]";
  const innerRadius = size === "lg" ? "rounded-[33px]" : "rounded-[23px]";

  return (
    <div
      className={`relative bg-[var(--phone-frame)] ring-1 ring-[var(--phone-ring)] ${outerPadding} ${className}`}
      style={{ boxShadow: "var(--phone-shadow)" }}
    >
      <div
        className={`relative aspect-[460/1024] w-full overflow-hidden bg-black ${innerRadius}`}
      >
        {children}
      </div>
    </div>
  );
}
