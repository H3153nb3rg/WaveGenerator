package wavegen.core;

import java.util.Random;

/**
 * Line bundle: many thin lines, each a slightly shifted variant of one base
 * wave. The "Fuzzy" group adds the hand-made irregularities (jitter, gaps,
 * varying stroke, sketch passes) that make prints lively.
 */
public class LineBundleLayer extends WaveLayer {
  public static final ParamDef[] LINE_DEFS = ParamDef.concat(new ParamDef[] {
    new ParamDef("Form", "count", "Linien", 1, 400, 90, true, 20, 220),
    new ParamDef("Form", "centerY", "Position Y", 0, 1, 0.5f, false, 0.3f, 0.7f),
    new ParamDef("Form", "spread", "Bündelbreite mm", 0, 400, 120, false, 20, 260),
    new ParamDef("Form", "rotation", "Rotation Grad", -90, 90, -6, false, -25, 25),
    new ParamDef("Form", "twist", "Einschnürung", 0, 1, 0.5f, false),
    new ParamDef("Form", "twistFreq", "Einschnürung Frequenz", 0, 6, 1.1f, false, 0.3f, 3),
    new ParamDef("Form", "taper", "Rand-Abklingen", 0, 1, 0, false, 0, 0.6f),

    new ParamDef("Welle", "amplitude", "Amplitude mm", 0, 250, 60, false, 10, 140),
    new ParamDef("Welle", "cycles", "Wellen über Breite", 0.2f, 8, 1.6f, false, 0.5f, 3.5f),
    new ParamDef("Welle", "phase", "Phase", 0, 1, 0, false),
    new ParamDef("Welle", "phaseSpread", "Phasenversatz je Linie", 0, 2, 0.35f, false, 0, 1),
    new ParamDef("Welle", "ampSpread", "Amplituden-Fächer", -2, 2, 0.6f, false, -1.2f, 1.2f),
    new ParamDef("Welle", "h2amp", "Oberwelle 2 Stärke", 0, 1, 0.3f, false, 0, 0.6f),
    new ParamDef("Welle", "h2freq", "Oberwelle 2 Frequenz", 1, 6, 2.3f, false),
    new ParamDef("Welle", "h3amp", "Oberwelle 3 Stärke", 0, 1, 0.12f, false, 0, 0.4f),
    new ParamDef("Welle", "h3freq", "Oberwelle 3 Frequenz", 1, 12, 4.7f, false),
    new ParamDef("Welle", "noiseAmp", "Noise mm", 0, 150, 18, false, 0, 60),
    new ParamDef("Welle", "noiseScale", "Noise Größe", 0.1f, 10, 1.5f, false, 0.3f, 4),
    new ParamDef("Welle", "noiseLine", "Noise je Linie", 0, 5, 0.8f, false, 0, 2),
    new ParamDef("Welle", "warp", "Verzerrung", 0, 1, 0.15f, false, 0, 0.5f),

    new ParamDef("Dämpfung", "damping", "Dämpfung entlang x", 0, 12, 0, false, 0, 6),
    new ParamDef("Dämpfung", "dampDir", "Richtung 0 links 1 rechts 2 Mitte", 0, 2, 0, true),
    new ParamDef("Dämpfung", "dampStart", "Dämpfung Startpunkt", 0, 0.9f, 0, false, 0, 0.5f),
    new ParamDef("Dämpfung", "dampNoise", "Noise mitdämpfen", 0, 1, 1, false),
    new ParamDef("Dämpfung", "delay", "Verzögerung je Linie", 0, 1, 0, false, 0, 0.5f),
    new ParamDef("Dämpfung", "lineDamp", "Scharen-Dämpfung (+ hinten stark, - vorn stark)", -1, 1, 0, false, -0.6f, 0.6f),

    new ParamDef("Fuzzy", "jitter", "Zittern mm", 0, 5, 0.3f, false, 0, 1.2f),
    new ParamDef("Fuzzy", "jitterFreq", "Zittern Frequenz", 10, 400, 120, false, 40, 250),
    new ParamDef("Fuzzy", "dropout", "Lücken", 0, 1, 0.08f, false, 0, 0.35f),
    new ParamDef("Fuzzy", "dropScale", "Lücken Größe", 0.5f, 30, 6, false, 2, 15),
    new ParamDef("Fuzzy", "strokeMin", "Strich min mm", 0.03f, 3, 0.15f, false, 0.05f, 0.4f),
    new ParamDef("Fuzzy", "strokeMax", "Strich max mm", 0.03f, 5, 0.6f, false, 0.2f, 1.5f),
    new ParamDef("Fuzzy", "strokeNoise", "Strichvariation", 0, 1, 0.6f, false),
    new ParamDef("Fuzzy", "alphaMin", "Deckkraft min", 0, 1, 0.25f, false, 0.05f, 0.5f),
    new ParamDef("Fuzzy", "alphaMax", "Deckkraft max", 0, 1, 0.9f, false, 0.5f, 1),
    new ParamDef("Fuzzy", "passes", "Skizzen-Durchgänge", 1, 4, 1, true, 1, 3),
    new ParamDef("Fuzzy", "passOffset", "Durchgang-Versatz mm", 0, 3, 0.4f, false, 0, 1.2f),

    new ParamDef("Farbe", "colorMode", "Farbe 0 X 1 Linie 2 Zufall 3 diagonal", 0, 3, 0, true),
    new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25f, 4, 1, false, 0.5f, 2),
    new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

    new ParamDef("Animation", "animPhase", "Phasen-Zyklen je Loop", -4, 4, 1, true, -2, 2),
    new ParamDef("Animation", "animNoise", "Noise-Drift je Loop", 0, 2, 0.4f, false, 0, 1)
  }, WaveLayer.SOUND_DEFS);

  public String type() { return "LineBundle"; }
  public String label() { return "Linienbündel"; }
  public ParamDef[] defs() { return LINE_DEFS; }

  public void render(RenderCtx c) {
    WaveCanvas g = c.canvas;
    double W = c.W, H = c.H;
    Random rnd = new Random(c.seed);
    Noise3 nz = new Noise3(c.seed ^ 0x5DEECE66DL);

    int n = i("count");
    double rot = Math.toRadians(f("rotation"));
    double ext = 0.03f * W + Math.abs(Math.sin(rot)) * H * 0.6f;
    double x0 = -ext, x1 = W + ext;
    int steps = (int) Math.ceil((x1 - x0) / c.stepMm) + 1;
    double dx = (x1 - x0) / (steps - 1);

    double cy = f("centerY") * H, spread = f("spread"), amp = f("amplitude");
    double cycles = f("cycles"), phase = f("phase"), phSpread = f("phaseSpread"), ampSpread = f("ampSpread");
    double h2a = f("h2amp"), h2f = f("h2freq"), h3a = f("h3amp"), h3f = f("h3freq");
    double twist = f("twist"), twistF = f("twistFreq"), taper = f("taper");
    double nAmp = f("noiseAmp"), nScale = f("noiseScale"), nLine = f("noiseLine"), warp = f("warp");
    double jit = f("jitter"), jitF = f("jitterFreq");
    double drop = f("dropout"), dropS = f("dropScale");
    double sMin = f("strokeMin"), sMax = Math.max(f("strokeMax"), f("strokeMin")), sNoise = f("strokeNoise");
    double aMin = f("alphaMin"), aMax = Math.max(f("alphaMax"), f("alphaMin"));
    int passes = i("passes");
    double passOff = f("passOffset");
    int cMode = i("colorMode");
    double cCycles = f("colorCycles"), cShift = f("colorShift");
    double damp = f("damping"), dampStart = f("dampStart"), dampNoise = f("dampNoise");
    int dampDir = i("dampDir");
    double delay = f("delay"), lineDamp = f("lineDamp");

    // Animation: phase advances whole cycles per loop, noise is sampled on a
    // circle, so the end of the loop matches its start exactly.
    double theta = c.anim * Math.PI * 2;
    double animPh = i("animPhase") * c.anim;
    double an = f("animNoise");
    double nOx = an * Math.cos(theta), nOy = an * Math.sin(theta);

    // fixed random draws (independent of resolution)
    double ph2 = rnd.nextDouble(), ph3 = rnd.nextDouble(), twPh = rnd.nextDouble();
    int[] pick = new int[n];
    for (int k = 0; k < n; k++) pick[k] = rnd.nextInt(Math.max(1, c.pal.size()));

    double span = W / cCycles;
    Gradient grad = new Gradient(c.pal, -cShift * span, span);

    g.save();
    g.rotate(rot, W / 2, H / 2);

    // sound: amplitude of the source line, inherited delayed and damped
    double[] gain = soundGains(c, n);

    double[] xs = new double[steps];
    double[] ys = new double[steps];
    for (int k = 0; k < steps; k++) xs[k] = x0 + k * dx;

    int chunk = Math.max(2, (int) Math.round(4.0f / dx));   // ~4 mm pieces
    boolean chunked = drop > 0.001f || sNoise > 0.001f;

    for (int pass = 0; pass < passes; pass++) {
      for (int li = 0; li < n; li++) {
        double s = n == 1 ? 0 : li / (double) (n - 1) - 0.5f;
        double phS = phase + s * phSpread;           // still part of the phase
        double ph = phS + animPh;
        double ampI = amp * (1 + s * ampSpread);
        if (gain != null) ampI *= gain[li];
        double passDy = pass == 0 ? 0 : passOff * nz.noise(li * 0.71f, pass * 5.3f, 2.2f) * 2;
        double lineNoiseY = s * nLine;
        // damping across the set: each line weaker than the one before
        double lineF = lineDamp == 0 ? 1 : Math.exp(-Math.abs(lineDamp) * 5 * (lineDamp > 0 ? s + 0.5f : 0.5f - s));
        double lineShift = (s + 0.5f) * delay;   // delay as a share of the canvas width

        for (int k = 0; k < steps; k++) {
          double uc = xs[k] / W;                        // 0..1 on canvas
          // delayed copy: the whole signal (wave, noise, damping) shifted per line
          double ud = uc - lineShift;
          double uw = ud + warp * 0.25f * nz.noise(uc * 2 + nOx, lineNoiseY * 0.5f + 31.7f, nOy);
          double env = 1 - taper * (1 - Math.sin(Math.PI * Math.max(0, Math.min(1, uc))));
          double base = Math.sin(MathF.TWO_PI * (uw * cycles + ph))
            + h2a * Math.sin(MathF.TWO_PI * (uw * cycles * h2f + phS * 1.3f + animPh + ph2))
            + h3a * Math.sin(MathF.TWO_PI * (uw * cycles * h3f + phS * 0.7f + animPh + ph3));
          // overtones and pinch move by whole cycles too, otherwise the loop jumps at its end
          double pinch = 1 + twist * (Math.sin(MathF.TWO_PI * (uw * twistF + twPh + animPh)) - 1) * 0.5f;
          double dEnv = damp > 0 ? dampEnvelope(ud, damp, dampDir, dampStart) : 1;
          double y = cy + s * spread * pinch + ampI * lineF * env * dEnv * base;
          double nF = dampNoise == 0 || (dEnv == 1 && lineF == 1) ? 1 : 1 - dampNoise + dampNoise * dEnv * lineF;
          y += nAmp * nz.fbm(uw * nScale + nOx, lineNoiseY + nOy, 7.7f) * nF;
          if (jit > 0) y += jit * nz.noise(uc * jitF, li * 1.37f + pass * 17.3f, 3.3f);
          ys[k] = y + passDy;
        }

        double wl = sMin + (sMax - sMin) * (0.5f + 0.5f * nz.noise(li * 0.37f, 11.3f, pass * 3.1f));
        double al = (aMin + (aMax - aMin) * (0.5f + 0.5f * nz.noise(li * 0.53f, 23.9f, pass * 1.7f))) * c.opacity;
        if (passes > 1 && pass > 0) al *= 0.7f;

        if (cMode == 1) g.setColor(c.pal.sampleMirror(cShift + (s + 0.5f) * cCycles), 1);
        else if (cMode == 2) g.setColor(c.pal.get(pick[li]), 1);
        else if (cMode == 3) g.setGradient(new Gradient(c.pal, -cShift * span + (s + 0.5f) * span, span));
        else g.setGradient(grad);
        g.setAlpha(al);

        if (!chunked) {
          g.setStroke(wl, true);
          g.strokePolyline(xs, ys, 0, steps - 1);
          continue;
        }
        for (int a = 0; a < steps - 1; a += chunk) {
          int b = Math.min(steps - 1, a + chunk);
          double um = (xs[(a + b) / 2]) / W;
          if (drop > 0.001f) {
            double v = 0.5f + 0.5f * nz.noise(um * dropS, li * 0.23f * dropS * 0.1f + 40.1f + pass * 9.1f, 5.5f) * 1.4f;
            if (v < drop) continue;
          }
          double w = wl * (1 + sNoise * nz.noise(um * 8, s * 4 + 70, pass + 0.5f) * 1.6f);
          if (w < 0.02f) continue;
          g.setStroke(w, false);
          g.strokePolyline(xs, ys, a, b);
        }
      }
    }
    g.restore();
  }

  // Exponential decay e^(-d t), t = distance from the start of the damping,
  // measured from the left, the right or outwards from the centre.
  static double dampEnvelope(double u, double d, int dir, double start) {
    double dist;
    if (dir == 1) dist = 1 - u;
    else if (dir == 2) dist = Math.abs(u - 0.5f) * 2;
    else dist = u;
    double t = (dist - start) / Math.max(1e-6f, 1 - start);
    if (t <= 0) return 1;
    return Math.exp(-d * t);
  }
}
