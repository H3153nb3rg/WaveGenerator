package wavegen.core;

import java.util.Random;

/**
 * Seeded 3D gradient noise (improved Perlin). Each layer owns its own
 * instance, so layers never influence each other's randomness.
 * Returns values roughly in [-1, 1].
 */
public final class Noise3 {
  private final int[] perm = new int[512];

  public Noise3(long seed) {
    int[] p = new int[256];
    for (int i = 0; i < 256; i++) p[i] = i;
    Random r = new Random(seed);
    for (int i = 255; i > 0; i--) {
      int j = r.nextInt(i + 1);
      int t = p[i]; p[i] = p[j]; p[j] = t;
    }
    for (int i = 0; i < 512; i++) perm[i] = p[i & 255];
  }

  private double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }
  private double lerpD(double t, double a, double b) { return a + t * (b - a); }

  private double grad(int hash, double x, double y, double z) {
    int h = hash & 15;
    double u = h < 8 ? x : y;
    double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
    return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
  }

  public double noise(double x, double y, double z) {
    int X = (int) Math.floor(x) & 255, Y = (int) Math.floor(y) & 255, Z = (int) Math.floor(z) & 255;
    x -= Math.floor(x); y -= Math.floor(y); z -= Math.floor(z);
    double u = fade(x), v = fade(y), w = fade(z);
    int A = perm[X] + Y, AA = perm[A] + Z, AB = perm[A + 1] + Z;
    int B = perm[X + 1] + Y, BA = perm[B] + Z, BB = perm[B + 1] + Z;
    return lerpD(w,
      lerpD(v, lerpD(u, grad(perm[AA], x, y, z), grad(perm[BA], x - 1, y, z)),
               lerpD(u, grad(perm[AB], x, y - 1, z), grad(perm[BB], x - 1, y - 1, z))),
      lerpD(v, lerpD(u, grad(perm[AA + 1], x, y, z - 1), grad(perm[BA + 1], x - 1, y, z - 1)),
               lerpD(u, grad(perm[AB + 1], x, y - 1, z - 1), grad(perm[BB + 1], x - 1, y - 1, z - 1))));
  }

  // Two octaves, still roughly in [-1, 1].
  public double fbm(double x, double y, double z) {
    return (noise(x, y, z) + 0.5f * noise(x * 2.03f + 17.1f, y * 2.03f + 3.7f, z * 2.03f + 9.2f)) / 1.5f;
  }
}
