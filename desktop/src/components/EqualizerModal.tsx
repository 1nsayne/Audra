import React from "react";
import { X, SlidersHorizontal } from "lucide-react";
import { EQ_FREQUENCIES, EQ_PRESETS } from "../types";

interface EqualizerModalProps {
  eqEnabled: boolean;
  eqBands: number[];
  normalizationEnabled: boolean;
  onToggleEq: (enabled: boolean) => void;
  onChangeBand: (index: number, db: number) => void;
  onApplyPreset: (bands: number[]) => void;
  onToggleNormalization: (enabled: boolean) => void;
  onClose: () => void;
}

export const EqualizerModal: React.FC<EqualizerModalProps> = ({
  eqEnabled,
  eqBands,
  normalizationEnabled,
  onToggleEq,
  onChangeBand,
  onApplyPreset,
  onToggleNormalization,
  onClose,
}) => {
  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-2xl rounded-3xl bg-[#0D0F14] border border-white/10 p-6 shadow-2xl space-y-5">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <SlidersHorizontal className="w-5 h-5 text-emerald-400" />
            <div>
              <h2 className="text-lg font-bold text-white">10-Band DSP Equalizer</h2>
              <p className="text-xs text-zinc-400">Real-time Web Audio Biquad EQ + Peak Limiter</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 rounded-full bg-white/[0.06] hover:bg-white/[0.12] text-zinc-300 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="flex items-center justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-2 flex-wrap">
            {EQ_PRESETS.map((p) => (
              <button
                key={p.id}
                onClick={() => onApplyPreset(p.bands)}
                className="px-3 py-1.5 rounded-full bg-white/[0.06] hover:bg-white/[0.14] text-xs font-medium text-zinc-200 transition cursor-pointer"
              >
                {p.name}
              </button>
            ))}
          </div>
          <label className="flex items-center gap-2 text-xs font-semibold text-zinc-200 cursor-pointer">
            <input
              type="checkbox"
              checked={eqEnabled}
              onChange={(e) => onToggleEq(e.target.checked)}
              className="accent-emerald-400"
            />
            EQ Active
          </label>
        </div>

        {/* 10 Vertical Band Sliders */}
        <div className="grid grid-cols-10 gap-2 pt-2 pb-1">
          {EQ_FREQUENCIES.map((freq, idx) => {
            const val = eqBands[idx] ?? 0;
            const label = freq >= 1000 ? `${freq / 1000}k` : `${freq}`;
            return (
              <div key={freq} className="flex flex-col items-center gap-2">
                <span className="text-[10px] tabular-nums text-emerald-400 font-semibold">
                  {val > 0 ? `+${val.toFixed(1)}` : val.toFixed(1)}
                </span>
                <div className="h-36 flex items-center justify-center">
                  <input
                    type="range"
                    min={-10}
                    max={10}
                    step={0.5}
                    value={val}
                    disabled={!eqEnabled}
                    onChange={(e) => onChangeBand(idx, Number(e.target.value))}
                    className="w-32 -rotate-90 cursor-pointer disabled:opacity-40"
                  />
                </div>
                <span className="text-[11px] text-zinc-400 font-medium">{label}</span>
              </div>
            );
          })}
        </div>

        <div className="pt-3 border-t border-white/[0.07] flex items-center justify-between">
          <div>
            <div className="text-sm font-semibold text-white">Loudness Normalization</div>
            <div className="text-xs text-zinc-400">Balances quiet & loud tracks cleanly with automatic EQ headroom</div>
          </div>
          <input
            type="checkbox"
            checked={normalizationEnabled}
            onChange={(e) => onToggleNormalization(e.target.checked)}
            className="w-4 h-4 accent-emerald-400 cursor-pointer"
          />
        </div>
      </div>
    </div>
  );
};
