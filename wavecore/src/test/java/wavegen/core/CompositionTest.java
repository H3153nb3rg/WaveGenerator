package wavegen.core;

import static org.junit.Assert.*;

import org.junit.Test;
import wavegen.core.sound.SoundHistory;
import wavegen.core.sound.SoundSnapshot;
import wavegen.core.sound.SoundSource;

public class CompositionTest {

  static Composition sample() {
    Composition c = Composition.createDefault(null);
    c.addLayer("Particles").set("rows", 20);
    c.layers.get(1).set("count", 30);
    return c;
  }

  static long render(Composition c, double anim, SoundSource s) {
    HashCanvas h = new HashCanvas();
    SceneRenderer.render(c, h, 0.5, anim, s);
    assertTrue(h.calls > 100);
    return h.h;
  }

  @Test
  public void jsonRoundTripIsStable() {
    Composition c = sample();
    String a = c.toStableJsonString();
    Composition back = Composition.fromJsonString(c.toJsonString(2));
    assertEquals(a, back.toStableJsonString());
    assertEquals(render(c, 0.3, null), render(back, 0.3, null));
  }

  @Test
  public void soundIsOffByDefault() {
    Composition c = sample();
    for (WaveLayer l : c.layers) assertEquals(0f, l.f("sndAmount"), 0);
    SoundHistory loud = new SoundHistory(60, 4);
    for (int k = 0; k < 100; k++) loud.push(new float[] { 1, 1, 1, 1 });
    // no layer listens, so the live sound changes nothing
    assertEquals(render(c, 0, null), render(c, 0, loud));
    assertFalse(c.usesSound());
  }

  @Test
  public void soundChangesTheImageAndSnapshotReproducesIt() {
    Composition c = sample();
    for (WaveLayer l : c.layers) l.set("sndAmount", 2);
    SoundHistory h = new SoundHistory(60, 8);
    for (int k = 0; k < 300; k++) {
      float x = (float) (0.5 + 0.5 * Math.sin(k * 0.21));
      h.push(new float[] { x, x * 0.9f, 1 - x, x * 0.3f });
    }
    long quiet = render(c, 0, null);
    assertNotEquals(quiet, render(c, 0, h));

    c.sound = h.snapshot(4.1);
    long withSnap = render(c, 0, null);
    Composition back = Composition.fromJsonString(c.toJsonString(0));
    assertNotNull(back.sound);
    assertEquals(withSnap, render(back, 0, null));
  }

  @Test
  public void soundGainsInheritDelayedAndDamped() {
    LineBundleLayer l = new LineBundleLayer();
    l.initDefaults();
    l.set("sndAmount", 1);
    l.set("sndFloor", 0);
    l.set("sndDamp", 0);
    l.set("sndDelay", 1);
    SoundHistory h = new SoundHistory(60, 4);
    // silence, a single loud frame half a second ago, silence since
    for (int k = 0; k < 90; k++) h.push(new float[4]);
    h.push(new float[] { 1, 1, 1, 1 });
    for (int k = 0; k < 30; k++) h.push(new float[4]);
    RenderCtx ctx = new RenderCtx();
    ctx.sound = h;
    double[] g = l.soundGains(ctx, 11);
    assertEquals(0, g[10], 1e-6);         // source line (drawn last = front): silent now
    assertEquals(1, g[5], 1e-6);          // middle line: 0.5 s behind, sees the pulse
    assertEquals(0, g[0], 1e-6);
    l.set("sndDamp", 0.5f);
    double[] d = l.soundGains(ctx, 11);
    assertTrue(d[5] < g[5] && d[5] > 0);  // same pulse, damped on the way
  }

  @Test
  public void randomizeLeavesSoundAlone() {
    WaveLayer l = Layers.create("Ribbons");
    l.set("sndAmount", 1.7f);
    l.randomize(new java.util.Random(1), 1);
    assertEquals(1.7f, l.f("sndAmount"), 1e-6);
  }

  @Test
  public void paletteTextAndAseRoundTrip() throws Exception {
    Palette p = PaletteIO.parsePaletteText("https://palette-vault.com/palette/b9dbca69958fe5c1a0f2e3d4", "pv");
    assertEquals(4, p.size());
    Palette back = PaletteIO.parseAse(PaletteIO.toAse(p), "x");
    assertEquals(p.cols, back.cols);
    Palette gpl = PaletteIO.parseGpl(PaletteIO.toGpl(p), "y");
    assertEquals(p.cols, gpl.cols);
  }

  @Test
  public void snapshotQuantisesExactly() {
    SoundHistory h = new SoundHistory(60, 2);
    h.push(new float[] { 0.12345f, 0.5f, 0.9999f, 0 });
    SoundSnapshot s = h.snapshot(1);
    SoundSnapshot back = SoundSnapshot.fromJson(new org.json.JSONObject(s.toJson().toString()));
    for (int b = 0; b < 4; b++) assertEquals(s.level(b, 0), back.level(b, 0), 0);
    assertEquals(0.123f, s.level(0, 0), 0);
  }
}
