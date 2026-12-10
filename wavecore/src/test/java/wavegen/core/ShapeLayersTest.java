package wavegen.core;

import static org.junit.Assert.*;

import org.junit.Test;
import wavegen.core.sound.SoundHistory;

public class ShapeLayersTest {

  static final String[] TYPES = { "Signal", "Bars", "Areas" };

  static Composition with(String type, String key, float v) {
    Composition c = new Composition();
    c.palette = Palette.fallback();
    WaveLayer l = c.addLayer(type);
    if (key != null) l.set(key, v);
    return c;
  }

  static long render(Composition c, double anim, SoundHistory s) {
    HashCanvas h = new HashCanvas();
    SceneRenderer.render(c, h, 0.5, anim, s);
    assertTrue(h.calls > 20);
    return h.h;
  }

  /** Max. difference (mm) of all drawn numbers between the start and the end of the loop; float 2 pi leaves ~1e-5. */
  static double loopGap(Composition c) {
    RecordCanvas a = new RecordCanvas(), b = new RecordCanvas();
    SceneRenderer.render(c, a, 0.5, 0, null);
    SceneRenderer.render(c, b, 0.5, 1, null);
    return a.maxDiff(b);
  }

  /** Every shape variant: renders, survives JSON, and loops seamlessly. */
  @Test
  public void allVariantsRoundTripAndLoop() {
    Object[][] variants = {
      { "Signal", "shape", 4 }, { "Bars", "mode", 3 }, { "Areas", "mode", 4 }
    };
    for (Object[] v : variants) {
      for (int m = 0; m < (Integer) v[2]; m++) {
        for (int env = 0; env < 4; env++) {
          Composition c = with((String) v[0], (String) v[1], m);
          WaveLayer l = c.layers.get(0);
          l.set("envMode", env);
          l.set("glow", 0.5f);
          String what = v[0] + " " + v[1] + "=" + m + " env=" + env;
          Composition back = Composition.fromJsonString(c.toJsonString(2));
          assertEquals(what, c.toStableJsonString(), back.toStableJsonString());
          assertEquals(what, render(c, 0.3, null), render(back, 0.3, null));
          assertTrue(what + " loop " + loopGap(c), loopGap(c) < 1e-3);
          assertNotEquals(what + " moves", render(c, 0, null), render(c, 0.25, null));
        }
      }
    }
  }

  @Test
  public void barOptionsLoopToo() {
    Composition c = with("Bars", "segHeight", 1.5f);
    WaveLayer l = c.layers.get(0);
    l.set("peakCap", 1);
    l.set("centerLine", 1);
    l.set("colorMode", 1);
    l.set("quantize", 8);
    l.set("round", 1);
    assertTrue(loopGap(c) < 1e-3);
  }

  @Test
  public void soundDrivesNewLayers() {
    SoundHistory h = new SoundHistory(60, 8);
    for (int k = 0; k < 300; k++) {
      float x = (float) (0.5 + 0.5 * Math.sin(k * 0.21));
      h.push(new float[] { x, x, 1 - x, x });
    }
    for (String t : TYPES) {
      Composition c = with(t, "count", 6);
      long quiet = render(c, 0, null);
      assertEquals(t + " ignores sound when off", quiet, render(c, 0, h));
      c.layers.get(0).set("sndAmount", 2);
      assertNotEquals(t + " reacts", render(c, 0, null), render(c, 0, h));
    }
  }

  @Test
  public void randomizeStaysInRange() {
    java.util.Random r = new java.util.Random(5);
    for (String t : TYPES) {
      WaveLayer l = Layers.create(t);
      for (int k = 0; k < 20; k++) {
        l.randomize(r, 1);
        for (ParamDef d : l.defs()) {
          float v = l.f(d.key);
          assertTrue(t + " " + d.key, v >= d.min && v <= d.max);
        }
        Composition c = new Composition();
        c.palette = Palette.fallback();
        l.id = "L1";
        c.layers.add(l);
        render(c, 0.1, null);
      }
    }
  }

  @Test
  public void paramKeysAreUnique() {
    for (String t : Layers.TYPES) {
      java.util.HashSet<String> seen = new java.util.HashSet<String>();
      for (ParamDef d : Layers.create(t).defs()) assertTrue(t + " " + d.key, seen.add(d.key));
    }
  }

  @Test
  public void morphIsSeamlessAndInRange() {
    for (int i = 0; i < 200; i++) {
      double a = Shapes.morph(42, i, 0, 0.8), b = Shapes.morph(42, i, Math.PI * 2, 0.8);
      assertEquals(a, b, 1e-9);
      assertTrue(a >= 0 && a <= 1);
    }
  }
}
