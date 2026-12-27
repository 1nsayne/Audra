import React, { useEffect, useRef, useState } from "react";
import { X, Camera, Trash2, Check, AlertCircle, Sparkles } from "lucide-react";
import type { AudraCloudAccount } from "../types";
import { ArtworkImg } from "./UiPrimitives";

const MAX_RAW_FILE_BYTES = 5 * 1024 * 1024; // 5 MB max input file
const TARGET_COMPRESSED_BYTES = 65 * 1024; // Compress down to <= 65 KB (bucket hard cap is 100 KB!)
const AVATAR_SIZE_PX = 256;
const COLOR_SWATCHES = ["#1ED760", "#38BDF8", "#A78BFA", "#FB7185", "#F59E0B", "#2DD4BF"];

interface EditProfileModalProps {
  open: boolean;
  account: AudraCloudAccount | null;
  accentHex: string;
  onClose: () => void;
  onSaved: (nextAccounts: any, message: string) => void;
}

/**
 * Center-crops and compresses any JPG/PNG/WebP image into a 256x256 JPEG <= 65 KB
 * so profile pictures stay 100% free on Supabase Free Storage (1 GB cap).
 */
async function compressAvatarFile(file: File): Promise<{ dataUrl: string; sizeBytes: number }> {
  const bitmapUrl = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error("Could not read image file."));
      el.src = bitmapUrl;
    });

    const canvas = document.createElement("canvas");
    canvas.width = AVATAR_SIZE_PX;
    canvas.height = AVATAR_SIZE_PX;
    const ctx = canvas.getContext("2d");
    if (!ctx) throw new Error("Canvas unavailable.");

    // Center-crop to square
    const side = Math.min(img.naturalWidth, img.naturalHeight);
    const sx = Math.max(0, Math.floor((img.naturalWidth - side) / 2));
    const sy = Math.max(0, Math.floor((img.naturalHeight - side) / 2));
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = "high";
    ctx.drawImage(img, sx, sy, side, side, 0, 0, AVATAR_SIZE_PX, AVATAR_SIZE_PX);

    // Step JPEG quality down until <= 65 KB
    const qualities = [0.84, 0.74, 0.64, 0.52, 0.4];
    let bestDataUrl = canvas.toDataURL("image/jpeg", 0.4);
    let bestBytes = Math.ceil(((bestDataUrl.split(",")[1] || "").length * 3) / 4);

    for (const q of qualities) {
      const candidate = canvas.toDataURL("image/jpeg", q);
      const estBytes = Math.ceil(((candidate.split(",")[1] || "").length * 3) / 4);
      bestDataUrl = candidate;
      bestBytes = estBytes;
      if (estBytes <= TARGET_COMPRESSED_BYTES) break;
    }

    if (bestBytes > 90 * 1024) {
      throw new Error("Image could not be compressed under 90 KB. Try a simpler photo.");
    }
    return { dataUrl: bestDataUrl, sizeBytes: bestBytes };
  } finally {
    URL.revokeObjectURL(bitmapUrl);
  }
}

export const EditProfileModal: React.FC<EditProfileModalProps> = ({
  open,
  account,
  accentHex,
  onClose,
  onSaved,
}) => {
  const [displayName, setDisplayName] = useState("");
  const [avatarColor, setAvatarColor] = useState(accentHex || "#1ED760");
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [pendingUploadB64, setPendingUploadB64] = useState<string | null>(null);
  const [compressedBytes, setCompressedBytes] = useState<number | null>(null);
  const [removePhotoRequested, setRemovePhotoRequested] = useState(false);
  const [saving, setSaving] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (!open || !account) return;
    setDisplayName(account.displayName || "");
    setAvatarColor(account.avatarColor || accentHex || "#1ED760");
    setPreviewUrl(account.avatarUrl || null);
    setPendingUploadB64(null);
    setCompressedBytes(null);
    setRemovePhotoRequested(false);
    setErrorMsg(null);
  }, [open, account]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape" && !saving) onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, saving, onClose]);

  if (!open || !account) return null;

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setErrorMsg(null);

    if (!/^image\/(jpeg|jpg|png|webp)$/i.test(file.type)) {
      setErrorMsg("Choose a JPG, PNG, or WebP image.");
      return;
    }
    if (file.size > MAX_RAW_FILE_BYTES) {
      setErrorMsg(`Photo is ${(file.size / (1024 * 1024)).toFixed(1)} MB — max upload limit is 5 MB.`);
      return;
    }
    try {
      const { dataUrl, sizeBytes } = await compressAvatarFile(file);
      setPreviewUrl(dataUrl);
      setPendingUploadB64(dataUrl);
      setCompressedBytes(sizeBytes);
      setRemovePhotoRequested(false);
    } catch (err: any) {
      setErrorMsg(err?.message || "Could not process image.");
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanName = displayName.trim();
    if (!cleanName) {
      setErrorMsg("Display name cannot be empty.");
      return;
    }
    setSaving(true);
    setErrorMsg(null);
    try {
      let nextAvatarUrl: string | null | undefined = undefined;
      if (pendingUploadB64) {
        const up = await window.audra.cloudUploadAvatar(pendingUploadB64);
        if (!up.ok || !up.avatarUrl) {
          setErrorMsg(up.error || "Could not upload profile picture.");
          return;
        }
        nextAvatarUrl = up.avatarUrl;
      } else if (removePhotoRequested) {
        await window.audra.cloudRemoveAvatar();
        nextAvatarUrl = null;
      }

      const res = await window.audra.cloudUpdateProfile(
        cleanName,
        account.favoriteArtists || [],
        avatarColor,
        nextAvatarUrl
      );
      if (!res.ok) {
        setErrorMsg(res.error || "Could not save profile changes.");
        return;
      }
      onSaved(res.accounts, "Profile updated & synced to Mobile!");
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/80 backdrop-blur-md flex items-center justify-center p-4"
      onClick={() => {
        if (!saving) onClose();
      }}
    >
      <div
        className="w-full max-w-[440px] rounded-[24px] bg-[#141418] border border-white/[0.1] shadow-[0_32px_90px_rgba(0,0,0,0.88)] overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between px-6 pt-5 pb-3 border-b border-white/[0.07]">
          <div>
            <h2 className="text-lg font-extrabold text-white">Edit profile</h2>
            <p className="text-[11px] text-zinc-400">Syncs live across Windows PC &amp; Android</p>
          </div>
          <button
            onClick={() => !saving && onClose()}
            className="w-8 h-8 rounded-full flex items-center justify-center text-zinc-400 hover:text-white hover:bg-white/[0.08] transition cursor-pointer"
            title="Close (Esc)"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSave} className="p-6 space-y-5">
          {/* Avatar Preview & Upload Picker */}
          <div className="flex flex-col items-center gap-3">
            <div className="relative group">
              {previewUrl ? (
                <ArtworkImg
                  src={previewUrl}
                  alt={displayName || account.displayName}
                  className="w-24 h-24 rounded-full object-cover ring-2 ring-white/20 shadow-xl"
                />
              ) : (
                <div
                  className="w-24 h-24 rounded-full flex items-center justify-center font-black text-3xl text-black shadow-xl ring-2 ring-white/15"
                  style={{ backgroundColor: avatarColor }}
                >
                  {(displayName.trim() || account.displayName || "A").slice(0, 1).toUpperCase()}
                </div>
              )}

              <button
                type="button"
                disabled={saving}
                onClick={() => fileInputRef.current?.click()}
                className="absolute inset-0 rounded-full bg-black/55 opacity-0 group-hover:opacity-100 flex flex-col items-center justify-center gap-1 text-white text-[11px] font-bold transition cursor-pointer"
              >
                <Camera className="w-5 h-5" />
                <span>Change</span>
              </button>
            </div>

            <input
              ref={fileInputRef}
              type="file"
              accept="image/jpeg,image/png,image/webp"
              onChange={(e) => void handleFileChange(e)}
              className="hidden"
            />

            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={saving}
                onClick={() => fileInputRef.current?.click()}
                className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full bg-white/[0.1] hover:bg-white/[0.18] text-xs font-bold text-white transition cursor-pointer"
              >
                <Camera className="w-3.5 h-3.5" />
                Upload photo
              </button>
              {previewUrl && (
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => {
                    setPreviewUrl(null);
                    setPendingUploadB64(null);
                    setCompressedBytes(null);
                    setRemovePhotoRequested(true);
                  }}
                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full bg-red-500/12 hover:bg-red-500/22 text-xs font-semibold text-red-400 transition cursor-pointer"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  Remove
                </button>
              )}
            </div>

            <div className="inline-flex items-center gap-1.5 text-[11px] text-zinc-400">
              <Sparkles className="w-3 h-3" style={{ color: accentHex }} />
              {compressedBytes ? (
                <span className="text-zinc-200 font-medium">
                  Compressed to 256×256 · {Math.max(1, Math.round(compressedBytes / 1024))} KB (ready)
                </span>
              ) : (
                <span>Max 5 MB input · Auto-compressed to 256×256 (≤ 65 KB)</span>
              )}
            </div>
          </div>

          {errorMsg && (
            <div className="rounded-xl bg-red-500/12 border border-red-500/30 px-3.5 py-2.5 flex items-start gap-2 text-xs text-red-300">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-red-400" />
              <span>{errorMsg}</span>
            </div>
          )}

          {/* Display Name Input */}
          <div>
            <div className="flex items-center justify-between mb-1.5">
              <label className="text-xs font-semibold text-zinc-300">Display name</label>
              <span className="text-[11px] font-mono text-zinc-400">{displayName.length}/40</span>
            </div>
            <input
              type="text"
              value={displayName}
              onChange={(e) => setDisplayName(e.target.value.slice(0, 40))}
              placeholder="Your display name"
              maxLength={40}
              disabled={saving}
              className="w-full bg-white/[0.06] border border-white/12 rounded-xl px-3.5 py-2.5 text-sm text-white placeholder-zinc-400 focus:outline-none focus:border-white/40 transition"
            />
          </div>

          {/* Avatar Fallback Color Swatches */}
          <div>
            <label className="block text-xs font-semibold text-zinc-300 mb-2">Badge color</label>
            <div className="flex items-center gap-2.5">
              {COLOR_SWATCHES.map((hex) => {
                const picked = avatarColor.toLowerCase() === hex.toLowerCase();
                return (
                  <button
                    key={hex}
                    type="button"
                    disabled={saving}
                    onClick={() => setAvatarColor(hex)}
                    className="w-8 h-8 rounded-full flex items-center justify-center transition hover:scale-110 cursor-pointer"
                    style={{
                      backgroundColor: hex,
                      boxShadow: picked ? "0 0 0 2px var(--audra-surface), 0 0 0 4px var(--audra-text)" : "none",
                    }}
                    title={hex}
                  >
                    {picked && <Check className="w-4 h-4 text-black" strokeWidth={3} />}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Actions */}
          <div className="flex items-center justify-end gap-2.5 pt-2">
            <button
              type="button"
              disabled={saving}
              onClick={onClose}
              className="px-4 py-2 rounded-full bg-white/[0.08] hover:bg-white/[0.15] text-xs font-bold text-zinc-200 cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving || !displayName.trim()}
              className="px-5 py-2 rounded-full text-black text-xs font-extrabold hover:scale-[1.02] disabled:opacity-50 transition cursor-pointer shadow-lg"
              style={{ backgroundColor: accentHex }}
            >
              {saving ? "Saving…" : "Save changes"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
