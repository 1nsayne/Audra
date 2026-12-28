import { EQ_FREQUENCIES, type ReplayGainMode } from "../types";

/**
 * Audra Desktop Dual-Deck Web Audio DSP Engine:
 * Dual HTMLAudioElement decks (Deck A + Deck B for true overlap Crossfade & Automix)
 * -> Deck GainNodes -> 10-Band Biquad EQ (31Hz–16kHz) -> Normalization + ReplayGain
 * -> Master Fade + Sleep Timer Gain -> True L/R Channel-Split Haas Spatial Audio
 * -> Soft Peak Limiter (DynamicsCompressor) -> 512-pt FFT AnalyserNode -> Audio Output Device
 */
export class AudraDesktopAudioEngine {
  public readonly audio: HTMLAudioElement;
  private readonly secondaryAudio: HTMLAudioElement;
  private activeSlot: "A" | "B" = "A";

  private ctx: AudioContext | null = null;
  private deckGainA: GainNode | null = null;
  private deckGainB: GainNode | null = null;
  private eqFilters: BiquadFilterNode[] = [];
  private normGain: GainNode | null = null;
  private fadeGain: GainNode | null = null;
  private sleepGain: GainNode | null = null;
  private spatialWetGain: GainNode | null = null;
  private limiter: DynamicsCompressorNode | null = null;
  private analyser: AnalyserNode | null = null;
  private fftData: Uint8Array<ArrayBuffer> = new Uint8Array(new ArrayBuffer(256));
  private timeData: Float32Array<ArrayBuffer> = new Float32Array(new ArrayBuffer(512 * 4));

  private eqEnabled = true;
  private eqBands = [1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6];
  private normalizationEnabled = true;
  private replayGainMode: ReplayGainMode = "OFF";
  private fadeDurationMs = 0;
  private spatialEnabled = false;
  private skipSilenceEnabled = false;
  private sleepFadeMultiplier = 1.0;
  private preferredOutputDeviceId = "";
  private pendingStartSeekCleanup: (() => void) | null = null;

  private trackLoudnessDb: number | null = null;
  private trackReplayGainTrackDb: number | null = null;
  private trackReplayGainAlbumDb: number | null = null;
  private isAlbumContext = false;

  private pendingPauseTimer: ReturnType<typeof setTimeout> | null = null;
  private crossfadeCleanupTimer: ReturnType<typeof setTimeout> | null = null;
  private silenceAccumMs = 0;
  private lastSilenceCheckAt = 0;
  private silenceInterval: ReturnType<typeof setInterval> | null = null;

  constructor() {
    this.audio = new Audio();
    this.audio.crossOrigin = "anonymous";
    this.audio.preload = "auto";
    this.audio.volume = 0.8;

    this.secondaryAudio = new Audio();
    this.secondaryAudio.crossOrigin = "anonymous";
    this.secondaryAudio.preload = "auto";
    this.secondaryAudio.volume = 0.8;

    this.startSilenceMonitor();

    // Auto-recover if a Bluetooth headset disconnects from Windows (e.g. switched to phone!)
    if (typeof navigator !== "undefined" && navigator.mediaDevices?.addEventListener) {
      navigator.mediaDevices.addEventListener("devicechange", () => {
        if (this.preferredOutputDeviceId) {
          void this.setOutputDevice(this.preferredOutputDeviceId);
        }
      });
    }
  }

  private getActiveElement(): HTMLAudioElement {
    return this.activeSlot === "A" ? this.audio : this.secondaryAudio;
  }

  private getInactiveElement(): HTMLAudioElement {
    return this.activeSlot === "A" ? this.secondaryAudio : this.audio;
  }

  private ensureGraph(): void {
    if (this.ctx) {
      if (this.ctx.state === "suspended") {
        void this.ctx.resume();
      }
      return;
    }

    const ctx = new AudioContext();
    const srcA = ctx.createMediaElementSource(this.audio);
    const srcB = ctx.createMediaElementSource(this.secondaryAudio);

    const deckGainA = ctx.createGain();
    deckGainA.gain.value = 1.0;
    const deckGainB = ctx.createGain();
    deckGainB.gain.value = 0.0;

    const mixBus = ctx.createGain();
    mixBus.gain.value = 1.0;
    srcA.connect(deckGainA);
    srcB.connect(deckGainB);
    deckGainA.connect(mixBus);
    deckGainB.connect(mixBus);

    const filters = EQ_FREQUENCIES.map((freq, idx) => {
      const f = ctx.createBiquadFilter();
      f.type = idx === 0 ? "lowshelf" : idx === EQ_FREQUENCIES.length - 1 ? "highshelf" : "peaking";
      f.frequency.value = freq;
      f.Q.value = 1.15;
      f.gain.value = this.eqEnabled ? this.eqBands[idx] || 0 : 0;
      return f;
    });

    const norm = ctx.createGain();
    norm.gain.value = 1.0;

    const fade = ctx.createGain();
    fade.gain.value = 1.0;

    const sleep = ctx.createGain();
    sleep.gain.value = this.sleepFadeMultiplier;

    // True Stereo Channel-Split Haas Spatial Audio Widener (delays Right channel by 12ms vs Left — zero mono comb filter!)
    const splitter = ctx.createChannelSplitter(2);
    const merger = ctx.createChannelMerger(2);
    const rightDelay = ctx.createDelay(0.05);
    rightDelay.delayTime.value = 0.012;
    const leftCross = ctx.createGain();
    leftCross.gain.value = -0.18;
    const rightCross = ctx.createGain();
    rightCross.gain.value = -0.18;
    const spatialWet = ctx.createGain();
    spatialWet.gain.value = this.spatialEnabled ? 0.34 : 0.0;

    const comp = ctx.createDynamicsCompressor();
    comp.threshold.value = -2.0;
    comp.knee.value = 6.0;
    comp.ratio.value = 6.0;
    comp.attack.value = 0.003;
    comp.release.value = 0.14;

    const analyser = ctx.createAnalyser();
    analyser.fftSize = 512;
    analyser.smoothingTimeConstant = 0.78;

    let head: AudioNode = mixBus;
    for (const f of filters) {
      head.connect(f);
      head = f;
    }
    head.connect(norm);
    norm.connect(fade);
    fade.connect(sleep);

    // Dry stereo path
    sleep.connect(comp);

    // True L/R split spatial widening wet path
    sleep.connect(splitter);
    // Left channel + subtle inverted R cross-feed; Right channel delayed 12ms + subtle inverted L cross-feed
    splitter.connect(merger, 0, 0);
    splitter.connect(leftCross, 1);
    leftCross.connect(merger, 0, 0);

    splitter.connect(rightDelay, 1);
    rightDelay.connect(merger, 0, 1);
    splitter.connect(rightCross, 0);
    rightCross.connect(merger, 0, 1);

    merger.connect(spatialWet);
    spatialWet.connect(comp);

    comp.connect(analyser);
    analyser.connect(ctx.destination);

    this.ctx = ctx;
    this.deckGainA = deckGainA;
    this.deckGainB = deckGainB;
    this.eqFilters = filters;
    this.normGain = norm;
    this.fadeGain = fade;
    this.sleepGain = sleep;
    this.spatialWetGain = spatialWet;
    this.limiter = comp;
    this.analyser = analyser;
    this.fftData = new Uint8Array(new ArrayBuffer(analyser.frequencyBinCount));
    this.timeData = new Float32Array(new ArrayBuffer(analyser.fftSize * 4));
    this.applyNormalizationGain();
    if (this.preferredOutputDeviceId) {
      void this.setOutputDevice(this.preferredOutputDeviceId);
    }
  }

  private cancelPendingPause(): void {
    if (this.pendingPauseTimer) {
      clearTimeout(this.pendingPauseTimer);
      this.pendingPauseTimer = null;
    }
  }

  private cancelCrossfadeCleanup(): void {
    if (this.crossfadeCleanupTimer) {
      clearTimeout(this.crossfadeCleanupTimer);
      this.crossfadeCleanupTimer = null;
    }
  }

  private startSilenceMonitor(): void {
    if (this.silenceInterval) return;
    this.silenceInterval = setInterval(() => {
      if (!this.skipSilenceEnabled || !this.analyser || this.audio.paused) {
        this.silenceAccumMs = 0;
        return;
      }
      const dur = this.audio.duration;
      const cur = this.audio.currentTime;
      if (!Number.isFinite(dur) || dur < 10 || cur < 2.0 || dur - cur < 3.0) {
        this.silenceAccumMs = 0;
        return;
      }
      this.analyser.getFloatTimeDomainData(this.timeData);
      let sumSq = 0;
      for (let i = 0; i < this.timeData.length; i++) {
        sumSq += this.timeData[i] * this.timeData[i];
      }
      const rms = Math.sqrt(sumSq / this.timeData.length);
      const now = Date.now();
      const dt = this.lastSilenceCheckAt ? Math.min(400, now - this.lastSilenceCheckAt) : 180;
      this.lastSilenceCheckAt = now;

      // ~ -48 dBFS silence threshold
      if (rms < 0.004) {
        this.silenceAccumMs += dt;
        if (this.silenceAccumMs >= 1200) {
          this.silenceAccumMs = 700;
          try {
            this.audio.currentTime = Math.min(dur - 1.2, cur + 0.85);
          } catch {
            // ignore seek error
          }
        }
      } else {
        this.silenceAccumMs = 0;
      }
    }, 180);
  }

  public async loadAndPlay(
    url: string,
    startTimeSec = 0,
    autoPlay = true,
    loudnessDb: number | null = null,
    opts?: {
      crossfadeSec?: number;
      replayGainTrackDb?: number | null;
      replayGainAlbumDb?: number | null;
      isAlbumContext?: boolean;
    }
  ): Promise<void> {
    this.ensureGraph();
    this.cancelPendingPause();
    this.cancelCrossfadeCleanup();

    this.trackLoudnessDb = loudnessDb;
    this.trackReplayGainTrackDb = opts?.replayGainTrackDb ?? null;
    this.trackReplayGainAlbumDb = opts?.replayGainAlbumDb ?? null;
    this.isAlbumContext = Boolean(opts?.isAlbumContext);
    this.applyNormalizationGain();

    const cfSec = Math.max(0, Math.min(12, opts?.crossfadeSec ?? 0));
    const shouldCrossfade =
      autoPlay &&
      cfSec > 0 &&
      !this.audio.paused &&
      Boolean(this.audio.src) &&
      startTimeSec < 0.5 &&
      this.ctx &&
      this.deckGainA &&
      this.deckGainB;

    if (shouldCrossfade && this.ctx && this.deckGainA && this.deckGainB) {
      // Snapshot outgoing audio onto secondaryAudio at current timestamp so `this.audio` stays the primary event emitter
      const oldSrc = this.audio.src;
      const oldTime = this.audio.currentTime;
      const now = this.ctx.currentTime;
      try {
        this.secondaryAudio.src = oldSrc;
        this.secondaryAudio.currentTime = oldTime;
        this.secondaryAudio.volume = this.audio.volume;
        this.deckGainB.gain.cancelScheduledValues(now);
        this.deckGainB.gain.setValueAtTime(1.0, now);
        this.deckGainB.gain.linearRampToValueAtTime(0.001, now + cfSec);
        void this.secondaryAudio.play().catch(() => {});
        this.crossfadeCleanupTimer = setTimeout(() => {
          this.secondaryAudio.pause();
          this.secondaryAudio.removeAttribute("src");
          this.secondaryAudio.load();
          if (this.deckGainB && this.ctx) {
            this.deckGainB.gain.setValueAtTime(0.0, this.ctx.currentTime);
          }
        }, Math.round(cfSec * 1000) + 120);
      } catch {
        // Fallback cleanly to instant swap
      }
    } else {
      this.secondaryAudio.pause();
      if (this.deckGainB && this.ctx) {
        this.deckGainB.gain.cancelScheduledValues(this.ctx.currentTime);
        this.deckGainB.gain.setValueAtTime(0.0, this.ctx.currentTime);
      }
    }

    if (this.pendingStartSeekCleanup) {
      this.pendingStartSeekCleanup();
      this.pendingStartSeekCleanup = null;
    }

    this.audio.src = url;
    this.audio.load();

    if (startTimeSec > 0.5) {
      const applyStartSeek = () => {
        try {
          if (Number.isFinite(this.audio.duration) && startTimeSec < this.audio.duration - 0.5) {
            this.audio.currentTime = startTimeSec;
            return true;
          }
        } catch {
          // ignore
        }
        return false;
      };

      await new Promise<void>((resolve) => {
        let settled = false;
        let timer: ReturnType<typeof setTimeout> | null = null;
        const done = () => {
          if (settled) return;
          settled = true;
          if (timer) clearTimeout(timer);
          this.audio.removeEventListener("loadedmetadata", onMeta);
          this.audio.removeEventListener("canplay", onMeta);
          this.audio.removeEventListener("error", onErr);
          resolve();
        };
        const onMeta = () => {
          applyStartSeek();
          done();
        };
        const onErr = () => done();
        this.audio.addEventListener("loadedmetadata", onMeta, { once: true });
        this.audio.addEventListener("canplay", onMeta, { once: true });
        this.audio.addEventListener("error", onErr, { once: true });
        timer = setTimeout(() => {
          // If metadata is still arriving on slow Wi-Fi, seek automatically once it arrives
          if (!applyStartSeek()) {
            const lateSeek = () => {
              applyStartSeek();
              this.pendingStartSeekCleanup = null;
            };
            this.audio.addEventListener("loadedmetadata", lateSeek, { once: true });
            this.pendingStartSeekCleanup = () => this.audio.removeEventListener("loadedmetadata", lateSeek);
          }
          done();
        }, 6000);
      });
    }

    if (autoPlay) {
      if (this.ctx && this.ctx.state === "suspended") {
        await this.ctx.resume().catch(() => {});
      }
      if (this.ctx && this.deckGainA) {
        const now = this.ctx.currentTime;
        this.deckGainA.gain.cancelScheduledValues(now);
        if (shouldCrossfade) {
          this.deckGainA.gain.setValueAtTime(0.01, now);
          this.deckGainA.gain.linearRampToValueAtTime(1.0, now + cfSec);
        } else {
          this.deckGainA.gain.setValueAtTime(1.0, now);
        }
      }
      // Also honor Fade on play/pause/skip when starting a new track without crossfade
      if (!shouldCrossfade && this.fadeDurationMs > 0 && this.fadeGain && this.ctx) {
        const now = this.ctx.currentTime;
        this.fadeGain.gain.cancelScheduledValues(now);
        this.fadeGain.gain.setValueAtTime(0.02, now);
        this.fadeGain.gain.linearRampToValueAtTime(1.0, now + this.fadeDurationMs / 1000);
      } else if (this.fadeGain && this.ctx) {
        this.fadeGain.gain.cancelScheduledValues(this.ctx.currentTime);
        this.fadeGain.gain.setValueAtTime(1.0, this.ctx.currentTime);
      }
      try {
        await this.audio.play();
      } catch (err: any) {
        if (err?.name === "AbortError") throw err;
        // Recover from disconnected Bluetooth / changed Windows default audio endpoint
        await this.setOutputDevice("default");
        if (this.ctx && this.ctx.state === "suspended") {
          await this.ctx.resume().catch(() => {});
        }
        await this.audio.play();
      }
    } else {
      this.audio.pause();
    }
  }

  public setFadeMs(ms: number): void {
    this.fadeDurationMs = Math.max(0, Math.min(1200, Math.round(ms)));
  }

  public setSpatialAudio(enabled: boolean): void {
    this.spatialEnabled = enabled;
    if (this.spatialWetGain && this.ctx) {
      this.spatialWetGain.gain.setTargetAtTime(enabled ? 0.34 : 0.0, this.ctx.currentTime, 0.04);
    }
  }

  public setSkipSilence(enabled: boolean): void {
    this.skipSilenceEnabled = enabled;
    if (!enabled) this.silenceAccumMs = 0;
  }

  public setReplayGainMode(mode: ReplayGainMode): void {
    this.replayGainMode = mode;
    this.applyNormalizationGain();
  }

  public setSleepFadeMultiplier(mult: number): void {
    this.sleepFadeMultiplier = Math.max(0.03, Math.min(1.0, mult));
    if (this.sleepGain && this.ctx) {
      this.sleepGain.gain.setTargetAtTime(this.sleepFadeMultiplier, this.ctx.currentTime, 0.08);
    }
  }

  public async setOutputDevice(deviceId: string): Promise<boolean> {
    const id = !deviceId || deviceId === "default" ? "" : deviceId;
    this.preferredOutputDeviceId = id;
    const applySink = async (sinkId: string) => {
      const a1 = this.audio as HTMLAudioElement & { setSinkId?: (id: string) => Promise<void> };
      const a2 = this.secondaryAudio as HTMLAudioElement & { setSinkId?: (id: string) => Promise<void> };
      if (typeof a1.setSinkId === "function") await a1.setSinkId(sinkId);
      if (typeof a2.setSinkId === "function") await a2.setSinkId(sinkId);
      const ctxAny = this.ctx as (AudioContext & { setSinkId?: (id: string) => Promise<void> }) | null;
      if (ctxAny && typeof ctxAny.setSinkId === "function") await ctxAny.setSinkId(sinkId);
    };
    try {
      await applySink(id);
      return true;
    } catch {
      // Stale/disconnected device (e.g. Bluetooth headset moved to phone) -> fall back to Windows default output
      if (id !== "") {
        this.preferredOutputDeviceId = "";
        try {
          await applySink("");
        } catch {
          // ignore
        }
      }
      return false;
    }
  }

  public async play(): Promise<void> {
    this.ensureGraph();
    this.cancelPendingPause();
    if (this.ctx && this.ctx.state === "suspended") {
      await this.ctx.resume().catch(() => {});
    }
    if (this.fadeDurationMs > 0 && this.fadeGain && this.ctx) {
      const now = this.ctx.currentTime;
      this.fadeGain.gain.cancelScheduledValues(now);
      this.fadeGain.gain.setValueAtTime(Math.max(0.02, this.fadeGain.gain.value * 0.2), now);
      this.fadeGain.gain.linearRampToValueAtTime(1.0, now + this.fadeDurationMs / 1000);
    } else if (this.fadeGain && this.ctx) {
      this.fadeGain.gain.cancelScheduledValues(this.ctx.currentTime);
      this.fadeGain.gain.setValueAtTime(1.0, this.ctx.currentTime);
    }
    try {
      await this.audio.play();
    } catch (err: any) {
      if (err?.name === "AbortError") throw err;
      await this.setOutputDevice("default");
      if (this.ctx && this.ctx.state === "suspended") {
        await this.ctx.resume().catch(() => {});
      }
      await this.audio.play();
    }
  }

  public pause(): void {
    this.cancelPendingPause();
    this.secondaryAudio.pause();
    if (this.fadeDurationMs > 0 && this.fadeGain && this.ctx && !this.audio.paused) {
      const now = this.ctx.currentTime;
      const ms = this.fadeDurationMs;
      this.fadeGain.gain.cancelScheduledValues(now);
      this.fadeGain.gain.setValueAtTime(this.fadeGain.gain.value, now);
      this.fadeGain.gain.linearRampToValueAtTime(0.01, now + ms / 1000);
      this.pendingPauseTimer = setTimeout(() => {
        this.pendingPauseTimer = null;
        this.audio.pause();
        if (this.fadeGain && this.ctx) {
          this.fadeGain.gain.cancelScheduledValues(this.ctx.currentTime);
          this.fadeGain.gain.setValueAtTime(1.0, this.ctx.currentTime);
        }
      }, ms);
      return;
    }
    this.audio.pause();
  }

  public seekTo(seconds: number): void {
    if (!Number.isFinite(seconds)) return;
    const dur = Number.isFinite(this.audio.duration) ? this.audio.duration : seconds;
    this.audio.currentTime = Math.max(0, Math.min(seconds, dur));
  }

  public setVolumePercent(percent: number): void {
    const vol = Math.max(0, Math.min(1, percent / 100));
    this.audio.volume = vol;
    this.secondaryAudio.volume = vol;
  }

  public setEq(enabled: boolean, bands: number[]): void {
    this.eqEnabled = enabled;
    this.eqBands = bands.slice(0, 10);
    this.eqFilters.forEach((f, idx) => {
      f.gain.value = enabled ? this.eqBands[idx] || 0 : 0;
    });
    this.applyNormalizationGain();
  }

  public setNormalization(enabled: boolean): void {
    this.normalizationEnabled = enabled;
    this.applyNormalizationGain();
  }

  private applyNormalizationGain(): void {
    if (!this.normGain) return;
    const maxBoost = this.eqEnabled ? Math.max(0, ...this.eqBands) : 0;
    const eqHeadroomDb = -maxBoost * 0.45;
    let normDb = 0;

    // 1) ReplayGain tags on local files when ReplayGain mode is active
    let rgDb: number | null = null;
    if (this.replayGainMode === "TRACK") {
      rgDb = this.trackReplayGainTrackDb ?? this.trackReplayGainAlbumDb;
    } else if (this.replayGainMode === "ALBUM") {
      rgDb = this.trackReplayGainAlbumDb ?? this.trackReplayGainTrackDb;
    } else if (this.replayGainMode === "SMART") {
      rgDb = this.isAlbumContext
        ? (this.trackReplayGainAlbumDb ?? this.trackReplayGainTrackDb)
        : (this.trackReplayGainTrackDb ?? this.trackReplayGainAlbumDb);
    }

    if (rgDb !== null && Number.isFinite(rgDb)) {
      normDb = Math.max(-9.0, Math.min(6.0, rgDb));
    } else if (this.normalizationEnabled && this.trackLoudnessDb !== null && Number.isFinite(this.trackLoudnessDb)) {
      // Target consistent loudness (~ -13.5 LUFS equivalent relative to YouTube's -14 LUFS loudnessDb)
      normDb = Math.max(-7.5, Math.min(5.0, -this.trackLoudnessDb + 0.5));
    }
    const totalDb = Math.max(-12, Math.min(6, normDb + eqHeadroomDb));
    this.normGain.gain.value = Math.pow(10, totalDb / 20);
  }

  public sampleSpectrum64(): number[] {
    if (!this.analyser || this.audio.paused) return new Array(64).fill(0);
    this.analyser.getByteFrequencyData(this.fftData);
    const out = new Array<number>(64);
    const bins = this.fftData.length;
    for (let i = 0; i < 64; i++) {
      const start = Math.floor(Math.pow(i / 64, 1.55) * (bins * 0.78));
      const end = Math.max(start + 1, Math.floor(Math.pow((i + 1) / 64, 1.55) * (bins * 0.78)));
      let sum = 0;
      for (let b = start; b < end && b < bins; b++) sum += this.fftData[b];
      out[i] = Math.min(1, sum / ((end - start) * 255));
    }
    return out;
  }
}
