import React, { useEffect, useRef, useState } from "react";
import {
  ChevronLeft,
  ChevronRight,
  Home,
  Search,
  Compass,
  Minus,
  Square,
  Copy,
  X,
  Speaker,
  Laptop2,
  Smartphone,
  Check,
  Volume2,
  Settings,
  LogIn,
  LogOut,
  Pencil,
  ArrowDownCircle,
} from "lucide-react";
import type { AudraConnectSnapshot, DesktopAccountsState, DesktopUpdateState, NavTab } from "../types";
import { ArtworkImg } from "./UiPrimitives";
import { tr } from "../utils/i18n";

interface TitleBarProps {
  activeTab: NavTab;
  searchQuery: string;
  canGoBack: boolean;
  canGoForward: boolean;
  connectState: AudraConnectSnapshot | null;
  accounts: DesktopAccountsState;
  accentHex: string;
  appLanguage?: string;
  updateState?: DesktopUpdateState | null;
  onOpenUpdateModal?: () => void;
  onGoBack: () => void;
  onGoForward: () => void;
  onGoHome: () => void;
  onGoExplore: () => void;
  onSearchChange: (q: string) => void;
  onSearchSubmit: (q: string) => void;
  onOpenConnect: () => void;
  onTransferToDevice: (deviceId: string) => void;
  onPullToPc: () => void;
  onSetRemoteVolume: (vol: number) => void;
  onOpenSignIn: () => void;
  onOpenEditProfile: () => void;
  onSignOut: () => void;
  onOpenSettings: () => void;
}

export const TitleBar: React.FC<TitleBarProps> = ({
  activeTab,
  searchQuery,
  canGoBack,
  canGoForward,
  connectState,
  accounts,
  accentHex,
  appLanguage = "English",
  updateState = null,
  onOpenUpdateModal,
  onGoBack,
  onGoForward,
  onGoHome,
  onGoExplore,
  onSearchChange,
  onSearchSubmit,
  onOpenConnect,
  onTransferToDevice,
  onPullToPc,
  onSetRemoteVolume,
  onOpenSignIn,
  onOpenEditProfile,
  onSignOut,
  onOpenSettings,
}) => {
  const [outputMenuOpen, setOutputMenuOpen] = useState(false);
  const [accountMenuOpen, setAccountMenuOpen] = useState(false);
  const [isMaximized, setIsMaximized] = useState(false);
  const outputMenuRef = useRef<HTMLDivElement | null>(null);
  const accountMenuRef = useRef<HTMLDivElement | null>(null);
  const searchInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    void window.audra.isMaximized?.().then(setIsMaximized).catch(() => {});
    const unsub = window.audra.onMaximizeChanged?.(setIsMaximized);
    return () => unsub?.();
  }, []);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOutputMenuOpen(false);
        setAccountMenuOpen(false);
      } else if ((e.ctrlKey || e.metaKey) && (e.key.toLowerCase() === "k" || e.key.toLowerCase() === "l")) {
        e.preventDefault();
        searchInputRef.current?.focus();
        searchInputRef.current?.select();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, []);

  useEffect(() => {
    if (!outputMenuOpen && !accountMenuOpen) return;
    const onDown = (e: MouseEvent) => {
      if (outputMenuRef.current && !outputMenuRef.current.contains(e.target as Node)) {
        setOutputMenuOpen(false);
      }
      if (accountMenuRef.current && !accountMenuRef.current.contains(e.target as Node)) {
        setAccountMenuOpen(false);
      }
    };
    window.addEventListener("mousedown", onDown);
    return () => window.removeEventListener("mousedown", onDown);
  }, [outputMenuOpen, accountMenuOpen]);

  const peerCount = connectState?.devices.length || 0;
  const isControllingRemote = Boolean(
    connectState?.isPaired &&
      connectState.activeDeviceId &&
      connectState.activeDeviceId !== connectState.myDeviceId
  );
  const profileAvatar = accounts.audra
    ? accounts.audra.avatarUrl || null
    : accounts.activeLocalProfile
      ? null
      : accounts.youtube?.avatarUrl || accounts.spotify?.avatarUrl || null;
  const profileName =
    accounts.audra?.displayName ||
    accounts.activeLocalProfile?.name ||
    accounts.youtube?.name ||
    accounts.spotify?.name ||
    null;
  const profileEmail = accounts.audra?.email || null;
  const profileColor =
    accounts.audra?.avatarColor || accounts.activeLocalProfile?.avatarColor || accentHex;

  return (
    <header className="drag-region h-14 bg-black flex items-center justify-between px-3.5 gap-3 shrink-0 select-none">
      {/* Left: Compact Brand + Back/Forward (leaves generous draggable gap on the right) */}
      <div className="no-drag flex items-center gap-1.5 shrink-0">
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
          <span className="text-[14px] font-bold tracking-tight text-white hidden xl:inline">
            Audra
          </span>
        </button>

        <div className="flex items-center gap-0.5 ml-0.5">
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

      {/* Center: Home Pill + Search Bar (outer spacer remains draggable!) */}
      <div className="flex-1 flex items-center justify-center min-w-0 px-2">
        <div className="no-drag flex items-center gap-2 w-full max-w-[460px]">
          <button
            onClick={onGoHome}
            className={`w-10 h-10 rounded-full flex items-center justify-center transition shrink-0 cursor-pointer ${
              activeTab === "HOME"
                ? "bg-[#2A2A2A] text-white"
                : "bg-[#1F1F1F] text-zinc-400 hover:text-white hover:scale-105"
            }`}
            title="Home"
          >
            <Home className="w-4.5 h-4.5" strokeWidth={activeTab === "HOME" ? 2.4 : 1.9} />
          </button>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              onSearchSubmit(searchQuery);
            }}
            className="flex items-center flex-1 h-10 rounded-full bg-[#1F1F1F] hover:bg-[#2A2A2A] focus-within:bg-[#2A2A2A] focus-within:ring-2 focus-within:ring-white/80 px-3.5 gap-2 transition min-w-0"
          >
            <Search className="w-4 h-4 text-zinc-400 shrink-0" />
            <input
              ref={searchInputRef}
              type="text"
              value={searchQuery}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder={`${tr(appLanguage, "searchPlaceholder")} (Ctrl+K)`}
              className="flex-1 bg-transparent text-[13.5px] text-white placeholder-[#A7A7A7] focus:outline-none min-w-0"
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
            <div className="h-4 w-px bg-white/15 shrink-0" />
            <button
              type="button"
              onClick={onGoExplore}
              className={`p-1 rounded-full transition cursor-pointer ${
                activeTab === "EXPLORE" ? "text-white" : "text-zinc-400 hover:text-white"
              }`}
              title="Explore Charts, New Releases & Moods"
            >
              <Compass className="w-4 h-4" />
            </button>
          </form>
        </div>
      </div>

      {/* Right: Update Pill (when available), Output Speaker Switcher, Account Avatar/Menu, Settings & Native Window Controls */}
      <div className="no-drag flex items-center gap-1.5 shrink-0">
        {updateState?.info &&
          onOpenUpdateModal &&
          ["AVAILABLE", "DOWNLOADING", "VERIFYING", "READY_TO_INSTALL", "ERROR"].includes(updateState.status) && (
            <button
              type="button"
              onClick={onOpenUpdateModal}
              className="h-7 px-2.5 rounded-full flex items-center gap-1.5 text-[11px] font-bold transition cursor-pointer hover:scale-[1.03]"
              style={{
                backgroundColor: `${accentHex}24`,
                color: accentHex,
                border: `1px solid ${accentHex}55`,
              }}
              title={`Update available: Audra v${updateState.info.latestVersion}`}
            >
              <ArrowDownCircle className="w-3.5 h-3.5 shrink-0" />
              <span className="hidden md:inline">
                {updateState.status === "READY_TO_INSTALL"
                  ? `Install v${updateState.info.latestVersion}`
                  : updateState.status === "DOWNLOADING"
                    ? `${Math.round((updateState.progress || 0) * 100)}%`
                    : `Update v${updateState.info.latestVersion}`}
              </span>
            </button>
          )}

        {/* Top Speaker / Output Switcher (Output to PC or Mobile) */}
        <div className="relative" ref={outputMenuRef}>
          <button
            onClick={() => {
              setAccountMenuOpen(false);
              setOutputMenuOpen((v) => !v);
            }}
            className="relative h-8 px-2.5 rounded-full flex items-center gap-1.5 text-xs font-semibold transition cursor-pointer hover:bg-white/[0.08]"
            style={{
              color: isControllingRemote ? accentHex : "var(--audra-icon)",
            }}
            title={
              isControllingRemote
                ? `Playing on ${connectState?.activeDeviceName || "Mobile"} — Click to switch output`
                : peerCount > 0
                  ? `Playing on This PC · ${connectState?.devices[0]?.name} online`
                  : "Output device — Switch between PC & Mobile"
            }
          >
            <Speaker className="w-4 h-4 shrink-0" />
            {isControllingRemote && (
              <span className="hidden lg:inline max-w-[115px] truncate">
                {connectState?.activeDeviceName}
              </span>
            )}
            {peerCount > 0 && (
              <span
                className="w-2 h-2 rounded-full shrink-0"
                style={{
                  backgroundColor: accentHex,
                  boxShadow: isControllingRemote ? `0 0 8px ${accentHex}` : "none",
                }}
              />
            )}
          </button>

          {outputMenuOpen && (
            <div className="absolute right-0 top-10 z-50 w-72 rounded-2xl bg-[#16161A] border border-white/[0.1] shadow-[0_24px_60px_rgba(0,0,0,0.85)] p-3 space-y-2.5">
              <div className="flex items-center justify-between px-1">
                <span className="text-xs font-bold text-white">Output device</span>
                <span className="text-[10px] font-semibold text-zinc-400">
                  {connectState?.relayConnected ? "Live Sync" : accounts.audra ? "Connecting…" : "Offline"}
                </span>
              </div>

              {/* Output to PC */}
              <button
                onClick={() => {
                  if (isControllingRemote) onPullToPc();
                  setOutputMenuOpen(false);
                }}
                className="w-full flex items-center gap-3 p-2.5 rounded-xl text-left transition cursor-pointer border"
                style={
                  !isControllingRemote
                    ? {
                        backgroundColor: `${accentHex}22`,
                        borderColor: `${accentHex}66`,
                      }
                    : {
                        backgroundColor: "rgba(255,255,255,0.04)",
                        borderColor: "transparent",
                      }
                }
              >
                <div
                  className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0"
                  style={
                    !isControllingRemote
                      ? { backgroundColor: accentHex, color: "#000000" }
                      : { backgroundColor: "var(--audra-chip)", color: "var(--audra-icon)" }
                  }
                >
                  <Laptop2 className="w-4 h-4" />
                </div>
                <div className="min-w-0 flex-1">
                  <div className="text-xs font-bold text-white truncate">Output to PC</div>
                  <div className="text-[11px] text-zinc-400 truncate">
                    {!isControllingRemote
                      ? `${connectState?.myDeviceName || "This Windows PC"} · Active`
                      : "Switch audio to this PC"}
                  </div>
                </div>
                {!isControllingRemote && (
                  <Check className="w-4 h-4 shrink-0" style={{ color: accentHex }} />
                )}
              </button>

              {/* Output to Mobile / Other Online Devices */}
              {connectState && connectState.devices.length > 0 ? (
                connectState.devices.map((peer) => {
                  const active = connectState.activeDeviceId === peer.deviceId;
                  const isMobilePeer = peer.type === "ANDROID";
                  return (
                    <div key={peer.deviceId} className="space-y-2">
                      <button
                        onClick={() => {
                          if (!active) onTransferToDevice(peer.deviceId);
                          setOutputMenuOpen(false);
                        }}
                        className="w-full flex items-center gap-3 p-2.5 rounded-xl text-left transition cursor-pointer border hover:bg-white/[0.08]"
                        style={
                          active
                            ? {
                                backgroundColor: `${accentHex}22`,
                                borderColor: `${accentHex}66`,
                              }
                            : {
                                backgroundColor: "rgba(255,255,255,0.04)",
                                borderColor: "transparent",
                              }
                        }
                      >
                        <div
                          className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0"
                          style={
                            active
                              ? { backgroundColor: accentHex, color: "#000000" }
                              : { backgroundColor: "var(--audra-chip)", color: "var(--audra-icon)" }
                          }
                        >
                          {isMobilePeer ? <Smartphone className="w-4 h-4" /> : <Laptop2 className="w-4 h-4" />}
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="text-xs font-bold text-white truncate">
                            {isMobilePeer ? `Output to Mobile · ${peer.name}` : `Output to PC · ${peer.name}`}
                          </div>
                          <div className="text-[11px] text-zinc-400 truncate">
                            {active
                              ? peer.nowPlayingTitle
                                ? `Playing "${peer.nowPlayingTitle}"`
                                : isMobilePeer
                                  ? "Active on mobile"
                                  : "Active on remote PC"
                              : isMobilePeer
                                ? "Switch audio to your phone"
                                : "Switch audio to this PC"}
                          </div>
                        </div>
                        {active && <Check className="w-4 h-4 shrink-0" style={{ color: accentHex }} />}
                      </button>

                      {active && (
                        <div className="flex items-center gap-2 px-2 pb-1">
                          <Volume2 className="w-3.5 h-3.5 shrink-0" style={{ color: accentHex }} />
                          <input
                            type="range"
                            min={0}
                            max={100}
                            value={connectState.remoteVolume}
                            onChange={(e) => onSetRemoteVolume(Number(e.target.value))}
                            className="audra-slider flex-1 cursor-pointer"
                            style={{
                              background: `linear-gradient(to right, ${accentHex} ${connectState.remoteVolume}%, rgba(255,255,255,0.22) ${connectState.remoteVolume}%)`,
                            }}
                          />
                          <span className="text-[11px] tabular-nums text-zinc-300 w-8 text-right">
                            {connectState.remoteVolume}%
                          </span>
                        </div>
                      )}
                    </div>
                  );
                })
              ) : accounts.audra ? (
                <div className="rounded-xl bg-white/[0.03] border border-white/[0.06] px-3 py-2.5 text-[11px] text-zinc-400 leading-relaxed">
                  No mobile device online yet. Open Audra on your phone signed in as{" "}
                  <span className="text-zinc-200 font-semibold">{accounts.audra.email}</span> — it connects automatically.
                </div>
              ) : (
                <button
                  onClick={() => {
                    setOutputMenuOpen(false);
                    onOpenSignIn();
                  }}
                  className="w-full py-2 rounded-full bg-white text-black text-xs font-bold hover:opacity-95 transition cursor-pointer"
                >
                  Sign in with Google to sync Mobile
                </button>
              )}

              <div className="pt-1.5 border-t border-white/[0.07] flex items-center justify-between">
                <button
                  onClick={() => {
                    setOutputMenuOpen(false);
                    onOpenConnect();
                  }}
                  className="text-[11px] font-semibold text-zinc-400 hover:text-white transition cursor-pointer"
                >
                  Open Connect view
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Account Avatar / Sign-in Button */}
        <div className="relative" ref={accountMenuRef}>
          <button
            onClick={() => {
              if (!profileName) {
                onOpenSignIn();
              } else {
                setOutputMenuOpen(false);
                setAccountMenuOpen((v) => !v);
              }
            }}
            className={`h-8 rounded-full flex items-center justify-center transition cursor-pointer ${
              profileName
                ? `w-8 overflow-hidden ${accountMenuOpen ? "ring-2 ring-white" : "ring-1 ring-white/25 hover:scale-105"}`
                : "px-3 gap-1.5 bg-white text-black text-xs font-bold hover:scale-105"
            }`}
            title={profileName ? `${profileName} — Account menu` : "Sign in to Audra"}
          >
            {profileAvatar ? (
              <ArtworkImg src={profileAvatar} alt={profileName || "Account"} className="w-full h-full object-cover" />
            ) : profileName ? (
              <span
                className="text-xs font-extrabold w-full h-full flex items-center justify-center text-black"
                style={{ backgroundColor: profileColor }}
              >
                {profileName.slice(0, 1).toUpperCase()}
              </span>
            ) : (
              <>
                <LogIn className="w-3.5 h-3.5" />
                <span>Sign in</span>
              </>
            )}
          </button>

          {accountMenuOpen && profileName && (
            <div className="absolute right-0 top-10 z-50 w-56 rounded-2xl bg-[#16161A] border border-white/[0.1] shadow-[0_24px_60px_rgba(0,0,0,0.85)] p-2 space-y-1">
              <div className="px-2.5 py-2 border-b border-white/[0.07]">
                <div className="text-xs font-bold text-white truncate">{profileName}</div>
                {profileEmail && <div className="text-[11px] text-zinc-400 truncate mt-0.5">{profileEmail}</div>}
              </div>
              {accounts.audra && (
                <button
                  onClick={() => {
                    setAccountMenuOpen(false);
                    onOpenEditProfile();
                  }}
                  className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-lg text-xs font-medium text-zinc-200 hover:bg-white/[0.08] transition cursor-pointer"
                >
                  <Pencil className="w-3.5 h-3.5 text-zinc-400" />
                  Edit profile
                </button>
              )}
              {accounts.audra && (
                <button
                  onClick={() => {
                    setAccountMenuOpen(false);
                    onSignOut();
                  }}
                  className="w-full flex items-center gap-2.5 px-2.5 py-2 rounded-lg text-xs font-semibold text-red-400 hover:bg-red-500/12 transition cursor-pointer"
                >
                  <LogOut className="w-3.5 h-3.5" />
                  Sign out
                </button>
              )}
            </div>
          )}
        </div>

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

        <div className="h-4 w-px bg-white/12 mx-0.5" />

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
          title={isMaximized ? "Restore" : "Maximize"}
        >
          {isMaximized ? <Copy className="w-3.5 h-3.5" /> : <Square className="w-3.5 h-3.5" />}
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
