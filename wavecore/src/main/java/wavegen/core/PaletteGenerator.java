package wavegen.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/**
 * Random palettes from colour-harmony rules, in OKLCH (lightness, chroma,
 * hue of Oklab), so equal steps look equally different. Chroma is pulled
 * back until each colour fits sRGB.
 */
public final class PaletteGenerator {
  private PaletteGenerator() { }

  public static final String[] HARMONIES = {
    "Analog", "Komplementär", "Split-Komplementär", "Triade",
    "Tetrade", "Quadrat", "Monochrom", "Goldener Winkel"
  };

  public static double[] harmonyOffsets(int h, double analogSpread) {
    switch (h) {
    case 1: return new double[] { 0, 180 };
    case 2: return new double[] { 0, 150, 210 };
    case 3: return new double[] { 0, 120, 240 };
    case 4: return new double[] { 0, 60, 180, 240 };
    case 5: return new double[] { 0, 90, 180, 270 };
    case 6: return new double[] { 0 };
    default: return new double[] { -analogSpread / 2, analogSpread / 2 };
    }
  }

  public static Palette generatePalette(int harmony, int count, double baseHue, double chroma,
                          double light, double lightRange, Random r) {
    harmony = MathF.constrain(harmony, 0, HARMONIES.length - 1);
    count = MathF.constrain(count, 2, 12);
    double lMin = Math.max(0.15f, light - lightRange / 2), lMax = Math.min(0.97f, light + lightRange / 2);
    ArrayList<double[]> lch = new ArrayList<double[]>();

    for (int k = 0; k < count; k++) {
      double t = count == 1 ? 0.5f : k / (double) (count - 1);
      double hue;
      if (harmony == 0) {                       // analog: even fan of 60°
        hue = baseHue + (t - 0.5f) * 60 + (r.nextDouble() - 0.5f) * 8;
      } else if (harmony == 7) {                // golden angle, endless variety
        hue = baseHue + k * 137.508f;
      } else if (harmony == 6) {                // monochrome: one hue, steps in lightness
        hue = baseHue + (r.nextDouble() - 0.5f) * 6;
      } else {
        double[] offs = harmonyOffsets(harmony, 60);
        hue = baseHue + offs[k % offs.length] + (r.nextDouble() - 0.5f) * 14;
      }
      double l;
      if (harmony == 6) l = lMin + (lMax - lMin) * t;
      else l = lMin + (lMax - lMin) * r.nextDouble();
      double c = chroma * (harmony == 6 ? 0.6f + 0.6f * (1 - Math.abs(t - 0.5f) * 2) : 0.75f + 0.4f * r.nextDouble());
      lch.add(new double[] { l, c, ((hue % 360) + 360) % 360 });
    }

    // order for smooth gradients: monochrome by lightness, the rest by hue
    // distance from the base, so related colours sit next to each other
    final double bh = baseHue;
    if (harmony == 6) {
      Collections.sort(lch, (a, b) -> Double.compare(b[0], a[0]));
    } else if (harmony != 7 && harmony != 0) {
      Collections.sort(lch, (a, b) -> Double.compare(hueDist(a[2], bh), hueDist(b[2], bh)));
    }

    Palette p = new Palette(HARMONIES[harmony] + " " + Math.round(((baseHue % 360) + 360) % 360) + "°");
    for (double[] v : lch) p.cols.add(oklchToRgbInGamut(v[0], v[1], v[2]));
    p.source = "generator";
    return p;
  }

  public static double hueDist(double h, double base) {
    // offsets slightly below the base (jitter) stay at the front
    return ((h - base + 30) % 360 + 360) % 360;
  }

  public static int oklchToRgbInGamut(double L, double C, double hDeg) {
    double h = Math.toRadians(hDeg);
    for (int it = 0; it < 40; it++) {
      double a = C * Math.cos(h), b = C * Math.sin(h);
      if (inSrgbGamut(L, a, b)) return Colors.fromOklab(new double[] { L, a, b });
      C *= 0.92f;
    }
    return Colors.fromOklab(new double[] { L, 0, 0 });
  }

  public static boolean inSrgbGamut(double L, double A, double B) {
    double l = L + 0.3963377774f * A + 0.2158037573f * B;
    double m = L - 0.1055613458f * A - 0.0638541728f * B;
    double s = L - 0.0894841775f * A - 1.2914855480f * B;
    l = l * l * l; m = m * m * m; s = s * s * s;
    double r = 4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s;
    double g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s;
    double b = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s;
    double e = 0.002f;
    return r >= -e && r <= 1 + e && g >= -e && g <= 1 + e && b >= -e && b <= 1 + e;
  }
}
