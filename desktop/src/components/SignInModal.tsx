import React, { useState } from "react";
import { X, Eye, EyeOff, Mail, Lock, User, CheckCircle2, AlertCircle } from "lucide-react";

interface SignInModalProps {
  open: boolean;
  accentHex: string;
  onClose: () => void;
  onCloudSignIn: (email: string, password: string) => Promise<{ ok: boolean; error?: string }>;
  onCloudSignUp: (
    email: string,
    password: string,
    displayName: string,
    favoriteArtists: string[]
  ) => Promise<{ ok: boolean; needsEmailConfirm?: boolean; message?: string; error?: string }>;
}

const SUGGESTED_ARTISTS = [
  "Ben&Ben",
  "Cup of Joe",
  "Hev Abi",
  "IV OF SPADES",
  "Arthur Nery",
  "Bruno Mars",
  "Taylor Swift",
  "The Weeknd",
  "SZA",
  "LANY",
];

export const SignInModal: React.FC<SignInModalProps> = ({
  open,
  accentHex,
  onClose,
  onCloudSignIn,
  onCloudSignUp,
}) => {
  const [mode, setMode] = useState<"LOGIN" | "SIGNUP">("LOGIN");
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [selectedArtists, setSelectedArtists] = useState<string[]>([]);
  const [busy, setBusy] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [infoMsg, setInfoMsg] = useState<string | null>(null);

  if (!open) return null;

  const toggleArtist = (artist: string) => {
    setSelectedArtists((prev) =>
      prev.includes(artist) ? prev.filter((a) => a !== artist) : [...prev, artist].slice(0, 6)
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    setInfoMsg(null);

    if (!email.trim() || !email.includes("@")) {
      setErrorMsg("Enter a valid email address.");
      return;
    }
    if (password.length < 6) {
      setErrorMsg("Password must be at least 6 characters.");
      return;
    }

    setBusy(true);
    try {
      if (mode === "LOGIN") {
        const res = await onCloudSignIn(email.trim(), password);
        if (res.ok) {
          setPassword("");
          onClose();
        } else {
          setErrorMsg(res.error || "Incorrect email or password.");
        }
      } else {
        const name = displayName.trim() || email.trim().split("@")[0];
        const res = await onCloudSignUp(email.trim(), password, name, selectedArtists);
        if (res.ok) {
          if (res.needsEmailConfirm) {
            setInfoMsg(
              res.message || "Account created! Check your email inbox to confirm, then log in."
            );
            setMode("LOGIN");
          } else {
            setPassword("");
            onClose();
          }
        } else {
          setErrorMsg(res.error || "Could not create account.");
        }
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/80 backdrop-blur-md flex items-center justify-center p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-[440px] rounded-[24px] bg-[#121215] border border-white/[0.09] shadow-[0_32px_90px_rgba(0,0,0,0.88)] overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Top Close Row */}
        <div className="flex justify-end px-5 pt-4">
          <button
            onClick={onClose}
            className="w-8 h-8 rounded-full flex items-center justify-center text-zinc-500 hover:text-white hover:bg-white/[0.08] transition cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="px-8 pb-8 -mt-1 max-h-[82vh] overflow-y-auto">
          {/* Spotify-Style Centered Brand Header */}
          <div className="flex flex-col items-center text-center mb-6">
            <img
              src="./audra-logo.jpg"
              alt="Audra"
              className="w-12 h-12 rounded-full object-cover ring-1 ring-white/15 shadow-lg mb-3.5"
            />
            <h2 className="text-[22px] font-extrabold tracking-tight text-white">
              {mode === "LOGIN" ? "Log in to Audra" : "Create your Audra account"}
            </h2>
            <p className="text-xs text-zinc-400 mt-1.5 leading-relaxed max-w-xs">
              Sign in with the same account on your phone and PC to sync your library and switch playback seamlessly.
            </p>
          </div>

          {/* Mode Pill Switcher */}
          <div className="inline-flex w-full p-1 rounded-full bg-white/[0.05] border border-white/[0.06] mb-5">
            <button
              type="button"
              onClick={() => {
                setMode("LOGIN");
                setErrorMsg(null);
              }}
              className={`flex-1 py-2 rounded-full text-xs font-bold transition cursor-pointer ${
                mode === "LOGIN" ? "bg-white text-black shadow-sm" : "text-zinc-400 hover:text-white"
              }`}
            >
              Log in
            </button>
            <button
              type="button"
              onClick={() => {
                setMode("SIGNUP");
                setErrorMsg(null);
                setInfoMsg(null);
              }}
              className={`flex-1 py-2 rounded-full text-xs font-bold transition cursor-pointer ${
                mode === "SIGNUP" ? "bg-white text-black shadow-sm" : "text-zinc-400 hover:text-white"
              }`}
            >
              Sign up
            </button>
          </div>

          {errorMsg && (
            <div className="mb-4 rounded-xl bg-red-500/12 border border-red-500/30 px-3.5 py-2.5 flex items-start gap-2.5 text-xs text-red-300">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-red-400" />
              <span>{errorMsg}</span>
            </div>
          )}

          {infoMsg && (
            <div className="mb-4 rounded-xl bg-emerald-500/12 border border-emerald-500/30 px-3.5 py-2.5 flex items-start gap-2.5 text-xs text-emerald-200">
              <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5 text-emerald-400" />
              <span>{infoMsg}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-3.5">
            {mode === "SIGNUP" && (
              <div>
                <label className="block text-xs font-semibold text-zinc-300 mb-1.5">Display name</label>
                <div className="relative">
                  <User className="w-4 h-4 text-zinc-500 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    value={displayName}
                    onChange={(e) => setDisplayName(e.target.value)}
                    placeholder="Your name"
                    maxLength={40}
                    className="w-full bg-white/[0.05] border border-white/12 rounded-xl pl-10 pr-4 py-2.5 text-sm text-white placeholder-zinc-500 focus:outline-none focus:border-white/40 transition"
                  />
                </div>
              </div>
            )}

            <div>
              <label className="block text-xs font-semibold text-zinc-300 mb-1.5">Email address</label>
              <div className="relative">
                <Mail className="w-4 h-4 text-zinc-500 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="name@example.com"
                  autoComplete="email"
                  required
                  className="w-full bg-white/[0.05] border border-white/12 rounded-xl pl-10 pr-4 py-2.5 text-sm text-white placeholder-zinc-500 focus:outline-none focus:border-white/40 transition"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-semibold text-zinc-300 mb-1.5">Password</label>
              <div className="relative">
                <Lock className="w-4 h-4 text-zinc-500 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type={showPassword ? "text" : "password"}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder={mode === "SIGNUP" ? "At least 6 characters" : "Enter your password"}
                  autoComplete={mode === "LOGIN" ? "current-password" : "new-password"}
                  required
                  className="w-full bg-white/[0.05] border border-white/12 rounded-xl pl-10 pr-10 py-2.5 text-sm text-white placeholder-zinc-500 focus:outline-none focus:border-white/40 transition"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-zinc-500 hover:text-zinc-200 cursor-pointer"
                  tabIndex={-1}
                >
                  {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>

            {mode === "SIGNUP" && (
              <div className="pt-1 space-y-2">
                <div className="flex items-center justify-between">
                  <label className="text-xs font-semibold text-zinc-300">Pick artists for your mixes (optional)</label>
                  <span className="text-[11px] font-mono text-zinc-500">{selectedArtists.length}/6</span>
                </div>
                <div className="flex flex-wrap gap-1.5">
                  {SUGGESTED_ARTISTS.map((artist) => {
                    const picked = selectedArtists.includes(artist);
                    return (
                      <button
                        key={artist}
                        type="button"
                        onClick={() => toggleArtist(artist)}
                        className={`px-2.5 py-1 rounded-full text-[11px] font-semibold transition cursor-pointer ${
                          picked
                            ? "bg-white text-black"
                            : "bg-white/[0.06] text-zinc-300 hover:bg-white/[0.12]"
                        }`}
                      >
                        {artist}
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            <button
              type="submit"
              disabled={busy}
              className="w-full mt-2 py-3 rounded-full text-black font-extrabold text-sm hover:scale-[1.01] active:scale-[0.99] disabled:opacity-50 transition cursor-pointer shadow-lg"
              style={{ backgroundColor: accentHex }}
            >
              {busy
                ? mode === "LOGIN"
                  ? "Signing in…"
                  : "Creating account…"
                : mode === "LOGIN"
                  ? "Log in"
                  : "Create account"}
            </button>
          </form>

          <div className="mt-5 text-center text-xs text-zinc-400">
            {mode === "LOGIN" ? (
              <>
                Don&apos;t have an account?{" "}
                <button
                  type="button"
                  onClick={() => {
                    setMode("SIGNUP");
                    setErrorMsg(null);
                  }}
                  className="text-white font-semibold hover:underline cursor-pointer"
                >
                  Sign up for free
                </button>
              </>
            ) : (
              <>
                Already have an account?{" "}
                <button
                  type="button"
                  onClick={() => {
                    setMode("LOGIN");
                    setErrorMsg(null);
                  }}
                  className="text-white font-semibold hover:underline cursor-pointer"
                >
                  Log in
                </button>
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
