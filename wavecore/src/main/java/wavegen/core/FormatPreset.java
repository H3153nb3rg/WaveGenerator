package wavegen.core;

/** Print formats, portrait base size in mm. */
public final class FormatPreset {
  public final String name;
  public final float w, h;

  public FormatPreset(String name, float w, float h) { this.name = name; this.w = w; this.h = h; }

  public static final FormatPreset[] ALL = {
    new FormatPreset("A6", 105, 148),
    new FormatPreset("A5", 148, 210),
    new FormatPreset("A4", 210, 297),
    new FormatPreset("A3", 297, 420),
    new FormatPreset("A2", 420, 594),
    new FormatPreset("30x40", 300, 400),
    new FormatPreset("40x50", 400, 500),
    new FormatPreset("Quadrat 30", 300, 300),
    new FormatPreset("Quadrat 40", 400, 400),
    new FormatPreset("Eigenes", 420, 594)
  };

  public static final float MAX_SIDE_MM = 594;   // A2 long side

  public static FormatPreset byName(String name) {
    for (FormatPreset f : ALL) if (f.name.equalsIgnoreCase(name)) return f;
    return null;
  }
}
