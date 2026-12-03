// One renderer for preview, PNG export and video. It draws with Java2D
// directly in millimetre space, so the preview and a 360 dpi print show
// the same image, just at different pixel densities.

class Renderer {

  void render(Composition c, Graphics2D g2, double pxPerMm, double anim) {
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g2.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);

    AffineTransform base = g2.getTransform();
    Composite baseComp = g2.getComposite();
    g2.scale(pxPerMm, pxPerMm);
    double W = c.fullW(), H = c.fullH();

    drawBackground(c, g2, W, H);

    for (WaveLayer l : c.layers) {
      if (!l.visible || l.opacity <= 0) continue;
      RenderCtx ctx = new RenderCtx();
      ctx.g2 = g2;
      ctx.W = W; ctx.H = H;
      ctx.pxPerMm = pxPerMm;
      ctx.stepMm = Math.max(0.12, 1.5 / pxPerMm);
      ctx.anim = anim;
      ctx.seed = l.layerSeed(c.seed);
      ctx.pal = c.paletteFor(l);
      ctx.opacity = l.opacity;
      AffineTransform t = g2.getTransform();
      try {
        l.render(ctx);
      } catch (Exception e) {
        println("Layer " + l.id + " Fehler: " + e);
      }
      g2.setTransform(t);
      g2.setComposite(baseComp);
    }

    drawGrain(c, g2, W, H);

    g2.setComposite(baseComp);
    g2.setTransform(base);
  }

  void drawBackground(Composition c, Graphics2D g2, double W, double H) {
    Rectangle2D.Double r = new Rectangle2D.Double(-1, -1, W + 2, H + 2);
    if (c.bgMode == 1) {
      g2.setPaint(new GradientPaint(0, 0, awtColor(c.bg1, 1), 0, (float) H, awtColor(c.bg2, 1)));
    } else if (c.bgMode == 2) {
      float rad = (float) (Math.hypot(W, H) / 2);
      g2.setPaint(new RadialGradientPaint(new Point2D.Double(W / 2, H / 2), rad,
        new float[] {0, 1}, new java.awt.Color[] {awtColor(c.bg1, 1), awtColor(c.bg2, 1)}));
    } else {
      g2.setPaint(awtColor(c.bg1, 1));
    }
    g2.fill(r);
  }

  // Paper grain: tiny dots, density per cm², deterministic from the seed.
  void drawGrain(Composition c, Graphics2D g2, double W, double H) {
    if (c.grainAmount <= 0) return;
    Random r = new Random(mixSeed(c.seed ^ 0xA5A5A5A5L));
    long count = Math.round(c.grainAmount * 60 * (W * H / 100.0));
    int tone = Math.round(c.grainTone * 255);
    int rgb = (tone << 16) | (tone << 8) | tone;
    g2.setComposite(AlphaComposite.SrcOver);
    Ellipse2D.Double e = new Ellipse2D.Double();
    for (long k = 0; k < count; k++) {
      double x = r.nextDouble() * W, y = r.nextDouble() * H;
      double s = c.grainSize * (0.4 + r.nextDouble());
      double a = 0.04 + 0.22 * r.nextDouble();
      g2.setPaint(awtColor(rgb, a));
      e.setFrame(x - s / 2, y - s / 2, s, s);
      g2.fill(e);
    }
  }

  // Renders into a fresh RGB image of the given pixel size, scaled to cover it.
  BufferedImage renderImage(Composition c, int wPx, int hPx, double anim) {
    BufferedImage img = new BufferedImage(wPx, hPx, BufferedImage.TYPE_INT_RGB);
    Graphics2D g2 = img.createGraphics();
    double s = Math.max(wPx / (double) c.fullW(), hPx / (double) c.fullH());
    g2.translate((wPx - c.fullW() * s) / 2, (hPx - c.fullH() * s) / 2);
    render(c, g2, s, anim);
    g2.dispose();
    return img;
  }
}
