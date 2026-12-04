package wavegen.core;

import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * A colour palette: a name plus an ordered list of sRGB colours (0xRRGGBB).
 * Gradients are interpolated in Oklab, which keeps transitions bright
 * instead of turning muddy or grey the way plain RGB blending does.
 */
public class Palette {
  public String name;
  public final ArrayList<Integer> cols = new ArrayList<Integer>();
  public String source = "";

  public Palette(String name) { this.name = name; }

  public Palette copy() {
    Palette p = new Palette(name);
    p.cols.addAll(cols);
    p.source = source;
    return p;
  }

  public int size() { return cols.size(); }

  public int get(int i) {
    if (cols.isEmpty()) return 0x808080;
    int n = cols.size();
    return cols.get(((i % n) + n) % n);
  }

  /** t in [0,1] -> colour, Oklab interpolation between evenly spaced stops. */
  public int sample(double t) {
    int n = cols.size();
    if (n == 0) return 0x808080;
    if (n == 1) return cols.get(0);
    t = Math.max(0, Math.min(1, t));
    double pos = t * (n - 1);
    int i = Math.min(n - 2, (int) Math.floor(pos));
    double f = pos - i;
    return Colors.mixOklab(cols.get(i), cols.get(i + 1), f);
  }

  /** Mirrored sampling for values outside [0,1] (used for repeats and shifts). */
  public int sampleMirror(double t) {
    double m = t % 2.0f;
    if (m < 0) m += 2.0f;
    return sample(m <= 1 ? m : 2 - m);
  }

  public String hexList() {
    StringBuilder sb = new StringBuilder();
    for (int c : cols) {
      if (sb.length() > 0) sb.append(' ');
      sb.append(Colors.hexOf(c));
    }
    return sb.toString();
  }

  public JSONObject toJson() {
    JSONObject o = new JSONObject();
    Json.put(o, "name", name);
    JSONArray a = new JSONArray();
    for (int c : cols) a.put(Colors.hexOf(c));
    Json.put(o, "colors", a);
    Json.put(o, "interpolation", "oklab");
    if (source != null && source.length() > 0) Json.put(o, "source", source);
    return o;
  }

  public String toJsonString() { return Json.format(toJson(), 2); }

  public static Palette fromJson(JSONObject o) {
    Palette p = new Palette(Json.s(o, "name", "Unbenannt"));
    JSONArray a = Json.arr(o, "colors");
    if (a != null) {
      for (int i = 0; i < a.length(); i++) {
        Integer c = Colors.parseHex(a.optString(i, null));
        if (c != null) p.cols.add(c);
      }
    }
    p.source = Json.s(o, "source", "");
    return p;
  }

  public static Palette fromJsonString(String text) { return fromJson(Json.parse(text)); }

  /** Built-in fallback when no palette is available. */
  public static Palette fallback() {
    Palette p = new Palette("Spektrum weich");
    int[] cs = { 0x6A3FD9, 0xE6398F, 0xF5C342, 0x3DBE6A, 0x2E9BE0 };
    for (int x : cs) p.cols.add(x);
    return p;
  }
}
