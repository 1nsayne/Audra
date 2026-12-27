import React from "react";
import { Minus, Square, X, Radio, Disc3 } from "lucide-react";
import type { AudraConnectSnapshot } from "../types";

interface TitleBarProps {
  connectState: AudraConnectSnapshot | null;
  onOpenConnect: () => void;
}

export const TitleBar: React.FC<TitleBarProps> = ({ connectState, onOpenConnect }) => {
  const peerCount = connectState?.devices.length || 0;
  const isControllingRemote = Boolean(
    connectState?.isPaired &&
      connectState.activeDeviceId &&
      connectState.activeDeviceId !== connectState.myDeviceId
  );

  return (
    <header className="drag-region h-10 bg-[#08090C] border-b border-white/[0.06] flex items-center justify-between px-3.5 shrink-0">
      <div className="flex items-center gap-2.5">
        <div className="w-5 h-5 rounded-md bg-gradient-to-br from-emerald-400 to-teal-600 flex items-center justify-center shadow-sm shadow-emerald-500/20">
          <Disc3 className="w-3.5 h-3.5 text-black" />
        </div>
        <span className="text-[13px] font-bold tracking-tight text-white">AUDRA</span>
        <span className="text-[10px] font-semibold uppercase tracking-widest px-1.5 py-0.5 rounded bg-white/[0.06] text-zinc-400">
          Windows Studio
        </span>
      </div>

      <div className="no-drag flex items-center gap-2">
        <button
          onClick={onOpenConnect}
          className={`flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-medium transition cursor-pointer ${
            isControllingRemote
              ? "bg-emerald-500/20 text-emerald-300 border border-emerald-500/40"
              : peerCount > 0
                ? "bg-emerald-500/10 text-emerald-400 border border-emerald-500/25 hover:bg-emerald-500/20"
                : "bg-white/[0.05] text-zinc-400 border border-white/[0.08] hover:text-white hover:bg-white/[0.09]"
          }`}
          title="Audra Connect — Sync with Phone"
        >
          <Radio className="w-3 h-3" />
          <span>
            {isControllingRemote
              ? `Playing on ${connectState?.activeDeviceName}`
              : peerCount > 0
                ? `${connectState?.devices[0].name} · ${connectState?.transport === "LAN_WIFI" ? "Wi-Fi" : "Relay"}`
                : "Pair Phone"}
          </span>
        </button>

        <div className="h-4 w-px bg-white/10 mx-1" />

        <button
          onClick={() => void window.audra.minimize()}
          className="w-8 h-7 rounded-md flex items-center justify-center text-zinc-400 hover:bg-white/10 hover:text-white transition cursor-pointer"
          title="Minimize"
        >
          <Minus className="w-3.5 h-3.5" />
        </button>
        <button
          onClick={() => void window.audra.maximizeToggle()}
          className="w-8 h-7 rounded-md flex items-center justify-center text-zinc-400 hover:bg-white/10 hover:text-white transition cursor-pointer"
          title="Maximize"
        >
          <Square className="w-3 h-3" />
        </button>
        <button
          onClick={() => void window.audra.close()}
          className="w-8 h-7 rounded-md flex items-center justify-center text-zinc-400 hover:bg-red-500/80 hover:text-white transition cursor-pointer"
          title="Close"
        >
          <X className="w-3.5 h-3.5" />
        </button>
      </div>
    </header>
  );
};
