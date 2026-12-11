package wavegen.core;

import java.util.Arrays;
import java.util.Random;

/**
 * Particle field: a grid of dots lifted by noise into a 3D height field and
 * seen through a tilted perspective camera. Three variants: organic,
 * terraces, ridges. Depth sorted and fully seed-reproducible.
 */
public class ParticleLayer extends WaveLayer {
  public static final ParamDef[] PARTICLE_DEFS = ParamDef.concat(new ParamDef[] {
    new ParamDef("Form", "cols", "Punkte quer", 5, 300, 45, true, 25, 120),
    new ParamDef("Form", "rows", "Punkte tief", 5, 300, 45, true, 25, 120),
    new ParamDef("Form", "fieldW", "Feldbreite x Bildbreite", 0.3f, 3, 1.0f, false, 0.7f, 1.8f),
    new ParamDef("Form", "fieldD", "Feldtiefe x Bildbreite", 0.3f, 3, 1.0f, false, 0.7f, 2),
    new ParamDef("Form", "centerY", "Position Y", 0, 1, 0.5f, false, 0.35f, 0.65f),

    new ParamDef("Kamera", "tilt", "Neigung Grad", 0, 90, 55, false, 35, 75),
    new ParamDef("Kamera", "rotZ", "Drehung Grad", -90, 90, 10, false, -45, 45),
    new ParamDef("Kamera", "perspective", "Kameraabstand", 0.6f, 8, 2, false, 1, 4),

    new ParamDef("Welle", "mode", "Form: 0 organisch 1 Terrassen 2 Kämme", 0, 2, 0, true),
    new ParamDef("Welle", "height", "Höhe mm", 0, 300, 70, false, 20, 140),
    new ParamDef("Welle", "noiseScale", "Noise Größe", 0.2f, 12, 2.4f, false, 1, 5),
    new ParamDef("Welle", "terraces", "Terrassen-Stufen", 2, 24, 8, true, 3, 14),
    new ParamDef("Welle", "ridgePow", "Kamm-Schärfe", 1, 6, 3, false, 1.5f, 4),
    new ParamDef("Welle", "swell", "Dünung Stärke", 0, 1, 0, false, 0, 0.6f),
    new ParamDef("Welle", "swellFreq", "Dünung Wellen", 0.2f, 8, 2, false, 0.5f, 4),
    new ParamDef("Welle", "flow", "Strömung (Noise-Versatz)", 0, 20, 0, false),

    new ParamDef("Partikel", "dotSize", "Punktgröße mm", 0.05f, 8, 2.4f, false, 0.8f, 4),
    new ParamDef("Partikel", "sizeByDepth", "Größe nach Nähe", 0, 1, 0.6f, false),
    new ParamDef("Partikel", "dotAlpha", "Deckkraft", 0, 1, 0.9f, false, 0.5f, 1),
    new ParamDef("Partikel", "fog", "Nebel hinten", 0, 1, 0.35f, false, 0, 0.7f),
    new ParamDef("Partikel", "lineAlpha", "Linien quer Deckkraft", 0, 1, 0, false, 0, 0.4f),
    new ParamDef("Partikel", "lineWidth", "Linien mm", 0.03f, 1, 0.15f, false, 0.05f, 0.4f),

    new ParamDef("Fuzzy", "jitter", "Raster-Zittern", 0, 1, 0, false, 0, 0.5f),
    new ParamDef("Fuzzy", "dropout", "Lücken", 0, 1, 0, false, 0, 0.3f),
    new ParamDef("Fuzzy", "sizeVar", "Größen-Streuung", 0, 1, 0, false, 0, 0.6f),

    new ParamDef("Farbe", "colorMode", "Farbe: 0 Höhe 1 X-Verlauf 2 Tiefe", 0, 2, 0, true),
    new ParamDef("Farbe", "colorCycles", "Paletten-Wiederholungen", 0.25f, 4, 1, false, 0.5f, 2),
    new ParamDef("Farbe", "colorShift", "Paletten-Verschiebung", 0, 1, 0, false),

    new ParamDef("Animation", "animPhase", "Dünung-Zyklen je Loop", -4, 4, 1, true, -2, 2),
    new ParamDef("Animation", "animNoise", "Noise-Drift je Loop", 0, 3, 0.6f, false, 0, 1.5f)
  }, WaveLayer.SOUND_DEFS);

  public String type() { return "Particles"; }
  public String label() { return "Partikelfeld"; }
  public ParamDef[] defs() { return PARTICLE_DEFS; }

  public void render(RenderCtx c) {
    WaveCanvas g = c.canvas;
    double W = c.W, H = c.H;
    Random rnd = new Random(c.seed);
    Noise3 nz = new Noise3(c.seed ^ 0x3C6EF372FE94F82AL);

    int cols = i("cols"), rows = i("rows");
    double Wf = f("fieldW") * W, Df = f("fieldD") * W;
    double cx = W / 2, cy = f("centerY") * H;
    double tilt = Math.toRadians(f("tilt")), rz = Math.toRadians(f("rotZ"));
    double camDist = f("perspective") * Wf;
    int mode = i("mode");
    double height = f("height"), nScale = f("noiseScale"), ridgePow = f("ridgePow");
    int terr = i("terraces");
    double swell = f("swell"), swellF = f("swellFreq"), flow = f("flow");
    double dot = f("dotSize"), sizeDepth = f("sizeByDepth"), dotA = f("dotAlpha"), fog = f("fog");
    double lineA = f("lineAlpha"), lineW = f("lineWidth");
    double jit = f("jitter"), drop = f("dropout"), sizeVar = f("sizeVar");
    int cMode = i("colorMode");
    double cCycles = f("colorCycles"), cShift = f("colorShift");

    double theta = c.anim * Math.PI * 2;
    double an = f("animNoise");
    double nOx = an * Math.cos(theta), nOy = an * Math.sin(theta);
    double swellPh = i("animPhase") * c.anim;

    double cosT = Math.cos(tilt), sinT = Math.sin(tilt), cosZ = Math.cos(rz), sinZ = Math.sin(rz);
    double dx = Wf / Math.max(1, cols - 1), dy = Df / Math.max(1, rows - 1);

    int n = cols * rows;
    double[] sx = new double[n], sy = new double[n], near = new double[n], hz = new double[n], sc = new double[n], sz = new double[n];
    boolean[] skip = new boolean[n];
    double nearMin = Double.MAX_VALUE, nearMax = -Double.MAX_VALUE;

    // sound: height of the front row, inherited delayed and damped towards the back
    double[] gain = soundGains(c, rows);

    for (int r = 0; r < rows; r++) {
      for (int q = 0; q < cols; q++) {
        int k = r * cols + q;
        // fixed random draws per point, independent of resolution
        double jx = (rnd.nextDouble() - 0.5f) * jit * dx;
        double jy = (rnd.nextDouble() - 0.5f) * jit * dy;
        skip[k] = rnd.nextDouble() < drop;
        sz[k] = 1 + (rnd.nextDouble() - 0.5f) * 2 * sizeVar;

        double x = -Wf / 2 + q * dx + jx, y = -Df / 2 + r * dy + jy;
        double u = (x / Wf + 0.5f) * nScale, v = (y / Df + 0.5f) * nScale + flow;
        double nv = 0.5f + 0.6f * nz.fbm(u + nOx, v + nOy, 0.37f);
        nv = Math.max(0, Math.min(1, nv));
        double z;
        if (mode == 1) {
          double st = Math.floor(nv * terr) / terr;
          z = (st - 0.5f) * 2 * height;
        } else if (mode == 2) {
          double ridge = 1 - Math.abs(nv * 2 - 1);
          z = Math.pow(ridge, ridgePow) * height * 1.6f - height * 0.4f;
        } else {
          z = (nv - 0.5f) * 2 * height;
        }
        if (swell > 0) z += swell * height * Math.sin(MathF.TWO_PI * ((y / Df + 0.5f) * swellF + swellPh));
        if (gain != null) z *= gain[r];   // row 0 is the back, rows-1 the front (= last index)
        hz[k] = z;

        // camera: turn around the vertical axis, then tilt towards the viewer
        double xr = x * cosZ - y * sinZ, yr = x * sinZ + y * cosZ;
        double screenY = yr * cosT - z * sinT;
        double nr = yr * sinT + z * cosT;           // > 0 = closer to the camera
        double s = camDist / Math.max(camDist * 0.05f, camDist - nr);
        sx[k] = cx + xr * s;
        sy[k] = cy + screenY * s;
        sc[k] = s;
        near[k] = nr;
        nearMin = Math.min(nearMin, nr);
        nearMax = Math.max(nearMax, nr);
      }
    }
    double nearSpan = Math.max(1e-6f, nearMax - nearMin);
    double hMin = mode == 2 ? -0.4f * height : -height - swell * height;
    double hMax = mode == 2 ? 1.2f * height : height + swell * height;
    double hSpan = Math.max(1e-6f, hMax - hMin);

    // lines along x, drawn first and from back to front by row depth
    if (lineA > 0) {
      g.setStroke(lineW, true);
      Integer[] rowOrder = new Integer[rows];
      final double[] rowNear = new double[rows];
      for (int r = 0; r < rows; r++) {
        rowOrder[r] = r;
        double sum = 0;
        for (int q = 0; q < cols; q++) sum += near[r * cols + q];
        rowNear[r] = sum / cols;
      }
      Arrays.sort(rowOrder, (a, b) -> Double.compare(rowNear[a], rowNear[b]));
      for (int r : rowOrder) {
        double depthT = (rowNear[r] - nearMin) / nearSpan;
        int col = c.pal.sampleMirror(cShift + depthT * cCycles);
        if (cMode != 2) {
          double hAvg = 0;
          for (int q = 0; q < cols; q++) hAvg += hz[r * cols + q];
          col = c.pal.sampleMirror(cShift + ((hAvg / cols - hMin) / hSpan) * cCycles);
        }
        g.setAlpha(1);
        g.setColor(col, lineA * c.opacity * (1 - fog * (1 - depthT)));
        g.strokePolyline(sx, sy, r * cols, r * cols + cols - 1);
      }
    }

    // dots, back to front
    Integer[] order = new Integer[n];
    for (int k = 0; k < n; k++) order[k] = k;
    final double[] nearF = near;
    Arrays.sort(order, (a, b) -> Double.compare(nearF[a], nearF[b]));

    g.setAlpha(1);
    for (int k : order) {
      if (skip[k]) continue;
      double depthT = (near[k] - nearMin) / nearSpan;
      double t;
      if (cMode == 1) t = sx[k] / W;
      else if (cMode == 2) t = depthT;
      else t = (hz[k] - hMin) / hSpan;
      int col = c.pal.sampleMirror(cShift + t * cCycles);
      double a = dotA * c.opacity * (1 - fog * (1 - depthT));
      if (a <= 0.002f) continue;
      double d = dot * (1 + sizeDepth * (sc[k] - 1)) * sz[k];
      if (d <= 0.01f) continue;
      g.setColor(col, a);
      g.fillEllipse(sx[k] - d / 2, sy[k] - d / 2, d, d);
    }
  }
}
