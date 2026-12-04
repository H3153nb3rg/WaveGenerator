package wavegen.core;

/**
 * A colour gradient along x: 32 stops sampled from a palette in Oklab,
 * from x0 to x0 + span, mirrored (reflected) outside that span.
 */
public final class Gradient {
  public static final int STOPS = 32;

  public final double x0, x1;
  public final float[] fractions = new float[STOPS];
  public final int[] colors = new int[STOPS];

  public Gradient(Palette pal, double x0, double span) {
    this.x0 = x0;
    this.x1 = x0 + Math.max(span, 1e-3f);
    for (int k = 0; k < STOPS; k++) {
      fractions[k] = k / (float) (STOPS - 1);
      colors[k] = pal.sample(fractions[k]);
    }
  }
}
