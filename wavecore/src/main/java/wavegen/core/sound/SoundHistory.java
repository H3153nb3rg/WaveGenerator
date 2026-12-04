package wavegen.core.sound;

/**
 * Ring buffer of band levels at a fixed frame rate. Written by the audio
 * thread, read by the render thread, so all access is synchronised.
 */
public final class SoundHistory implements SoundSource {
  private final float rate;
  private final float[][] buf;
  private int head = -1, count = 0;

  /** @param rate frames per second, @param seconds how far back to keep */
  public SoundHistory(float rate, float seconds) {
    this.rate = rate;
    buf = new float[BANDS][Math.max(2, (int) Math.ceil(rate * seconds) + 1)];
  }

  public float rate() { return rate; }

  public synchronized void push(float[] levels) {
    int cap = buf[0].length;
    head = (head + 1) % cap;
    for (int b = 0; b < BANDS; b++) buf[b][head] = levels[b];
    count = Math.min(cap, count + 1);
  }

  public synchronized void clear() {
    head = -1;
    count = 0;
  }

  @Override
  public synchronized float level(int band, double secondsAgo) {
    if (count == 0) return 0;
    band = Math.max(0, Math.min(BANDS - 1, band));
    double pos = Math.max(0, secondsAgo) * rate;
    int i0 = (int) Math.floor(pos);
    double f = pos - i0;
    float a = at(band, i0), b = at(band, i0 + 1);
    return (float) (a + (b - a) * f);
  }

  private float at(int band, int ago) {
    ago = Math.min(ago, count - 1);
    int cap = buf[0].length;
    return buf[band][((head - ago) % cap + cap) % cap];
  }

  /** Frozen copy of the last seconds, for reproducible stills. */
  public synchronized SoundSnapshot snapshot(double seconds) {
    int len = Math.max(1, Math.min(count, (int) Math.ceil(seconds * rate) + 2));
    float[][] v = new float[BANDS][len];
    for (int b = 0; b < BANDS; b++) for (int k = 0; k < len; k++) v[b][k] = count == 0 ? 0 : at(b, k);
    return new SoundSnapshot(rate, v);
  }
}
