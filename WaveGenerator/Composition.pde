// The complete description of one image. Everything that influences the
// pixels lives here, so the sidecar JSON alone reproduces an image.

class FormatPreset {
  String name;
  float w, h;   // portrait, mm
  FormatPreset(String name, float w, float h) { this.name = name; this.w = w; this.h = h; }
}

FormatPreset[] FORMATS = {
  new FormatPreset("A6", 105, 148),
  new FormatPreset("A5", 148, 210),
  new FormatPreset("A4", 210, 297),
  new FormatPreset("A3", 297, 420),
  new FormatPreset("A2", 420, 594),
  new FormatPreset("30x40", 300, 400),
  new FormatPreset("40x50", 400, 500),
  new FormatPreset("Quadrat 30", 300, 300),
  new FormatPreset("Quadrat 40", 400, 400),
  new FormatPreset("Eigenes", 420, 594)
};

final float MAX_SIDE_MM = 594;   // A2 long side

FormatPreset formatByName(String name) {
  for (FormatPreset f : FORMATS) if (f.name.equalsIgnoreCase(name)) return f;
  return null;
}

class Composition {
  String formatName = "A2";
  float widthMm = 420, heightMm = 594;   // portrait base size
  boolean landscape = false;
  float bleedMm = 3;
  int dpi = 360;

  long seed = 48151623;

  int bgMode = 0;                         // 0 solid, 1 vertical gradient, 2 radial
  int bg1 = 0xFFFFFF, bg2 = 0xF1EEE8;
  float grainAmount = 0, grainSize = 0.25, grainTone = 0;

  float loopSeconds = 10;
  int videoPreset = 0, videoFps = 30, videoLoops = 1;

  Palette palette;
  ArrayList<WaveLayer> layers = new ArrayList<WaveLayer>();

  float pageW() { return landscape ? heightMm : widthMm; }
  float pageH() { return landscape ? widthMm : heightMm; }
  float fullW() { return pageW() + 2 * bleedMm; }
  float fullH() { return pageH() + 2 * bleedMm; }

  int pxW() { return Math.round(fullW() / 25.4f * dpi); }
  int pxH() { return Math.round(fullH() / 25.4f * dpi); }

  void applyFormat(String name) {
    FormatPreset f = formatByName(name);
    if (f == null) return;
    formatName = f.name;
    if (!f.name.equals("Eigenes")) { widthMm = f.w; heightMm = f.h; }
  }

  String nextLayerId() {
    int max = 0;
    for (WaveLayer l : layers) {
      try { max = Math.max(max, Integer.parseInt(l.id.substring(1))); } catch (Exception e) { }
    }
    return "L" + (max + 1);
  }

  WaveLayer addLayer(String type) {
    WaveLayer l = createLayer(type);
    l.id = nextLayerId();
    layers.add(l);
    return l;
  }

  Palette paletteFor(WaveLayer l) {
    return l.palette != null ? l.palette : palette;
  }

  Composition copy() { return compositionFromJSON(toJSON()); }

  JSONObject toJSON() {
    JSONObject o = new JSONObject();
    o.setString("schema", SCHEMA);
    o.setString("appVersion", APP_VERSION);
    o.setString("created", isoNow());
    o.setLong("seed", seed);

    JSONObject f = new JSONObject();
    f.setString("name", formatName);
    f.setFloat("widthMm", widthMm);
    f.setFloat("heightMm", heightMm);
    f.setString("orientation", landscape ? "landscape" : "portrait");
    f.setFloat("bleedMm", bleedMm);
    f.setInt("dpi", dpi);
    f.setInt("pixelWidth", pxW());
    f.setInt("pixelHeight", pxH());
    o.setJSONObject("format", f);

    JSONObject b = new JSONObject();
    b.setString("type", bgMode == 0 ? "solid" : bgMode == 1 ? "linear" : "radial");
    b.setString("color", hexOf(bg1));
    b.setString("color2", hexOf(bg2));
    JSONObject gr = new JSONObject();
    gr.setFloat("amount", grainAmount);
    gr.setFloat("sizeMm", grainSize);
    gr.setFloat("tone", grainTone);
    b.setJSONObject("grain", gr);
    o.setJSONObject("background", b);

    JSONObject an = new JSONObject();
    an.setFloat("loopSeconds", loopSeconds);
    an.setInt("videoPreset", videoPreset);
    an.setInt("fps", videoFps);
    an.setInt("loops", videoLoops);
    o.setJSONObject("animation", an);

    o.setJSONObject("palette", palette.toJSON());

    JSONArray ls = new JSONArray();
    for (WaveLayer l : layers) ls.append(l.toJSON());
    o.setJSONArray("layers", ls);
    return o;
  }
}

Composition compositionFromJSON(JSONObject o) {
  String schema = o.hasKey("schema") ? o.getString("schema") : "";
  if (!schema.startsWith("wavegen/")) throw new RuntimeException("Keine WaveGenerator-Datei (schema fehlt)");
  // Future schema versions get migrated here before reading.

  Composition c = new Composition();
  if (o.hasKey("seed")) c.seed = o.getLong("seed");

  if (o.hasKey("format")) {
    JSONObject f = o.getJSONObject("format");
    c.formatName = f.hasKey("name") ? f.getString("name") : "Eigenes";
    c.widthMm = f.hasKey("widthMm") ? f.getFloat("widthMm") : c.widthMm;
    c.heightMm = f.hasKey("heightMm") ? f.getFloat("heightMm") : c.heightMm;
    c.landscape = f.hasKey("orientation") && f.getString("orientation").equals("landscape");
    c.bleedMm = f.hasKey("bleedMm") ? f.getFloat("bleedMm") : 0;
    c.dpi = f.hasKey("dpi") ? f.getInt("dpi") : 300;
  }

  if (o.hasKey("background")) {
    JSONObject b = o.getJSONObject("background");
    String t = b.hasKey("type") ? b.getString("type") : "solid";
    c.bgMode = t.equals("linear") ? 1 : t.equals("radial") ? 2 : 0;
    Integer c1 = parseHex(b.hasKey("color") ? b.getString("color") : null);
    Integer c2 = parseHex(b.hasKey("color2") ? b.getString("color2") : null);
    if (c1 != null) c.bg1 = c1;
    if (c2 != null) c.bg2 = c2;
    if (b.hasKey("grain")) {
      JSONObject gr = b.getJSONObject("grain");
      c.grainAmount = gr.hasKey("amount") ? gr.getFloat("amount") : 0;
      c.grainSize = gr.hasKey("sizeMm") ? gr.getFloat("sizeMm") : 0.25;
      c.grainTone = gr.hasKey("tone") ? gr.getFloat("tone") : 0;
    }
  }

  if (o.hasKey("animation")) {
    JSONObject an = o.getJSONObject("animation");
    if (an.hasKey("loopSeconds")) c.loopSeconds = an.getFloat("loopSeconds");
    if (an.hasKey("videoPreset")) c.videoPreset = an.getInt("videoPreset");
    if (an.hasKey("fps")) c.videoFps = an.getInt("fps");
    if (an.hasKey("loops")) c.videoLoops = an.getInt("loops");
  }

  c.palette = o.hasKey("palette") ? paletteFromJSON(o.getJSONObject("palette")) : null;
  if (c.palette == null || c.palette.size() == 0) c.palette = fallbackPalette();

  if (o.hasKey("layers")) {
    JSONArray ls = o.getJSONArray("layers");
    for (int k = 0; k < ls.size(); k++) {
      JSONObject lo = ls.getJSONObject(k);
      WaveLayer l = createLayer(lo.hasKey("type") ? lo.getString("type") : "LineBundle");
      l.id = "L" + (k + 1);
      l.loadJSON(lo);
      c.layers.add(l);
    }
  }
  return c;
}

Palette fallbackPalette() {
  Palette p = new Palette("Spektrum weich");
  int[] cs = { 0x6A3FD9, 0xE6398F, 0xF5C342, 0x3DBE6A, 0x2E9BE0 };
  for (int x : cs) p.cols.add(x);
  return p;
}

String isoNow() {
  java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
  return f.format(new Date());
}

Composition defaultComposition(Palette pal) {
  Composition c = new Composition();
  c.palette = pal != null ? pal.copy() : fallbackPalette();
  c.addLayer("Ribbons");
  WaveLayer lines = c.addLayer("LineBundle");
  lines.set("count", 60);
  lines.set("spread", 90);
  lines.set("amplitude", 70);
  lines.set("cycles", 1.8);
  lines.set("rotation", 0);
  lines.opacity = 0.8;
  return c;
}
