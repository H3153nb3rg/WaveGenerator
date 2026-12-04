// Bridge to the shared core (code/wavecore.jar, built from ../wavecore).
// The wave maths, the model, palettes, JSON and the sound analysis live in
// the core, so the Android app uses exactly the same code. This tab only
// adds the Java2D drawing surface and a few short names for the UI code.

FormatPreset[] FORMATS = FormatPreset.ALL;
final float MAX_SIDE_MM = FormatPreset.MAX_SIDE_MM;
String[] HARMONIES = PaletteGenerator.HARMONIES;

String hexOf(int rgb) { return Colors.hexOf(rgb); }
Integer parseHex(String s) { return Colors.parseHex(s); }

java.awt.Color awtColor(int rgb, double alpha) {
  int a = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255);
  return new java.awt.Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, a);
}

// Preview, PNG export and video all render through here.
class Renderer {
  void render(Composition c, Graphics2D g2, double pxPerMm, double anim, SoundSource sound) {
    SceneRenderer.render(c, new Java2DCanvas(g2), pxPerMm, anim, sound);
  }

  // Renders into a fresh RGB image of the given pixel size, scaled to cover it.
  BufferedImage renderImage(Composition c, int wPx, int hPx, double anim, SoundSource sound) {
    BufferedImage img = new BufferedImage(wPx, hPx, BufferedImage.TYPE_INT_RGB);
    Graphics2D g2 = img.createGraphics();
    double s = Math.max(wPx / (double) c.fullW(), hPx / (double) c.fullH());
    g2.translate((wPx - c.fullW() * s) / 2, (hPx - c.fullH() * s) / 2);
    render(c, g2, s, anim, sound);
    g2.dispose();
    return img;
  }
}

// WaveCanvas on top of Java2D.
class Java2DCanvas implements WaveCanvas {
  final Graphics2D g2;
  final ArrayDeque<AffineTransform> transforms = new ArrayDeque<AffineTransform>();
  final ArrayDeque<Composite> composites = new ArrayDeque<Composite>();
  final Ellipse2D.Double ellipse = new Ellipse2D.Double();
  Gradient lastGradient;
  Paint lastGradientPaint;

  Java2DCanvas(Graphics2D g2) {
    this.g2 = g2;
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g2.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
  }

  public void scale(double s) { g2.scale(s, s); }

  public void save() {
    transforms.push(g2.getTransform());
    composites.push(g2.getComposite());
  }

  public void restore() {
    g2.setTransform(transforms.pop());
    g2.setComposite(composites.pop());
  }

  public void rotate(double rad, double cx, double cy) { g2.rotate(rad, cx, cy); }

  public void setAlpha(double a) {
    g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, a))));
  }

  public void setColor(int rgb, double alpha) { g2.setPaint(awtColor(rgb, alpha)); }

  public void setGradient(Gradient g) {
    if (g != lastGradient) {
      java.awt.Color[] cs = new java.awt.Color[g.colors.length];
      for (int k = 0; k < cs.length; k++) cs[k] = awtColor(g.colors[k], 1);
      lastGradientPaint = new LinearGradientPaint(new Point2D.Double(g.x0, 0), new Point2D.Double(g.x1, 0),
        g.fractions, cs, MultipleGradientPaint.CycleMethod.REFLECT);
      lastGradient = g;
    }
    g2.setPaint(lastGradientPaint);
  }

  public void setVerticalGradient(int rgb1, double y0, int rgb2, double y1) {
    g2.setPaint(new GradientPaint(0, (float) y0, awtColor(rgb1, 1), 0, (float) y1, awtColor(rgb2, 1)));
  }

  public void setRadialGradient(double cx, double cy, double radius, int rgbInner, int rgbOuter) {
    g2.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) radius,
      new float[] {0, 1}, new java.awt.Color[] {awtColor(rgbInner, 1), awtColor(rgbOuter, 1)}));
  }

  public void setStroke(double width, boolean round) {
    g2.setStroke(new BasicStroke((float) width, round ? BasicStroke.CAP_ROUND : BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
  }

  public void strokePolyline(double[] xs, double[] ys, int a, int b) {
    Path2D.Double path = new Path2D.Double();
    path.moveTo(xs[a], ys[a]);
    for (int k = a + 1; k <= b; k++) path.lineTo(xs[k], ys[k]);
    g2.draw(path);
  }

  public void fillBand(double[] xs, double[] top, double[] bot, double dy) {
    Path2D.Double p = new Path2D.Double(Path2D.WIND_NON_ZERO);
    int n = xs.length;
    p.moveTo(xs[0], top[0] + dy);
    for (int k = 1; k < n; k++) p.lineTo(xs[k], top[k] + dy);
    for (int k = n - 1; k >= 0; k--) p.lineTo(xs[k], bot[k] + dy);
    p.closePath();
    g2.fill(p);
  }

  public void fillEllipse(double x, double y, double w, double h) {
    ellipse.setFrame(x, y, w, h);
    g2.fill(ellipse);
  }

  public void fillRect(double x, double y, double w, double h) {
    g2.fill(new Rectangle2D.Double(x, y, w, h));
  }
}
