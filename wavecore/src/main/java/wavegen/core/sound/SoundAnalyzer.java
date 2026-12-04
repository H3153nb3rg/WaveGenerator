package wavegen.core.sound;

/**
 * Turns raw audio samples into four smoothed, self-levelling band values
 * (overall level, bass, mids, highs) at a fixed frame rate and writes them
 * into a {@link SoundHistory}.
 *
 * <p>Feed it mono samples in -1..1 from any source: javax.sound on the
 * desktop, AudioRecord on Android. Each band levels itself against its own
 * recent peak (automatic gain), so quiet rooms and loud music both use the
 * full range.
 */
public final class SoundAnalyzer {
  public static final float FRAME_RATE = 60;
  public static final float HISTORY_SECONDS = 8;

  private final float sampleRate;
  private final int hop;
  private final FFT fft;
  private final float[] ring;
  private int ringPos = 0, sinceHop = 0;
  private final double[] re, im, window;
  private final double[] peak = new double[SoundSource.BANDS];
  private final float[] smooth = new float[SoundSource.BANDS];
  private final float[] raw = new float[SoundSource.BANDS];
  private final double peakDecay;

  public final SoundHistory history = new SoundHistory(FRAME_RATE, HISTORY_SECONDS);

  /** Amplification of the levelled value, 1 = normal. */
  public volatile float sensitivity = 1.5f;
  /** 0 = follows instantly, 1 = very slow release. */
  public volatile float smoothing = 0.6f;
  /** Peaks below this are treated as silence (about -46 dBFS). */
  public volatile float noiseFloor = 0.005f;

  public SoundAnalyzer(float sampleRate) {
    this.sampleRate = sampleRate;
    hop = Math.max(1, Math.round(sampleRate / FRAME_RATE));
    int n = 1024;
    while (n < sampleRate / 20) n <<= 1;    // ~50 ms window: 2048 at 44.1 kHz
    fft = new FFT(n);
    ring = new float[n];
    re = new double[n];
    im = new double[n];
    window = new double[n];
    for (int k = 0; k < n; k++) window[k] = 0.5 - 0.5 * Math.cos(2 * Math.PI * k / (n - 1));
    peakDecay = Math.pow(0.5, 1.0 / (4 * FRAME_RATE));   // peak halves in ~4 s
    for (int b = 0; b < peak.length; b++) peak[b] = noiseFloor;
  }

  public float sampleRate() { return sampleRate; }

  /** Feeds mono samples in -1..1. */
  public void process(float[] samples, int off, int len) {
    for (int k = 0; k < len; k++) {
      ring[ringPos] = samples[off + k];
      ringPos = (ringPos + 1) % ring.length;
      if (++sinceHop >= hop) {
        sinceHop = 0;
        analyse();
      }
    }
  }

  /** Feeds 16-bit PCM mono samples (Android AudioRecord). */
  public void process(short[] samples, int off, int len) {
    float[] f = new float[len];
    for (int k = 0; k < len; k++) f[k] = samples[off + k] / 32768f;
    process(f, 0, len);
  }

  /** Latest raw (not levelled) band values, for meters. */
  public float[] rawLevels() { return raw.clone(); }

  /** Latest smoothed band values 0..1. */
  public float[] levels() { return smooth.clone(); }

  private void analyse() {
    int n = ring.length;
    double sumSq = 0;
    for (int k = 0; k < n; k++) {
      float x = ring[(ringPos + k) % n];
      sumSq += x * x;
      re[k] = x * window[k];
      im[k] = 0;
    }
    fft.transform(re, im);

    double binHz = sampleRate / n;
    double[] e = new double[4];
    e[SoundSource.LEVEL] = Math.sqrt(sumSq / n);
    e[SoundSource.BASS] = bandAmp(20, 250, binHz);
    e[SoundSource.MID] = bandAmp(250, 2000, binHz);
    e[SoundSource.HIGH] = bandAmp(2000, Math.min(10000, sampleRate / 2), binHz);

    float sens = sensitivity, sm = Math.max(0, Math.min(0.98f, smoothing));
    float release = 1 - sm;                       // per frame
    float attack = Math.max(release, 0.65f);
    float floor = noiseFloor;
    for (int b = 0; b < 4; b++) {
      raw[b] = (float) e[b];
      peak[b] = Math.max(e[b], Math.max(floor, peak[b] * peakDecay));
      double gate = Math.max(0, Math.min(1, (e[b] - floor * 0.5) / (floor * 0.5)));   // soft gate around the floor
      float target = (float) Math.min(1, e[b] / peak[b] * sens * gate);
      float k = target > smooth[b] ? attack : release;
      smooth[b] += (target - smooth[b]) * k;
    }
    history.push(smooth);
  }

  // RMS-like amplitude of a frequency band (Hann window compensated).
  private double bandAmp(double f0, double f1, double binHz) {
    int a = Math.max(1, (int) Math.floor(f0 / binHz));
    int b = Math.min(re.length / 2 - 1, (int) Math.ceil(f1 / binHz));
    double s = 0;
    for (int k = a; k <= b; k++) s += re[k] * re[k] + im[k] * im[k];
    int n = re.length;
    return Math.sqrt(2 * s) / (n * 0.5) / Math.sqrt(0.375) * Math.sqrt(0.5);
  }
}
