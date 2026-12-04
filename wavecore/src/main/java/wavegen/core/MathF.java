package wavegen.core;

/**
 * Small math helpers with the same float semantics as Processing's PApplet,
 * so results match the original sketch bit for bit.
 */
public final class MathF {
  private MathF() { }

  public static final float PI = (float) Math.PI;
  public static final float TWO_PI = (float) (2.0 * Math.PI);

  public static float constrain(float v, float lo, float hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }

  public static int constrain(int v, int lo, int hi) {
    return v < lo ? lo : (v > hi ? hi : v);
  }

  public static double clamp01(double v) {
    return Math.max(0, Math.min(1, v));
  }
}
