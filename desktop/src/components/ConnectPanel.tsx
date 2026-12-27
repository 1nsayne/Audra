import React from "react";
import {
  Laptop2,
  Smartphone,
  Cloud,
  Volume2,
  RefreshCw,
  LogOut,
  LogIn,
  ArrowRightLeft,
} from "lucide-react";
import type { AudraCloudAccount, AudraConnectSnapshot } from "../types";

interface ConnectPanelProps {
  audraAccount: AudraCloudAccount | null;
  connectState: AudraConnectSnapshot | null;
  isControllingRemote: boolean;
  onOpenSignIn: () => void;
  onSignOut: () => Promise<void>;
  onTransferToDevice: (deviceId: string) => Promise<void>;
  onPullToPc: () => Promise<void>;
  onSetRemoteVolume: (vol: number) => void;
  onSyncFavorites: () => Promise<void>;
}

export const ConnectPanel: React.FC<ConnectPanelProps> = ({
  audraAccount,
  connectState,
  isControllingRemote,
  onOpenSignIn,
  onSignOut,
  onTransferToDevice,
  onPullToPc,
  onSetRemoteVolume,
  onSyncFavorites,
}) => {
  const pcIsActive = !isControllingRemote;

  return (
    <div className="max-w-4xl mx-auto space-y-6 pb-8">
      <div className="flex items-start justify-between gap-4 flex-wrap">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-white flex items-center gap-2.5">
            <ArrowRightLeft className="w-6 h-6 text-emerald-400" />
            Audra Connect
          </h1>
          <p className="text-sm text-zinc-400 mt-1">
            Switch music seamlessly between your Android phone and Windows PC — automatic whenever both devices are signed into the same Audra account.
          </p>
        </div>

        {audraAccount && (
          <div className="flex items-center gap-2 px-3 py-1.5 rounded-full bg-white/[0.05] border border-white/10 text-xs">
            <span
              className={`w-2 h-2 rounded-full ${
                connectState?.relayConnected ? "bg-emerald-400" : "bg-amber-400 animate-pulse"
              }`}
            />
            <Cloud className="w-3.5 h-3.5 text-emerald-400" />
            <span className="text-zinc-200 font-medium">
              {connectState?.relayConnected ? "Audra Cloud Live" : "Connecting…"}
            </span>
          </div>
        )}
      </div>

      {!audraAccount ? (
        <div className="rounded-2xl bg-[#141418] border border-white/[0.08] p-10 flex flex-col items-center text-center space-y-4">
          <img
            src="./audra-logo.jpg"
            alt="Audra"
            className="w-14 h-14 rounded-full object-cover ring-1 ring-white/15 shadow-lg"
          />
          <div className="space-y-1.5 max-w-md">
            <h2 className="text-lg font-bold text-white">Sign in to connect your devices</h2>
            <p className="text-xs text-zinc-400 leading-relaxed">
              Log in with the same Audra account on your Android phone and Windows PC. Your likes, playlists, and live playback controls will sync automatically — no QR codes needed.
            </p>
          </div>
          <button
            onClick={onOpenSignIn}
            className="mt-1 inline-flex items-center gap-2 px-6 py-2.5 rounded-full bg-white text-black text-sm font-bold hover:scale-[1.02] transition cursor-pointer shadow-lg"
          >
            <LogIn className="w-4 h-4" />
            Log in or Sign up
          </button>
        </div>
      ) : (
        <>
          {/* Live Devices Grid */}
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {/* This Windows PC Card */}
            <div
              onClick={() => {
                if (!pcIsActive) void onPullToPc();
              }}
              className={`rounded-2xl p-4 border transition ${
                pcIsActive
                  ? "bg-emerald-500/12 border-emerald-500/40"
                  : "bg-white/[0.04] border-white/[0.08] hover:border-emerald-500/40 cursor-pointer"
              }`}
            >
              <div className="flex items-center gap-3.5">
                <div
                  className={`w-11 h-11 rounded-xl flex items-center justify-center ${
                    pcIsActive ? "bg-emerald-400 text-black" : "bg-white/[0.08] text-zinc-200"
                  }`}
                >
                  <Laptop2 className="w-5 h-5" />
                </div>
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2">
                    <span className="text-sm font-bold text-white truncate">
                      {connectState?.myDeviceName || "This Windows PC"}
                    </span>
                    {pcIsActive && (
                      <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-400/20 text-emerald-300">
                        ACTIVE
                      </span>
                    )}
                  </div>
                  <div className="text-xs text-zinc-400 mt-0.5">
                    {pcIsActive
                      ? "Playing locally on this PC"
                      : "Click to seamlessly switch audio to this PC"}
                  </div>
                </div>
              </div>
            </div>

            {/* Online Devices Signed Into the Same Audra Account */}
            {connectState && connectState.devices.length > 0 ? (
              connectState.devices.map((peer) => {
                const active = connectState.activeDeviceId === peer.deviceId;
                return (
                  <div
                    key={peer.deviceId}
                    onClick={() => void onTransferToDevice(peer.deviceId)}
                    className={`rounded-2xl p-4 border transition cursor-pointer ${
                      active
                        ? "bg-emerald-500/14 border-emerald-500/45"
                        : "bg-white/[0.04] border-white/[0.08] hover:border-emerald-500/40"
                    }`}
                  >
                    <div className="flex items-center gap-3.5">
                      <div
                        className={`w-11 h-11 rounded-xl flex items-center justify-center ${
                          active ? "bg-emerald-400 text-black" : "bg-white/[0.08] text-zinc-200"
                        }`}
                      >
                        <Smartphone className="w-5 h-5" />
                      </div>
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-2">
                          <span className="text-sm font-bold text-white truncate">{peer.name}</span>
                          {active && (
                            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-400/20 text-emerald-300">
                              PLAYING
                            </span>
                          )}
                        </div>
                        <div className="text-xs text-zinc-400 truncate mt-0.5">
                          {active
                            ? peer.nowPlayingTitle
                              ? `Playing "${peer.nowPlayingTitle}" · Use PC controls to remote control`
                              : "Playing on phone · Use PC controls to remote control"
                            : "Click to seamlessly switch playback to this phone"}
                        </div>
                      </div>
                    </div>

                    {active && (
                      <div
                        className="mt-3 pt-3 border-t border-white/10 flex items-center gap-2.5"
                        onClick={(e) => e.stopPropagation()}
                      >
                        <Volume2 className="w-4 h-4 text-emerald-400 shrink-0" />
                        <input
                          type="range"
                          min={0}
                          max={100}
                          value={connectState.remoteVolume}
                          onChange={(e) => onSetRemoteVolume(Number(e.target.value))}
                          className="flex-1 h-1 cursor-pointer"
                        />
                        <span className="text-xs tabular-nums text-zinc-300 w-9 text-right">
                          {connectState.remoteVolume}%
                        </span>
                      </div>
                    )}
                  </div>
                );
              })
            ) : (
              <div className="rounded-2xl p-4 border border-dashed border-white/15 bg-white/[0.02] flex items-center gap-3.5">
                <div className="w-11 h-11 rounded-xl bg-white/[0.05] flex items-center justify-center text-zinc-500">
                  <Smartphone className="w-5 h-5" />
                </div>
                <div>
                  <div className="text-sm font-semibold text-zinc-300">No other devices online yet</div>
                  <div className="text-xs text-zinc-500 mt-0.5">
                    Open Audra on your phone and log in as <strong className="text-zinc-300">{audraAccount.email}</strong> — it will appear here automatically.
                  </div>
                </div>
              </div>
            )}
          </div>

          {/* Signed-in Account Summary & Cloud Sync Bar */}
          <div className="rounded-2xl bg-[#141418] border border-white/[0.08] p-5 flex items-center justify-between gap-4 flex-wrap">
            <div className="flex items-center gap-3.5 min-w-0">
              <div
                className="w-11 h-11 rounded-full flex items-center justify-center font-black text-base text-black shrink-0"
                style={{ backgroundColor: audraAccount.avatarColor }}
              >
                {audraAccount.displayName.slice(0, 1).toUpperCase()}
              </div>
              <div className="min-w-0">
                <div className="text-sm font-bold text-white truncate">{audraAccount.displayName}</div>
                <div className="text-xs text-zinc-400 truncate">{audraAccount.email} · Cloud sync enabled</div>
              </div>
            </div>

            <div className="flex items-center gap-2.5 flex-wrap">
              <button
                onClick={() => void onSyncFavorites()}
                className="flex items-center gap-1.5 px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-white transition cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5 text-emerald-400" />
                Sync Library Now
              </button>
              <button
                onClick={() => void onSignOut()}
                className="flex items-center gap-1.5 px-4 py-2 rounded-full bg-red-500/12 hover:bg-red-500/20 text-xs font-semibold text-red-400 transition cursor-pointer"
              >
                <LogOut className="w-3.5 h-3.5" />
                Sign out
              </button>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
