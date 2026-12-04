package wavegen.core;

/** Seed helpers. */
public final class Seeds {
  private Seeds() { }

  /** SplitMix64: turns any seed into a well mixed 64-bit value. */
  public static long mix(long x) {
    long z = x + 0x9E3779B97F4A7C15L;
    z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
    z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
    return z ^ (z >>> 31);
  }
}
