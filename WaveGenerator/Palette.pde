// Colour palettes: a name plus an ordered list of sRGB colours.
// Gradients are interpolated in Oklab, which keeps transitions bright
// instead of turning muddy or grey the way plain RGB blending does.

class Palette {
  String name;
  ArrayList<Integer> cols = new ArrayList<Integer>();   // 0xRRGGBB
  String source = "";

  Palette(String name) { this.name = name; }

  Palette copy() {
    Palette p = new Palette(name);
    p.cols.addAll(cols);
    p.source = source;
    return p;
  }

  int size() { return cols.size(); }

  int get(int i) {
    if (cols.isEmpty()) return 0x808080;
    int n = cols.size();
    return cols.get(((i % n) + n) % n);
  }

  // t in [0,1] -> colour, Oklab interpolation between evenly spaced stops.
  int sample(double t) {
    int n = cols.size();
    if (n == 0) return 0x808080;
    if (n == 1) return cols.get(0);
    t = Math.max(0, Math.min(1, t));
    double pos = t * (n - 1);
    int i = Math.min(n - 2, (int) Math.floor(pos));
    double f = pos - i;
    return mixOklab(cols.get(i), cols.get(i + 1), f);
  }

  // Mirrored sampling for values outside [0,1] (used for repeats and shifts).
  int sampleMirror(double t) {
    double m = t % 2.0;
    if (m < 0) m += 2.0;
    return sample(m <= 1 ? m : 2 - m);
  }

  String hexList() {
    StringBuilder sb = new StringBuilder();
    for (int c : cols) {
      if (sb.length() > 0) sb.append(' ');
      sb.append(hexOf(c));
    }
    return sb.toString();
  }

  JSONObject toJSON() {
    JSONObject o = new JSONObject();
    o.setString("name", name);
    JSONArray a = new JSONArray();
    for (int c : cols) a.append(hexOf(c));
    o.setJSONArray("colors", a);
    o.setString("interpolation", "oklab");
    if (source != null && source.length() > 0) o.setString("source", source);
    return o;
  }
}

Palette paletteFromJSON(JSONObject o) {
  Palette p = new Palette(o.hasKey("name") ? o.getString("name") : "Unbenannt");
  if (o.hasKey("colors")) {
    JSONArray a = o.getJSONArray("colors");
    for (int i = 0; i < a.size(); i++) {
      Integer c = parseHex(a.getString(i));
      if (c != null) p.cols.add(c);
    }
  }
  if (o.hasKey("source")) p.source = o.getString("source");
  return p;
}

String hexOf(int rgb) {
  return String.format("#%06X", rgb & 0xFFFFFF);
}

Integer parseHex(String s) {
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

java.awt.Color awtColor(int rgb, double alpha) {
  int a = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
  return new java.awt.Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, a);
}

// ---------- Oklab ----------

double srgbToLinear(double c) {
  return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
}

double linearToSrgb(double c) {
  c = Math.max(0, Math.min(1, c));
  return c <= 0.0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - 0.055;
}

double[] toOklab(int rgb) {
  double r = srgbToLinear(((rgb >> 16) & 255) / 255.0);
  double g = srgbToLinear(((rgb >> 8) & 255) / 255.0);
  double b = srgbToLinear((rgb & 255) / 255.0);
  double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
  double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
  double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
  return new double[] {
    0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
    1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
    0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
  };
}

int fromOklab(double[] lab) {
  double l = lab[0] + 0.3963377774 * lab[1] + 0.2158037573 * lab[2];
  double m = lab[0] - 0.1055613458 * lab[1] - 0.0638541728 * lab[2];
  double s = lab[0] - 0.0894841775 * lab[1] - 1.2914855480 * lab[2];
  l = l * l * l; m = m * m * m; s = s * s * s;
  double r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
  double g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
  double b = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s;
  int R = (int) Math.round(linearToSrgb(r) * 255);
  int G = (int) Math.round(linearToSrgb(g) * 255);
  int B = (int) Math.round(linearToSrgb(b) * 255);
  return (R << 16) | (G << 8) | B;
}

int mixOklab(int c1, int c2, double f) {
  double[] a = toOklab(c1), b = toOklab(c2);
  return fromOklab(new double[] {
    a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f
  });
}

// ---------- Library on disk (data/palettes/*.json) ----------

class PaletteLibrary {
  File dir;
  ArrayList<Palette> list = new ArrayList<Palette>();

  PaletteLibrary(File dir) {
    this.dir = dir;
    dir.mkdirs();
    reload();
  }

  void reload() {
    list.clear();
    File[] files = dir.listFiles();
    if (files == null) return;
    Arrays.sort(files);
    for (File f : files) {
      if (!f.getName().toLowerCase().endsWith(".json")) continue;
      try {
        Palette p = paletteFromJSON(loadJSONObject(f));
        if (p.size() > 0) list.add(p);
      } catch (Exception e) {
        println("Palette nicht lesbar: " + f + " (" + e.getMessage() + ")");
      }
    }
  }

  Palette get(String name) {
    for (Palette p : list) if (p.name.equalsIgnoreCase(name)) return p;
    return list.isEmpty() ? null : list.get(0);
  }

  ArrayList<String> names() {
    ArrayList<String> n = new ArrayList<String>();
    for (Palette p : list) n.add(p.name);
    return n;
  }

  File save(Palette p) {
    String slug = p.name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    if (slug.length() == 0) slug = "palette";
    File f = new File(dir, slug + ".json");
    saveJSONObject(p.toJSON(), f.getAbsolutePath());
    reload();
    return f;
  }
}
