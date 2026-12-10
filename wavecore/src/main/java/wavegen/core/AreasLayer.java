package wavegen.core;

/**
 * Areas: stacked filled shapes. Mountains rising from a base line, mirrored
 * spindles, sharp spikes and alternating bubbles, each layer slightly
 * shifted in phase and frequency, translucent so the overlaps mix.
 */
public class AreasLayer extends WaveLayer {
  public static final ParamDef[] AREA_DEFS = ParamDef.join(new ParamDef[] {
    new ParamDef("Form", "count", "Schichten", 1, 24, 4, true, 2, 8),
    new ParamDef("Form", "mode", "Form: 0 Berge 1 gespiegelt 2 Spitzen 3 Blasen", 0, 3, 0, true),
    new ParamDef("Form", "centerY", "Grundlinie Y", 0, 1, 0.62f, false, 0.4f, 0.7f),
    new ParamDef("Form", "margin", "Rand links/rechts", 0, 0.45f, 0.08f, false, 0, 0.2f),
    new ParamDef("Form", "rotation", "Rotation Grad", -90, 90, 0, false, -10, 10),

    new ParamDef("Welle", "height", "Höhe mm", 0, 300, 80, false, 30, 150),
    new ParamDef("Welle", "heightStep", "Höhe vorn/hinten", -1, 1, -0.2f, false, -0.5f, 0.5f),
    new ParamDef("Welle", "cycles", "Wellen über Breite", 0.3f, 80, 2.2f, false, 1, 8),
    new ParamDef("Welle", "cycleSpread", "Frequenz-Streuung", 0, 1, 0.25f, false, 0, 0.5f),
    new ParamDef("Welle", "phaseSpread", "Phasenstreuung", 0, 1, 0.35f, false),
    new ParamDef("Welle", "h2amp", "Oberwelle Stärke", 0, 1, 0.35f, false, 0, 0.7f),
    new ParamDef("Welle", "h2freq", "Oberwelle Frequenz", 1, 6, 2.3f, false),
    new ParamDef("Welle", "noiseAmp", "Noise-Anteil", 0, 1, 0.15f, false, 0, 0.5f),
    new ParamDef("Welle", "noiseScale", "Noise Größe", 0.2f, 20, 3, false, 1, 8),
    new ParamDef("Welle", "sharpness", "Schärfe", 0.3f, 5, 1, false, 0.6f, 2.5f),
    new ParamDef("Welle", "ampRandom", "Zufallshöhen (Spitzen, Blasen)", 0, 1, 0.5f, false)
  }, Shapes.envDefs(1, 3, 0.6f, 0), new ParamDef[] {
    new ParamDef("Fläche", "fillAlpha", "Füllung Deckkraft", 0, 1, 0.55f, false, 0.2f, 0.85f),
    new ParamDef("Fläche", "alphaStep", "Deckkraft vorn/hinten", -1, 1, 0.3f, false, -0.5f, 0.6f),
    new ParamDef("Fläche", "edgeAlpha", "Kante Deckkraft", 0, 1, 0, false, 0, 0.8f),
    new ParamDef("Fläche", "edgeWidth", "Kante mm", 0.03f, 4, 0.4f, false, 0.1f, 1.2f)
  }, Shapes.glowDefs(0, 3, 0), new ParamDef[] {
    new ParamDef("Fuzzy", "fuzz", "Weiche Kanten", 0, 1, 0, false, 0, 0.6f),
    new ParamDef("Fuzzy", "edgeJitter", "Kanten-Zittern mm", 0, 5, 0, false, 0, 1),
    new ParamDef("Fuzzy", "jitterFreq", "Zittern Frequenz", 10, 400, 120, false, 40, 250),

    new ParamDef("Farbe", "colorMode", "Farbe: 0 je Schicht 1 X-Verlauf 2 vertikal", 0, 2, 0, true),
    new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25f, 4, 1, false, 0.5f, 2),
    new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

    new ParamDef("Animation", "animPhase", "Phasen-Zyklen je Loop", -4, 4, 1, true, -2, 2),
    new ParamDef("Animation", "animNoise", "Noise-Drift je Loop", 0, 2, 0.4f, false, 0, 1)
  }, WaveLayer.SOUND_DEFS);

  public String type() { return "Areas"; }
  public String label() { return "Flächen"; }
  public ParamDef[] defs() { return AREA_DEFS; }

  public void render(RenderCtx c) {
    WaveCanvas g = c.canvas;
    double W = c.W, H = c.H;
    Noise3 nz = new Noise3(c.seed ^ 0x3C6EF372FE94F82BL);

    int n = i("count"), mode = i("mode");
    double rot = Math.toRadians(f("rotation"));
    double margin = f("margin");
    double ext = 0.03f * W + Math.abs(Math.sin(rot)) * H * 0.6f;
    double xa = margin > 0 ? margin * W : -ext, xb = margin > 0 ? (1 - margin) * W : W + ext;
    double tw = W * (1 - 2 * margin);

    double cy = f("centerY") * H, height = f("height"), hStep = f("heightStep");
    double cycles = f("cycles"), cycSpread = f("cycleSpread"), phSpread = f("phaseSpread");
    double h2a = f("h2amp"), h2f = f("h2freq"), nAmp = f("noiseAmp"), nScale = f("noiseScale");
    double sharp = f("sharpness"), ampRnd = f("ampRandom");
    double fillA = f("fillAlpha"), aStep = f("alphaStep"), edgeA = f("edgeAlpha"), edgeW = f("edgeWidth");
    double glow = f("glow"), glowW = f("glowWidth"), light = f("coreLight");
    double fuzz = f("fuzz"), eJit = f("edgeJitter"), jitF = f("jitterFreq");
    int cMode = i("colorMode");
    double cCycles = f("colorCycles"), cShift = f("colorShift");

    double theta = c.anim * Math.PI * 2;
    double animPh = i("animPhase") * c.anim;
    double an = f("animNoise");
    double nOx = an * Math.cos(theta), nOy = an * Math.sin(theta);

    double maxCyc = cycles * (1 + cycSpread) * Math.max(1, h2f) * (xb - xa) / Math.max(1, tw);
    double[] xs = Shapes.samples(xa, xb, c.stepMm, maxCyc, mode >= 2 ? 10 : 6);
    int steps = xs.length;
    double[] top = new double[steps], bot = new double[steps], mid = new double[steps];
    java.util.Arrays.fill(mid, cy);

    double span = tw / cCycles;
    Gradient grad = new Gradient(c.pal, margin * W - cShift * span, span);
    double[] gain = soundGains(c, n);

    g.save();
    g.rotate(rot, W / 2, H / 2);

    for (int j = 0; j < n; j++) {
      double sj = n == 1 ? 0 : j / (double) (n - 1) * 2 - 1;     // -1 back .. 1 front
      double s01 = (sj + 1) / 2;
      double hj = height * Math.max(0.05, 1 + hStep * sj) * (gain != null ? gain[j] : 1);
      double cyc = cycles * (1 + cycSpread * (Shapes.hash01(c.seed, j, 11) * 2 - 1));
      double ph = phSpread * Shapes.hash01(c.seed, j, 12);
      double ph2 = Shapes.hash01(c.seed, j, 13);
      long ls = c.seed + j * 104729L;

      for (int k = 0; k < steps; k++) {
        double t = (xs[k] - margin * W) / tw;
        double p = t * cyc + ph;
        double up, dn;
        if (mode <= 1) {
          // whole cycles per loop for fundamental and overtone: seamless
          double w = 0.5 + 0.5 * (Math.sin(MathF.TWO_PI * (p + animPh))
            + h2a * Math.sin(MathF.TWO_PI * (p * h2f + ph2 + animPh))) / (1 + h2a);
          if (nAmp > 0) w += nAmp * nz.fbm(t * nScale + nOx, j * 1.7 + nOy, 4.1);
          w = Math.pow(Math.max(0, w), sharp);
          up = w;
          dn = mode == 1 ? w : 0;
        } else if (mode == 2) {
          long i0 = (long) Math.floor(p);
          double fr = p - i0;
          double tri = Math.pow(1 - Math.abs(2 * fr - 1), Math.max(0.3, sharp * 1.5));
          up = tri * (1 - ampRnd + ampRnd * Shapes.morph(ls, i0, theta, an));
          dn = tri * 0.7 * (1 - ampRnd + ampRnd * Shapes.morph(ls, i0, theta + 1.3, an * 0.8 + 0.01));
        } else {
          double sv = Math.sin(MathF.TWO_PI * p);
          long i0 = (long) Math.floor(p * 2);
          double r = 1 - ampRnd + ampRnd * Shapes.morph(ls, i0, theta, an);
          double b = Math.pow(Math.abs(sv), Math.max(0.3, 1 / sharp)) * r;
          up = sv > 0 ? b : 0;
          dn = sv < 0 ? b : 0;
        }
        if (mode >= 2 && nAmp > 0) {
          double m = 1 + nAmp * nz.fbm(t * nScale + nOx, j * 1.7 + nOy, 4.1);
          up *= m; dn *= m;
        }
        double env = Shapes.envelope(this, t, animPh, nz, nOx, nOy + j * 0.41);
        double jt = eJit > 0 ? eJit * nz.noise(xs[k] / W * jitF, j * 2.3, 4.4) : 0;
        double jb = eJit > 0 ? eJit * nz.noise(xs[k] / W * jitF, j * 2.3 + 50, 4.4) : 0;
        top[k] = cy - hj * env * up + jt;
        bot[k] = cy + hj * env * dn + (mode == 0 ? 0 : jb);
      }

      double a = MathF.clamp01(fillA * (1 + aStep * sj)) * c.opacity;
      int layerCol = c.pal.sampleMirror(cShift + s01 * cCycles);

      // fill, plus soft offset copies for fuzzy edges
      fill(g, xs, top, bot, mid, 0, a * (fuzz > 0 ? 1 - fuzz * 0.5 : 1), cMode, mode, grad, layerCol, c, cy, hj, cShift, cCycles);
      if (fuzz > 0) {
        double off = fuzz * 3;
        fill(g, xs, top, bot, mid, -off, a * fuzz * 0.35, cMode, mode, grad, layerCol, c, cy, hj, cShift, cCycles);
        fill(g, xs, top, bot, mid, off, a * fuzz * 0.35, cMode, mode, grad, layerCol, c, cy, hj, cShift, cCycles);
      }

      if ((edgeA > 0 || glow > 0) && edgeW > 0) {
        double ea = edgeA * c.opacity;
        setPaint(g, cMode, grad, layerCol, c, cy, -hj, cShift, cCycles);
        Shapes.glowStroke(g, xs, top, 0, steps - 1, edgeW, ea, glow, glowW, light, c.opacity, true);
        if (mode != 0) {
          setPaint(g, cMode, grad, layerCol, c, cy, hj, cShift, cCycles);
          Shapes.glowStroke(g, xs, bot, 0, steps - 1, edgeW, ea, glow, glowW, light, c.opacity, true);
        }
      }
    }
    g.restore();
  }

  private static void setPaint(WaveCanvas g, int cMode, Gradient grad, int layerCol, RenderCtx c,
                               double cy, double toTip, double cShift, double cCycles) {
    if (cMode == 1) g.setGradient(grad);
    else if (cMode == 2) g.setVerticalGradient(c.pal.sampleMirror(cShift), cy, c.pal.sampleMirror(cShift + cCycles), cy + toTip);
    else g.setColor(layerCol, 1);
  }

  // Vertical gradients run from the base line outwards, so mirrored shapes are filled in two halves.
  private static void fill(WaveCanvas g, double[] xs, double[] top, double[] bot, double[] mid, double dy, double a,
                           int cMode, int mode, Gradient grad, int layerCol, RenderCtx c, double cy, double hj,
                           double cShift, double cCycles) {
    g.setAlpha(a);
    if (cMode == 2 && mode != 0) {
      setPaint(g, cMode, grad, layerCol, c, cy, -hj, cShift, cCycles);
      g.fillBand(xs, top, mid, dy);
      setPaint(g, cMode, grad, layerCol, c, cy, hj, cShift, cCycles);
      g.fillBand(xs, mid, bot, dy);
    } else {
      setPaint(g, cMode, grad, layerCol, c, cy, -hj, cShift, cCycles);
      g.fillBand(xs, top, bot, dy);
    }
  }
}
