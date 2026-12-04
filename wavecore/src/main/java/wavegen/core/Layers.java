package wavegen.core;

/** Layer types by name. */
public final class Layers {
  private Layers() { }

  public static final String[] TYPES = { "LineBundle", "Ribbons", "Particles" };

  public static WaveLayer create(String type) {
    WaveLayer l;
    if ("Ribbons".equals(type)) l = new RibbonLayer();
    else if ("Particles".equals(type)) l = new ParticleLayer();
    else l = new LineBundleLayer();
    l.initDefaults();
    return l;
  }
}
