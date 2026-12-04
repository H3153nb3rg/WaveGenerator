package wavegen.core;

/**
 * The drawing surface the core renders onto. Coordinates are millimetres
 * after {@link #scale}. Desktop implements it with Java2D, an Android app
 * with android.graphics.Canvas. Everything the wave layers need is here,
 * nothing more.
 *
 * <p>Semantics follow Java2D: {@link #setAlpha} is a layer-wide opacity
 * applied on top of the current paint (SRC_OVER with extra alpha), a solid
 * colour can carry its own alpha as well.
 */
public interface WaveCanvas {
  /** Uniform scale, called once per frame before anything else. */
  void scale(double s);

  /** Pushes the transform and the alpha. */
  void save();

  /** Pops what {@link #save} pushed. */
  void restore();

  /** Rotates by rad radians around (cx, cy). */
  void rotate(double rad, double cx, double cy);

  /** Extra opacity 0..1 for everything drawn next (SRC_OVER). */
  void setAlpha(double a);

  /** Solid paint, colour 0xRRGGBB, alpha 0..1 (rounded to 1/255). */
  void setColor(int rgb, double alpha);

  /** Paint that runs along x, see {@link Gradient}. */
  void setGradient(Gradient g);

  /** Vertical two-colour gradient from y0 to y1 (clamped outside). */
  void setVerticalGradient(int rgb1, double y0, int rgb2, double y1);

  /** Radial two-colour gradient. */
  void setRadialGradient(double cx, double cy, double radius, int rgbInner, int rgbOuter);

  /** Stroke width in mm. round: round caps and joins, else butt caps with round joins. */
  void setStroke(double width, boolean round);

  /** Strokes the polyline through points a..b (inclusive). */
  void strokePolyline(double[] xs, double[] ys, int a, int b);

  /** Fills the closed band between top[] and bot[] (shifted by dy), non-zero winding. */
  void fillBand(double[] xs, double[] top, double[] bot, double dy);

  /** Fills the ellipse inside the given frame. */
  void fillEllipse(double x, double y, double w, double h);

  void fillRect(double x, double y, double w, double h);
}
