package wavegen.core.sound;

/** In-place iterative radix-2 FFT. Size must be a power of two. */
public final class FFT {
  private final int n;
  private final double[] cos, sin;
  private final int[] rev;

  public FFT(int n) {
    if (n < 2 || Integer.bitCount(n) != 1) throw new IllegalArgumentException("FFT-Größe muss eine Zweierpotenz sein: " + n);
    this.n = n;
    cos = new double[n / 2];
    sin = new double[n / 2];
    for (int k = 0; k < n / 2; k++) {
      cos[k] = Math.cos(-2 * Math.PI * k / n);
      sin[k] = Math.sin(-2 * Math.PI * k / n);
    }
    rev = new int[n];
    int bits = Integer.numberOfTrailingZeros(n);
    for (int k = 0; k < n; k++) rev[k] = Integer.reverse(k) >>> (32 - bits);
  }

  public int size() { return n; }

  /** Transforms re/im in place. */
  public void transform(double[] re, double[] im) {
    for (int k = 0; k < n; k++) {
      int r = rev[k];
      if (r > k) {
        double t = re[k]; re[k] = re[r]; re[r] = t;
        t = im[k]; im[k] = im[r]; im[r] = t;
      }
    }
    for (int len = 2; len <= n; len <<= 1) {
      int half = len >> 1, step = n / len;
      for (int i = 0; i < n; i += len) {
        for (int j = 0; j < half; j++) {
          double wr = cos[j * step], wi = sin[j * step];
          int a = i + j, b = a + half;
          double xr = re[b] * wr - im[b] * wi;
          double xi = re[b] * wi + im[b] * wr;
          re[b] = re[a] - xr; im[b] = im[a] - xi;
          re[a] += xr; im[a] += xi;
        }
      }
    }
  }
}
