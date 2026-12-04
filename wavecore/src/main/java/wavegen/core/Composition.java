package wavegen.core;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import org.json.JSONArray;
import org.json.JSONObject;
import wavegen.core.sound.SoundSnapshot;

/**
 * The complete description of one image. Everything that influences the
 * pixels lives here, so the JSON alone reproduces an image.
 */
public class Composition {
  public String formatName = "A2";
  public float widthMm = 420, heightMm = 594;   // portrait base size
  public boolean landscape = false;
  public float bleedMm = 3;
  public int dpi = 360;

  public long seed = 48151623;

  public int bgMode = 0;                         // 0 solid, 1 vertical gradient, 2 radial
  public int bg1 = 0xFFFFFF, bg2 = 0xF1EEE8;
  public float grainAmount = 0, grainSize = 0.25f, grainTone = 0;

  public float loopSeconds = 10;
  public int videoPreset = 0, videoFps = 30, videoLoops = 1;

  public Palette palette;
  public final ArrayList<WaveLayer> layers = new ArrayList<WaveLayer>();

  /** Frozen sound levels for reproducible stills of sound-driven layers, or null. */
  public SoundSnapshot sound;

  public float pageW() { return landscape ? heightMm : widthMm; }
  public float pageH() { return landscape ? widthMm : heightMm; }
  public float fullW() { return pageW() + 2 * bleedMm; }
  public float fullH() { return pageH() + 2 * bleedMm; }

  public int pxW() { return Math.round(fullW() / 25.4f * dpi); }
  public int pxH() { return Math.round(fullH() / 25.4f * dpi); }

  public void applyFormat(String name) {
    FormatPreset f = FormatPreset.byName(name);
    if (f == null) return;
    formatName = f.name;
    if (!f.name.equals("Eigenes")) { widthMm = f.w; heightMm = f.h; }
  }

  public String nextLayerId() {
    int max = 0;
    for (WaveLayer l : layers) {
      try { max = Math.max(max, Integer.parseInt(l.id.substring(1))); } catch (Exception e) { }
    }
    return "L" + (max + 1);
  }

  public WaveLayer addLayer(String type) {
    WaveLayer l = Layers.create(type);
    l.id = nextLayerId();
    layers.add(l);
    return l;
  }

  public Palette paletteFor(WaveLayer l) {
    return l.palette != null ? l.palette : palette;
  }

  /** True if any visible layer reacts to sound. */
  public boolean usesSound() {
    for (WaveLayer l : layers) if (l.visible && l.f("sndAmount") > 0) return true;
    return false;
  }

  public Composition copy() { return fromJson(toJson()); }

  // ---------- JSON ----------

  public JSONObject toJson() {
    JSONObject o = new JSONObject();
    Json.put(o, "schema", WaveCore.SCHEMA);
    Json.put(o, "appVersion", WaveCore.VERSION);
    Json.put(o, "created", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX").format(new Date()));
    Json.put(o, "seed", seed);

    JSONObject f = new JSONObject();
    Json.put(f, "name", formatName);
    Json.putF(f, "widthMm", widthMm);
    Json.putF(f, "heightMm", heightMm);
    Json.put(f, "orientation", landscape ? "landscape" : "portrait");
    Json.putF(f, "bleedMm", bleedMm);
    Json.put(f, "dpi", dpi);
    Json.put(f, "pixelWidth", pxW());
    Json.put(f, "pixelHeight", pxH());
    Json.put(o, "format", f);

    JSONObject b = new JSONObject();
    Json.put(b, "type", bgMode == 0 ? "solid" : bgMode == 1 ? "linear" : "radial");
    Json.put(b, "color", Colors.hexOf(bg1));
    Json.put(b, "color2", Colors.hexOf(bg2));
    JSONObject gr = new JSONObject();
    Json.putF(gr, "amount", grainAmount);
    Json.putF(gr, "sizeMm", grainSize);
    Json.putF(gr, "tone", grainTone);
    Json.put(b, "grain", gr);
    Json.put(o, "background", b);

    JSONObject an = new JSONObject();
    Json.putF(an, "loopSeconds", loopSeconds);
    Json.put(an, "videoPreset", videoPreset);
    Json.put(an, "fps", videoFps);
    Json.put(an, "loops", videoLoops);
    Json.put(o, "animation", an);

    Json.put(o, "palette", palette.toJson());

    JSONArray ls = new JSONArray();
    for (WaveLayer l : layers) ls.put(l.toJson());
    Json.put(o, "layers", ls);

    if (sound != null && usesSound()) Json.put(o, "sound", sound.toJson());
    return o;
  }

  /** JSON text; indent 0 = one line. */
  public String toJsonString(int indent) { return Json.format(toJson(), indent); }

  /** Same as {@link #toJsonString} but without the creation time (for undo snapshots and comparisons). */
  public String toStableJsonString() {
    JSONObject o = toJson();
    o.remove("created");
    return Json.format(o, 0);
  }

  public static Composition fromJsonString(String text) { return fromJson(Json.parse(text)); }

  public static Composition fromJson(JSONObject o) {
    String schema = Json.s(o, "schema", "");
    if (!schema.startsWith("wavegen/")) throw new IllegalArgumentException("Keine WaveGenerator-Datei (schema fehlt)");
    // Future schema versions get migrated here before reading.

    Composition c = new Composition();
    c.seed = Json.l(o, "seed", c.seed);

    JSONObject f = Json.obj(o, "format");
    if (f != null) {
      c.formatName = Json.s(f, "name", "Eigenes");
      c.widthMm = Json.f(f, "widthMm", c.widthMm);
      c.heightMm = Json.f(f, "heightMm", c.heightMm);
      c.landscape = "landscape".equals(Json.s(f, "orientation", ""));
      c.bleedMm = Json.f(f, "bleedMm", 0);
      c.dpi = Json.i(f, "dpi", 300);
    }

    JSONObject b = Json.obj(o, "background");
    if (b != null) {
      String t = Json.s(b, "type", "solid");
      c.bgMode = t.equals("linear") ? 1 : t.equals("radial") ? 2 : 0;
      Integer c1 = Colors.parseHex(Json.s(b, "color", null));
      Integer c2 = Colors.parseHex(Json.s(b, "color2", null));
      if (c1 != null) c.bg1 = c1;
      if (c2 != null) c.bg2 = c2;
      JSONObject gr = Json.obj(b, "grain");
      if (gr != null) {
        c.grainAmount = Json.f(gr, "amount", 0);
        c.grainSize = Json.f(gr, "sizeMm", 0.25f);
        c.grainTone = Json.f(gr, "tone", 0);
      }
    }

    JSONObject an = Json.obj(o, "animation");
    if (an != null) {
      c.loopSeconds = Json.f(an, "loopSeconds", c.loopSeconds);
      c.videoPreset = Json.i(an, "videoPreset", c.videoPreset);
      c.videoFps = Json.i(an, "fps", c.videoFps);
      c.videoLoops = Json.i(an, "loops", c.videoLoops);
    }

    JSONObject pal = Json.obj(o, "palette");
    c.palette = pal != null ? Palette.fromJson(pal) : null;
    if (c.palette == null || c.palette.size() == 0) c.palette = Palette.fallback();

    JSONArray ls = Json.arr(o, "layers");
    if (ls != null) {
      for (int k = 0; k < ls.length(); k++) {
        JSONObject lo = ls.optJSONObject(k);
        if (lo == null) continue;
        WaveLayer l = Layers.create(Json.s(lo, "type", "LineBundle"));
        l.id = "L" + (k + 1);
        l.loadJson(lo);
        c.layers.add(l);
      }
    }

    JSONObject snd = Json.obj(o, "sound");
    if (snd != null) c.sound = SoundSnapshot.fromJson(snd);
    return c;
  }

  /** The start image: ribbons plus a line bundle. */
  public static Composition createDefault(Palette pal) {
    Composition c = new Composition();
    c.palette = pal != null ? pal.copy() : Palette.fallback();
    c.addLayer("Ribbons");
    WaveLayer lines = c.addLayer("LineBundle");
    lines.set("count", 60);
    lines.set("spread", 90);
    lines.set("amplitude", 70);
    lines.set("cycles", 1.8f);
    lines.set("rotation", 0);
    lines.opacity = 0.8f;
    return c;
  }
}
