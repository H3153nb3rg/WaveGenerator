package wavegen.core;

import java.util.Random;
import wavegen.core.sound.SoundSource;

/**
 * Draws a composition onto any {@link WaveCanvas}: background, layers,
 * paper grain. All in millimetres, so a preview and a 360 dpi print show
 * the same image at different pixel densities.
 */
public final class SceneRenderer {
  private SceneRenderer() { }

  /**
   * @param pxPerMm canvas pixels per millimetre
   * @param anim    animation phase 0..1 (one seamless loop)
   * @param sound   live sound, or null to use the composition's frozen snapshot (if any)
   */
  public static void render(Composition c, WaveCanvas g, double pxPerMm, double anim, SoundSource sound) {
    render(c, g, pxPerMm, anim, sound, 1.5);
  }

  /**
   * Like {@link #render(Composition, WaveCanvas, double, double, SoundSource)}, with the
   * sampling step along the waves in pixels: 1.5 for print quality, 3 to 5 for fast
   * live animation on a phone (fewer points per line, same shapes).
   */
  public static void render(Composition c, WaveCanvas g, double pxPerMm, double anim, SoundSource sound, double stepPx) {
    g.save();
    g.scale(pxPerMm);
    double W = c.fullW(), H = c.fullH();
    SoundSource snd = sound != null ? sound : c.sound;

    drawBackground(c, g, W, H);

    for (WaveLayer l : c.layers) {
      if (!l.visible || l.opacity <= 0) continue;
      RenderCtx ctx = new RenderCtx();
      ctx.canvas = g;
      ctx.W = W; ctx.H = H;
      ctx.pxPerMm = pxPerMm;
      ctx.stepMm = stepPx == 1.5 ? Math.max(0.12f, 1.5f / pxPerMm) : Math.max(0.12f, stepPx / pxPerMm);
      ctx.anim = anim;
      ctx.seed = l.layerSeed(c.seed);
      ctx.pal = c.paletteFor(l);
      ctx.opacity = l.opacity;
      ctx.sound = snd;
      g.save();
      try {
        l.render(ctx);
      } catch (RuntimeException e) {
        System.err.println("Layer " + l.id + " Fehler: " + e);
      }
      g.restore();
    }

    drawGrain(c, g, W, H);
    g.restore();
  }

  static void drawBackground(Composition c, WaveCanvas g, double W, double H) {
    if (c.bgMode == 1) {
      g.setVerticalGradient(c.bg1, 0, c.bg2, H);
    } else if (c.bgMode == 2) {
      float rad = (float) (Math.hypot(W, H) / 2);
      g.setRadialGradient(W / 2, H / 2, rad, c.bg1, c.bg2);
    } else {
      g.setColor(c.bg1, 1);
    }
    g.fillRect(-1, -1, W + 2, H + 2);
  }

  /** Paper grain: tiny dots, density per cm², deterministic from the seed. */
  static void drawGrain(Composition c, WaveCanvas g, double W, double H) {
    if (c.grainAmount <= 0) return;
    Random r = new Random(Seeds.mix(c.seed ^ 0xA5A5A5A5L));
    long count = Math.round(c.grainAmount * 60 * (W * H / 100.0f));
    int tone = Math.round(c.grainTone * 255);
    int rgb = (tone << 16) | (tone << 8) | tone;
    g.setAlpha(1);
    for (long k = 0; k < count; k++) {
      double x = r.nextDouble() * W, y = r.nextDouble() * H;
      double s = c.grainSize * (0.4f + r.nextDouble());
      double a = 0.04f + 0.22f * r.nextDouble();
      g.setColor(rgb, a);
      g.fillEllipse(x - s / 2, y - s / 2, s, s);
    }
  }
}
