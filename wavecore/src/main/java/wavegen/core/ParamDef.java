package wavegen.core;

/**
 * One adjustable parameter of a layer type. One ParamDef list per layer
 * type drives the UI sliders, the JSON fields and the randomizer, so a new
 * parameter only has to be declared once.
 */
public final class ParamDef {
  public final String key, label, group;
  public final float min, max, def;
  public final float rmin, rmax;      // range used by "Alles würfeln"
  public final boolean isInt;

  public ParamDef(String group, String key, String label, float min, float max, float def, boolean isInt) {
    this(group, key, label, min, max, def, isInt, min, max);
  }

  public ParamDef(String group, String key, String label, float min, float max, float def, boolean isInt, float rmin, float rmax) {
    this.group = group; this.key = key; this.label = label;
    this.min = min; this.max = max; this.def = def; this.isInt = isInt;
    this.rmin = rmin; this.rmax = rmax;
  }

  /** Concatenates parameter lists (used to append the shared sound group). */
  public static ParamDef[] concat(ParamDef[] a, ParamDef[] b) {
    ParamDef[] r = new ParamDef[a.length + b.length];
    System.arraycopy(a, 0, r, 0, a.length);
    System.arraycopy(b, 0, r, a.length, b.length);
    return r;
  }

  /** Concatenates any number of parameter lists. */
  public static ParamDef[] join(ParamDef[]... parts) {
    int n = 0;
    for (ParamDef[] a : parts) n += a.length;
    ParamDef[] r = new ParamDef[n];
    int o = 0;
    for (ParamDef[] a : parts) { System.arraycopy(a, 0, r, o, a.length); o += a.length; }
    return r;
  }
}
