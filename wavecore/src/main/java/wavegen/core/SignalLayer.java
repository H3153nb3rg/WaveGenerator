package wavegen.core;

/**
 * Signal line: one or a few glowing lines like an oscilloscope or audio
 * display. Shapes: smooth sine, sharp zigzag (ECG-like, random peak
 * heights), dense spikes (audio waveform) and noise. An envelope (bell,
 * wave packets, noise) shapes the amplitude along x.
 */
public class SignalLayer extends WaveLayer {
  public static final ParamDef[] SIGNAL_DEFS = ParamDef.join(new ParamDef[] {
    new ParamDef("Form", "count", "Linien", 1, 40, 1, true, 1, 6),
    new ParamDef("Form", "centerY", "Position Y", 0, 1, 0.5f, false, 0.35f, 0.65f),
    new ParamDef("Form", "spread", "Linienabstand mm", 0, 200, 0, false, 0, 20),
    new ParamDef("Form", "rotation", "Rotation Grad", -90, 90, 0, false, -10, 10),
    new ParamDef("Form", "margin", "Rand links/rechts", 0, 0.45f, 0.06f, false, 0, 0.2f),

    new ParamDef("Welle", "shape", "Form: 0 Sinus 1 Zacken/EKG 2 Spikes 3 Rauschen", 0, 3, 1, true),
    new ParamDef("Welle", "amplitude", "Amplitude mm", 0, 250, 60, false, 20, 120),
    new ParamDef("Welle", "cycles", "Schwingungen über Breite", 0.5f, 200, 14, false, 3, 60),
    new ParamDef("Welle", "chirp", "Frequenz-Anstieg", -1, 1, 0, false, -0.5f, 0.5f),
    new ParamDef("Welle", "phase", "Phase", 0, 1, 0, false),
    new ParamDef("Welle", "phaseSpread", "Phasenversatz je Linie", 0, 2, 0.3f, false, 0, 1),
    new ParamDef("Welle", "cycleSpread", "Frequenz-Streuung je Linie", 0, 1, 0, false, 0, 0.3f),
    new ParamDef("Welle", "ampRandom", "Zufallshöhen", 0, 1, 0.7f, false),
    new ParamDef("Welle", "sharpness", "Schärfe", 0.3f, 4, 1, false, 0.5f, 2.5f),
    new ParamDef("Welle", "h2amp", "Oberwelle Stärke", 0, 1, 0.2f, false, 0, 0.5f),
    new ParamDef("Welle", "noiseAmp", "Drift mm", 0, 80, 0, false, 0, 10),
    new ParamDef("Welle", "noiseScale", "Drift Größe", 0.2f, 20, 3, false, 1, 8)
  }, Shapes.envDefs(1, 4, 1, 0.08f), new ParamDef[] {
    new ParamDef("Linie", "lineWidth", "Linie mm", 0.05f, 8, 0.8f, false, 0.2f, 2),
    new ParamDef("Linie", "alpha", "Deckkraft", 0, 1, 1, false, 0.6f, 1),
    new ParamDef("Linie", "widthSpread", "Breite je Linie (Streuung)", 0, 1, 0, false, 0, 0.6f)
  }, Shapes.glowDefs(0.6f, 3, 0.35f), new ParamDef[] {
    new ParamDef("Fuzzy", "jitter", "Zittern mm", 0, 5, 0, false, 0, 0.8f),
    new ParamDef("Fuzzy", "jitterFreq", "Zittern Frequenz", 10, 400, 150, false, 40, 250),

    new ParamDef("Farbe", "colorMode", "Farbe: 0 X-Verlauf 1 je Linie 2 Zufall", 0, 2, 0, true),
    new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25f, 4, 1, false, 0.5f, 2),
    new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

    new ParamDef("Animation", "animPhase", "Phasen-Zyklen je Loop", -4, 4, 1, true, -2, 2),
    new ParamDef("Animation", "animNoise", "Höhen-Bewegung je Loop", 0, 2, 0.5f, false, 0, 1)
  }, WaveLayer.SOUND_DEFS);

  public String type() { return "Signal"; }
  public String label() { return "Signallinie"; }
  public ParamDef[] defs() { return SIGNAL_DEFS; }

  public void render(RenderCtx c) {
    WaveCanvas g = c.canvas;
    double W = c.W, H = c.H;
    Noise3 nz = new Noise3(c.seed ^ 0x6A09E667F3BCC909L);

    int n = i("count");
    double rot = Math.toRadians(f("rotation"));
    double margin = f("margin");
    double ext = 0.03f * W + Math.abs(Math.sin(rot)) * H * 0.6f;
    double xa = margin > 0 ? margin * W : -ext, xb = margin > 0 ? (1 - margin) * W : W + ext;
    double tw = W * (1 - 2 * margin);           // width that t = 0..1 spans

    int shape = i("shape");
    double cy = f("centerY") * H, spread = f("spread"), amp = f("amplitude");
    double cycles = f("cycles"), chirp = f("chirp"), phase = f("phase");
    double phSpread = f("phaseSpread"), cycSpread = f("cycleSpread");
    double ampRnd = f("ampRandom"), sharp = f("sharpness"), h2a = f("h2amp");
    double nAmp = f("noiseAmp"), nScale = f("noiseScale");
    double lw = f("lineWidth"), alpha = f("alpha"), wSpread = f("widthSpread");
    double glow = f("glow"), glowW = f("glowWidth"), light = f("coreLight");
    double jit = f("jitter"), jitF = f("jitterFreq");
    int cMode = i("colorMode");
    double cCycles = f("colorCycles"), cShift = f("colorShift");

    double theta = c.anim * Math.PI * 2;
    double animPh = i("animPhase") * c.anim;
    double an = f("animNoise");
    double nOx = an * Math.cos(theta), nOy = an * Math.sin(theta);

    double maxCyc = cycles * (1 + cycSpread) * (1 + 2 * Math.abs(chirp)) * (xb - xa) / Math.max(1, tw);
    double[] xs = Shapes.samples(xa, xb, c.stepMm, maxCyc, shape == 1 ? 6 : 12);
    int steps = xs.length;
    double[] ys = new double[steps];

    double span = tw / cCycles;
    Gradient grad = new Gradient(c.pal, margin * W - cShift * span, span);
    double[] gain = soundGains(c, n);

    g.save();
    g.rotate(rot, W / 2, H / 2);

    for (int li = 0; li < n; li++) {
      double s = n == 1 ? 0 : li / (double) (n - 1) - 0.5;
      double ph = phase + s * phSpread;
      double cyc = cycles * (1 + 2 * s * cycSpread);
      double ampI = amp * (gain != null ? gain[li] : 1);
      long lineSeed = c.seed + li * 7919L;
      double ph2 = Shapes.hash01(c.seed, li, 9);

      for (int k = 0; k < steps; k++) {
        double t = (xs[k] - margin * W) / tw;
        double base = cyc * (t + chirp * t * t);
        double p = base + ph;
        double v;
        if (shape == 0) {
          // the phase moves by whole cycles per loop (fundamental and overtone), so the loop is seamless
          v = (Math.sin(MathF.TWO_PI * (p + animPh)) + h2a * Math.sin(MathF.TWO_PI * (p * 2.03 + ph2 + 2 * animPh))) / (1 + h2a);
          v = Math.signum(v) * Math.pow(Math.abs(v), sharp);
        } else if (shape == 1) {
          // zigzag through peaks at half periods, alternating up and down
          double q = p * 2;
          long i0 = (long) Math.floor(q);
          double fr = q - i0;
          double a0 = peak(lineSeed, i0, theta, an, ampRnd), a1 = peak(lineSeed, i0 + 1, theta, an, ampRnd);
          if (sharp != 1) fr = fr < 0.5 ? 0.5 * Math.pow(2 * fr, sharp) : 1 - 0.5 * Math.pow(2 - 2 * fr, sharp);
          v = a0 + (a1 - a0) * fr;
        } else if (shape == 2) {
          long i0 = (long) Math.floor(p);
          double fr = p - i0;
          double sm = fr * fr * (3 - 2 * fr);
          double r0 = 1 - ampRnd + ampRnd * Shapes.morph(lineSeed, i0, theta, an);
          double r1 = 1 - ampRnd + ampRnd * Shapes.morph(lineSeed, i0 + 1, theta, an);
          double b = Math.sin(MathF.TWO_PI * p);
          v = Math.signum(b) * Math.pow(Math.abs(b), sharp) * (r0 + (r1 - r0) * sm);
        } else {
          v = 1.6 * nz.fbm(t * cyc * 0.5 + ph * 3 + nOx, li * 3.7 + nOy, 2.2);
          v = Math.max(-1, Math.min(1, Math.signum(v) * Math.pow(Math.abs(v), sharp)));
        }
        double env = Shapes.envelope(this, t, animPh, nz, nOx, nOy + li * 0.37);
        double y = cy + s * spread + ampI * env * v;
        if (nAmp > 0) y += nAmp * nz.noise(t * nScale + nOx * 0.5, li * 1.1 + 40, 9.9 + nOy * 0.5);
        if (jit > 0) y += jit * nz.noise(xs[k] / W * jitF, li * 1.37 + 5, 3.3);
        ys[k] = y;
      }

      double w = lw * (1 + wSpread * (Shapes.hash01(c.seed, li, 4) * 2 - 1));
      setPaint(g, c, cMode, s, li, cShift, cCycles, grad);
      Shapes.glowStroke(g, xs, ys, 0, steps - 1, w, alpha * c.opacity, glow, glowW, light, c.opacity, true);
    }
    g.restore();
  }

  private void setPaint(WaveCanvas g, RenderCtx c, int cMode, double s, int li, double cShift, double cCycles, Gradient grad) {
    if (cMode == 1) g.setColor(c.pal.sampleMirror(cShift + (s + 0.5) * cCycles), 1);
    else if (cMode == 2) g.setColor(c.pal.get((int) (Shapes.hash01(c.seed, li, 5) * Math.max(1, c.pal.size()))), 1);
    else g.setGradient(grad);
  }

  // Peak i of the zigzag: alternating sign, random height.
  private static double peak(long seed, long i, double theta, double an, double ampRnd) {
    double r = 1 - ampRnd + ampRnd * Shapes.morph(seed, i, theta, an);
    return (i % 2 == 0 ? 1 : -1) * r;
  }
}
