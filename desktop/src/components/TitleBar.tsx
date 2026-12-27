import React from "react";
import {
  ChevronLeft,
  ChevronRight,
  Home,
  Search,
  Compass,
  Minus,
  Square,
  X,
  SlidersHorizontal,
  Smartphone,
  Settings,
  LogIn,
} from "lucide-react";
import type { AudraConnectSnapshot, DesktopAccountsState, NavTab } from "../types";

interface TitleBarProps {
  activeTab: NavTab;
  searchQuery: string;
  canGoBack: boolean;
  canGoForward: boolean;
  connectState: AudraConnectSnapshot | null;
  accounts: DesktopAccountsState;
  signingInGoogle: boolean;
  accentHex: string;
  onGoBack: () => void;
  onGoForward: () => void;
  onGoHome: () => void;
  onGoExplore: () => void;
  onSearchChange: (q: string) => void;
  onSearchSubmit: (q: string) => void;
  onOpenConnect: () => void;
  onOpenEq: () => void;
  onSignInGoogle: () => void;
  onOpenSettings: () => void;
}

export const TitleBar: React.FC<TitleBarProps> = ({
  activeTab,
  searchQuery,
  canGoBack,
  canGoForward,
  connectState,
  accounts,
  signingInGoogle,
  accentHex,
  onGoBack,
  onGoForward,
  onGoHome,
  onGoExplore,
  onSearchChange,
  onSearchSubmit,
  onOpenConnect,
  onOpenEq,
  onSignInGoogle,
  onOpenSettings,
}) => {
  const peerCount = connectState?.devices.length || 0;
  const isControllingRemote = Boolean(
    connectState?.isPaired &&
      connectState.activeDeviceId &&
      connectState.activeDeviceId !== connectState.myDeviceId
  );
  const profileAvatar = accounts.audra || accounts.activeLocalProfile
    ? null
    : accounts.youtube?.avatarUrl || accounts.spotify?.avatarUrl || null;
  const profileName =
    accounts.audra?.displayName ||
    accounts.activeLocalProfile?.name ||
    accounts.youtube?.name ||
    accounts.spotify?.name ||
    null;
  const profileColor =
    accounts.audra?.avatarColor || accounts.activeLocalProfile?.avatarColor || "#1ED760";

  return (
    <header className="drag-region h-14 bg-black flex items-center justify-between px-3.5 gap-3 shrink-0 select-none">
      {/* Left: Audra Emblem + Back/Forward Nav */}
      <div className="no-drag flex items-center gap-2 min-w-[160px]">
        <button
          onClick={onGoHome}
          className="flex items-center gap-2 group cursor-pointer pr-1"
          title="Audra Home"
        >
          <img
            src="./audra-logo.jpg"
            alt="Audra"
            className="w-8 h-8 rounded-full object-cover ring-1 ring-white/15 group-hover:ring-white/40 transition"
          />
          <span className="text-[14px] font-bold tracking-tight text-white hidden sm:inline">
            Audra
          </span>
        </button>

        <div className="flex items-center gap-1 ml-1">
          <button
            onClick={onGoBack}
            disabled={!canGoBack}
            className="w-8 h-8 rounded-full flex items-center justify-center text-zinc-400 hover:text-white hover:bg-white/[0.08] disabled:opacity-30 disabled:hover:bg-transparent transition cursor-pointer"
            title="Go back"
          >
            <ChevronLeft className="w-5 h-5" />
          </button>
          <button
            onClick={onGoForward}
            disabled={!canGoForward}
            className="w-8 h-8 rounded-full flex items-center justify-center text-zinc-400 hover:text-white hover:bg-white/[0.08] disabled:opacity-30 disabled:hover:bg-transparent transition cursor-pointer"
            title="Go forward"
          >
            <ChevronRight className="w-5 h-5" />
          </button>
        </div>
      </div>

      {/* Center: Home Pill + Spotify-Style Global Search Bar with Browse/Explore */}
      <div className="no-drag flex items-center gap-2 flex-1 max-w-[540px] justify-center">
        <button
          onClick={onGoHome}
          className={`w-11 h-11 rounded-full flex items-center justify-center transition shrink-0 cursor-pointer ${
            activeTab === "HOME"
              ? "bg-[#2A2A2A] text-white"
              : "bg-[#1F1F1F] text-zinc-400 hover:text-white hover:scale-105"
          }`}
          title="Home"
        >
          <Home className="w-5 h-5" strokeWidth={activeTab === "HOME" ? 2.4 : 1.9} />
        </button>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            onSearchSubmit(searchQuery);
          }}
          className="flex items-center flex-1 h-11 rounded-full bg-[#1F1F1F] hover:bg-[#2A2A2A] focus-within:bg-[#2A2A2A] focus-within:ring-2 focus-within:ring-white/80 px-3.5 gap-2.5 transition"
        >
          <Search className="w-4.5 h-4.5 text-zinc-400 shrink-0" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="What do you want to play?"
            className="flex-1 bg-transparent text-[14px] text-white placeholder-[#A7A7A7] focus:outline-none min-w-0"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => onSearchChange("")}
              className="text-zinc-400 hover:text-white cursor-pointer"
              title="Clear search"
            >
              <X className="w-4 h-4" />
            </button>
          )}
          <div className="h-5 w-px bg-white/15 shrink-0" />
          <button
            type="button"
            onClick={onGoExplore}
            className={`p-1 rounded-full transition cursor-pointer ${
              activeTab === "EXPLORE" ? "text-white" : "text-zinc-400 hover:text-white"
            }`}
            title="Explore Charts, New Releases & Moods"
          >
            <Compass className="w-4.5 h-4.5" />
          </button>
        </form>
      </div>

      {/* Right: DSP EQ, Audra Connect, Settings Avatar & Native Windows Controls */}
      <div className="no-drag flex items-center gap-1.5 min-w-[190px] justify-end">
        <button
          onClick={onOpenEq}
          className="w-8 h-8 rounded-full flex items-center justify-center text-zinc-400 hover:text-white hover:bg-white/[0.08] transition cursor-pointer"
          title="10-Band DSP Equalizer"
        >
          <SlidersHorizontal className="w-4 h-4" />
        </button>

        <button
          onClick={onOpenConnect}
          className="relative h-8 px-2.5 rounded-full flex items-center gap-1.5 text-xs font-semibold transition cursor-pointer hover:bg-white/[0.08]"
          style={{
            color: isControllingRemote || peerCount > 0 ? accentHex : "#A7A7A7",
          }}
          title={connectState?.statusText || "Audra Connect — Sync with Phone"}
        >
          <Smartphone className="w-4 h-4" />
          {(isControllingRemote || peerCount > 0) && (
            <span className="hidden lg:inline max-w-[110px] truncate">
              {isControllingRemote ? connectState?.activeDeviceName : connectState?.devices[0]?.name}
            </span>
          )}
          {peerCount > 0 && (
            <span
              className="w-2 h-2 rounded-full shrink-0"
              style={{ backgroundColor: accentHex, boxShadow: `0 0 8px ${accentHex}` }}
            />
          )}
        </button>

        <button
          onClick={onSignInGoogle}
          className={`h-8 rounded-full flex items-center justify-center transition cursor-pointer ${
            profileName
              ? `w-8 overflow-hidden ${activeTab === "SETTINGS" ? "ring-2 ring-white" : "ring-1 ring-white/25 hover:scale-105"}`
              : "px-3 gap-1.5 bg-white text-black text-xs font-bold hover:scale-105"
          }`}
          title={profileName ? `${profileName} — Switch account or sign in` : "Sign in to Audra"}
        >
          {profileAvatar ? (
            <img src={profileAvatar} alt={profileName || "Account"} className="w-full h-full object-cover" />
          ) : profileName ? (
            <span
              className="text-xs font-extrabold w-full h-full flex items-center justify-center"
              style={{
                backgroundColor: profileColor,
                color: accounts.activeLocalProfile ? "#000000" : "#FFFFFF",
              }}
            >
              {profileName.slice(0, 1).toUpperCase()}
            </span>
          ) : (
            <>
              <LogIn className="w-3.5 h-3.5" />
              <span>{signingInGoogle ? "Waiting..." : "Sign in"}</span>
            </>
          )}
        </button>

        <button
          onClick={onOpenSettings}
          className={`w-8 h-8 rounded-full flex items-center justify-center transition cursor-pointer ${
            activeTab === "SETTINGS"
              ? "bg-[#282828] text-white"
              : "text-zinc-400 hover:text-white hover:bg-white/[0.08]"
          }`}
          title="Settings & Personalize"
        >
          <Settings className="w-4 h-4" />
        </button>

        <div className="h-4 w-px bg-white/12 mx-1" />

        <button
          onClick={() => void window.audra.minimize()}
          className="w-8 h-8 rounded-md flex items-center justify-center text-zinc-400 hover:bg-white/10 hover:text-white transition cursor-pointer"
          title="Minimize"
        >
          <Minus className="w-4 h-4" />
        </button>
        <button
          onClick={() => void window.audra.maximizeToggle()}
          className="w-8 h-8 rounded-md flex items-center justify-center text-zinc-400 hover:bg-white/10 hover:text-white transition cursor-pointer"
          title="Maximize"
        >
          <Square className="w-3.5 h-3.5" />
        </button>
        <button
          onClick={() => void window.audra.close()}
          className="w-8 h-8 rounded-md flex items-center justify-center text-zinc-400 hover:bg-red-600 hover:text-white transition cursor-pointer"
          title="Close"
        >
          <X className="w-4 h-4" />
        </button>
      </div>
    </header>
  );
};
