package wavegen.core;

/** Colour helpers: hex strings, sRGB <-> Oklab, CIE Lab. Colours are 0xRRGGBB ints. */
public final class Colors {
  private Colors() { }

  public static String hexOf(int rgb) {
    return String.format("#%06X", rgb & 0xFFFFFF);
  }

  public static Integer parseHex(String s) {
    if (s == null) return null;
    s = s.trim();
    if (s.startsWith("#")) s = s.substring(1);
    if (s.length() == 3) {
      s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
    }
    if (s.length() != 6) return null;
    try {
      return Integer.parseInt(s, 16);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  public static double srgbToLinear(double c) {
    return c <= 0.04045f ? c / 12.92f : Math.pow((c + 0.055f) / 1.055f, 2.4f);
  }

  public static double linearToSrgb(double c) {
    c = Math.max(0, Math.min(1, c));
    return c <= 0.0031308f ? c * 12.92f : 1.055f * Math.pow(c, 1 / 2.4f) - 0.055f;
  }

  public static double[] toOklab(int rgb) {
    double r = srgbToLinear(((rgb >> 16) & 255) / 255.0f);
    double g = srgbToLinear(((rgb >> 8) & 255) / 255.0f);
    double b = srgbToLinear((rgb & 255) / 255.0f);
    double l = Math.cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b);
    double m = Math.cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b);
    double s = Math.cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b);
    return new double[] {
      0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
      1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
      0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    };
  }

  public static int fromOklab(double[] lab) {
    double l = lab[0] + 0.3963377774f * lab[1] + 0.2158037573f * lab[2];
    double m = lab[0] - 0.1055613458f * lab[1] - 0.0638541728f * lab[2];
    double s = lab[0] - 0.0894841775f * lab[1] - 1.2914855480f * lab[2];
    l = l * l * l; m = m * m * m; s = s * s * s;
    double r = 4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s;
    double g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s;
    double b = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s;
    int R = (int) Math.round(linearToSrgb(r) * 255);
    int G = (int) Math.round(linearToSrgb(g) * 255);
    int B = (int) Math.round(linearToSrgb(b) * 255);
    return (R << 16) | (G << 8) | B;
  }

  public static int mixOklab(int c1, int c2, double f) {
    double[] a = toOklab(c1), b = toOklab(c2);
    return fromOklab(new double[] {
      a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f
    });
  }

  public static int rgbOf(double r, double g, double b) {
    int R = MathF.constrain((int) Math.round(r * 255), 0, 255);
    int G = MathF.constrain((int) Math.round(g * 255), 0, 255);
    int B = MathF.constrain((int) Math.round(b * 255), 0, 255);
    return (R << 16) | (G << 8) | B;
  }

  // CIE Lab (D50) -> sRGB, with Bradford adaptation to D65.
  public static int labD50ToRgb(double L, double a, double b) {
    double fy = (L + 16) / 116, fx = fy + a / 500, fz = fy - b / 200;
    double e = 216.0f / 24389, k = 24389.0f / 27;
    double xr = fx * fx * fx > e ? fx * fx * fx : (116 * fx - 16) / k;
    double yr = L > k * e ? fy * fy * fy : L / k;
    double zr = fz * fz * fz > e ? fz * fz * fz : (116 * fz - 16) / k;
    double X = xr * 0.96422f, Y = yr, Z = zr * 0.82521f;
    double X65 = 0.9555766f * X - 0.0230393f * Y + 0.0631636f * Z;
    double Y65 = -0.0282895f * X + 1.0099416f * Y + 0.0210077f * Z;
    double Z65 = 0.0122982f * X - 0.0204830f * Y + 1.3299098f * Z;
    double r = 3.2404542f * X65 - 1.5371385f * Y65 - 0.4985314f * Z65;
    double g = -0.9692660f * X65 + 1.8760108f * Y65 + 0.0415560f * Z65;
    double bl = 0.0556434f * X65 - 0.2040259f * Y65 + 1.0572252f * Z65;
    return rgbOf(linearToSrgb(r), linearToSrgb(g), linearToSrgb(bl));
  }
}
