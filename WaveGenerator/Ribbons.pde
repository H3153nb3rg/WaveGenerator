// Ribbons: several translucent filled bands that wave, twist and overlap,
// with a colour gradient running along x (the look of the reference image).
// Edge lines and thin inner lines give the silky, layered feel.

ParamDef[] RIBBON_DEFS = {
  new ParamDef("Form", "count", "Bänder", 1, 40, 9, true, 3, 18),
  new ParamDef("Form", "centerY", "Position Y", 0, 1, 0.5, false, 0.3, 0.7),
  new ParamDef("Form", "rotation", "Rotation Grad", -90, 90, 0, false, -25, 25),
  new ParamDef("Form", "thickness", "Banddicke mm", 2, 300, 70, false, 20, 140),
  new ParamDef("Form", "thickVar", "Dicke-Streuung", 0, 1, 0.4, false),
  new ParamDef("Form", "yScatter", "Y-Streuung mm", 0, 200, 25, false, 0, 70),
  new ParamDef("Form", "twist", "Verdrehung", 0, 1, 0.65, false),
  new ParamDef("Form", "twistFreq", "Verdrehung Frequenz", 0, 6, 1.4, false, 0.4, 3),
  new ParamDef("Form", "taper", "Rand-Abklingen", 0, 1, 0, false, 0, 0.6),

  new ParamDef("Welle", "amplitude", "Amplitude mm", 0, 250, 70, false, 15, 140),
  new ParamDef("Welle", "cycles", "Wellen über Breite", 0.2, 8, 1.8, false, 0.6, 3.5),
  new ParamDef("Welle", "phase", "Phase", 0, 1, 0, false),
  new ParamDef("Welle", "phaseSpread", "Phasenstreuung", 0, 1, 0.18, false, 0, 0.5),
  new ParamDef("Welle", "ampSpread", "Amplitudenstreuung", 0, 1, 0.35, false),
  new ParamDef("Welle", "h2amp", "Oberwelle Stärke", 0, 1, 0.25, false, 0, 0.6),
  new ParamDef("Welle", "h2freq", "Oberwelle Frequenz", 1, 6, 2.1, false),
  new ParamDef("Welle", "noiseAmp", "Noise mm", 0, 100, 8, false, 0, 40),
  new ParamDef("Welle", "noiseScale", "Noise Größe", 0.1, 10, 1.2, false, 0.3, 4),

  new ParamDef("Fläche", "fillAlpha", "Füllung Deckkraft", 0, 1, 0.16, false, 0.05, 0.35),
  new ParamDef("Fläche", "edgeAlpha", "Kante Deckkraft", 0, 1, 0.35, false, 0, 0.7),
  new ParamDef("Fläche", "edgeWidth", "Kante mm", 0, 2, 0.25, false, 0.05, 0.8),
  new ParamDef("Fläche", "innerLines", "Innenlinien", 0, 40, 6, true, 0, 16),
  new ParamDef("Fläche", "innerAlpha", "Innenlinien Deckkraft", 0, 1, 0.25, false, 0.05, 0.5),
  new ParamDef("Fläche", "innerWidth", "Innenlinien mm", 0.03, 1, 0.15, false, 0.05, 0.4),

  new ParamDef("Fuzzy", "fuzz", "Weiche Kanten", 0, 1, 0.2, false, 0, 0.7),
  new ParamDef("Fuzzy", "edgeJitter", "Kanten-Zittern mm", 0, 5, 0.3, false, 0, 1.5),
  new ParamDef("Fuzzy", "jitterFreq", "Zittern Frequenz", 10, 400, 120, false, 40, 250),

  new ParamDef("Farbe", "colorMode", "Farbe: 0 X-Verlauf 1 je Band 2 versetzt", 0, 2, 0, true),
  new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25, 4, 1, false, 0.5, 2),
  new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

  new ParamDef("Animation", "animPhase", "Phasen-Zyklen je Loop", -4, 4, 1, true, -2, 2),
  new ParamDef("Animation", "animNoise", "Noise-Drift je Loop", 0, 2, 0.3, false, 0, 1)
};

class RibbonLayer extends WaveLayer {
  String type() { return "Ribbons"; }
  String label() { return "Bänder"; }
  ParamDef[] defs() { return RIBBON_DEFS; }

  void render(RenderCtx c) {
    Graphics2D g2 = c.g2;
    double W = c.W, H = c.H;
    Random rnd = new Random(c.seed);
    Noise3 nz = new Noise3(c.seed ^ 0x2545F4914F6CDD1DL);

    int n = i("count");
    double rot = Math.toRadians(f("rotation"));
    double ext = 0.03 * W + Math.abs(Math.sin(rot)) * H * 0.6;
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
    Paint grad = xGradient(c.pal, -cShift * span, span, 0);

    AffineTransform saved = g2.getTransform();
    g2.rotate(rot, W / 2, H / 2);

    double[] xs = new double[steps], top = new double[steps], bot = new double[steps], tmp = new double[steps];
    for (int k = 0; k < steps; k++) xs[k] = x0 + k * dx;

    for (int j = 0; j < n; j++) {
      // fixed number of random draws per ribbon
      double phOff = (rnd.nextDouble() - 0.5) * phSpread;
      double ampF = 1 + (rnd.nextDouble() - 0.5) * 2 * ampSpread;
      double yOff = (rnd.nextDouble() - 0.5) * 2 * yScatter;
      double thF = Math.max(0.05, 1 + (rnd.nextDouble() - 0.5) * 2 * thickVar);
      double twPh = rnd.nextDouble();
      double colT = rnd.nextDouble();
      double s = n == 1 ? 0.5 : j / (double) (n - 1);

      for (int k = 0; k < steps; k++) {
        double uc = xs[k] / W;
        double env = 1 - taper * (1 - Math.sin(Math.PI * Math.max(0, Math.min(1, uc))));
        double ph = phase + phOff + animPh;
        double centre = cy + yOff + amp * ampF * env * (Math.sin(TWO_PI * (uc * cycles + ph))
          + h2a * Math.sin(TWO_PI * (uc * cycles * h2f + ph * 1.7 + phOff * 2)));
        centre += nAmp * nz.fbm(uc * nScale + nOx, j * 0.91 + nOy, 1.3);
        double tw = Math.abs(Math.cos(Math.PI * (uc * twistF + twPh + animPh * 0.5)));
        double th = thick * thF * env * (1 - twist + twist * tw);
        double jt = eJit > 0 ? eJit * nz.noise(uc * jitF, j * 2.3, 4.4) : 0;
        double jb = eJit > 0 ? eJit * nz.noise(uc * jitF, j * 2.3 + 50, 4.4) : 0;
        top[k] = centre - th / 2 + jt;
        bot[k] = centre + th / 2 + jb;
      }

      Paint paint;
      if (cMode == 1) paint = awtColor(c.pal.sampleMirror(cShift + s * cCycles), 1);
      else if (cMode == 2) paint = xGradient(c.pal, -cShift * span + colT * span * 0.6, span, 0);
      else paint = grad;
      g2.setPaint(paint);

      // fill (plus soft offset copies for fuzzy edges)
      setAlpha(g2, fillA * c.opacity * (fuzz > 0 ? 1 - fuzz * 0.5 : 1));
      g2.fill(band(xs, top, bot, 0));
      if (fuzz > 0) {
        double off = fuzz * 3;
        setAlpha(g2, fillA * c.opacity * fuzz * 0.35);
        g2.fill(band(xs, top, bot, -off));
        g2.fill(band(xs, top, bot, off));
      }

      if (edgeA > 0 && edgeW > 0) {
        setAlpha(g2, edgeA * c.opacity);
        g2.setStroke(new BasicStroke((float) edgeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(polyline(xs, top, 0, steps - 1));
        g2.draw(polyline(xs, bot, 0, steps - 1));
      }

      if (inner > 0 && innerA > 0) {
        setAlpha(g2, innerA * c.opacity);
        g2.setStroke(new BasicStroke((float) innerW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int q = 1; q <= inner; q++) {
          double t = q / (double) (inner + 1);
          for (int k = 0; k < steps; k++) tmp[k] = top[k] + (bot[k] - top[k]) * t;
          g2.draw(polyline(xs, tmp, 0, steps - 1));
        }
      }
    }
    g2.setTransform(saved);
  }

  Path2D.Double band(double[] xs, double[] top, double[] bot, double dy) {
    Path2D.Double p = new Path2D.Double(Path2D.WIND_NON_ZERO);
    int n = xs.length;
    p.moveTo(xs[0], top[0] + dy);
    for (int k = 1; k < n; k++) p.lineTo(xs[k], top[k] + dy);
    for (int k = n - 1; k >= 0; k--) p.lineTo(xs[k], bot[k] + dy);
    p.closePath();
    return p;
  }
}
