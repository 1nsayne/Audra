import { EQ_FREQUENCIES } from "../types";

/**
 * Audra Desktop Web Audio DSP Engine:
 * HTMLAudioElement -> 10-Band Biquad EQ (31Hz–16kHz) -> Volume/Normalization Gain
 * -> Soft Peak Limiter (DynamicsCompressor) -> 512-pt FFT AnalyserNode -> Speakers
 */
export class AudraDesktopAudioEngine {
  public readonly audio: HTMLAudioElement;
  private ctx: AudioContext | null = null;
  private sourceNode: MediaElementAudioSourceNode | null = null;
  private eqFilters: BiquadFilterNode[] = [];
  private normGain: GainNode | null = null;
  private limiter: DynamicsCompressorNode | null = null;
  private analyser: AnalyserNode | null = null;
  private fftData: Uint8Array<ArrayBuffer> = new Uint8Array(new ArrayBuffer(256));

  private eqEnabled = true;
  private eqBands = [1.5, 1.0, 0.4, 0, -0.3, 0.2, 1.0, 1.8, 2.2, 1.6];
  private normalizationEnabled = true;
  private trackLoudnessDb: number | null = null;

  constructor() {
    this.audio = new Audio();
    this.audio.crossOrigin = "anonymous";
    this.audio.preload = "auto";
    this.audio.volume = 0.8;
  }

  private ensureGraph(): void {
    if (this.ctx) {
      if (this.ctx.state === "suspended") {
        void this.ctx.resume();
      }
      return;
    }

    const ctx = new AudioContext();
    const src = ctx.createMediaElementSource(this.audio);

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

    const comp = ctx.createDynamicsCompressor();
    comp.threshold.value = -2.0;
    comp.knee.value = 6.0;
    comp.ratio.value = 6.0;
    comp.attack.value = 0.003;
    comp.release.value = 0.14;

    const analyser = ctx.createAnalyser();
    analyser.fftSize = 512;
    analyser.smoothingTimeConstant = 0.78;

    let head: AudioNode = src;
    for (const f of filters) {
      head.connect(f);
      head = f;
    }
    head.connect(norm);
    norm.connect(comp);
    comp.connect(analyser);
    analyser.connect(ctx.destination);

    this.ctx = ctx;
    this.sourceNode = src;
    this.eqFilters = filters;
    this.normGain = norm;
    this.limiter = comp;
    this.analyser = analyser;
    this.fftData = new Uint8Array(new ArrayBuffer(analyser.frequencyBinCount));
    this.applyNormalizationGain();
  }

  public async loadAndPlay(url: string, startTimeSec = 0, autoPlay = true, loudnessDb: number | null = null): Promise<void> {
    this.ensureGraph();
    this.trackLoudnessDb = loudnessDb;
    this.applyNormalizationGain();

    this.audio.src = url;
    this.audio.load();

    if (startTimeSec > 0.5) {
      await new Promise<void>((resolve) => {
        const onMeta = () => {
          this.audio.removeEventListener("loadedmetadata", onMeta);
          this.audio.removeEventListener("error", onMeta);
          try {
            if (Number.isFinite(this.audio.duration) && startTimeSec < this.audio.duration) {
              this.audio.currentTime = startTimeSec;
            }
          } catch {
            // ignore
          }
          resolve();
        };
        this.audio.addEventListener("loadedmetadata", onMeta, { once: true });
        this.audio.addEventListener("error", onMeta, { once: true });
        setTimeout(resolve, 1800);
      });
    }

    if (autoPlay) {
      await this.audio.play();
    } else {
      this.audio.pause();
    }
  }

  public async play(): Promise<void> {
    this.ensureGraph();
    await this.audio.play();
  }

  public pause(): void {
    this.audio.pause();
  }

  public seekTo(seconds: number): void {
    if (!Number.isFinite(seconds)) return;
    const dur = Number.isFinite(this.audio.duration) ? this.audio.duration : seconds;
    this.audio.currentTime = Math.max(0, Math.min(seconds, dur));
  }

  public setVolumePercent(percent: number): void {
    this.audio.volume = Math.max(0, Math.min(1, percent / 100));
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
    if (this.normalizationEnabled && this.trackLoudnessDb !== null && Number.isFinite(this.trackLoudnessDb)) {
      // Target consistent loudness (~ -13.5 LUFS equivalent relative to YouTube's -14 LUFS loudnessDb)
      normDb = Math.max(-7.5, Math.min(5.0, -this.trackLoudnessDb + 0.5));
    }
    const totalDb = Math.max(-12, Math.min(5, normDb + eqHeadroomDb));
    this.normGain.gain.value = Math.pow(10, totalDb / 20);
  }

  public sampleSpectrum64(): number[] {
    if (!this.analyser) return new Array(64).fill(0);
    this.analyser.getByteFrequencyData(this.fftData);
    const out = new Array<number>(64);
    const bins = this.fftData.length;
    for (let i = 0; i < 64; i++) {
      // Logarithmic frequency spacing so bass, mids, and treble look balanced like Audra Android
      const start = Math.floor(Math.pow(i / 64, 1.55) * (bins * 0.78));
      const end = Math.max(start + 1, Math.floor(Math.pow((i + 1) / 64, 1.55) * (bins * 0.78)));
      let sum = 0;
      for (let b = start; b < end && b < bins; b++) sum += this.fftData[b];
      out[i] = Math.min(1, sum / ((end - start) * 255));
    }
    return out;
  }
}
