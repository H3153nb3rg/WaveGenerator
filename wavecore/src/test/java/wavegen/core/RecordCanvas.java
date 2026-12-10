package wavegen.core;

import java.util.ArrayList;

/** Test canvas: records every number of every drawing call, for comparisons with a tolerance. */
class RecordCanvas implements WaveCanvas {
  final ArrayList<Double> v = new ArrayList<Double>();

  private void add(double... xs) { for (double x : xs) v.add(x); }

  public void scale(double s) { add(1, s); }
  public void save() { add(2); }
  public void restore() { add(3); }
  public void rotate(double rad, double cx, double cy) { add(4, rad, cx, cy); }
  public void setAlpha(double a) { add(5, a); }
  public void setColor(int rgb, double alpha) { add(6, rgb, alpha); }
  public void setGradient(Gradient g) { add(7, g.x0, g.x1); }
  public void setVerticalGradient(int a, double y0, int b, double y1) { add(8, a, y0, b, y1); }
  public void setRadialGradient(double cx, double cy, double r, int a, int b) { add(9, cx, cy, r, a, b); }
  public void setStroke(double w, boolean round) { add(10, w, round ? 1 : 0); }
  public void strokePolyline(double[] xs, double[] ys, int a, int b) {
    add(11, a, b);
    for (int k = a; k <= b; k++) add(xs[k], ys[k]);
  }
  public void fillBand(double[] xs, double[] top, double[] bot, double dy) {
    add(12, dy);
    for (int k = 0; k < xs.length; k++) add(xs[k], top[k], bot[k]);
  }
  public void fillEllipse(double x, double y, double w, double h) { add(13, x, y, w, h); }
  public void fillRect(double x, double y, double w, double h) { add(14, x, y, w, h); }

  /** Largest difference to another recording, or infinity if the calls differ in number. */
  double maxDiff(RecordCanvas o) {
    if (o.v.size() != v.size()) return Double.POSITIVE_INFINITY;
    double m = 0;
    for (int k = 0; k < v.size(); k++) m = Math.max(m, Math.abs(v.get(k) - o.v.get(k)));
    return m;
  }
}
