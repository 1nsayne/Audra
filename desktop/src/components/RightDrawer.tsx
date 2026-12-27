import React from "react";
import { X, Trash2 } from "lucide-react";
import type { DesktopLyricLine, DesktopTrack } from "../types";

interface RightDrawerProps {
  mode: "QUEUE" | "LYRICS";
  onSwitchMode: (mode: "QUEUE" | "LYRICS") => void;
  onClose: () => void;
  currentTrack: DesktopTrack | null;
  queue: DesktopTrack[];
  queueLabel: string;
  lyrics: DesktopLyricLine[];
  positionSec: number;
  onPlayFromQueue: (track: DesktopTrack) => void;
  onRemoveFromQueue: (trackId: string) => void;
  onSeek: (sec: number) => void;
}

export const RightDrawer: React.FC<RightDrawerProps> = ({
  mode,
  onSwitchMode,
  onClose,
  currentTrack,
  queue,
  queueLabel,
  lyrics,
  positionSec,
  onPlayFromQueue,
  onRemoveFromQueue,
  onSeek,
}) => {
  const activeLyricIdx = lyrics.reduce((acc, line, idx) => (line.timeSec <= positionSec ? idx : acc), -1);

  return (
    <aside className="w-80 bg-[#0A0B0F] border-l border-white/[0.07] flex flex-col shrink-0">
      <div className="px-4 py-3 border-b border-white/[0.06] flex items-center justify-between">
        <div className="flex items-center gap-1 p-0.5 rounded-lg bg-white/[0.05]">
          <button
            onClick={() => onSwitchMode("QUEUE")}
            className={`px-3 py-1 rounded-md text-xs font-semibold transition cursor-pointer ${
              mode === "QUEUE" ? "bg-white text-black" : "text-zinc-400 hover:text-white"
            }`}
          >
            Up Next
          </button>
          <button
            onClick={() => onSwitchMode("LYRICS")}
            className={`px-3 py-1 rounded-md text-xs font-semibold transition cursor-pointer ${
              mode === "LYRICS" ? "bg-white text-black" : "text-zinc-400 hover:text-white"
            }`}
          >
            Lyrics
          </button>
        </div>
        <button
          onClick={onClose}
          className="p-1.5 rounded-lg text-zinc-400 hover:text-white hover:bg-white/[0.07] cursor-pointer"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      {mode === "QUEUE" ? (
        <div className="flex-1 overflow-y-auto p-3 space-y-3">
          {currentTrack && (
            <div>
              <div className="text-[10px] font-semibold uppercase tracking-widest text-zinc-500 px-2 mb-1.5">
                Now Playing
              </div>
              <div className="flex items-center gap-2.5 p-2 rounded-xl bg-emerald-500/12 border border-emerald-500/25">
                {currentTrack.artworkUrl ? (
                  <img src={currentTrack.artworkUrl} alt="" className="w-10 h-10 rounded-lg object-cover shrink-0" />
                ) : (
                  <div className="w-10 h-10 rounded-lg bg-zinc-800 shrink-0" />
                )}
                <div className="min-w-0 flex-1">
                  <div className="text-xs font-bold text-emerald-300 truncate">{currentTrack.title}</div>
                  <div className="text-[11px] text-zinc-400 truncate">{currentTrack.artist}</div>
                </div>
              </div>
            </div>
          )}

          <div>
            <div className="text-[10px] font-semibold uppercase tracking-widest text-zinc-500 px-2 mb-1.5">
              Up Next · {queueLabel}
            </div>
            {queue.length === 0 ? (
              <div className="text-xs text-zinc-500 px-2 py-4">Queue is empty. Play a song to start smart radio.</div>
            ) : (
              <div className="space-y-1">
                {queue.map((t) => (
                  <div
                    key={t.id}
                    className="group flex items-center gap-2.5 p-2 rounded-xl hover:bg-white/[0.06] transition"
                  >
                    <button
                      onClick={() => onPlayFromQueue(t)}
                      className="flex items-center gap-2.5 min-w-0 flex-1 text-left cursor-pointer"
                    >
                      {t.artworkUrl ? (
                        <img src={t.artworkUrl} alt="" className="w-9 h-9 rounded-lg object-cover shrink-0" />
                      ) : (
                        <div className="w-9 h-9 rounded-lg bg-zinc-800 shrink-0" />
                      )}
                      <div className="min-w-0 flex-1">
                        <div className="text-xs font-medium text-white truncate">{t.title}</div>
                        <div className="text-[11px] text-zinc-400 truncate">{t.artist}</div>
                      </div>
                    </button>
                    <button
                      onClick={() => onRemoveFromQueue(t.id)}
                      className="opacity-0 group-hover:opacity-100 p-1.5 rounded-lg text-zinc-400 hover:text-red-400 transition cursor-pointer"
                      title="Remove from queue"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="flex-1 overflow-y-auto p-4 space-y-2.5">
          {lyrics.length === 0 ? (
            <div className="text-xs text-zinc-500 text-center py-10">No synced lyrics available for this song.</div>
          ) : (
            lyrics.map((line, i) => {
              const active = i === activeLyricIdx;
              return (
                <button
                  key={`${line.timeSec}-${i}`}
                  onClick={() => onSeek(line.timeSec)}
                  className={`block w-full text-left transition cursor-pointer ${
                    active ? "text-white font-bold text-[15px]" : "text-zinc-500 hover:text-zinc-300 text-xs"
                  }`}
                >
                  {line.text}
                </button>
              );
            })
          )}
        </div>
      )}
    </aside>
  );
};
