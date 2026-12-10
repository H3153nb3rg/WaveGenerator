package wavegen.core;

/**
 * Shared building blocks of the signal, bar and area layers: the amplitude
 * envelope (flat, bell, wave packets, noise), seeded per-index random values
 * that morph seamlessly over an animation loop, and the glow stroke.
 */
final class Shapes {
  private Shapes() { }

  static final String ENV_GROUP = "Hüllkurve";
  static final String GLOW_GROUP = "Glühen";

  /** Envelope parameters with layer-specific defaults. */
  static ParamDef[] envDefs(int mode, float packets, float pow, float floor) {
    return new ParamDef[] {
      new ParamDef(ENV_GROUP, "envMode", "Hülle: 0 flach 1 Glocke 2 Pakete 3 Noise", 0, 3, mode, true),
      new ParamDef(ENV_GROUP, "envPackets", "Pakete / Noise-Größe", 0.5f, 24, packets, false, 1, 8),
      new ParamDef(ENV_GROUP, "envPow", "Hüllen-Schärfe", 0.1f, 6, pow, false, 0.4f, 2.5f),
      new ParamDef(ENV_GROUP, "envFloor", "Hülle Minimum", 0, 1, floor, false, 0, 0.4f),
      new ParamDef(ENV_GROUP, "envPhase", "Hülle Phase", 0, 1, 0, false)
    };
  }

  /** Glow parameters: soft halo around strokes plus an optional bright core. */
  static ParamDef[] glowDefs(float glow, float width, float light) {
    return new ParamDef[] {
      new ParamDef(GLOW_GROUP, "glow", "Glühen Stärke", 0, 1, glow, false, 0, 0.9f),
      new ParamDef(GLOW_GROUP, "glowWidth", "Glühen Breite mm", 0, 20, width, false, 0.5f, 8),
      new ParamDef(GLOW_GROUP, "coreLight", "Heller Kern", 0, 1, light, false, 0, 0.6f)
    };
  }

  /** Envelope value 0..1 at t (0..1 across the shape). animPh shifts the packets by whole periods per loop. */
  static double envelope(WaveLayer l, double t, double animPh, Noise3 nz, double nOx, double nOy) {
    int mode = l.i("envMode");
    double e;
    if (mode == 0) return 1;
    double pow = l.f("envPow"), packets = l.f("envPackets"), ph = l.f("envPhase");
    if (mode == 1) {
      e = Math.sin(Math.PI * MathF.clamp01(t));
    } else if (mode == 2) {
      e = Math.abs(Math.sin(Math.PI * (t * packets + ph + animPh)));
    } else {
      e = MathF.clamp01(0.5 + 0.8 * nz.fbm(t * packets * 0.6 + ph * 7 + nOx, 91.3 + nOy, 0.7));
    }
    e = Math.pow(Math.max(0, e), pow);
    double floor = l.f("envFloor");
    return floor + (1 - floor) * e;
  }

  /** Uniform 0..1 from a seed, an index and a salt. Independent of resolution. */
  static double hash01(long seed, long i, int salt) {
    long z = Seeds.mix(seed ^ Seeds.mix(i * 0x9E3779B97F4A7C15L + salt * 0xD1B54A32D192ED03L));
    return (z >>> 11) * 0x1.0p-53;
  }

  /**
   * Random height 0..1 for element i that wobbles seamlessly over the loop
   * (theta = 2 pi anim). an = 0 keeps it still.
   */
  static double morph(long seed, long i, double theta, double an) {
    double h1 = hash01(seed, i, 1);
    if (an <= 0) return 0.5 + 0.5 * Math.sin(MathF.TWO_PI * h1);
    int m = hash01(seed, i, 2) < 0.5 ? 1 : 2;
    double h3 = hash01(seed, i, 3);
    return 0.5 + 0.5 * Math.sin(MathF.TWO_PI * h1 + an * 1.5 * Math.sin(theta * m + MathF.TWO_PI * h3));
  }

  static final int GLOW_PASSES = 5;

  /**
   * Strokes a polyline with a soft halo: wide low-alpha passes first, then
   * the core, then optionally a thin whitish centre. The caller sets the
   * paint before; the bright core replaces it with white, so set the paint
   * again before the next call.
   *
   * @param coreA   alpha of the core line (opacity already applied), 0 = no core
   * @param glow    halo strength 0..1
   * @param opacity layer opacity, applied to the halo
   */
  static void glowStroke(WaveCanvas g, double[] xs, double[] ys, int a, int b, double coreW, double coreA,
                         double glow, double glowW, double light, double opacity, boolean round) {
    if (b <= a) return;
    if (glow > 0 && glowW > 0) {
      g.setAlpha(opacity * glow * 0.16);
      for (int k = GLOW_PASSES; k >= 1; k--) {
        g.setStroke(coreW + 2 * glowW * k / GLOW_PASSES, true);
        g.strokePolyline(xs, ys, a, b);
      }
    }
    if (coreA > 0 && coreW > 0) {
      g.setAlpha(coreA);
      g.setStroke(coreW, round);
      g.strokePolyline(xs, ys, a, b);
      if (light > 0) {
        g.setColor(0xFFFFFF, 1);
        g.setAlpha(coreA * light);
        g.setStroke(coreW * 0.45, round);
        g.strokePolyline(xs, ys, a, b);
      }
    }
  }

  /** Sampling positions from xa to xb with at most stepMm spacing and at least minPerCycle points per cycle. */
  static double[] samples(double xa, double xb, double stepMm, double cyclesOverRange, int minPerCycle) {
    double step = stepMm;
    if (cyclesOverRange > 0) step = Math.min(step, (xb - xa) / (cyclesOverRange * minPerCycle));
    int steps = (int) Math.min(40000, Math.ceil((xb - xa) / Math.max(1e-4, step)) + 1);
    steps = Math.max(2, steps);
    double[] xs = new double[steps];
    double dx = (xb - xa) / (steps - 1);
    for (int k = 0; k < steps; k++) xs[k] = xa + k * dx;
    return xs;
  }
}
