import React, { useState } from "react";
import {
  Laptop2,
  Smartphone,
  Wifi,
  Cloud,
  Copy,
  Check,
  RefreshCw,
  Volume2,
  Heart,
  Unlink,
  ArrowRightLeft,
} from "lucide-react";
import type { AudraConnectSnapshot } from "../types";

interface ConnectPanelProps {
  connectState: AudraConnectSnapshot | null;
  isControllingRemote: boolean;
  onPairCode: (code: string) => Promise<void>;
  onRegenerateCode: () => Promise<void>;
  onUnpair: () => Promise<void>;
  onTransferToDevice: (deviceId: string) => Promise<void>;
  onPullToPc: () => Promise<void>;
  onSetRemoteVolume: (vol: number) => void;
  onSyncFavorites: () => Promise<void>;
}

export const ConnectPanel: React.FC<ConnectPanelProps> = ({
  connectState,
  isControllingRemote,
  onPairCode,
  onRegenerateCode,
  onUnpair,
  onTransferToDevice,
  onPullToPc,
  onSetRemoteVolume,
  onSyncFavorites,
}) => {
  const [inputCode, setInputCode] = useState("");
  const [copied, setCopied] = useState(false);

  const copyCode = async () => {
    if (!connectState?.pairCode) return;
    await navigator.clipboard.writeText(connectState.pairCode);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const pcIsActive = !isControllingRemote;

  return (
    <div className="max-w-4xl mx-auto space-y-6 pb-8">
      <div className="flex items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-white flex items-center gap-2.5">
            <ArrowRightLeft className="w-6 h-6 text-emerald-400" />
            Audra Connect
          </h1>
          <p className="text-sm text-zinc-400 mt-1">
            Switch music seamlessly between your Android phone and Windows PC — encrypted over Local Wi-Fi with automatic Cloud Relay fallback.
          </p>
        </div>

        {connectState && (
          <div className="flex items-center gap-2 px-3 py-1.5 rounded-full bg-white/[0.05] border border-white/10 text-xs">
            {connectState.transport === "LAN_WIFI" ? (
              <Wifi className="w-3.5 h-3.5 text-emerald-400" />
            ) : (
              <Cloud className="w-3.5 h-3.5 text-sky-400" />
            )}
            <span className="text-zinc-200 font-medium">
              {connectState.transport === "LAN_WIFI"
                ? "Local Wi-Fi Direct"
                : connectState.relayConnected
                  ? "Encrypted Cloud Relay"
                  : "Connecting..."}
            </span>
          </div>
        )}
      </div>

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
                  ? `Playing locally · LAN ${connectState?.lanHost || "127.0.0.1"}:${connectState?.lanPort || 47922}`
                  : "Click to seamlessly pull playback onto this PC"}
              </div>
            </div>
          </div>
        </div>

        {/* Paired Remote Devices */}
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
                      <span className="text-[10px] px-1.5 py-0.5 rounded bg-white/[0.08] text-zinc-300">
                        {peer.transport === "LAN_WIFI" ? "Wi-Fi" : "Relay"}
                      </span>
                      {active && (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-400/20 text-emerald-300">
                          PLAYING
                        </span>
                      )}
                    </div>
                    <div className="text-xs text-zinc-400 truncate mt-0.5">
                      {active
                        ? "Playing on phone · Use PC controls to remote control"
                        : "Click to seamlessly transfer current track & queue to phone"}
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
              <div className="text-sm font-semibold text-zinc-300">Waiting for Android phone...</div>
              <div className="text-xs text-zinc-500 mt-0.5">
                Open Audra Android → Now Playing → Output → Pair PC and enter the code below.
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Pairing Code + QR + Actions */}
      <div className="rounded-2xl bg-[#0D0F14] border border-white/[0.08] p-6 grid grid-cols-1 md:grid-cols-[200px_1fr] gap-6 items-center">
        <div className="flex flex-col items-center">
          {connectState?.qrDataUrl ? (
            <img
              src={connectState.qrDataUrl}
              alt="Audra Connect QR"
              className="w-44 h-44 rounded-2xl border border-emerald-500/30 bg-[#090B0E] p-1"
            />
          ) : (
            <div className="w-44 h-44 rounded-2xl border border-white/10 bg-black/40 flex items-center justify-center text-xs text-zinc-500">
              QR Ready on Pair
            </div>
          )}
          <span className="text-[11px] text-zinc-500 mt-2">End-to-End AES-256-GCM</span>
        </div>

        <div className="space-y-4">
          <div>
            <div className="text-xs uppercase tracking-widest text-zinc-500 font-semibold">
              Your Audra Connect Code
            </div>
            <div className="mt-1.5 flex items-center gap-3 flex-wrap">
              <span className="text-3xl font-mono font-bold tracking-[0.18em] text-emerald-400">
                {connectState?.formattedPairCode || "----"}
              </span>
              <button
                onClick={() => void copyCode()}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white/[0.08] hover:bg-white/[0.14] text-xs font-medium text-white transition cursor-pointer"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? "Copied" : "Copy"}
              </button>
              <button
                onClick={() => void onRegenerateCode()}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white/[0.06] hover:bg-white/[0.12] text-xs font-medium text-zinc-300 transition cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                New Code
              </button>
            </div>
          </div>

          <div className="pt-2 border-t border-white/[0.07]">
            <div className="text-xs text-zinc-400 mb-2">Or enter a code generated on your Android phone:</div>
            <div className="flex items-center gap-2">
              <input
                type="text"
                value={inputCode}
                onChange={(e) => setInputCode(e.target.value)}
                placeholder="e.g. AB12-CD34"
                className="flex-1 bg-white/[0.06] border border-white/10 rounded-xl px-3.5 py-2 text-sm text-white placeholder-zinc-500 focus:outline-none focus:border-emerald-400"
              />
              <button
                onClick={() => {
                  if (inputCode.trim()) {
                    void onPairCode(inputCode.trim());
                    setInputCode("");
                  }
                }}
                className="px-4 py-2 rounded-xl bg-emerald-400 text-black text-xs font-bold hover:bg-emerald-300 transition cursor-pointer"
              >
                Pair
              </button>
            </div>
          </div>

          <div className="flex items-center gap-2.5 pt-1 flex-wrap">
            <button
              onClick={() => void onSyncFavorites()}
              className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-white/[0.07] hover:bg-white/[0.12] text-xs font-semibold text-white transition cursor-pointer"
            >
              <Heart className="w-3.5 h-3.5 text-rose-400" />
              Sync Liked Songs to Phone
            </button>
            {connectState?.isPaired && (
              <button
                onClick={() => void onUnpair()}
                className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-red-500/10 hover:bg-red-500/20 text-xs font-semibold text-red-400 transition cursor-pointer"
              >
                <Unlink className="w-3.5 h-3.5" />
                Unpair
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
