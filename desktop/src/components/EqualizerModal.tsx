import React, { useEffect } from "react";
import { X, SlidersHorizontal } from "lucide-react";
import { EQ_FREQUENCIES, EQ_PRESETS } from "../types";

interface EqualizerModalProps {
  eqEnabled: boolean;
  eqBands: number[];
  normalizationEnabled: boolean;
  accentHex: string;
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
  accentHex,
  onToggleEq,
  onChangeBand,
  onApplyPreset,
  onToggleNormalization,
  onClose,
}) => {
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  const activePresetId =
    EQ_PRESETS.find(
      (p) => p.bands.length === eqBands.length && p.bands.every((v, i) => Math.abs(v - (eqBands[i] ?? 0)) < 0.05)
    )?.id || null;

  return (
    <div
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-2xl rounded-3xl bg-[#0D0F14] border border-white/10 p-6 shadow-2xl space-y-5"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <SlidersHorizontal className="w-5 h-5" style={{ color: accentHex }} />
            <div>
              <h2 className="text-lg font-bold text-white">10-Band DSP Equalizer</h2>
              <p className="text-xs text-zinc-400">Real-time Web Audio Biquad EQ + Peak Limiter</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 rounded-full bg-white/[0.06] hover:bg-white/[0.12] text-zinc-300 cursor-pointer"
            title="Close (Esc)"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="flex items-center justify-between gap-3 flex-wrap">
          <div className="flex items-center gap-2 flex-wrap">
            {EQ_PRESETS.map((p) => {
              const isSelected = activePresetId === p.id;
              return (
                <button
                  key={p.id}
                  onClick={() => onApplyPreset(p.bands)}
                  className="px-3 py-1.5 rounded-full text-xs font-semibold transition cursor-pointer"
                  style={
                    isSelected
                      ? { backgroundColor: accentHex, color: "#000000" }
                      : { backgroundColor: "var(--audra-chip)", color: "var(--audra-text)" }
                  }
                >
                  {p.name}
                </button>
              );
            })}
          </div>
          <label className="flex items-center gap-2 text-xs font-semibold text-zinc-200 cursor-pointer">
            <input
              type="checkbox"
              checked={eqEnabled}
              onChange={(e) => onToggleEq(e.target.checked)}
              style={{ accentColor: accentHex }}
            />
            EQ Active
          </label>
        </div>

        {/* 10 Clean Vertical Band Sliders (zero column overflow) */}
        <div className="grid grid-cols-10 gap-1.5 pt-2 pb-1">
          {EQ_FREQUENCIES.map((freq, idx) => {
            const val = eqBands[idx] ?? 0;
            const label = freq >= 1000 ? `${freq / 1000}k` : `${freq}`;
            return (
              <div key={freq} className="flex flex-col items-center gap-2">
                <span className="text-[10px] tabular-nums font-semibold" style={{ color: accentHex }}>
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
                    className="audra-vertical-slider disabled:opacity-35"
                    aria-label={`${label} Hz`}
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
            <div className="text-xs text-zinc-400">
              Balances quiet &amp; loud tracks cleanly with automatic EQ headroom
            </div>
          </div>
          <input
            type="checkbox"
            checked={normalizationEnabled}
            onChange={(e) => onToggleNormalization(e.target.checked)}
            className="w-4 h-4 cursor-pointer"
            style={{ accentColor: accentHex }}
          />
        </div>
      </div>
    </div>
  );
};
