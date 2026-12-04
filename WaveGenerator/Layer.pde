// Parameter definitions and the layer base class.
// One ParamDef list per layer type drives the UI sliders, the JSON fields
// and the randomizer, so a new parameter only has to be declared once.

class ParamDef {
  String key, label, group;
  float min, max, def;
  float rmin, rmax;      // range used by "Alles würfeln"
  boolean isInt;

  ParamDef(String group, String key, String label, float min, float max, float def, boolean isInt) {
    this(group, key, label, min, max, def, isInt, min, max);
  }

  ParamDef(String group, String key, String label, float min, float max, float def, boolean isInt, float rmin, float rmax) {
    this.group = group; this.key = key; this.label = label;
    this.min = min; this.max = max; this.def = def; this.isInt = isInt;
    this.rmin = rmin; this.rmax = rmax;
  }
}

// Everything a layer needs to draw itself. Coordinates are millimetres;
// the Graphics2D is already scaled so that 1 unit = 1 mm.
class RenderCtx {
  Graphics2D g2;
  double W, H;           // full canvas incl. bleed, mm
  double pxPerMm;
  double stepMm;         // sampling step along x
  double anim;           // animation phase 0..1 (one loop)
  long seed;             // this layer's seed
  Palette pal;
  float opacity;
}

abstract class WaveLayer {
  String id;
  boolean visible = true;
  float opacity = 1;
  long seedOffset = 0;
  Palette palette = null;   // null = use the composition palette
  LinkedHashMap<String, Float> p = new LinkedHashMap<String, Float>();
  HashSet<String> locked = new HashSet<String>();

  abstract String type();
  abstract String label();
  abstract ParamDef[] defs();
  abstract void render(RenderCtx ctx);

  void initDefaults() {
    for (ParamDef d : defs()) p.put(d.key, d.def);
  }

  ParamDef def(String key) {
    for (ParamDef d : defs()) if (d.key.equals(key)) return d;
    return null;
  }

  float f(String key) {
    Float v = p.get(key);
    if (v != null) return v;
    ParamDef d = def(key);
    return d == null ? 0 : d.def;
  }

  int i(String key) { return Math.round(f(key)); }

  void set(String key, float v) {
    ParamDef d = def(key);
    if (d == null) return;
    v = constrain(v, d.min, d.max);
    if (d.isInt) v = Math.round(v);
    p.put(key, v);
  }

  // amount >= 1: new value anywhere in the random range.
  // amount < 1: small variation around the current value.
  void randomize(Random r, float amount) {
    for (ParamDef d : defs()) {
      if (locked.contains(d.key)) continue;
      float v;
      if (amount >= 1) {
        v = d.rmin + r.nextFloat() * (d.rmax - d.rmin);
      } else {
        v = f(d.key) + (r.nextFloat() * 2 - 1) * amount * (d.rmax - d.rmin);
      }
      set(d.key, v);
    }
  }

  long layerSeed(long master) {
    return mixSeed(master ^ mixSeed(id.hashCode() * 0x9E3779B97F4A7C15L + seedOffset));
  }

  JSONObject toJSON() {
    JSONObject o = new JSONObject();
    o.setString("id", id);
    o.setString("type", type());
    o.setBoolean("visible", visible);
    o.setFloat("opacity", opacity);
    o.setLong("seedOffset", seedOffset);
    JSONArray l = new JSONArray();
    for (String k : locked) l.append(k);
    o.setJSONArray("locked", l);
    if (palette != null) o.setJSONObject("palette", palette.toJSON());
    JSONObject po = new JSONObject();
    for (ParamDef d : defs()) po.setFloat(d.key, f(d.key));
    o.setJSONObject("params", po);
    return o;
  }

  void loadJSON(JSONObject o) {
    id = o.hasKey("id") ? o.getString("id") : id;
    visible = !o.hasKey("visible") || o.getBoolean("visible");
    opacity = o.hasKey("opacity") ? o.getFloat("opacity") : 1;
    seedOffset = o.hasKey("seedOffset") ? o.getLong("seedOffset") : 0;
    locked.clear();
    if (o.hasKey("locked")) {
      JSONArray l = o.getJSONArray("locked");
      for (int k = 0; k < l.size(); k++) locked.add(l.getString(k));
    }
    palette = o.hasKey("palette") ? paletteFromJSON(o.getJSONObject("palette")) : null;
    initDefaults();   // unknown params keep their defaults (older files)
    if (o.hasKey("params")) {
      JSONObject po = o.getJSONObject("params");
      for (ParamDef d : defs()) if (po.hasKey(d.key)) set(d.key, po.getFloat(d.key));
    }
  }

  // ---- shared helpers for subclasses ----

  // Gradient along x in Oklab, mirrored outside the span.
  Paint xGradient(Palette pal, double x0, double span, int alphaStops) {
    int n = 32;
    float[] fr = new float[n];
    java.awt.Color[] cs = new java.awt.Color[n];
    for (int k = 0; k < n; k++) {
      fr[k] = k / (float) (n - 1);
      cs[k] = awtColor(pal.sample(fr[k]), 1);
    }
    return new LinearGradientPaint(
      new Point2D.Double(x0, 0), new Point2D.Double(x0 + Math.max(span, 1e-3), 0),
      fr, cs, MultipleGradientPaint.CycleMethod.REFLECT);
  }

  void setAlpha(Graphics2D g2, double a) {
    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, a))));
  }
}

WaveLayer createLayer(String type) {
  WaveLayer l;
  if (type.equals("Ribbons")) l = new RibbonLayer();
  else if (type.equals("Particles")) l = new ParticleLayer();
  else l = new LineBundleLayer();
  l.initDefaults();
  return l;
}
