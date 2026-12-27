import React from "react";
import { Home, Search, HardDrive, Heart, Smartphone, SlidersHorizontal, Sparkles } from "lucide-react";
import type { AudraConnectSnapshot, NavTab } from "../types";

interface SidebarProps {
  activeTab: NavTab;
  onSelectTab: (tab: NavTab) => void;
  likedCount: number;
  localCount: number;
  connectState: AudraConnectSnapshot | null;
  onOpenEq: () => void;
  onOpenStudio: () => void;
  hasActiveTrack: boolean;
}

export const Sidebar: React.FC<SidebarProps> = ({
  activeTab,
  onSelectTab,
  likedCount,
  localCount,
  connectState,
  onOpenEq,
  onOpenStudio,
  hasActiveTrack,
}) => {
  const navItems: { id: NavTab; label: string; icon: React.ReactNode; badge?: string }[] = [
    { id: "HOME", label: "Home & Charts", icon: <Home className="w-4 h-4" /> },
    { id: "SEARCH", label: "Search Music", icon: <Search className="w-4 h-4" /> },
    {
      id: "LOCAL",
      label: "Local Hi-Res",
      icon: <HardDrive className="w-4 h-4" />,
      badge: localCount > 0 ? String(localCount) : undefined,
    },
    {
      id: "LIKED",
      label: "Liked Songs",
      icon: <Heart className="w-4 h-4" />,
      badge: likedCount > 0 ? String(likedCount) : undefined,
    },
    {
      id: "CONNECT",
      label: "Audra Connect",
      icon: <Smartphone className="w-4 h-4" />,
      badge: connectState && connectState.devices.length > 0 ? "LIVE" : undefined,
    },
  ];

  return (
    <aside className="w-56 bg-[#090A0E] border-r border-white/[0.06] flex flex-col justify-between p-3 shrink-0">
      <div className="space-y-1">
        <div className="px-2.5 pb-1.5 pt-1 text-[10px] font-semibold uppercase tracking-widest text-zinc-500">
          Library
        </div>
        {navItems.map((item) => {
          const active = activeTab === item.id;
          return (
            <button
              key={item.id}
              onClick={() => onSelectTab(item.id)}
              className={`w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-[13px] font-medium transition cursor-pointer ${
                active
                  ? "bg-white/[0.11] text-white shadow-sm"
                  : "text-zinc-400 hover:bg-white/[0.05] hover:text-zinc-100"
              }`}
            >
              <span className="flex items-center gap-2.5">
                <span className={active ? "text-emerald-400" : ""}>{item.icon}</span>
                {item.label}
              </span>
              {item.badge && (
                <span
                  className={`text-[10px] font-bold px-1.5 py-0.5 rounded-md ${
                    item.badge === "LIVE"
                      ? "bg-emerald-500/20 text-emerald-300"
                      : "bg-white/[0.07] text-zinc-400"
                  }`}
                >
                  {item.badge}
                </span>
              )}
            </button>
          );
        })}

        <div className="px-2.5 pb-1.5 pt-5 text-[10px] font-semibold uppercase tracking-widest text-zinc-500">
          Studio Tools
        </div>
        <button
          onClick={onOpenEq}
          className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl text-[13px] font-medium text-zinc-400 hover:bg-white/[0.05] hover:text-white transition cursor-pointer"
        >
          <SlidersHorizontal className="w-4 h-4" />
          10-Band DSP EQ
        </button>
        {hasActiveTrack && (
          <button
            onClick={onOpenStudio}
            className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl text-[13px] font-medium text-zinc-400 hover:bg-white/[0.05] hover:text-white transition cursor-pointer"
          >
            <Sparkles className="w-4 h-4 text-emerald-400" />
            Now Playing Studio
          </button>
        )}
      </div>

      {/* Quick Connect Status Footer Card */}
      <button
        onClick={() => onSelectTab("CONNECT")}
        className="w-full text-left rounded-2xl bg-gradient-to-br from-white/[0.06] to-white/[0.02] border border-white/[0.08] p-3 hover:border-emerald-500/40 transition cursor-pointer"
      >
        <div className="flex items-center justify-between mb-1">
          <span className="text-[11px] font-semibold text-zinc-200">Phone ↔ PC Sync</span>
          <span
            className={`w-2 h-2 rounded-full ${
              connectState && connectState.devices.length > 0
                ? "bg-emerald-400 shadow-[0_0_8px_#34d399]"
                : "bg-zinc-600"
            }`}
          />
        </div>
        <div className="text-[11px] text-zinc-400 truncate">
          {connectState?.devices.length
            ? `${connectState.devices[0].name} ready`
            : connectState?.formattedPairCode
              ? `Code: ${connectState.formattedPairCode}`
              : "Click to pair phone"}
        </div>
      </button>
    </aside>
  );
};
