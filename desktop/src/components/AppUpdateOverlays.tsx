import React from "react";
import {
  CheckCircle2,
  ChevronDown,
  Download,
  AlertCircle,
  ExternalLink,
  RefreshCw,
} from "lucide-react";
import type { DesktopUpdateState } from "../types";

function formatMegabytes(bytes: number): string {
  if (!bytes || bytes <= 0) return "";
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

interface AppUpdateModalProps {
  state: DesktopUpdateState;
  visible: boolean;
  accentHex: string;
  onStartDownload: () => void;
  onRetryUpdate: () => void;
  onMinimize: () => void;
  onCancelDownload: () => void;
  onInstallNow: () => void;
  onDismissLater: () => void;
  onOpenReleasePage: () => void;
}

export const AppUpdateModal: React.FC<AppUpdateModalProps> = ({
  state,
  visible,
  accentHex,
  onStartDownload,
  onRetryUpdate,
  onMinimize,
  onCancelDownload,
  onInstallNow,
  onDismissLater,
  onOpenReleasePage,
}) => {
  const info = state.info;
  if (!visible || !info) return null;

  const isBusy =
    state.status === "DOWNLOADING" ||
    state.status === "VERIFYING" ||
    state.status === "INSTALLING";
  const pct = Math.min(100, Math.max(0, Math.round((state.progress || 0) * 100)));
  const sizeLabel = formatMegabytes(info.sizeBytes);
  const dlText = formatMegabytes(state.downloadedBytes);
  const totalText = formatMegabytes(state.totalBytes > 0 ? state.totalBytes : info.sizeBytes);

  const heading =
    state.status === "DOWNLOADING"
      ? "Downloading update"
      : state.status === "VERIFYING"
        ? "Verifying update"
        : state.status === "READY_TO_INSTALL"
          ? "Ready to install"
          : state.status === "INSTALLING"
            ? "Launching installer"
            : state.status === "ERROR"
              ? "Update couldn't finish"
              : "Update available";

  return (
    <div
      className="fixed inset-0 z-[70] bg-black/75 backdrop-blur-sm flex items-center justify-center p-4"
      onClick={() => {
        if (isBusy || state.status === "READY_TO_INSTALL") onMinimize();
        else onDismissLater();
      }}
    >
      <div
        className="w-full max-w-[460px] rounded-3xl bg-[#141417] border border-white/[0.1] shadow-[0_28px_80px_rgba(0,0,0,0.85)] p-6 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0 flex-1">
            <h2 className="text-[20px] font-extrabold tracking-tight text-white">{heading}</h2>
            <div className="text-xs text-[#A7A7A7] tabular-nums mt-0.5">
              v{state.currentVersion} → v{info.latestVersion}
              {sizeLabel ? ` • ${sizeLabel}` : ""}
              {info.isPortableBuild ? " • Portable" : ""}
            </div>
          </div>

          {isBusy || state.status === "READY_TO_INSTALL" ? (
            <button
              type="button"
              onClick={onMinimize}
              className="w-9 h-9 rounded-full bg-white/[0.08] hover:bg-white/[0.16] flex items-center justify-center text-white transition cursor-pointer shrink-0"
              title="Minimize to background"
            >
              <ChevronDown className="w-5 h-5" />
            </button>
          ) : (
            <div
              className="w-9 h-9 rounded-full flex items-center justify-center shrink-0"
              style={{ backgroundColor: `${accentHex}22`, color: accentHex }}
            >
              <Download className="w-4.5 h-4.5" />
            </div>
          )}
        </div>

        {/* Scrollable What's New Card (matching Audra Mobile) */}
        <div className="rounded-2xl bg-[#1C1C20] border border-white/[0.06] max-h-[280px] overflow-y-auto p-4 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <span className="text-[11.5px] font-bold uppercase tracking-wider text-[#A7A7A7]">
              What&apos;s new
              {info.combinedReleaseCount > 1 ? ` (${info.combinedReleaseCount} releases)` : ""}
            </span>
            <button
              type="button"
              onClick={onOpenReleasePage}
              className="inline-flex items-center gap-1 text-[11px] font-semibold text-zinc-400 hover:text-white transition cursor-pointer"
              title="Open full release notes on GitHub"
            >
              <span>GitHub</span>
              <ExternalLink className="w-3 h-3" />
            </button>
          </div>

          <p className="text-[13px] text-zinc-200 leading-relaxed">{info.summaryHeadline}</p>

          {info.whatsNewItems.length > 0 && (
            <div className="pt-2.5 border-t border-white/[0.07] space-y-2.5">
              {info.whatsNewItems.map((entry, idx) => (
                <div key={`${entry.title}-${idx}`} className="space-y-0.5">
                  <div className="text-[13px] font-semibold text-white leading-snug">{entry.title}</div>
                  {entry.detail && (
                    <div className="text-[12px] text-[#A7A7A7] leading-relaxed">{entry.detail}</div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Live Progress / Status Section */}
        {state.status === "DOWNLOADING" && (
          <div className="space-y-2">
            <div className="flex items-center justify-between text-xs tabular-nums">
              <span className="text-[#A7A7A7]">
                {dlText && totalText ? `${dlText} / ${totalText}` : "Downloading…"}
              </span>
              <span className="font-bold text-white">{pct}%</span>
            </div>
            <div className="h-1.5 w-full rounded-full bg-white/[0.12] overflow-hidden">
              <div
                className="h-full rounded-full transition-all duration-150"
                style={{ width: `${Math.max(4, pct)}%`, backgroundColor: accentHex }}
              />
            </div>
          </div>
        )}

        {state.status === "VERIFYING" && (
          <div className="space-y-2">
            <div className="flex items-center gap-2 text-xs text-[#A7A7A7]">
              <RefreshCw className="w-3.5 h-3.5 animate-spin" style={{ color: accentHex }} />
              <span>Verifying SHA-256 package integrity…</span>
            </div>
            <div className="h-1.5 w-full rounded-full bg-white/[0.12] overflow-hidden">
              <div
                className="h-full w-full rounded-full animate-pulse"
                style={{ backgroundColor: accentHex }}
              />
            </div>
          </div>
        )}

        {state.status === "READY_TO_INSTALL" && (
          <div className="flex items-center gap-2.5 rounded-xl bg-emerald-500/12 border border-emerald-500/25 px-3.5 py-2.5">
            <CheckCircle2 className="w-4.5 h-4.5 text-emerald-400 shrink-0" />
            <span className="text-xs font-semibold text-white">
              Update verified and ready. Audra will close and launch the Windows installer.
            </span>
          </div>
        )}

        {state.status === "INSTALLING" && (
          <div className="flex items-center gap-2 text-xs text-[#A7A7A7]">
            <RefreshCw className="w-3.5 h-3.5 animate-spin" style={{ color: accentHex }} />
            <span>Starting Windows installer… Audra will close momentarily.</span>
          </div>
        )}

        {state.status === "ERROR" && (
          <div className="flex items-start gap-2.5 rounded-xl bg-red-500/12 border border-red-500/25 px-3.5 py-2.5">
            <AlertCircle className="w-4.5 h-4.5 text-red-400 shrink-0 mt-0.5" />
            <span className="text-xs text-red-200 leading-relaxed">
              {state.errorMessage || "Update couldn't finish. Please try again."}
            </span>
          </div>
        )}

        {/* Action Buttons */}
        <div className="flex items-center gap-2.5 pt-1">
          {state.status === "DOWNLOADING" || state.status === "VERIFYING" ? (
            <>
              <button
                type="button"
                onClick={onCancelDownload}
                className="flex-1 h-11 rounded-full bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-zinc-300 transition cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={onMinimize}
                className="flex-[1.35] h-11 rounded-full bg-white text-black text-xs font-bold hover:opacity-95 transition cursor-pointer"
              >
                Minimize
              </button>
            </>
          ) : state.status === "READY_TO_INSTALL" ? (
            <>
              <button
                type="button"
                onClick={onMinimize}
                className="flex-1 h-11 rounded-full bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-white transition cursor-pointer"
              >
                Later
              </button>
              <button
                type="button"
                onClick={onInstallNow}
                className="flex-[1.35] h-11 rounded-full text-black text-xs font-extrabold hover:scale-[1.01] transition cursor-pointer"
                style={{ backgroundColor: accentHex }}
              >
                Install now
              </button>
            </>
          ) : state.status === "INSTALLING" ? (
            <button
              type="button"
              onClick={onMinimize}
              className="w-full h-11 rounded-full bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-white transition cursor-pointer"
            >
              Minimize
            </button>
          ) : state.status === "ERROR" ? (
            <>
              <button
                type="button"
                onClick={onDismissLater}
                className="flex-1 h-11 rounded-full bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-zinc-300 transition cursor-pointer"
              >
                Later
              </button>
              <button
                type="button"
                onClick={onRetryUpdate}
                className="flex-[1.35] h-11 rounded-full bg-white text-black text-xs font-bold hover:opacity-95 transition cursor-pointer"
              >
                Try again
              </button>
            </>
          ) : (
            <>
              <button
                type="button"
                onClick={onDismissLater}
                className="flex-1 h-11 rounded-full bg-white/[0.08] hover:bg-white/[0.14] text-xs font-semibold text-zinc-300 transition cursor-pointer"
              >
                Later
              </button>
              <button
                type="button"
                onClick={onStartDownload}
                className="flex-[1.35] h-11 rounded-full text-black text-xs font-extrabold hover:scale-[1.01] transition cursor-pointer"
                style={{ backgroundColor: accentHex }}
              >
                Update now
              </button>
            </>
          )}
        </div>
      </div>
    </div>
  );
};

interface MinimizedUpdatePillProps {
  state: DesktopUpdateState;
  visible: boolean;
  accentHex: string;
  onExpandOrInstall: () => void;
}

export const MinimizedUpdatePill: React.FC<MinimizedUpdatePillProps> = ({
  state,
  visible,
  accentHex,
  onExpandOrInstall,
}) => {
  const info = state.info;
  if (!visible || !info) return null;
  if (!["DOWNLOADING", "VERIFYING", "READY_TO_INSTALL", "INSTALLING", "ERROR"].includes(state.status)) {
    return null;
  }

  const pct = Math.min(100, Math.max(0, Math.round((state.progress || 0) * 100)));

  return (
    <button
      type="button"
      onClick={onExpandOrInstall}
      className="fixed top-16 left-1/2 -translate-x-1/2 z-[65] flex items-center gap-2.5 px-4 py-2 rounded-full bg-[#1C1C21]/95 border border-white/[0.12] shadow-[0_14px_38px_rgba(0,0,0,0.7)] hover:scale-[1.02] transition cursor-pointer backdrop-blur-md"
    >
      {state.status === "DOWNLOADING" && (
        <>
          <RefreshCw className="w-3.5 h-3.5 animate-spin shrink-0" style={{ color: accentHex }} />
          <span className="text-xs font-semibold text-white tabular-nums">
            Updating to v{info.latestVersion} • {pct}%
          </span>
        </>
      )}
      {state.status === "VERIFYING" && (
        <>
          <RefreshCw className="w-3.5 h-3.5 animate-spin shrink-0" style={{ color: accentHex }} />
          <span className="text-xs font-semibold text-white">Verifying v{info.latestVersion}…</span>
        </>
      )}
      {state.status === "READY_TO_INSTALL" && (
        <>
          <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />
          <span className="text-xs font-semibold text-white">
            v{info.latestVersion} ready • Click to install
          </span>
        </>
      )}
      {state.status === "INSTALLING" && (
        <>
          <RefreshCw className="w-3.5 h-3.5 animate-spin shrink-0" style={{ color: accentHex }} />
          <span className="text-xs font-semibold text-white">Launching installer…</span>
        </>
      )}
      {state.status === "ERROR" && (
        <>
          <AlertCircle className="w-4 h-4 text-red-400 shrink-0" />
          <span className="text-xs font-semibold text-white">Update failed • Click to retry</span>
        </>
      )}
    </button>
  );
};
