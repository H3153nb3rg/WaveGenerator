package wavegen.core;

/** Test canvas: folds every drawing call into one hash, so two renders can be compared without pixels. */
class HashCanvas implements WaveCanvas {
  long h = 1125899906842597L;
  int calls = 0;

  private void mix(double... v) {
    calls++;
    for (double x : v) h = 31 * h + Double.doubleToLongBits(x);
  }

  public void scale(double s) { mix(1, s); }
  public void save() { mix(2); }
  public void restore() { mix(3); }
  public void rotate(double rad, double cx, double cy) { mix(4, rad, cx, cy); }
  public void setAlpha(double a) { mix(5, a); }
  public void setColor(int rgb, double alpha) { mix(6, rgb, alpha); }
  public void setGradient(Gradient g) { mix(7, g.x0, g.x1, g.colors[0], g.colors[31]); }
  public void setVerticalGradient(int a, double y0, int b, double y1) { mix(8, a, y0, b, y1); }
  public void setRadialGradient(double cx, double cy, double r, int a, int b) { mix(9, cx, cy, r, a, b); }
  public void setStroke(double w, boolean round) { mix(10, w, round ? 1 : 0); }
  public void strokePolyline(double[] xs, double[] ys, int a, int b) {
    mix(11, a, b);
    for (int k = a; k <= b; k++) mix(xs[k], ys[k]);
  }
  public void fillBand(double[] xs, double[] top, double[] bot, double dy) {
    mix(12, dy);
    for (int k = 0; k < xs.length; k++) mix(xs[k], top[k], bot[k]);
  }
  public void fillEllipse(double x, double y, double w, double hh) { mix(13, x, y, w, hh); }
  public void fillRect(double x, double y, double w, double hh) { mix(14, x, y, w, hh); }
}
