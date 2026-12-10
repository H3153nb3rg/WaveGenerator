package wavegen.core;

/** Layer types by name. */
public final class Layers {
  private Layers() { }

  public static final String[] TYPES = { "LineBundle", "Ribbons", "Particles", "Signal", "Bars", "Areas" };

  public static WaveLayer create(String type) {
    WaveLayer l;
    if ("Ribbons".equals(type)) l = new RibbonLayer();
    else if ("Particles".equals(type)) l = new ParticleLayer();
    else if ("Signal".equals(type)) l = new SignalLayer();
    else if ("Bars".equals(type)) l = new BarsLayer();
    else if ("Areas".equals(type)) l = new AreasLayer();
    else l = new LineBundleLayer();
    l.initDefaults();
    return l;
  }
}
