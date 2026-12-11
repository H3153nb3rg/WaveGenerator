package wavegen.core;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;
import wavegen.core.sound.SoundSource;

/** Base class of all layer types: parameters, seeds, JSON, sound coupling. */
public abstract class WaveLayer {
  public String id;
  public boolean visible = true;
  public float opacity = 1;
  public long seedOffset = 0;
  public Palette palette = null;   // null = use the composition palette
  public final LinkedHashMap<String, Float> p = new LinkedHashMap<String, Float>();
  public final HashSet<String> locked = new HashSet<String>();

  public abstract String type();
  public abstract String label();
  public abstract ParamDef[] defs();
  public abstract void render(RenderCtx ctx);

  // ---- sound: shared parameter group of every layer type ----

  public static final String SOUND_GROUP = "Schall";

  /**
   * The loudness of the chosen band drives the amplitude of the source line
   * (front, middle or back). The other lines inherit it with a delay that
   * grows with their distance from the source, and damped. Amount 0 = off,
   * which keeps the image exactly as without sound.
   */
  public static final ParamDef[] SOUND_DEFS = {
    new ParamDef(SOUND_GROUP, "sndAmount", "Schall-Stärke (0 = aus)", 0, 4, 0, false),
    new ParamDef(SOUND_GROUP, "sndBand", "Band: 0 Pegel 1 Bass 2 Mitten 3 Höhen", 0, 3, 1, true),
    new ParamDef(SOUND_GROUP, "sndFloor", "Amplitude bei Stille", 0, 1, 1, false),
    new ParamDef(SOUND_GROUP, "sndFrom", "Quelle: 0 vorn 1 Mitte 2 hinten", 0, 2, 0, true),
    new ParamDef(SOUND_GROUP, "sndDelay", "Verzögerung über die Schar s", 0, 4, 0.6f, false),
    new ParamDef(SOUND_GROUP, "sndDamp", "Dämpfung über die Schar", 0, 1, 0.5f, false)
  };

  /**
   * Amplitude factor per line, or null when sound is off. Index k is the
   * drawing order: the line drawn last lies on top and is the front, so the
   * loud source line ("vorn") is never covered by the damped lines behind it
   * and the maxima travel from front to back.
   */
  public double[] soundGains(RenderCtx c, int n) {
    return soundGains(c, n, true);
  }

  /** @param lastIsFront false: index 0 is "vorn" (for layers without depth, e.g. bars from left to right) */
  public double[] soundGains(RenderCtx c, int n, boolean lastIsFront) {
    float amount = f("sndAmount");
    if (amount <= 0) return null;
    SoundSource src = c.sound;
    int band = i("sndBand");
    double floor = f("sndFloor"), delay = f("sndDelay"), damp = f("sndDamp");
    int from = i("sndFrom");
    double[] g = new double[n];
    for (int k = 0; k < n; k++) {
      double pos = n == 1 ? 0 : k / (double) (n - 1);
      if (lastIsFront) pos = 1 - pos;
      double dist = from == 1 ? Math.abs(pos - 0.5) * 2 : from == 2 ? 1 - pos : pos;
      double lvl = src == null ? 0 : src.level(band, dist * delay);
      g[k] = floor + amount * lvl * Math.exp(-damp * 5 * dist);
    }
    return g;
  }

  // ---- parameters ----

  public void initDefaults() {
    for (ParamDef d : defs()) p.put(d.key, d.def);
  }

  public ParamDef def(String key) {
    for (ParamDef d : defs()) if (d.key.equals(key)) return d;
    return null;
  }

  public float f(String key) {
    Float v = p.get(key);
    if (v != null) return v;
    ParamDef d = def(key);
    return d == null ? 0 : d.def;
  }

  public int i(String key) { return Math.round(f(key)); }

  public void set(String key, float v) {
    ParamDef d = def(key);
    if (d == null) return;
    v = MathF.constrain(v, d.min, d.max);
    if (d.isInt) v = Math.round(v);
    p.put(key, v);
  }

  /**
   * amount >= 1: new value anywhere in the random range.
   * amount < 1: small variation around the current value.
   * Locked parameters and the sound group stay as they are.
   */
  public void randomize(Random r, float amount) {
    for (ParamDef d : defs()) {
      if (locked.contains(d.key) || d.group.equals(SOUND_GROUP)) continue;
      float v;
      if (amount >= 1) {
        v = d.rmin + r.nextFloat() * (d.rmax - d.rmin);
      } else {
        v = f(d.key) + (r.nextFloat() * 2 - 1) * amount * (d.rmax - d.rmin);
      }
      set(d.key, v);
    }
  }

  public long layerSeed(long master) {
    return Seeds.mix(master ^ Seeds.mix(id.hashCode() * 0x9E3779B97F4A7C15L + seedOffset));
  }

  public WaveLayer copy() {
    WaveLayer l = Layers.create(type());
    l.loadJson(toJson());
    return l;
  }

  // ---- JSON ----

  public JSONObject toJson() {
    JSONObject o = new JSONObject();
    Json.put(o, "id", id);
    Json.put(o, "type", type());
    Json.put(o, "visible", visible);
    Json.putF(o, "opacity", opacity);
    Json.put(o, "seedOffset", seedOffset);
    JSONArray l = new JSONArray();
    for (String k : locked) l.put(k);
    Json.put(o, "locked", l);
    if (palette != null) Json.put(o, "palette", palette.toJson());
    JSONObject po = new JSONObject();
    for (ParamDef d : defs()) Json.putF(po, d.key, f(d.key));
    Json.put(o, "params", po);
    return o;
  }

  public void loadJson(JSONObject o) {
    id = Json.s(o, "id", id);
    visible = Json.b(o, "visible", true);
    opacity = Json.f(o, "opacity", 1);
    seedOffset = Json.l(o, "seedOffset", 0);
    locked.clear();
    JSONArray l = Json.arr(o, "locked");
    if (l != null) for (int k = 0; k < l.length(); k++) locked.add(l.optString(k));
    JSONObject pal = Json.obj(o, "palette");
    palette = pal != null ? Palette.fromJson(pal) : null;
    initDefaults();   // unknown params keep their defaults (older files)
    JSONObject po = Json.obj(o, "params");
    if (po != null) {
      for (ParamDef d : defs()) if (po.has(d.key)) set(d.key, Json.f(po, d.key, d.def));
    }
  }
}
