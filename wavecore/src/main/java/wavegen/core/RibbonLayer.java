package wavegen.core;

import java.util.Random;

/**
 * Ribbons: several translucent filled bands that wave, twist and overlap,
 * with a colour gradient running along x. Edge lines and thin inner lines
 * give the silky, layered feel.
 */
public class RibbonLayer extends WaveLayer {
  public static final ParamDef[] RIBBON_DEFS = ParamDef.concat(new ParamDef[] {
    new ParamDef("Form", "count", "Bänder", 1, 40, 9, true, 3, 18),
    new ParamDef("Form", "centerY", "Position Y", 0, 1, 0.5f, false, 0.3f, 0.7f),
    new ParamDef("Form", "rotation", "Rotation Grad", -90, 90, 0, false, -25, 25),
    new ParamDef("Form", "thickness", "Banddicke mm", 2, 300, 70, false, 20, 140),
    new ParamDef("Form", "thickVar", "Dicke-Streuung", 0, 1, 0.4f, false),
    new ParamDef("Form", "yScatter", "Y-Streuung mm", 0, 200, 25, false, 0, 70),
    new ParamDef("Form", "twist", "Verdrehung", 0, 1, 0.65f, false),
    new ParamDef("Form", "twistFreq", "Verdrehung Frequenz", 0, 6, 1.4f, false, 0.4f, 3),
    new ParamDef("Form", "taper", "Rand-Abklingen", 0, 1, 0, false, 0, 0.6f),

    new ParamDef("Welle", "amplitude", "Amplitude mm", 0, 250, 70, false, 15, 140),
    new ParamDef("Welle", "cycles", "Wellen über Breite", 0.2f, 8, 1.8f, false, 0.6f, 3.5f),
    new ParamDef("Welle", "phase", "Phase", 0, 1, 0, false),
    new ParamDef("Welle", "phaseSpread", "Phasenstreuung", 0, 1, 0.18f, false, 0, 0.5f),
    new ParamDef("Welle", "ampSpread", "Amplitudenstreuung", 0, 1, 0.35f, false),
    new ParamDef("Welle", "h2amp", "Oberwelle Stärke", 0, 1, 0.25f, false, 0, 0.6f),
    new ParamDef("Welle", "h2freq", "Oberwelle Frequenz", 1, 6, 2.1f, false),
    new ParamDef("Welle", "noiseAmp", "Noise mm", 0, 100, 8, false, 0, 40),
    new ParamDef("Welle", "noiseScale", "Noise Größe", 0.1f, 10, 1.2f, false, 0.3f, 4),

    new ParamDef("Fläche", "fillAlpha", "Füllung Deckkraft", 0, 1, 0.16f, false, 0.05f, 0.35f),
    new ParamDef("Fläche", "edgeAlpha", "Kante Deckkraft", 0, 1, 0.35f, false, 0, 0.7f),
    new ParamDef("Fläche", "edgeWidth", "Kante mm", 0, 2, 0.25f, false, 0.05f, 0.8f),
    new ParamDef("Fläche", "innerLines", "Innenlinien", 0, 40, 6, true, 0, 16),
    new ParamDef("Fläche", "innerAlpha", "Innenlinien Deckkraft", 0, 1, 0.25f, false, 0.05f, 0.5f),
    new ParamDef("Fläche", "innerWidth", "Innenlinien mm", 0.03f, 1, 0.15f, false, 0.05f, 0.4f),

    new ParamDef("Fuzzy", "fuzz", "Weiche Kanten", 0, 1, 0.2f, false, 0, 0.7f),
    new ParamDef("Fuzzy", "edgeJitter", "Kanten-Zittern mm", 0, 5, 0.3f, false, 0, 1.5f),
    new ParamDef("Fuzzy", "jitterFreq", "Zittern Frequenz", 10, 400, 120, false, 40, 250),

    new ParamDef("Farbe", "colorMode", "Farbe: 0 X-Verlauf 1 je Band 2 versetzt", 0, 2, 0, true),
    new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25f, 4, 1, false, 0.5f, 2),
    new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

    new ParamDef("Animation", "animPhase", "Phasen-Zyklen je Loop", -4, 4, 1, true, -2, 2),
    new ParamDef("Animation", "animNoise", "Noise-Drift je Loop", 0, 2, 0.3f, false, 0, 1)
  }, WaveLayer.SOUND_DEFS);

  public String type() { return "Ribbons"; }
  public String label() { return "Bänder"; }
  public ParamDef[] defs() { return RIBBON_DEFS; }

  public void render(RenderCtx c) {
    WaveCanvas g = c.canvas;
    double W = c.W, H = c.H;
    Random rnd = new Random(c.seed);
    Noise3 nz = new Noise3(c.seed ^ 0x2545F4914F6CDD1DL);

    int n = i("count");
    double rot = Math.toRadians(f("rotation"));
    double ext = 0.03f * W + Math.abs(Math.sin(rot)) * H * 0.6f;
    double x0 = -ext, x1 = W + ext;
    int steps = (int) Math.ceil((x1 - x0) / c.stepMm) + 1;
    double dx = (x1 - x0) / (steps - 1);

    double cy = f("centerY") * H, thick = f("thickness"), thickVar = f("thickVar"), yScatter = f("yScatter");
    double twist = f("twist"), twistF = f("twistFreq"), taper = f("taper");
    double amp = f("amplitude"), cycles = f("cycles"), phase = f("phase");
    double phSpread = f("phaseSpread"), ampSpread = f("ampSpread"), h2a = f("h2amp"), h2f = f("h2freq");
    double nAmp = f("noiseAmp"), nScale = f("noiseScale");
    double fillA = f("fillAlpha"), edgeA = f("edgeAlpha"), edgeW = f("edgeWidth");
    int inner = i("innerLines");
    double innerA = f("innerAlpha"), innerW = f("innerWidth");
    double fuzz = f("fuzz"), eJit = f("edgeJitter"), jitF = f("jitterFreq");
    int cMode = i("colorMode");
    double cCycles = f("colorCycles"), cShift = f("colorShift");

    double theta = c.anim * Math.PI * 2;
    double animPh = i("animPhase") * c.anim;
    double an = f("animNoise");
    double nOx = an * Math.cos(theta), nOy = an * Math.sin(theta);

    double span = W / cCycles;
    Gradient grad = new Gradient(c.pal, -cShift * span, span);

    g.save();
    g.rotate(rot, W / 2, H / 2);

    double[] xs = new double[steps], top = new double[steps], bot = new double[steps], tmp = new double[steps];
    for (int k = 0; k < steps; k++) xs[k] = x0 + k * dx;

    double[] gain = soundGains(c, n);

    for (int j = 0; j < n; j++) {
      // fixed number of random draws per ribbon
      double phOff = (rnd.nextDouble() - 0.5f) * phSpread;
      double ampF = 1 + (rnd.nextDouble() - 0.5f) * 2 * ampSpread;
      double yOff = (rnd.nextDouble() - 0.5f) * 2 * yScatter;
      double thF = Math.max(0.05f, 1 + (rnd.nextDouble() - 0.5f) * 2 * thickVar);
      double twPh = rnd.nextDouble();
      double colT = rnd.nextDouble();
      double s = n == 1 ? 0.5f : j / (double) (n - 1);
      if (gain != null) ampF *= gain[j];

      for (int k = 0; k < steps; k++) {
        double uc = xs[k] / W;
        double env = 1 - taper * (1 - Math.sin(Math.PI * Math.max(0, Math.min(1, uc))));
        double phS = phase + phOff;
        double ph = phS + animPh;
        // the overtone and the twist move by whole cycles per loop, so the loop is seamless
        double centre = cy + yOff + amp * ampF * env * (Math.sin(MathF.TWO_PI * (uc * cycles + ph))
          + h2a * Math.sin(MathF.TWO_PI * (uc * cycles * h2f + phS * 1.7f + 2 * animPh + phOff * 2)));
        centre += nAmp * nz.fbm(uc * nScale + nOx, j * 0.91f + nOy, 1.3f);
        double tw = Math.abs(Math.cos(Math.PI * (uc * twistF + twPh + animPh)));
        double th = thick * thF * env * (1 - twist + twist * tw);
        double jt = eJit > 0 ? eJit * nz.noise(uc * jitF, j * 2.3f, 4.4f) : 0;
        double jb = eJit > 0 ? eJit * nz.noise(uc * jitF, j * 2.3f + 50, 4.4f) : 0;
        top[k] = centre - th / 2 + jt;
        bot[k] = centre + th / 2 + jb;
      }

      if (cMode == 1) g.setColor(c.pal.sampleMirror(cShift + s * cCycles), 1);
      else if (cMode == 2) g.setGradient(new Gradient(c.pal, -cShift * span + colT * span * 0.6f, span));
      else g.setGradient(grad);

      // fill (plus soft offset copies for fuzzy edges)
      g.setAlpha(fillA * c.opacity * (fuzz > 0 ? 1 - fuzz * 0.5f : 1));
      g.fillBand(xs, top, bot, 0);
      if (fuzz > 0) {
        double off = fuzz * 3;
        g.setAlpha(fillA * c.opacity * fuzz * 0.35f);
        g.fillBand(xs, top, bot, -off);
        g.fillBand(xs, top, bot, off);
      }

      if (edgeA > 0 && edgeW > 0) {
        g.setAlpha(edgeA * c.opacity);
        g.setStroke(edgeW, true);
        g.strokePolyline(xs, top, 0, steps - 1);
        g.strokePolyline(xs, bot, 0, steps - 1);
      }

      if (inner > 0 && innerA > 0) {
        g.setAlpha(innerA * c.opacity);
        g.setStroke(innerW, true);
        for (int q = 1; q <= inner; q++) {
          double t = q / (double) (inner + 1);
          for (int k = 0; k < steps; k++) tmp[k] = top[k] + (bot[k] - top[k]) * t;
          g.strokePolyline(xs, tmp, 0, steps - 1);
        }
      }
    }
    g.restore();
  }
}
