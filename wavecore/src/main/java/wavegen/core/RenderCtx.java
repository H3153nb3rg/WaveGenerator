package wavegen.core;

import wavegen.core.sound.SoundSource;

/** Everything a layer needs to draw itself. Coordinates are millimetres. */
public final class RenderCtx {
  public WaveCanvas canvas;
  public double W, H;           // full canvas incl. bleed, mm
  public double pxPerMm;
  public double stepMm;         // sampling step along x
  public double anim;           // animation phase 0..1 (one loop)
  public long seed;             // this layer's seed
  public Palette pal;
  public float opacity;
  public SoundSource sound;     // null = no sound
}
