package wavegen.core;

/**
 * Bars: equalizer columns or audio-waveform hairlines. Standing on a base
 * line, hanging from it, or mirrored around it. Heights come from an
 * envelope (wave packets, bell, noise) times random and smooth noise;
 * optional LED segments, peak caps, a glowing centre line.
 */
public class BarsLayer extends WaveLayer {
  public static final ParamDef[] BAR_DEFS = ParamDef.join(new ParamDef[] {
    new ParamDef("Form", "count", "Balken", 3, 600, 64, true, 24, 160),
    new ParamDef("Form", "mode", "Ausrichtung: 0 stehend 1 gespiegelt 2 hängend", 0, 2, 1, true),
    new ParamDef("Form", "centerY", "Grundlinie Y", 0, 1, 0.5f, false, 0.35f, 0.65f),
    new ParamDef("Form", "margin", "Rand links/rechts", 0, 0.45f, 0.08f, false, 0, 0.2f),
    new ParamDef("Form", "barFill", "Balkenbreite (Anteil)", 0.03f, 1, 0.55f, false, 0.12f, 0.9f),
    new ParamDef("Form", "round", "Runde Enden (0/1)", 0, 1, 0, true),
    new ParamDef("Form", "rotation", "Rotation Grad", -90, 90, 0, false, -10, 10),

    new ParamDef("Höhe", "height", "Höhe mm", 0, 300, 90, false, 30, 160),
    new ParamDef("Höhe", "randomness", "Zufall je Balken", 0, 1, 0.6f, false),
    new ParamDef("Höhe", "smoothAmt", "Weicher Noise-Anteil", 0, 1, 0.3f, false),
    new ParamDef("Höhe", "noiseScale", "Noise Größe", 0.2f, 20, 4, false, 1, 10),
    new ParamDef("Höhe", "minHeight", "Mindesthöhe mm", 0, 30, 0.8f, false, 0, 4),
    new ParamDef("Höhe", "quantize", "Stufen (0 = stufenlos)", 0, 24, 0, true, 0, 0)
  }, Shapes.envDefs(2, 3, 1.2f, 0.06f), new ParamDef[] {
    new ParamDef("Segmente", "segHeight", "LED-Segment mm (0 = durchgehend)", 0, 20, 0, false, 0, 0),
    new ParamDef("Segmente", "segGap", "Segment-Abstand mm", 0, 8, 0.8f, false, 0.3f, 2),
    new ParamDef("Segmente", "peakCap", "Spitzen-Kappe (0/1)", 0, 1, 0, true),
    new ParamDef("Segmente", "capGap", "Kappen-Abstand mm", 0, 20, 2.5f, false, 1, 6),

    new ParamDef("Mittellinie", "centerLine", "Mittellinie Deckkraft", 0, 1, 0, false, 0, 1),
    new ParamDef("Mittellinie", "centerWidth", "Mittellinie mm", 0.05f, 10, 1, false, 0.2f, 3),

    new ParamDef("Linie", "alpha", "Deckkraft", 0, 1, 1, false, 0.6f, 1)
  }, Shapes.glowDefs(0.25f, 2, 0), new ParamDef[] {
    new ParamDef("Fuzzy", "xJitter", "Versatz x (Anteil)", 0, 1, 0, false, 0, 0.4f),
    new ParamDef("Fuzzy", "alphaVar", "Deckkraft-Streuung", 0, 1, 0, false, 0, 0.5f),
    new ParamDef("Fuzzy", "widthVar", "Breiten-Streuung", 0, 1, 0, false, 0, 0.5f),
    new ParamDef("Fuzzy", "dropout", "Lücken", 0, 1, 0, false, 0, 0.2f),

    new ParamDef("Farbe", "colorMode", "Farbe: 0 X-Verlauf 1 vertikal 2 nach Höhe 3 Zufall", 0, 3, 0, true),
    new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25f, 4, 1, false, 0.5f, 2),
    new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

    new ParamDef("Animation", "animPhase", "Hüllen-Zyklen je Loop", -4, 4, 1, true, -2, 2),
    new ParamDef("Animation", "animNoise", "Höhen-Bewegung je Loop", 0, 2, 0.8f, false, 0, 1.5f)
  }, WaveLayer.SOUND_DEFS);

  public String type() { return "Bars"; }
  public String label() { return "Balken"; }
  public ParamDef[] defs() { return BAR_DEFS; }

  public void render(RenderCtx c) {
    WaveCanvas g = c.canvas;
    double W = c.W, H = c.H;
    Noise3 nz = new Noise3(c.seed ^ 0xBB67AE8584CAA73BL);

    int n = i("count"), mode = i("mode");
    double rot = Math.toRadians(f("rotation"));
    double margin = f("margin");
    double xa = margin * W, xb = (1 - margin) * W;
    double slot = (xb - xa) / n;
    double cy = f("centerY") * H, height = f("height");
    double rndAmt = f("randomness"), smooth = f("smoothAmt"), nScale = f("noiseScale"), minH = f("minHeight");
    int quant = i("quantize");
    double bw0 = slot * f("barFill");
    boolean round = i("round") == 1;
    double seg = f("segHeight"), segGap = f("segGap");
    boolean cap = i("peakCap") == 1;
    double capGap = f("capGap");
    double cLineA = f("centerLine"), cLineW = f("centerWidth");
    double alpha = f("alpha");
    double glow = f("glow"), glowW = f("glowWidth"), light = f("coreLight");
    double xJit = f("xJitter"), aVar = f("alphaVar"), wVar = f("widthVar"), drop = f("dropout");
    int cMode = i("colorMode");
    double cCycles = f("colorCycles"), cShift = f("colorShift");

    double theta = c.anim * Math.PI * 2;
    double animPh = i("animPhase") * c.anim;
    double an = f("animNoise");
    double nOx = an * Math.cos(theta), nOy = an * Math.sin(theta);

    double span = (xb - xa) / cCycles;
    Gradient grad = new Gradient(c.pal, xa - cShift * span, span);
    int colBase = c.pal.sampleMirror(cShift), colTip = c.pal.sampleMirror(cShift + cCycles);
    double[] gain = soundGains(c, n, false);   // bars have no depth: 0 = left

    g.save();
    g.rotate(rot, W / 2, H / 2);

    BarPaint bp = new BarPaint();
    bp.grad = grad; bp.base = colBase; bp.tip = colTip; bp.cy = cy; bp.full = height + minH;
    bp.mode = cMode;
    double[] px = new double[2], py = new double[2];
    for (int k = 0; k < n; k++) {
      if (drop > 0 && Shapes.hash01(c.seed, k, 6) < drop) continue;
      double t = (k + 0.5) / n;
      double x = xa + (k + 0.5) * slot + (xJit > 0 ? xJit * slot * (Shapes.hash01(c.seed, k, 7) - 0.5) : 0);
      double r = Shapes.morph(c.seed, k, theta, an);
      double sm = MathF.clamp01(0.5 + 0.9 * nz.fbm(t * nScale + nOx, 12.7 + nOy, 0.3));
      double v = (1 - smooth) * (1 - rndAmt + rndAmt * r) + smooth * sm;
      double env = Shapes.envelope(this, t, animPh, nz, nOx, nOy);
      double hn = MathF.clamp01(v * env * (gain != null ? gain[k] : 1));
      if (quant > 0) hn = Math.ceil(hn * quant) / quant;
      double h = minH + height * hn;
      double bw = Math.max(0.03, bw0 * (1 + wVar * (Shapes.hash01(c.seed, k, 8) * 2 - 1)));
      double a = alpha * c.opacity * (1 - aVar * Shapes.hash01(c.seed, k, 10));
      if (cMode == 2) bp.solid = c.pal.sampleMirror(cShift + cCycles * hn);
      else if (cMode == 3) bp.solid = c.pal.get((int) (Shapes.hash01(c.seed, k, 5) * Math.max(1, c.pal.size())));
      px[0] = x; px[1] = x;

      // side -1 = upwards (smaller y), +1 = downwards
      for (int side = -1; side <= 1; side += 2) {
        if (mode == 0 && side == 1) continue;
        if (mode == 2 && side == -1) continue;
        bp.side = side;
        double tip = cy + side * h;
        if (seg > 0) {
          double pitch = seg + segGap;
          int segs = Math.max(1, (int) Math.floor((h + segGap) / pitch));
          for (int q = 0; q < segs; q++) {
            double y0 = cy + side * (q * pitch + (mode == 1 ? segGap * 0.5 : 0)), y1 = y0 + side * seg;
            column(g, bp, px, py, y0, y1, bw, a, glow, glowW, light, c.opacity, false);
          }
        } else {
          double y1 = tip;
          if (round && h > bw) y1 = tip - side * bw / 2;   // round caps reach out by half the width
          column(g, bp, px, py, cy, y1, bw, a, glow, glowW, light, c.opacity, round);
        }
        if (cap) {
          double ch = seg > 0 ? seg : Math.max(0.3, bw * 0.4);
          double y0 = tip + side * capGap;
          column(g, bp, px, py, y0, y0 + side * ch, bw, a, glow, glowW, light, c.opacity, false);
        }
      }
    }

    if (cLineA > 0) {
      double[] lx = { xa - slot * 0.5, xb + slot * 0.5 }, ly = { cy, cy };
      g.setGradient(grad);
      Shapes.glowStroke(g, lx, ly, 0, 1, cLineW, cLineA * c.opacity, Math.max(glow, 0.5), Math.max(glowW, cLineW * 2), light, c.opacity, true);
    }
    g.restore();
  }

  /** How a bar is painted; set again before every stroke because the bright core turns the paint white. */
  private static final class BarPaint {
    int mode, base, tip, solid, side;
    Gradient grad;
    double cy, full;

    void apply(WaveCanvas g) {
      if (mode == 1) g.setVerticalGradient(base, cy, tip, cy + side * full);
      else if (mode == 2 || mode == 3) g.setColor(solid, 1);
      else g.setGradient(grad);
    }
  }

  private static void column(WaveCanvas g, BarPaint bp, double[] px, double[] py, double y0, double y1, double bw,
                             double a, double glow, double glowW, double light, double opacity, boolean round) {
    bp.apply(g);
    py[0] = y0; py[1] = y1;
    Shapes.glowStroke(g, px, py, 0, 1, bw, a, glow, glowW, light, opacity, round);
  }
}
