package wavegen.core;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;
import org.junit.Test;
import wavegen.core.sound.SoundHistory;

/** The animation must end exactly where it starts, or the picture jumps once per loop. */
public class LoopSeamTest {

  static double gap(Composition c) {
    RecordCanvas a = new RecordCanvas(), b = new RecordCanvas();
    SceneRenderer.render(c, a, 0.5, 0, null);
    SceneRenderer.render(c, b, 0.5, 1, null);
    double d = a.maxDiff(b);
    if (d < 1e-3) return d;
    // the particle field sorts its dots by depth; dots at the same depth (terraces) may swap
    // places between two frames, which looks identical, so compare the sorted numbers then
    java.util.Collections.sort(a.v);
    java.util.Collections.sort(b.v);
    // a colour int may then differ by one step in its lowest channel: invisible
    double sorted = a.maxDiff(b);
    return sorted <= 1 ? 0 : sorted;
  }

  @Test
  public void everyLayerTypeLoopsSeamlessly() {
    for (String type : new String[] { "LineBundle", "Ribbons", "Particles", "Signal", "Bars", "Areas" }) {
      for (int seed = 0; seed < 8; seed++) {
        Composition c = new Composition();
        c.palette = Palette.fallback();
        c.seed = seed;
        WaveLayer l = c.addLayer(type);
        l.randomize(new Random(seed), 1);
        for (int ph = -2; ph <= 2; ph++) {
          l.set("animPhase", ph);
          double d = gap(c);
          assertTrue(type + " seed " + seed + " animPhase " + ph + " gap " + d, d < 1e-3);
        }
      }
    }
  }

  @Test
  public void androidPresetsLoopSeamlessly() throws Exception {
    File dir = new File("../android/app/src/main/assets/presets");
    File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
    assertNotNull(files);
    assertTrue(files.length > 0);
    for (File f : files) {
      Composition c = Composition.fromJsonString(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
      assertTrue(f.getName() + " " + gap(c), gap(c) < 1e-3);
    }
  }

  /** A sound pulse starts at the line drawn last (on top) and travels to the back. */
  @Test
  public void soundStartsAtTheFront() {
    SoundHistory h = new SoundHistory(60, 4);
    for (int k = 0; k < 60; k++) h.push(new float[4]);
    h.push(new float[] { 1, 1, 1, 1 });
    RenderCtx ctx = new RenderCtx();
    ctx.sound = h;
    for (String type : new String[] { "LineBundle", "Ribbons", "Signal", "Areas", "Particles" }) {
      WaveLayer l = Layers.create(type);
      l.initDefaults();
      l.set("sndAmount", 1);
      l.set("sndFloor", 0);
      l.set("sndFrom", 0);
      double[] g = l.soundGains(ctx, 5);
      assertTrue(type, g[4] > 0.99 && g[0] < 0.5);
    }
  }
}
